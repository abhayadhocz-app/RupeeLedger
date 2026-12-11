package com.example.sms

import com.example.data.local.MerchantRuleEntity
import com.example.data.local.PaymentMode
import com.example.data.local.TransactionType
import java.security.MessageDigest
import java.util.Locale

data class ParsedSmsTransaction(
    val sender: String,
    val amount: Double,
    val type: TransactionType,
    val paymentMode: PaymentMode,
    val accountLastFour: String?,
    val merchant: String,
    val category: String,
    val needsCategoryReview: Boolean,
    val timestamp: Long,
    val smsHash: String,
    val rawBody: String
)

sealed class SmsParseResult {
    data class Parsed(val transaction: ParsedSmsTransaction) : SmsParseResult()
    data class Ignored(val reason: String) : SmsParseResult()
}

object SmsParserEngine {

    // Matches standard 10-digit Indian mobile numbers (optional +91 / 91 / 0 prefix)
    private val personalMobileRegex = Regex("""^(?:\+?91|0)?[6-9]\d{9}$""")

    // Matches Indian DLT transactional sender IDs like AX-HDFCBK, JD-SBIUPI, VM-ICICIB-S, AD-FEDBNK
    private val dltSenderRegex = Regex("""^[A-Za-z]{2}-[A-Za-z0-9]{3,12}(?:-[A-Za-z])?$""")

    // Fallback alphanumeric sender ID (e.g., HDFCBK, SBIINB, ICICIB)
    private val alphanumericSenderRegex = Regex("""^[A-Za-z][A-Za-z0-9\-_]{2,14}$""")

