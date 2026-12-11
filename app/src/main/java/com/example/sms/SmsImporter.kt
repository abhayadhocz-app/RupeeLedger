package com.example.sms

import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.PaymentMode
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.repository.LedgerRepository

data class SmsImportOutcome(
    val parseResult: SmsParseResult,
    val importedTransactionId: Long? = null,
    val isDuplicate: Boolean = false
)

class SmsImporter(
    private val repository: LedgerRepository
) {
    suspend fun processIncomingSms(
        sender: String,
        body: String,
        timestampMs: Long
    ): SmsImportOutcome {
        repository.ensureSeedData()
        val rules = repository.getAllMerchantRulesOnce()
        val accounts = repository.getAllAccountsOnce()

        val parseResult = SmsParserEngine.parseSms(
            sender = sender,
            body = body,
            timestampMs = timestampMs,
            learnedRules = rules
        )

        if (parseResult !is SmsParseResult.Parsed) {
            return SmsImportOutcome(parseResult = parseResult)
        }

        val parsed = parseResult.transaction
        val (sourceAccount, destinationAccount) = resolveAccounts(parsed, accounts)

        val ensuredSourceId = sourceAccount?.id ?: run {
            val fallbackType = when (parsed.paymentMode) {
                PaymentMode.CREDIT_CARD -> AccountType.CREDIT_CARD
                PaymentMode.CASH -> AccountType.BANK
                else -> AccountType.BANK
            }
            repository.addAccount(
                AccountEntity(
                    name = if (fallbackType == AccountType.CREDIT_CARD) "Primary Credit Card" else "Primary Bank",
                    type = fallbackType,
                    lastFourDigits = parsed.accountLastFour,
                    balance = 0.0,
                    creditLimit = if (fallbackType == AccountType.CREDIT_CARD) 100000.0 else null
                )
            )
        }

        val ensuredDestId = when (parsed.type) {
            TransactionType.SELF_TRANSFER -> {
                destinationAccount?.id ?: repository.addAccount(
                    AccountEntity(
                        name = "Cash in Hand",
                        type = AccountType.CASH,
                        balance = 0.0,
                        colorHex = 0xFF15803D
                    )
                )
            }
            TransactionType.CC_BILL_PAYMENT -> destinationAccount?.id
            else -> null
        }

        val entity = TransactionEntity(
            type = parsed.type,
            amount = parsed.amount,
            category = parsed.category,
            merchant = parsed.merchant,
            note = "Auto-imported from ${parsed.sender}",
            paymentMode = parsed.paymentMode,
            accountId = ensuredSourceId,
            toAccountId = ensuredDestId,
            timestamp = parsed.timestamp,
            isFromSms = true,
            smsHash = parsed.smsHash,
            rawSmsBody = parsed.rawBody,
            needsCategoryReview = parsed.needsCategoryReview
        )

        val insertedId = repository.recordTransaction(entity)
        return if (insertedId != null) {
            SmsImportOutcome(
                parseResult = parseResult,
                importedTransactionId = insertedId,
                isDuplicate = false
            )
        } else {
            SmsImportOutcome(
                parseResult = parseResult,
                importedTransactionId = null,
                isDuplicate = true
            )
        }
    }

    private fun resolveAccounts(
        parsed: ParsedSmsTransaction,
        accounts: List<AccountEntity>
    ): Pair<AccountEntity?, AccountEntity?> {
        val bankAccounts = accounts.filter { it.type == AccountType.BANK }
        val cashAccount = accounts.firstOrNull { it.type == AccountType.CASH }
        val creditCards = accounts.filter { it.type == AccountType.CREDIT_CARD }

        val last4 = parsed.accountLastFour
        val senderHint = parsed.sender.substringAfter("-", parsed.sender)

        fun matchByLast4OrBankName(candidates: List<AccountEntity>): AccountEntity? {
            if (!last4.isNullOrBlank()) {
                candidates.firstOrNull { it.lastFourDigits == last4 }?.let { return it }
            }
            candidates.firstOrNull { acc ->
                val token = acc.name.split(" ").firstOrNull().orEmpty()
                token.length >= 3 && senderHint.contains(token, ignoreCase = true)
            }?.let { return it }
            return candidates.firstOrNull()
        }

        return when (parsed.type) {
            TransactionType.SELF_TRANSFER -> {
                val fromBank = matchByLast4OrBankName(bankAccounts)
                fromBank to cashAccount
            }
            TransactionType.CC_BILL_PAYMENT -> {
                val fromBank = matchByLast4OrBankName(bankAccounts)
                val toCard = matchByLast4OrBankName(creditCards)
                fromBank to toCard
            }
            TransactionType.EXPENSE -> {
                if (parsed.paymentMode == PaymentMode.CREDIT_CARD) {
                    matchByLast4OrBankName(creditCards) to null
                } else {
                    matchByLast4OrBankName(bankAccounts) to null
                }
            }
            TransactionType.INCOME -> {
                val bankMatch = matchByLast4OrBankName(bankAccounts)
                (bankMatch ?: cashAccount) to null
            }
        }
    }
}
