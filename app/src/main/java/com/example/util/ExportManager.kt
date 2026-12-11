package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.AccountEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.MerchantRuleEntity
import com.example.data.local.TransactionEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExportManager {

    private val isoFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    fun buildCsv(
        transactions: List<TransactionEntity>,
        accounts: List<AccountEntity>
    ): String {
        val accountMap = accounts.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("ID,DateTime,Type,Amount_INR,Category,Merchant,PaymentMode,Account,ToAccount,Note,Source")

        for (tx in transactions) {
            val fromName = accountMap[tx.accountId]?.name ?: "Account #${tx.accountId}"
            val toName = tx.toAccountId?.let { accountMap[it]?.name ?: "Account #$it" } ?: ""
            val dateStr = isoFormatter.format(Date(tx.timestamp))
            val source = if (tx.isFromSms) "SMS" else "Manual"

            sb.appendLine(
                listOf(
                    tx.id.toString(),
                    escapeCsv(dateStr),
                    escapeCsv(tx.type.name),
                    String.format(Locale.US, "%.2f", tx.amount),
                    escapeCsv(tx.category),
                    escapeCsv(tx.merchant),
                    escapeCsv(tx.paymentMode.name),
                    escapeCsv(fromName),
                    escapeCsv(toName),
                    escapeCsv(tx.note),
                    escapeCsv(source)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildJson(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>,
        merchantRules: List<MerchantRuleEntity>
    ): String {
        val root = JSONObject()
        root.put("app", "RupeeLedger")
        root.put("exportedAt", isoFormatter.format(Date()))
        root.put("currency", "INR")

        val accountsArray = JSONArray()
        for (acc in accounts) {
            accountsArray.put(
                JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("type", acc.type.name)
                    put("lastFourDigits", acc.lastFourDigits ?: JSONObject.NULL)
                    put("balance", acc.balance)
                    put("creditLimit", acc.creditLimit ?: JSONObject.NULL)
                }
            )
        }
        root.put("accounts", accountsArray)

        val txArray = JSONArray()
        for (tx in transactions) {
            txArray.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("type", tx.type.name)
                    put("amount", tx.amount)
                    put("category", tx.category)
                    put("merchant", tx.merchant)
                    put("note", tx.note)
                    put("paymentMode", tx.paymentMode.name)
                    put("accountId", tx.accountId)
                    put("toAccountId", tx.toAccountId ?: JSONObject.NULL)
                    put("timestamp", tx.timestamp)
                    put("dateTime", isoFormatter.format(Date(tx.timestamp)))
                    put("isFromSms", tx.isFromSms)
                }
            )
        }
        root.put("transactions", txArray)

        val catArray = JSONArray()
        for (cat in categories) {
            catArray.put(
                JSONObject().apply {
                    put("name", cat.name)
                    put("isIncome", cat.isIncome)
                    put("isCustom", cat.isCustom)
                }
            )
        }
        root.put("categories", catArray)

        val ruleArray = JSONArray()
        for (rule in merchantRules) {
            ruleArray.put(
                JSONObject().apply {
                    put("merchantPattern", rule.merchantPattern)
                    put("categoryName", rule.categoryName)
                    put("isIncome", rule.isIncome)
                }
            )
        }
        root.put("merchantRules", ruleArray)

        return root.toString(2)
    }

    suspend fun writeToUri(context: Context, uri: Uri, content: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("Unable to open output stream for selected file")
            }
        }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n")
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