    // Amount regex supporting Rs., Rs, INR, ₹ with Indian/international comma formatting
    private val amountRegex = Regex(
        """(?i)(?:Rs\.?|INR|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    // Alternative amount regex when currency follows number: "450.00 INR"
    private val trailingAmountRegex = Regex(
        """(?i)([0-9][0-9,]*(?:\.[0-9]{1,2})?)\s*(?:INR|Rs\.?|₹)"""
    )

    // Account or card last 4 digits: A/c XX1234, Acct *5678, Card XX9012, ending 4321
    private val lastFourRegex = Regex(
        """(?i)(?:a/c|ac\.?|acct|account|card)\s*(?:no\.?\s*)?(?:ending\s*(?:with\s*)?)?(?:[xX*\.]{1,8}|ending\s*)(\d{4})\b"""
    )
    private val endingDigitsFallbackRegex = Regex(
        """(?i)(?:ending\s*(?:with\s*)?|[xX*]{2,})(\d{4})\b"""
    )

    private val otpKeywords = listOf(
        "otp", "one time password", "one-time password", "verification code",
        "do not share", "valid for", "auth code", "security code", "mpin"
    )

    private val promoKeywords = listOf(
        "offer", "cashback up to", "apply now", "pre-approved", "preapproved",
        "loan approved", "instant loan", "win ", "congratulations", "flat ",
        "discount", "hurry", "limited period", "claim now", "click here", "use code"
    )

    private val reminderKeywords = listOf(
        "due on", "bill generated", "payment reminder", "minimum due", "overdue",
        "pay before", "upcoming bill", "is due", "statement generated", "total due",
        "auto-debit scheduled", "will be debited"
    )

    private val balanceEnquiryKeywords = listOf(
        "available balance is", "avl bal is", "clear balance is",
        "bal enquiry", "balance inquiry", "mini statement"
    )

    private val debitRegex = Regex(
        """(?i)\b(debited|spent|paid|sent|withdrawn|dr\.?|purchase|deducted|transferred\s+from)\b"""
    )

    private val creditRegex = Regex(
        """(?i)\b(credited|received|deposited|refund|refunded|cr\.?|salary\s+credited|reversed)\b"""
    )

    private val atmWithdrawalRegex = Regex(
        """(?i)\b(atm\s+cash|cash\s+withdrawal|withdrawn\s+(?:at|from)\s+atm|atm\s+wdl|nfs\s*/?\s*cash|atm\s+txn)\b"""
    )

    private val ccBillPaymentRegex = Regex(
        """(?i)\b(credit\s*card\s*(?:bill\s*)?payment|cc\s+bill|card\s+bill\s+payment|towards\s+(?:your\s+)?credit\s*card)\b"""
    )

    private val upiIndicators = listOf(
        "upi", "vpa", "@ok", "@ybl", "@ibl", "@axl", "@paytm", "@sbi", "@hdfc", "@icici", "gpay", "phonepe"
    )

    private val creditCardIndicators = listOf(
        "credit card", "cc ", "cc.", "cc ending", "creditcard"
    )

    private val merchantExtractors = listOf(
        Regex("""(?i)\bVPA\s+([A-Za-z0-9._\-@]+)"""),
        Regex("""(?i)\b(?:trf\s+to|transferred\s+to|paid\s+to|sent\s+to|to)\s+([A-Za-z0-9&'._\-@ ]{2,40}?)(?=\s+(?:on|via|ref|upi|avl|bal|using|from|not\s+you)\b|[.;,(\n]|$)"""),
        Regex("""(?i)\b(?:at|@)\s+([A-Za-z0-9&'._\- ]{2,40}?)(?=\s+(?:on|via|ref|upi|avl|bal|using|for|not\s+you)\b|[.;,(\n]|$)"""),
        Regex("""(?i)\binfo\s*[:\-]?\s*(?:UPI/|IMPS/|NEFT/|ATM/)?([A-Za-z0-9&'._\-@ ]{2,40}?)(?=\s+(?:on|via|ref|avl|bal)\b|[.;,(\n/]|$)"""),
        Regex("""(?i)\b(?:from|by)\s+([A-Za-z0-9&'._\- ]{2,40}?)(?=\s+(?:on|via|ref|upi|avl|bal|into|to)\b|[.;,(\n]|$)""")
    )

    private val defaultExpenseKeywords: List<Pair<List<String>, String>> = listOf(
        listOf("swiggy", "zomato", "dominos", "mcdonald", "kfc", "starbucks", "chai", "cafe", "coffee", "restaurant", "bakery", "biryani", "eatsure", "burger", "pizza", "food", "haldiram") to "Food",
        listOf("blinkit", "zepto", "bigbasket", "instamart", "dmart", "reliance fresh", "jiomart", "grocery", "supermarket", "kirana", "milk", "fresh", "more retail") to "Groceries",
        listOf("petrol", "fuel", "bpcl", "hpcl", "iocl", "indianoil", "bharat petroleum", "shell", "uber", "ola", "rapido", "metro", "irctc", "fastag", "toll", "indigo", "vistara", "air india") to "Transport",
        listOf("amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho", "croma", "reliance digital", "decathlon", "zudio", "westside", "tata cliq", "ikea", "lifestyle") to "Shopping",
        listOf("jio", "airtel", "vodafone", "vi ", "bsnl", "electricity", "bescom", "msedcl", "tata power", "adani electricity", "gas", "mahanagar", "indane", "broadband", "act fibernet", "recharge", "billdesk", "bharat bill", "bbps") to "Bills",
        listOf("pharmacy", "apollo", "1mg", "pharmeasy", "netmeds", "medplus", "hospital", "clinic", "doctor", "practo", "diagnostic", "pathology", "health", "fortis", "max health") to "Health",
        listOf("netflix", "hotstar", "spotify", "prime video", "bookmyshow", "pvr", "inox", "youtube", "sonyliv", "zee5", "jiocinema") to "Entertainment",
        listOf("rent", "nobroker", "society", "maintenance", "urban company") to "Rent & Home",
        listOf("udemy", "coursera", "school", "college", "tuition", "byjus", "unacademy") to "Education"
    )

    private val defaultIncomeKeywords: List<Pair<List<String>, String>> = listOf(
        listOf("salary", "payroll", "stipend", "wages") to "Salary",
        listOf("refund", "reversal", "cashback", "chargeback") to "Refund",
        listOf("dividend", "div ") to "Dividend",
        listOf("interest", "int.pd", "int pd", "sb int") to "Interest",
        listOf("freelance", "consulting", "invoice", "upwork", "fiverr") to "Freelance",
        listOf("gift") to "Gift"
    )

    fun isTransactionalSender(sender: String): Boolean {
        val cleaned = sender.trim().replace(" ", "")
        if (cleaned.isEmpty()) return false
        if (personalMobileRegex.matches(cleaned)) return false
        if (cleaned.all { it.isDigit() || it == '+' }) return false
        return dltSenderRegex.matches(cleaned) || alphanumericSenderRegex.matches(cleaned)
    }

    fun parseSms(
        sender: String,
        body: String,
        timestampMs: Long,
        learnedRules: List<MerchantRuleEntity> = emptyList()
    ): SmsParseResult {
        val cleanSender = sender.trim()
        val cleanBody = body.trim().replace(Regex("\\s+"), " ")
        val lowerBody = cleanBody.lowercase(Locale.ROOT)

        if (cleanBody.length < 12) {
            return SmsParseResult.Ignored("Message too short")
        }

        if (!isTransactionalSender(cleanSender)) {
            return SmsParseResult.Ignored("Personal or non-DLT sender ($cleanSender)")
        }

        if (otpKeywords.any { lowerBody.contains(it) }) {
            return SmsParseResult.Ignored("OTP / verification SMS")
        }

        val hasDebit = debitRegex.containsMatchIn(cleanBody)
        val hasCredit = creditRegex.containsMatchIn(cleanBody)

        if (!hasDebit && !hasCredit) {
            if (balanceEnquiryKeywords.any { lowerBody.contains(it) }) {
                return SmsParseResult.Ignored("Balance inquiry alert")
            }
            if (reminderKeywords.any { lowerBody.contains(it) }) {
                return SmsParseResult.Ignored("Payment reminder")
            }
            if (promoKeywords.any { lowerBody.contains(it) }) {
                return SmsParseResult.Ignored("Promotional SMS")
            }
            return SmsParseResult.Ignored("No debit/credit transaction verb found")
        }

        // Discard reminders/promos even if they mention "will be debited" or "get cashback"
        if (reminderKeywords.any { lowerBody.contains(it) } && !lowerBody.contains("has been debited") && !lowerBody.contains("is debited")) {
            return SmsParseResult.Ignored("Bill or payment reminder")
        }
        if (promoKeywords.any { lowerBody.contains(it) } && !lowerBody.contains("a/c") && !lowerBody.contains("acct") && !lowerBody.contains("card") && !lowerBody.contains("upi")) {
            return SmsParseResult.Ignored("Promotional SMS")
        }

        val amount = extractAmount(cleanBody)
            ?: return SmsParseResult.Ignored("No valid INR amount found")
        if (amount <= 0.0) {
            return SmsParseResult.Ignored("Amount is zero")
        }

        val isAtmWithdrawal = atmWithdrawalRegex.containsMatchIn(cleanBody)
        val isCcBillPayment = ccBillPaymentRegex.containsMatchIn(cleanBody)

        // Determine transaction type carefully when both debit & credit words appear
        val type = when {
            isAtmWithdrawal -> TransactionType.SELF_TRANSFER
            isCcBillPayment && hasDebit -> TransactionType.CC_BILL_PAYMENT
            hasDebit && !hasCredit -> TransactionType.EXPENSE
            hasCredit && !hasDebit -> TransactionType.INCOME
            else -> {
                // Both appear (e.g., "Rs.500 debited from A/c... and credited to VPA...").
                // Check which verb occurs first!
                val firstDebit = debitRegex.find(cleanBody)?.range?.first ?: Int.MAX_VALUE
                val firstCredit = creditRegex.find(cleanBody)?.range?.first ?: Int.MAX_VALUE
                if (firstDebit <= firstCredit) TransactionType.EXPENSE else TransactionType.INCOME
            }
        }

        val isCreditCard = creditCardIndicators.any { lowerBody.contains(it) } &&
            type != TransactionType.CC_BILL_PAYMENT
        val isUpi = upiIndicators.any { lowerBody.contains(it) }

        val paymentMode = when {
            isAtmWithdrawal -> PaymentMode.CASH
            isCreditCard -> PaymentMode.CREDIT_CARD
            isUpi -> PaymentMode.UPI
            else -> PaymentMode.BANK_TRANSFER
        }

        val lastFour = extractLastFourDigits(cleanBody)
        val merchant = when (type) {
            TransactionType.SELF_TRANSFER -> "ATM Cash Withdrawal"
            TransactionType.CC_BILL_PAYMENT -> "Credit Card Bill Payment"
            else -> extractMerchant(cleanBody, cleanSender, type == TransactionType.INCOME)
        }

        val (category, needsReview) = when (type) {
            TransactionType.SELF_TRANSFER -> "Self-Transfer" to false
            TransactionType.CC_BILL_PAYMENT -> "Credit Card Bill" to false
            TransactionType.INCOME -> categorize(merchant, cleanBody, isIncome = true, learnedRules = learnedRules)
            TransactionType.EXPENSE -> categorize(merchant, cleanBody, isIncome = false, learnedRules = learnedRules)
        }

        val hash = computeSmsHash(
            sender = cleanSender,
            amount = amount,
            timestampMs = timestampMs,
            body = cleanBody
        )

        return SmsParseResult.Parsed(
            ParsedSmsTransaction(
                sender = cleanSender,
                amount = amount,
                type = type,
                paymentMode = paymentMode,
                accountLastFour = lastFour,
                merchant = merchant,
                category = category,
                needsCategoryReview = needsReview,
                timestamp = timestampMs,
                smsHash = hash,
                rawBody = cleanBody
            )
        )
    }

    fun extractAmount(body: String): Double? {
        val match = amountRegex.find(body) ?: trailingAmountRegex.find(body) ?: return null
        val numeric = match.groupValues[1].replace(",", "")
        return numeric.toDoubleOrNull()
    }

    fun extractLastFourDigits(body: String): String? {
        val primary = lastFourRegex.find(body)?.groupValues?.getOrNull(1)
        if (!primary.isNullOrBlank()) return primary
        return endingDigitsFallbackRegex.find(body)?.groupValues?.getOrNull(1)
    }

    fun extractMerchant(body: String, sender: String, isIncome: Boolean): String {
        for (regex in merchantExtractors) {
            val match = regex.find(body)
            if (match != null) {
                val raw = match.groupValues[1]
                    .trim()
                    .trimEnd('.', ',', ';', ':', '-', '/')
                    .replace(Regex("""^(?i)(?:vpa|upi|mr|ms|m/s)\s+"""), "")
                    .trim()
                if (raw.length >= 2 && !raw.equals("your", ignoreCase = true) && !raw.startsWith("A/c", ignoreCase = true) && !raw.startsWith("Acct", ignoreCase = true)) {
                    // Clean VPA handles slightly for nicer display while keeping readable merchant name
                    return prettifyMerchant(raw)
                }
            }
        }
        val lower = body.lowercase(Locale.ROOT)
        if (isIncome) {
            if (lower.contains("salary")) return "Salary Credit"
            if (lower.contains("refund")) return "Merchant Refund"
            if (lower.contains("interest")) return "Bank Interest"
            if (lower.contains("dividend")) return "Dividend Payout"
        }
        val senderCode = sender.substringAfter("-", sender)
        return if (senderCode.isNotBlank()) senderCode else "Unknown Merchant"
    }

    private fun prettifyMerchant(raw: String): String {
        val cleaned = raw.replace(Regex("\\s+"), " ").trim()
        if (cleaned.contains("@")) {
            val handle = cleaned.substringBefore("@").replace(".", " ").replace("_", " ").replace("-", " ")
            if (handle.length >= 3 && handle.any { it.isLetter() }) {
                return handle.split(" ")
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { word ->
                        word.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
                    }
            }
            return cleaned
        }
        return if (cleaned == cleaned.uppercase(Locale.ROOT) && cleaned.length > 4) {
            cleaned.split(" ")
                .filter { it.isNotBlank() }
                .joinToString(" ") { word ->
                    word.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
                }
        } else {
            cleaned
        }
    }

    private fun categorize(
        merchant: String,
        fullBody: String,
        isIncome: Boolean,
        learnedRules: List<MerchantRuleEntity>
    ): Pair<String, Boolean> {
        val upperMerchant = merchant.uppercase(Locale.ROOT)
        val upperBody = fullBody.uppercase(Locale.ROOT)

        // 1. Check user-learned rules first (highest priority)
        val matchingRule = learnedRules.firstOrNull { rule ->
            rule.isIncome == isIncome &&
                (upperMerchant == rule.merchantPattern ||
                    upperMerchant.contains(rule.merchantPattern) ||
                    upperBody.contains(rule.merchantPattern))
        }
        if (matchingRule != null) {
            return matchingRule.categoryName to false
        }

        // 2. Check default Indian keyword mappings
        val combinedLower = "${merchant.lowercase(Locale.ROOT)} ${fullBody.lowercase(Locale.ROOT)}"
        val keywordMap = if (isIncome) defaultIncomeKeywords else defaultExpenseKeywords
        for ((keywords, category) in keywordMap) {
            if (keywords.any { combinedLower.contains(it) }) {
                return category to false
            }
        }

        // 3. Fallback
        return if (isIncome) {
            "Other" to false
        } else {
            "Uncategorized" to true
        }
    }

    fun computeSmsHash(
        sender: String,
        amount: Double,
        timestampMs: Long,
        body: String
    ): String {
        val minuteBucket = timestampMs / 60_000L
        val normalizedAmount = String.format(Locale.US, "%.2f", amount)
        val snippet = body.trim().replace(Regex("\\s+"), " ").take(48).lowercase(Locale.ROOT)
        val payload = "${sender.trim().uppercase(Locale.ROOT)}|$normalizedAmount|$minuteBucket|$snippet"
        val digest = MessageDigest.getInstance("SHA-256").digest(payload.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
