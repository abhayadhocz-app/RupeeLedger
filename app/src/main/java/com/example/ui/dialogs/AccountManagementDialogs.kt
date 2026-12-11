package com.example.ui.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType

@Composable
fun AccountEditorDialog(
    accountType: AccountType,
    existing: AccountEntity?,
    onSave: (AccountEntity) -> Unit,
    onDelete: ((AccountEntity) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var name by remember(existing?.id) {
        mutableStateOf(
            existing?.name ?: when (accountType) {
                AccountType.BANK -> ""
                AccountType.CASH -> "Cash in Hand"
                AccountType.CREDIT_CARD -> ""
            }
        )
    }
    var lastFour by remember(existing?.id) {
        mutableStateOf(existing?.lastFourDigits ?: "")
    }
    var balanceText by remember(existing?.id) {
        mutableStateOf(
            existing?.balance?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""
        )
    }
    var creditLimitText by remember(existing?.id) {
        mutableStateOf(
            existing?.creditLimit?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "100000"
        )
    }

    val title = when {
        existing != null -> "Edit ${existing.name}"
        accountType == AccountType.BANK -> "Add Bank Account"
        accountType == AccountType.CREDIT_CARD -> "Add Credit Card"
        else -> "Edit Cash in Hand"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = {
                        Text(
                            when (accountType) {
                                AccountType.BANK -> "Bank Name"
                                AccountType.CREDIT_CARD -> "Card Name"
                                AccountType.CASH -> "Wallet Label"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_dialog_name_input")
                )

                if (accountType != AccountType.CASH) {
                    OutlinedTextField(
                        value = lastFour,
                        onValueChange = { lastFour = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Last 4 Digits (Optional, for SMS matching)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_dialog_last4_input")
                    )
                }

                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it },
                    label = {
                        Text(
                            if (accountType == AccountType.CREDIT_CARD) "Current Outstanding Due (₹)" else "Current Balance (₹)"
                        )
                    },
                    prefix = { Text("₹ ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_dialog_balance_input")
                )

                if (accountType == AccountType.CREDIT_CARD) {
                    OutlinedTextField(
                        value = creditLimitText,
                        onValueChange = { creditLimitText = it },
                        label = { Text("Credit Limit (₹)") },
                        prefix = { Text("₹ ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_dialog_limit_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedBalance = balanceText.replace(",", "").toDoubleOrNull() ?: 0.0
                    val parsedLimit = if (accountType == AccountType.CREDIT_CARD) {
                        creditLimitText.replace(",", "").toDoubleOrNull() ?: 100000.0
                    } else null

                    val entity = (existing ?: AccountEntity(name = "", type = accountType)).copy(
                        name = name.trim().ifBlank {
                            when (accountType) {
                                AccountType.BANK -> "Bank Account"
                                AccountType.CASH -> "Cash in Hand"
                                AccountType.CREDIT_CARD -> "Credit Card"
                            }
                        },
                        lastFourDigits = lastFour.ifBlank { null },
                        balance = parsedBalance,
                        creditLimit = parsedLimit,
                        colorHex = existing?.colorHex ?: when (accountType) {
                            AccountType.BANK -> 0xFF0E7460
                            AccountType.CASH -> 0xFF15803D
                            AccountType.CREDIT_CARD -> 0xFFD9922A
                        }
                    )
                    onSave(entity)
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("account_dialog_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existing != null && onDelete != null && accountType != AccountType.CASH) {
                    TextButton(
                        onClick = {
                            onDelete(existing)
                            onDismiss()
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun AddCategoryDialog(
    onSave: (name: String, isIncome: Boolean, colorHex: Long) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var isIncome by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Category", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isIncome,
                        onClick = { isIncome = false },
                        label = { Text("Expense") }
                    )
                    FilterChip(
                        selected = isIncome,
                        onClick = { isIncome = true },
                        label = { Text("Income") }
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name (e.g., Gym, Pets, Bonus)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_category_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val color = if (isIncome) 0xFF15803D else 0xFF0E7460
                    onSave(name.trim(), isIncome, color)
                    onDismiss()
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("custom_category_save_button")
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
