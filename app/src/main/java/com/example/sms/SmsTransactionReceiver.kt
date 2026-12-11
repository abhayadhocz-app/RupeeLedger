package com.example.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.data.local.RupeeLedgerDatabase
import com.example.data.repository.LedgerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SmsTransactionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Group multi-part SMS by originating address
        val grouped = linkedMapOf<String, Pair<StringBuilder, Long>>()
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: continue
            val bodyPart = sms.messageBody ?: continue
            val timestamp = if (sms.timestampMillis > 0) sms.timestampMillis else System.currentTimeMillis()
            val entry = grouped.getOrPut(sender) { StringBuilder() to timestamp }
            entry.first.append(bodyPart)
        }

        if (grouped.isEmpty()) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val db = RupeeLedgerDatabase.getInstance(appContext)
                val importer = SmsImporter(LedgerRepository(db))
                for ((sender, content) in grouped) {
                    importer.processIncomingSms(
                        sender = sender,
                        body = content.first.toString(),
                        timestampMs = content.second
                    )
                }
            } catch (_: Exception) {
                // Fail safely without crashing receiver
            } finally {
                pendingResult.finish()
            }
        }
    }
}
