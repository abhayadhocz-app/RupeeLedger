package com.example.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.CategoryEntity
import com.example.data.local.PaymentMode
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.theme.LedgerTextStyles
import com.example.util.IndianCurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddTransactionSheet(
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    editingTransaction: TransactionEntity?,
    onSave: (
        existingId: Long?,
        type: TransactionType,
        amount: Double,
        category: String,
        merchant: String,
        note: String,
        paymentMode: PaymentMode,
        accountId: Long,
        toAccountId: Long?,
        timestamp: Long
    ) -> Unit,
    onDelete: (TransactionEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Tab 0: Expense, Tab 1: Income, Tab 2: Transfer / CC Payment
    var selectedTab by remember(editingTransaction?.id) {
        mutableIntStateOf(
            when (editingTransaction?.type) {
                TransactionType.INCOME -> 1
                TransactionType.SELF_TRANSFER, TransactionType.CC_BILL_PAYMENT -> 2
                else -> 0
            }
        )
    }

    var isCcBillPayment by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.type == TransactionType.CC_BILL_PAYMENT)
    }

    var amountText by remember(editingTransaction?.id) {
        mutableStateOf(
            editingTransaction?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var merchantText by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.merchant ?: "")
    }
    var noteText by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.note ?: "")
    }
    var timestampMs by remember(editingTransaction?.id) {
        mutableLongStateOf(editingTransaction?.timestamp ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val bankAccounts = remember(accounts) { accounts.filter { it.type == AccountType.BANK } }
    val cashAccounts = remember(accounts) { accounts.filter { it.type == AccountType.CASH } }
    val creditCards = remember(accounts) { accounts.filter { it.type == AccountType.CREDIT_CARD } }
    val nonCcAccounts = remember(accounts) { accounts.filter { it.type != AccountType.CREDIT_CARD } }

    var selectedAccountId by remember(editingTransaction?.id, accounts) {
        mutableLongStateOf(
            editingTransaction?.accountId
                ?: bankAccounts.firstOrNull()?.id
                ?: accounts.firstOrNull()?.id
                ?: 0L
        )
    }

    var selectedToAccountId by remember(editingTransaction?.id, accounts) {
        mutableStateOf(
            editingTransaction?.toAccountId
                ?: cashAccounts.firstOrNull()?.id
                ?: creditCards.firstOrNull()?.id
        )
    }

    var selectedPaymentMode by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.paymentMode ?: PaymentMode.UPI)
    }

    val expenseCategories = remember(categories) {
        categories.filter { !it.isIncome && it.name != "Uncategorized" }
    }
    val incomeCategories = remember(categories) {
        categories.filter { it.isIncome }
    }

    var selectedCategory by remember(editingTransaction?.id, selectedTab) {
        mutableStateOf(
            editingTransaction?.category ?: when (selectedTab) {
                1 -> incomeCategories.firstOrNull()?.name ?: "Salary"
                else -> expenseCategories.firstOrNull()?.name ?: "Food"
            }
        )
    }

    // Keep account selection valid when switching tabs
    LaunchedEffect(selectedTab, isCcBillPayment) {
        when (selectedTab) {
            1 -> { // Income goes to Bank or Cash
                if (nonCcAccounts.none { it.id == selectedAccountId }) {
                    selectedAccountId = nonCcAccounts.firstOrNull()?.id ?: selectedAccountId
                }
                if (incomeCategories.none { it.name == selectedCategory }) {
                    selectedCategory = incomeCategories.firstOrNull()?.name ?: "Salary"
                }
            }
            2 -> {
                if (isCcBillPayment) {
                    if (bankAccounts.none { it.id == selectedAccountId }) {
                        selectedAccountId = bankAccounts.firstOrNull()?.id ?: selectedAccountId
                    }
                    if (creditCards.none { it.id == selectedToAccountId }) {
                        selectedToAccountId = creditCards.firstOrNull()?.id
                    }
                } else {
                    if (nonCcAccounts.none { it.id == selectedAccountId }) {
                        selectedAccountId = nonCcAccounts.firstOrNull()?.id ?: selectedAccountId
                    }
                    if (selectedToAccountId == null || selectedToAccountId == selectedAccountId) {
                        selectedToAccountId = nonCcAccounts.firstOrNull { it.id != selectedAccountId }?.id
                    }
                }
            }
            else -> {
                if (expenseCategories.none { it.name == selectedCategory }) {
                    selectedCategory = expenseCategories.firstOrNull()?.name ?: "Food"
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTransaction == null) "Quick Add Entry" else "Edit Transaction",
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.testTag("quick_add_date_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarToday,
                        contentDescription = "Select Date",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(IndianCurrencyFormatter.formatDateHeader(timestampMs))
                }
            }

            // 3-tab Segmented Switch
            val tabs = listOf("Expense", "Income", "Transfer / CC")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, title ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                        modifier = Modifier.testTag("quick_add_tab_$index")
                    ) {
                        Text(title, maxLines = 1)
                    }
                }
            }

            // Amount Input
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    val filtered = input.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1) {
                        amountText = filtered
                    }
                },
                label = { Text("Amount (INR)") },
                prefix = {
                    Text(
                        text = "₹ ",
                        style = LedgerTextStyles.cardAmount,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                textStyle = LedgerTextStyles.cardAmount,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_add_amount_input")
            )

            // Transfer Sub-mode Switch
            if (selectedTab == 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !isCcBillPayment,
                        onClick = { isCcBillPayment = false },
                        label = { Text("Self-Transfer / ATM") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("transfer_mode_self")
                    )
                    FilterChip(
                        selected = isCcBillPayment,
                        onClick = { isCcBillPayment = true },
                        label = { Text("CC Bill Payment") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("transfer_mode_cc_bill")
                    )
                }
            }

            // Source Account Picker
            val sourceCandidates = when {
                selectedTab == 0 -> accounts
                selectedTab == 1 -> nonCcAccounts
                isCcBillPayment -> bankAccounts
                else -> nonCcAccounts
            }
            Text(
                text = when (selectedTab) {
                    0 -> "Payment Source"
                    1 -> "Credit Into Account"
                    else -> "From Account"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sourceCandidates.forEach { acc ->
                    val isSelected = acc.id == selectedAccountId
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedAccountId = acc.id
                            selectedPaymentMode = when (acc.type) {
                                AccountType.CASH -> PaymentMode.CASH
                                AccountType.CREDIT_CARD -> PaymentMode.CREDIT_CARD
                                AccountType.BANK -> if (selectedPaymentMode == PaymentMode.BANK_TRANSFER) PaymentMode.BANK_TRANSFER else PaymentMode.UPI
                            }
                        },
                        label = { Text(acc.name) },
                        leadingIcon = if (isSelected) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.testTag("source_account_${acc.id}")
                    )
                }
            }

            // UPI vs Bank sub-mode when a Bank account is selected for Expense/Income
            val selectedSourceAcc = accounts.firstOrNull { it.id == selectedAccountId }
            if (selectedTab != 2 && selectedSourceAcc?.type == AccountType.BANK) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedPaymentMode == PaymentMode.UPI,
                        onClick = { selectedPaymentMode = PaymentMode.UPI },
                        label = { Text("UPI") },
                        modifier = Modifier.testTag("mode_upi_chip")
                    )
                    FilterChip(
                        selected = selectedPaymentMode == PaymentMode.BANK_TRANSFER,
                        onClick = { selectedPaymentMode = PaymentMode.BANK_TRANSFER },
                        label = { Text("NetBanking / NEFT / Debit") },
                        modifier = Modifier.testTag("mode_bank_chip")
                    )
                }
            }

            // Destination Account Picker for Transfers & CC Bill Payments
            if (selectedTab == 2) {
                val destCandidates = if (isCcBillPayment) {
                    creditCards
                } else {
                    nonCcAccounts.filter { it.id != selectedAccountId }
                }
                Text(
                    text = if (isCcBillPayment) "Select Credit Card to Pay" else "To Account",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (destCandidates.isEmpty()) {
                    Text(
                        text = if (isCcBillPayment) {
                            "Add a Credit Card in Accounts tab first."
                        } else {
                            "Add at least 2 Bank/Cash accounts to make a self-transfer."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        destCandidates.forEach { acc ->
                            val isSelected = acc.id == selectedToAccountId
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedToAccountId = acc.id },
                                label = { Text(acc.name) },
                                leadingIcon = if (isSelected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                modifier = Modifier.testTag("dest_account_${acc.id}")
                            )
                        }
                    }
                }
            }

            // Category Chips (Expense or Income only)
            if (selectedTab != 2) {
                val catList = if (selectedTab == 1) incomeCategories else expenseCategories
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    catList.forEach { cat ->
                        val isSelected = selectedCategory == cat.name
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat.name },
                            label = { Text(cat.name) },
                            modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            // Merchant / Title & Note
            if (selectedTab != 2) {
                OutlinedTextField(
                    value = merchantText,
                    onValueChange = { merchantText = it },
                    label = {
                        Text(if (selectedTab == 1) "Source / Payer (e.g., Employer, Refund)" else "Merchant / Paid To (e.g., Swiggy, Chai)")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_add_merchant_input")
                )
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Note (Optional)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_add_note_input")
            )

            // Save & Delete Actions
            val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
            val canSave = parsedAmount > 0.0 && selectedAccountId > 0L &&
                (selectedTab != 2 || (selectedToAccountId != null && selectedToAccountId != selectedAccountId))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (editingTransaction != null) {
                    OutlinedButton(
                        onClick = {
                            onDelete(editingTransaction)
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("delete_transaction_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete transaction")
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                }

                Button(
                    onClick = {
                        val finalType = when (selectedTab) {
                            1 -> TransactionType.INCOME
                            2 -> if (isCcBillPayment) TransactionType.CC_BILL_PAYMENT else TransactionType.SELF_TRANSFER
                            else -> TransactionType.EXPENSE
                        }
                        val finalCategory = when (finalType) {
                            TransactionType.SELF_TRANSFER -> "Self-Transfer"
                            TransactionType.CC_BILL_PAYMENT -> "Credit Card Bill"
                            else -> selectedCategory
                        }
                        val finalMerchant = when (finalType) {
                            TransactionType.SELF_TRANSFER -> "Self-Transfer"
                            TransactionType.CC_BILL_PAYMENT -> "Credit Card Bill Payment"
                            else -> merchantText.trim().ifBlank { finalCategory }
                        }
                        val finalMode = when (selectedSourceAcc?.type) {
                            AccountType.CASH -> PaymentMode.CASH
                            AccountType.CREDIT_CARD -> PaymentMode.CREDIT_CARD
                            else -> if (selectedTab == 2) PaymentMode.BANK_TRANSFER else selectedPaymentMode
                        }
                        onSave(
                            editingTransaction?.id,
                            finalType,
                            parsedAmount,
                            finalCategory,
                            finalMerchant,
                            noteText.trim(),
                            finalMode,
                            selectedAccountId,
                            if (selectedTab == 2) selectedToAccountId else null,
                            timestampMs
                        )
                        onDismiss()
                    },
                    enabled = canSave,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_transaction_button")
                ) {
                    Text(
                        text = if (editingTransaction == null) "Save Entry" else "Update Entry",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = timestampMs)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { timestampMs = it }
                        showDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
