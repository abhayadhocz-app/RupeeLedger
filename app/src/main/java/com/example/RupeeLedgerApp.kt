package com.example

import android.app.Application
import com.example.data.local.RupeeLedgerDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.repository.LedgerRepository
import com.example.sms.SmsImporter
import com.example.sms.SmsInboxScanner

class RupeeLedgerApp : Application() {
    val database: RupeeLedgerDatabase by lazy { RupeeLedgerDatabase.getInstance(this) }
    val repository: LedgerRepository by lazy { LedgerRepository(database) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val smsImporter: SmsImporter by lazy { SmsImporter(repository) }
    val smsInboxScanner: SmsInboxScanner by lazy { SmsInboxScanner(this, smsImporter) }
}
