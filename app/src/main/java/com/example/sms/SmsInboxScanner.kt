package com.example.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SmsScanSummary(
    val scannedMessages: Int,
    val importedCount: Int,
    val duplicateCount: Int,
    val uncategorizedCount: Int
)

class SmsInboxScanner(
    private val context: Context,
    private val importer: SmsImporter
) {
    fun hasReadSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun scanLastDays(days: Int = 30): Result<SmsScanSummary> = withContext(Dispatchers.IO) {
        if (!hasReadSmsPermission()) {
            return@withContext Result.failure(SecurityException("READ_SMS permission not granted"))
        }

        val cutoffMillis = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        var scanned = 0
        var imported = 0
        var duplicates = 0
        var uncategorized = 0

        try {
            val uri = Uri.parse("content://sms/inbox")
            val projection = arrayOf("address", "body", "date")
            val selection = "date >= ?"
            val selectionArgs = arrayOf(cutoffMillis.toString())
            val sortOrder = "date ASC"

            context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val addressIdx = cursor.getColumnIndex("address")
                val bodyIdx = cursor.getColumnIndex("body")
                val dateIdx = cursor.getColumnIndex("date")

                while (cursor.moveToNext()) {
                    scanned++
                    val sender = if (addressIdx >= 0) cursor.getString(addressIdx).orEmpty() else ""
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                    val timestamp = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()

                    val outcome = importer.processIncomingSms(
                        sender = sender,
                        body = body,
                        timestampMs = timestamp
                    )
                    if (outcome.importedTransactionId != null) {
                        imported++
                        val parsed = (outcome.parseResult as? SmsParseResult.Parsed)?.transaction
                        if (parsed?.needsCategoryReview == true) {
                            uncategorized++
                        }
                    } else if (outcome.isDuplicate) {
                        duplicates++
                    }
                }
            }

            Result.success(
                SmsScanSummary(
                    scannedMessages = scanned,
                    importedCount = imported,
                    duplicateCount = duplicates,
                    uncategorizedCount = uncategorized
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
