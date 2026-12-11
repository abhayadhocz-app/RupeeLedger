package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.PaymentMode
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.LedgerUiState
import com.example.ui.components.TransactionRow
import com.example.ui.components.findAccountName
import com.example.ui.theme.LocalRupeeColors
import com.example.util.IndianCurrencyFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    uiState: LedgerUiState,
    onTransactionClick: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf<TransactionType?>(null) }
    var selectedMode by remember { mutableStateOf<PaymentMode?>(null) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var dateRange by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    var showCategoryMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val allCategoryNames = remember(uiState.categories, uiState.transactions) {
        (uiState.categories.map { it.name } + uiState.transactions.map { it.category })
            .distinct()
            .sorted()
    }

    val filteredTransactions = remember(
        uiState.transactions,
        searchQuery,
        selectedType,
        selectedMode,
        selectedCategory,
        dateRange
    ) {
        uiState.transactions.filter { tx ->
            val matchesQuery = searchQuery.isBlank() ||
                tx.merchant.contains(searchQuery, ignoreCase = true) ||
                tx.category.contains(searchQuery, ignoreCase = true) ||
                tx.note.contains(searchQuery, ignoreCase = true) ||
                (tx.rawSmsBody?.contains(searchQuery, ignoreCase = true) == true)

            val matchesType = selectedType == null || tx.type == selectedType
            val matchesMode = selectedMode == null || tx.paymentMode == selectedMode
            val matchesCategory = selectedCategory == null || tx.category == selectedCategory
            val matchesDate = dateRange == null || tx.timestamp in dateRange!!.first..(dateRange!!.second + 86_399_999L)

            matchesQuery && matchesType && matchesMode && matchesCategory && matchesDate
        }
    }

    val groupedByDate = remember(filteredTransactions) {
        filteredTransactions.groupBy { IndianCurrencyFormatter.formatDateHeader(it.timestamp) }
    }

    val hasActiveFilters = searchQuery.isNotBlank() ||
        selectedType != null ||
        selectedMode != null ||
        selectedCategory != null ||
        dateRange != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Full Ledger",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "${filteredTransactions.size} entries • Tap any item to edit or delete",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (hasActiveFilters) {
                TextButton(
                    onClick = {
                        searchQuery = ""
                        selectedType = null
                        selectedMode = null
                        selectedCategory = null
                        dateRange = null
                    },
                    modifier = Modifier.testTag("clear_filters_button")
                ) {
                    Text("Reset")
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search merchant, category, note, or SMS...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("transactions_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Type Filter Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedType == null,
                onClick = { selectedType = null },
                label = { Text("All Types") },
                modifier = Modifier.testTag("filter_type_all")
            )
            FilterChip(
                selected = selectedType == TransactionType.EXPENSE,
                onClick = { selectedType = if (selectedType == TransactionType.EXPENSE) null else TransactionType.EXPENSE },
                label = { Text("Expense") },
                modifier = Modifier.testTag("filter_type_expense")
            )
            FilterChip(
                selected = selectedType == TransactionType.INCOME,
                onClick = { selectedType = if (selectedType == TransactionType.INCOME) null else TransactionType.INCOME },
                label = { Text("Income") },
                modifier = Modifier.testTag("filter_type_income")
            )
            FilterChip(
                selected = selectedType == TransactionType.SELF_TRANSFER,
                onClick = { selectedType = if (selectedType == TransactionType.SELF_TRANSFER) null else TransactionType.SELF_TRANSFER },
                label = { Text("Transfer") },
                modifier = Modifier.testTag("filter_type_transfer")
            )
            FilterChip(
                selected = selectedType == TransactionType.CC_BILL_PAYMENT,
                onClick = { selectedType = if (selectedType == TransactionType.CC_BILL_PAYMENT) null else TransactionType.CC_BILL_PAYMENT },
                label = { Text("CC Bill") },
                modifier = Modifier.testTag("filter_type_cc_bill")
            )
        }

        // Secondary Filters: Mode, Category Dropdown, Date Range
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Mode filters
            listOf(
                PaymentMode.UPI to "UPI",
                PaymentMode.BANK_TRANSFER to "Bank",
                PaymentMode.CASH to "Cash",
                PaymentMode.CREDIT_CARD to "Credit Card"
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { selectedMode = if (selectedMode == mode) null else mode },
                    label = { Text(label) },
                    modifier = Modifier.testTag("filter_mode_${mode.name.lowercase()}")
                )
            }

            // Category Dropdown Chip
            Column {
                FilterChip(
                    selected = selectedCategory != null,
                    onClick = { showCategoryMenu = true },
                    leadingIcon = {
                        Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text(selectedCategory ?: "Category") },
                    modifier = Modifier.testTag("filter_category_chip")
                )
                DropdownMenu(
                    expanded = showCategoryMenu,
                    onDismissRequest = { showCategoryMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All Categories") },
                        onClick = {
                            selectedCategory = null
                            showCategoryMenu = false
                        }
                    )
                    allCategoryNames.forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat) },
                            onClick = {
                                selectedCategory = cat
                                showCategoryMenu = false
                            }
                        )
                    }
                }
            }

            // Date Range Chip
            FilterChip(
                selected = dateRange != null,
                onClick = { showDatePicker = true },
                leadingIcon = {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                label = {
                    Text(
                        dateRange?.let { (s, e) ->
                            "${IndianCurrencyFormatter.formatShortDate(s)} - ${IndianCurrencyFormatter.formatShortDate(e)}"
                        } ?: "Date Range"
                    )
                },
                modifier = Modifier.testTag("filter_date_range_chip")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (filteredTransactions.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, LocalRupeeColors.current.cardBorder.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (hasActiveFilters) "No matching transactions" else "Your ledger is empty",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (hasActiveFilters) {
                            "Try clearing one of the active filters."
                        } else {
                            "Add an expense, income, transfer, or scan your SMS inbox to build your ledger."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("transactions_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                groupedByDate.forEach { (dateLabel, txs) ->
                    item(key = "header_$dateLabel") {
                        val dayExpense = txs
                            .filter { it.type == TransactionType.EXPENSE }
                            .sumOf { it.amount }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (dayExpense > 0.0) {
                                Text(
                                    text = "Spent ${IndianCurrencyFormatter.formatInr(dayExpense, hideAmount = uiState.hideBalances, includeDecimals = false)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    items(txs, key = { it.id }) { tx ->
                        TransactionRow(
                            transaction = tx,
                            accountName = findAccountName(uiState.accounts, tx.accountId),
                            toAccountName = findAccountName(uiState.accounts, tx.toAccountId),
                            hideAmount = uiState.hideBalances,
                            onClick = { onTransactionClick(tx) }
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = dateRange?.first,
            initialSelectedEndDateMillis = dateRange?.second
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start = pickerState.selectedStartDateMillis
                        val end = pickerState.selectedEndDateMillis ?: start
                        if (start != null && end != null) {
                            dateRange = start to end
                        }
                        showDatePicker = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        dateRange = null
                        showDatePicker = false
                    }
                ) { Text("Clear") }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                modifier = Modifier.height(460.dp)
            )
        }
    }
}
