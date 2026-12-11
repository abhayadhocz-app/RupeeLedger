package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.LedgerViewModel
import com.example.ui.RupeeLedgerRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as RupeeLedgerApp

        setContent {
            val viewModel: LedgerViewModel = viewModel(
                factory = LedgerViewModel.Factory(
                    repository = app.repository,
                    preferences = app.preferences,
                    smsImporter = app.smsImporter,
                    smsInboxScanner = app.smsInboxScanner
                )
            )
            RupeeLedgerRoot(viewModel = viewModel)
        }
    }
}
