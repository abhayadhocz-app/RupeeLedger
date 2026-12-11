package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.CategoryEntity
import com.example.data.local.DefaultCategories
import com.example.data.local.MerchantRuleEntity
import com.example.data.local.RupeeLedgerDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import kotlinx.coroutines.flow.Flow

class LedgerRepository(
    private val database: RupeeLedgerDatabase
) {
    private val accountDao = database.accountDao()
    private val transactionDao = database.transactionDao()
    private val categoryDao = database.categoryDao()
    private val merchantRuleDao = database.merchantRuleDao()

    val accounts: Flow<List<AccountEntity>> = accountDao.observeAllAccounts()
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAllTransactions()
    val uncategorizedTransactions: Flow<List<TransactionEntity>> =
        transactionDao.observeUncategorizedTransactions()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAllCategories()
    val merchantRules: Flow<List<MerchantRuleEntity>> = merchantRuleDao.observeAllRules()

    suspend fun ensureSeedData() {
        val existingCategories = categoryDao.getAllCategoriesOnce()
        if (existingCategories.isEmpty()) {
            categoryDao.insertAll(DefaultCategories.all)
        }
    }

    suspend fun getAllAccountsOnce(): List<AccountEntity> = accountDao.getAllAccountsOnce()

    suspend fun getAllTransactionsOnce(): List<TransactionEntity> =
        transactionDao.getAllTransactionsOnce()

    suspend fun getAllCategoriesOnce(): List<CategoryEntity> = categoryDao.getAllCategoriesOnce()

    suspend fun getAllMerchantRulesOnce(): List<MerchantRuleEntity> =
        merchantRuleDao.getAllRulesOnce()

    suspend fun addAccount(account: AccountEntity): Long = accountDao.insertAccount(account)

    suspend fun updateAccount(account: AccountEntity) = accountDao.updateAccount(account)

    suspend fun deleteAccount(account: AccountEntity) = accountDao.deleteAccount(account)

    /**
     * Completes onboarding by inserting all configured bank accounts, cash balance,
     * and credit cards inside a single Room transaction.
     */
    suspend fun saveInitialAccounts(
        bankAccounts: List<AccountEntity>,
        cashBalance: Double,
        creditCards: List<AccountEntity>
    ) {
        database.withTransaction {
            ensureSeedData()
            val existing = accountDao.getAllAccountsOnce()
            if (existing.isEmpty()) {
                bankAccounts.forEach { accountDao.insertAccount(it) }
                accountDao.insertAccount(
                    AccountEntity(
                        name = "Cash in Hand",
                        type = AccountType.CASH,
                        balance = cashBalance,
                        colorHex = 0xFF15803D
                    )
                )
                creditCards.forEach { accountDao.insertAccount(it) }
            }
        }
    }

    /**
     * Records a new transaction and atomically adjusts account balances according to
     * double-entry-safe ledger rules. Returns null if deduplicated via smsHash.
     */
    suspend fun recordTransaction(transaction: TransactionEntity): Long? {
        return database.withTransaction {
            if (transaction.smsHash != null) {
                val existingCount = transactionDao.countBySmsHash(transaction.smsHash)
                if (existingCount > 0) return@withTransaction null
            }
            val insertedId = transactionDao.insertTransaction(transaction)
            if (insertedId == -1L) return@withTransaction null
            applyBalanceEffect(transaction, reverse = false)
            insertedId
        }
    }

    /**
     * Edits an existing transaction by atomically reversing the previous balance effect
     * and applying the new transaction's balance effect.
     */
    suspend fun updateTransaction(updated: TransactionEntity) {
        database.withTransaction {
            val previous = transactionDao.getTransactionById(updated.id) ?: return@withTransaction
            applyBalanceEffect(previous, reverse = true)
            transactionDao.updateTransaction(updated)
            applyBalanceEffect(updated, reverse = false)
        }
    }

    /**
     * Deletes a transaction and reverses its balance impact so all account balances stay accurate.
     */
    suspend fun deleteTransaction(transaction: TransactionEntity) {
        database.withTransaction {
            val existing = transactionDao.getTransactionById(transaction.id) ?: return@withTransaction
            applyBalanceEffect(existing, reverse = true)
            transactionDao.deleteTransaction(existing)
        }
    }

    /**
     * Core ledger math:
     * 1. EXPENSE:
     *    - Bank/Cash account: balance -= amount
     *    - Credit Card account: outstanding (balance) += amount
     * 2. INCOME:
     *    - Bank/Cash account: balance += amount
     * 3. SELF_TRANSFER:
     *    - Source account (from): balance -= amount
     *    - Destination account (to): balance += amount
     * 4. CC_BILL_PAYMENT:
     *    - Bank account (from): balance -= amount
     *    - Credit Card account (to): outstanding (balance) -= amount
     */
    private suspend fun applyBalanceEffect(tx: TransactionEntity, reverse: Boolean) {
        val sign = if (reverse) -1.0 else 1.0
        val sourceAccount = accountDao.getAccountById(tx.accountId)

        when (tx.type) {
            TransactionType.EXPENSE -> {
                if (sourceAccount != null) {
                    val delta = if (sourceAccount.type == AccountType.CREDIT_CARD) {
                        tx.amount * sign // Increases CC outstanding
                    } else {
                        -tx.amount * sign // Deducts from Bank or Cash
                    }
                    accountDao.adjustBalance(sourceAccount.id, delta)
                }
            }

            TransactionType.INCOME -> {
                if (sourceAccount != null) {
                    val delta = if (sourceAccount.type == AccountType.CREDIT_CARD) {
                        -tx.amount * sign // Refund to credit card lowers outstanding
                    } else {
                        tx.amount * sign // Adds to Bank or Cash
                    }
                    accountDao.adjustBalance(sourceAccount.id, delta)
                }
            }

            TransactionType.SELF_TRANSFER -> {
                if (sourceAccount != null) {
                    accountDao.adjustBalance(sourceAccount.id, -tx.amount * sign)
                }
                val destId = tx.toAccountId
                if (destId != null) {
                    accountDao.adjustBalance(destId, tx.amount * sign)
                }
            }

            TransactionType.CC_BILL_PAYMENT -> {
                if (sourceAccount != null) {
                    accountDao.adjustBalance(sourceAccount.id, -tx.amount * sign)
                }
                val ccId = tx.toAccountId
                if (ccId != null) {
                    accountDao.adjustBalance(ccId, -tx.amount * sign)
                }
            }
        }
    }

    suspend fun categorizeUncategorizedTransaction(
        transaction: TransactionEntity,
        newCategory: String,
        saveRuleForFuture: Boolean = true
    ) {
        database.withTransaction {
            transactionDao.updateTransactionCategory(transaction.id, newCategory)
            val normalizedMerchant = transaction.merchant.trim()
            if (saveRuleForFuture && normalizedMerchant.isNotBlank() &&
                !normalizedMerchant.equals("Unknown Merchant", ignoreCase = true)
            ) {
                merchantRuleDao.upsertRule(
                    MerchantRuleEntity(
                        merchantPattern = normalizedMerchant.uppercase(),
                        categoryName = newCategory,
                        isIncome = transaction.type == TransactionType.INCOME
                    )
                )
                transactionDao.resolveCategoryForMerchant(normalizedMerchant, newCategory)
            }
        }
    }

    suspend fun addCustomCategory(name: String, isIncome: Boolean, iconKey: String, colorHex: Long) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        categoryDao.insertCategory(
            CategoryEntity(
                name = trimmed,
                isIncome = isIncome,
                iconKey = iconKey,
                colorHex = colorHex,
                isCustom = true
            )
        )
    }

    suspend fun deleteCustomCategory(category: CategoryEntity) {
        if (category.isCustom) {
            categoryDao.deleteCategory(category)
        }
    }

    suspend fun addMerchantRule(pattern: String, categoryName: String, isIncome: Boolean) {
        val cleaned = pattern.trim().uppercase()
        if (cleaned.isEmpty()) return
        merchantRuleDao.upsertRule(
            MerchantRuleEntity(
                merchantPattern = cleaned,
                categoryName = categoryName,
                isIncome = isIncome
            )
        )
    }

    suspend fun deleteMerchantRule(rule: MerchantRuleEntity) {
        merchantRuleDao.deleteRule(rule)
    }
}
