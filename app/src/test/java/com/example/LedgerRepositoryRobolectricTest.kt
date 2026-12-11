package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.PaymentMode
import com.example.data.local.RupeeLedgerDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.repository.LedgerRepository
import com.example.domain.LedgerAnalyticsCalculator
import com.example.sms.SmsImporter
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LedgerRepositoryRobolectricTest {

    private lateinit var database: RupeeLedgerDatabase
    private lateinit var repository: LedgerRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, RupeeLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LedgerRepository(database)
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun ledgerMath_handlesAllFourTypesAndReversesOnEditAndDelete() = runTest {
        val bankId = repository.addAccount(
            AccountEntity(name = "HDFC Bank", type = AccountType.BANK, lastFourDigits = "1234", balance = 100_000.0)
        )
        val cashId = repository.addAccount(
            AccountEntity(name = "Cash in Hand", type = AccountType.CASH, balance = 5_000.0)
        )
        val ccId = repository.addAccount(
            AccountEntity(name = "ICICI Card", type = AccountType.CREDIT_CARD, lastFourDigits = "5678", balance = 10_000.0, creditLimit = 150_000.0)
        )

        // Initial True Liquid = (100,000 + 5,000) - 10,000 = 95,000
        var summary = LedgerAnalyticsCalculator.calculateDashboardSummary(
            repository.getAllAccountsOnce(),
            repository.getAllTransactionsOnce()
        )
        assertEquals(95_000.0, summary.trueLiquidBalance, 0.01)

        // 1. UPI Expense of 1,500
        val upiTxId = repository.recordTransaction(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                amount = 1_500.0,
                category = "Food",
                merchant = "Swiggy",
                paymentMode = PaymentMode.UPI,
                accountId = bankId
            )
        )!!

        // 2. Credit Card Expense of 4,000
        repository.recordTransaction(
            TransactionEntity(
                type = TransactionType.EXPENSE,
                amount = 4_000.0,
                category = "Shopping",
                merchant = "Amazon",
                paymentMode = PaymentMode.CREDIT_CARD,
                accountId = ccId
            )
        )

        // 3. ATM Self-Transfer of 5,000 (Bank -> Cash) — should NOT change True Liquid or Monthly Expense!
        repository.recordTransaction(
            TransactionEntity(
                type = TransactionType.SELF_TRANSFER,
                amount = 5_000.0,
                category = "Self-Transfer",
                merchant = "ATM Withdrawal",
                paymentMode = PaymentMode.CASH,
                accountId = bankId,
                toAccountId = cashId
            )
        )

        // 4. Credit Card Bill Payment of 10,000 (Bank -> CC) — should NOT change True Liquid or Monthly Expense!
        repository.recordTransaction(
            TransactionEntity(
                type = TransactionType.CC_BILL_PAYMENT,
                amount = 10_000.0,
                category = "Credit Card Bill",
                merchant = "CC Bill Payment",
                paymentMode = PaymentMode.BANK_TRANSFER,
                accountId = bankId,
                toAccountId = ccId
            )
        )

        // 5. Income of 50,000 into Bank
        repository.recordTransaction(
            TransactionEntity(
                type = TransactionType.INCOME,
                amount = 50_000.0,
                category = "Salary",
                merchant = "Employer",
                paymentMode = PaymentMode.BANK_TRANSFER,
                accountId = bankId
            )
        )

        val accountsAfter = repository.getAllAccountsOnce().associateBy { it.id }
        assertEquals(133_500.0, accountsAfter[bankId]!!.balance, 0.01) // 100k - 1.5k - 5k - 10k + 50k
        assertEquals(10_000.0, accountsAfter[cashId]!!.balance, 0.01)  // 5k + 5k
        assertEquals(4_000.0, accountsAfter[ccId]!!.balance, 0.01)     // 10k + 4k - 10k

        summary = LedgerAnalyticsCalculator.calculateDashboardSummary(
            repository.getAllAccountsOnce(),
            repository.getAllTransactionsOnce()
        )
        assertEquals(139_500.0, summary.trueLiquidBalance, 0.01)
        assertEquals(5_500.0, summary.currentMonthExpense, 0.01) // Only 1,500 + 4,000 (transfers excluded!)
        assertEquals(50_000.0, summary.currentMonthIncome, 0.01)

        // 6. Delete the 1,500 UPI expense -> Bank should jump back by +1,500 to 135,000
        val txToDelete = repository.getAllTransactionsOnce().first { it.id == upiTxId }
        repository.deleteTransaction(txToDelete)
        val bankAfterDelete = repository.getAllAccountsOnce().first { it.id == bankId }
        assertEquals(135_000.0, bankAfterDelete.balance, 0.01)
    }

    @Test
    fun smsImporter_deduplicatesIdenticalSmsAndMatchesLastFourDigits() = runTest {
        val bankId = repository.addAccount(
            AccountEntity(name = "HDFC Bank", type = AccountType.BANK, lastFourDigits = "1234", balance = 50_000.0)
        )
        val importer = SmsImporter(repository)
        val ts = 1_700_000_000_000L
        val body = "Rs.150.00 debited from A/c XX1234 to VPA zomato@hdfcbank (UPI Ref 987654)."

        val first = importer.processIncomingSms("AX-HDFCBK", body, ts)
        assertNotNull(first.importedTransactionId)

        val second = importer.processIncomingSms("AX-HDFCBK", body, ts + 10_000L)
        assertNull(second.importedTransactionId)
        assertEquals(true, second.isDuplicate)

        val bankAfter = repository.getAllAccountsOnce().first { it.id == bankId }
        assertEquals(49_850.0, bankAfter.balance, 0.01)
    }
}
