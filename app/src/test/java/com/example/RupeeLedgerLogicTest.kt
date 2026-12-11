package com.example

import com.example.data.local.MerchantRuleEntity
import com.example.data.local.PaymentMode
import com.example.data.local.TransactionType
import com.example.sms.SmsParseResult
import com.example.sms.SmsParserEngine
import com.example.util.IndianCurrencyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RupeeLedgerLogicTest {

    @Test
    fun indianCurrencyFormatting_usesLakhsAndCroresGrouping() {
        assertEquals("₹1,24,500.00", IndianCurrencyFormatter.formatInr(124500.0))
        assertEquals("₹1,23,45,678.50", IndianCurrencyFormatter.formatInr(12345678.5))
        assertEquals("-₹4,500.25", IndianCurrencyFormatter.formatInr(-4500.25))
        assertEquals("₹999.00", IndianCurrencyFormatter.formatInr(999.0))
        assertEquals("+₹85,000.00", IndianCurrencyFormatter.formatInr(85000.0, showPlusSign = true))
        assertEquals("₹1.2L", IndianCurrencyFormatter.formatCompact(120000.0))
    }

    @Test
    fun smsParser_ignoresPersonalMobileNumbersAndOtpsAndPromos() {
        val personal = SmsParserEngine.parseSms(
            sender = "+919876543210",
            body = "Rs. 500 debited from A/c XX1234 to Swiggy",
            timestampMs = 1_700_000_000_000L
        )
        assertTrue(personal is SmsParseResult.Ignored)

        val otp = SmsParserEngine.parseSms(
            sender = "AX-HDFCBK",
            body = "Your OTP for INR 4,500.00 transaction on card XX5678 is 849201. Do not share with anyone.",
            timestampMs = 1_700_000_000_000L
        )
        assertTrue(otp is SmsParseResult.Ignored)

        val reminder = SmsParserEngine.parseSms(
            sender = "VM-ICICIB",
            body = "Payment reminder: Your Credit Card XX5678 bill of Rs. 12,450.00 is due on 15-Dec-26. Pay before due date.",
            timestampMs = 1_700_000_000_000L
        )
        assertTrue(reminder is SmsParseResult.Ignored)

        val balEnquiry = SmsParserEngine.parseSms(
            sender = "JD-SBIUPI",
            body = "Dear Customer, Available balance is Rs. 45,230.00 in your A/c XX1234.",
            timestampMs = 1_700_000_000_000L
        )
        assertTrue(balEnquiry is SmsParseResult.Ignored)
    }

    @Test
    fun smsParser_extractsUpiDebitSalaryCreditCardAndAtmWithdrawal() {
        val upi = SmsParserEngine.parseSms(
            sender = "AX-HDFCBK",
            body = "Rs.185.00 debited from A/c XX1234 on 10-Dec-26 to VPA swiggy@icici (UPI Ref No 434512890123).",
            timestampMs = 1_700_000_000_000L
        ) as SmsParseResult.Parsed
        assertEquals(TransactionType.EXPENSE, upi.transaction.type)
        assertEquals(185.0, upi.transaction.amount, 0.01)
        assertEquals(PaymentMode.UPI, upi.transaction.paymentMode)
        assertEquals("1234", upi.transaction.accountLastFour)
        assertEquals("Food", upi.transaction.category)
        assertFalse(upi.transaction.needsCategoryReview)

        val salary = SmsParserEngine.parseSms(
            sender = "JD-SBIUPI",
            body = "Your A/c XX1234 is credited with INR 1,24,500.00 on 01-Dec-26 info NEFT/Salary by ACME TECH.",
            timestampMs = 1_700_000_000_000L
        ) as SmsParseResult.Parsed
        assertEquals(TransactionType.INCOME, salary.transaction.type)
        assertEquals(124500.0, salary.transaction.amount, 0.01)
        assertEquals("Salary", salary.transaction.category)

        val cc = SmsParserEngine.parseSms(
            sender = "VM-ICICIB",
            body = "INR 4,299.00 spent on ICICI Bank Credit Card XX5678 at AMAZON INDIA on 10-Dec-26.",
            timestampMs = 1_700_000_000_000L
        ) as SmsParseResult.Parsed
        assertEquals(TransactionType.EXPENSE, cc.transaction.type)
        assertEquals(PaymentMode.CREDIT_CARD, cc.transaction.paymentMode)
        assertEquals("5678", cc.transaction.accountLastFour)
        assertEquals("Shopping", cc.transaction.category)

        val atm = SmsParserEngine.parseSms(
            sender = "AD-HDFCBK",
            body = "Rs. 5,000.00 withdrawn at ATM from A/c XX1234 on 10-Dec-26 at MG ROAD ATM.",
            timestampMs = 1_700_000_000_000L
        ) as SmsParseResult.Parsed
        assertEquals(TransactionType.SELF_TRANSFER, atm.transaction.type)
        assertEquals(5000.0, atm.transaction.amount, 0.01)
    }

    @Test
    fun smsParser_marksUnknownMerchantForReviewThenLearnsRule() {
        val smsBody = "Rs. 320.00 debited from A/c XX1234 to VPA rameshtraders@ybl on 10-Dec-26."
        val initial = SmsParserEngine.parseSms(
            sender = "AX-HDFCBK",
            body = smsBody,
            timestampMs = 1_700_000_000_000L,
            learnedRules = emptyList()
        ) as SmsParseResult.Parsed
        assertEquals("Uncategorized", initial.transaction.category)
        assertTrue(initial.transaction.needsCategoryReview)

        val learnedRule = MerchantRuleEntity(
            merchantPattern = initial.transaction.merchant.uppercase(),
            categoryName = "Groceries",
            isIncome = false
        )
        val afterLearning = SmsParserEngine.parseSms(
            sender = "AX-HDFCBK",
            body = smsBody,
            timestampMs = 1_700_000_060_000L,
            learnedRules = listOf(learnedRule)
        ) as SmsParseResult.Parsed
        assertEquals("Groceries", afterLearning.transaction.category)
        assertFalse(afterLearning.transaction.needsCategoryReview)
    }

    @Test
    fun analyticsCalculator_computesLiquidBalanceBurnRateMicroSpendsAndExcludesTransfers() {
        val now = System.currentTimeMillis()
        val accounts = listOf(
            com.example.data.local.AccountEntity(id = 1, name = "HDFC", type = com.example.data.local.AccountType.BANK, balance = 90_000.0),
            com.example.data.local.AccountEntity(id = 2, name = "Cash", type = com.example.data.local.AccountType.CASH, balance = 5_000.0),
            com.example.data.local.AccountEntity(id = 3, name = "ICICI CC", type = com.example.data.local.AccountType.CREDIT_CARD, balance = 15_000.0, creditLimit = 100_000.0)
        )
        val txs = listOf(
            com.example.data.local.TransactionEntity(id = 1, type = TransactionType.INCOME, amount = 100_000.0, category = "Salary", merchant = "Employer", paymentMode = PaymentMode.BANK_TRANSFER, accountId = 1, timestamp = now),
            com.example.data.local.TransactionEntity(id = 2, type = TransactionType.EXPENSE, amount = 120.0, category = "Food", merchant = "Chai", paymentMode = PaymentMode.UPI, accountId = 1, timestamp = now),
            com.example.data.local.TransactionEntity(id = 3, type = TransactionType.EXPENSE, amount = 180.0, category = "Transport", merchant = "Auto", paymentMode = PaymentMode.UPI, accountId = 1, timestamp = now),
            com.example.data.local.TransactionEntity(id = 4, type = TransactionType.EXPENSE, amount = 2_000.0, category = "Shopping", merchant = "Amazon", paymentMode = PaymentMode.CREDIT_CARD, accountId = 3, timestamp = now),
            com.example.data.local.TransactionEntity(id = 5, type = TransactionType.SELF_TRANSFER, amount = 5_000.0, category = "Self-Transfer", merchant = "ATM", paymentMode = PaymentMode.CASH, accountId = 1, toAccountId = 2, timestamp = now),
            com.example.data.local.TransactionEntity(id = 6, type = TransactionType.CC_BILL_PAYMENT, amount = 10_000.0, category = "Credit Card Bill", merchant = "CC Bill", paymentMode = PaymentMode.BANK_TRANSFER, accountId = 1, toAccountId = 3, timestamp = now)
        )

        val dash = com.example.domain.LedgerAnalyticsCalculator.calculateDashboardSummary(accounts, txs, now)
        assertEquals(80_000.0, dash.trueLiquidBalance, 0.01) // (90k + 5k) - 15k
        assertEquals(2_300.0, dash.currentMonthExpense, 0.01) // 120 + 180 + 2000 only!
        assertEquals(100_000.0, dash.currentMonthIncome, 0.01)

        val report = com.example.domain.LedgerAnalyticsCalculator.calculateAnalytics(
            transactions = txs,
            categories = com.example.data.local.DefaultCategories.all,
            timeRange = com.example.domain.AnalyticsTimeRange.THIS_MONTH,
            nowMs = now
        )
        assertEquals(97_700.0, report.netSaved, 0.01)
        assertEquals(300.0, report.upiMicroSpend.totalAmount, 0.01)
        assertEquals(2, report.upiMicroSpend.transactionCount)
        assertEquals(3, report.categoryBreakdown.size)
        assertEquals("Shopping", report.categoryBreakdown.first().category)
    }
}
