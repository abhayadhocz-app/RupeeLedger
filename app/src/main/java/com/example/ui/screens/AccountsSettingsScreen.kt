package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.CategoryEntity
import com.example.data.local.MerchantRuleEntity
import com.example.data.local.ThemeMode
import com.example.sms.SmsParseResult
import com.example.sms.SmsSamples
import com.example.ui.LedgerUiState
import com.example.ui.dialogs.AccountEditorDialog
import com.example.ui.dialogs.AddCategoryDialog
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.LocalRupeeColors
import com.example.util.IndianCurrencyFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountsSettingsScreen(
    uiState: LedgerUiState,
    hasSmsPermission: Boolean,
    onRequestSmsPermission: () -> Unit,
    onScanRecentSms: () -> Unit,
    onSaveAccount: (AccountEntity) -> Unit,
    onDeleteAccount: (AccountEntity) -> Unit,
    onAddCustomCategory: (name: String, isIncome: Boolean, colorHex: Long) -> Unit,
    onDeleteCustomCategory: (CategoryEntity) -> Unit,
    onDeleteMerchantRule: (MerchantRuleEntity) -> Unit,
    onPreviewSms: (sender: String, body: String) -> SmsParseResult,
    onImportSimulatedSms: (sender: String, body: String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rupeeColors = LocalRupeeColors.current
    val banks = uiState.accounts.filter { it.type == AccountType.BANK }
    val cashAccounts = uiState.accounts.filter { it.type == AccountType.CASH }
    val cards = uiState.accounts.filter { it.type == AccountType.CREDIT_CARD }
    val customCategories = uiState.categories.filter { it.isCustom }

    var editingAccountDialog by remember { mutableStateOf<Pair<AccountType, AccountEntity?>?>(null) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    // SMS Simulator state
    var simSender by remember { mutableStateOf("AX-HDFCBK") }
    var simBody by remember { mutableStateOf("") }
    var lastPreview by remember { mutableStateOf<SmsParseResult?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("accounts_settings_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Accounts & Settings",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        // 1. Bank Accounts Section
        item {
            SettingsSectionCard(
                title = "Bank Accounts",
                icon = Icons.Rounded.AccountBalance,
                actionLabel = "Add Bank",
                actionTestTag = "add_bank_account_button",
                onAction = { editingAccountDialog = AccountType.BANK to null }
            ) {
                if (banks.isEmpty()) {
                    Text(
                        text = "No bank accounts added yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        banks.forEach { bank ->
                            AccountListTile(
                                account = bank,
                                subtitle = bank.lastFourDigits?.let { "A/c •••• $it" } ?: "Bank Account",
                                amountText = IndianCurrencyFormatter.formatInr(bank.balance, hideAmount = uiState.hideBalances),
                                accentColor = MaterialTheme.colorScheme.primary,
                                onEdit = { editingAccountDialog = AccountType.BANK to bank }
                            )
                        }
                    }
                }
            }
        }

        // 2. Cash in Hand Section
        item {
            val cash = cashAccounts.firstOrNull()
            SettingsSectionCard(
                title = "Cash in Hand",
                icon = Icons.Rounded.AccountBalanceWallet,
                actionLabel = if (cash == null) "Setup Cash" else "Edit",
                actionTestTag = "edit_cash_account_button",
                onAction = { editingAccountDialog = AccountType.CASH to cash }
            ) {
                if (cash != null) {
                    AccountListTile(
                        account = cash,
                        subtitle = "Physical Wallet Balance",
                        amountText = IndianCurrencyFormatter.formatInr(cash.balance, hideAmount = uiState.hideBalances),
                        accentColor = rupeeColors.income,
                        onEdit = { editingAccountDialog = AccountType.CASH to cash }
                    )
                } else {
                    Text(
                        text = "Tap Setup Cash to track your physical cash balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. Credit Cards Section
        item {
            SettingsSectionCard(
                title = "Credit Cards",
                icon = Icons.Rounded.CreditCard,
                actionLabel = "Add Card",
                actionTestTag = "add_credit_card_button",
                onAction = { editingAccountDialog = AccountType.CREDIT_CARD to null }
            ) {
                if (cards.isEmpty()) {
                    Text(
                        text = "No credit cards added yet. Add cards to track outstanding dues & utilization.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        cards.forEach { card ->
                            val limit = card.creditLimit ?: 0.0
                            val util = if (limit > 0.0) (card.balance / limit).toFloat().coerceIn(0f, 1f) else 0f
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                AccountListTile(
                                    account = card,
                                    subtitle = buildString {
                                        if (!card.lastFourDigits.isNullOrBlank()) append("•••• ${card.lastFourDigits} • ")
                                        append("Limit ${IndianCurrencyFormatter.formatCompact(limit)}")
                                    },
                                    amountText = "Due ${IndianCurrencyFormatter.formatInr(card.balance, hideAmount = uiState.hideBalances)}",
                                    accentColor = rupeeColors.creditCard,
                                    onEdit = { editingAccountDialog = AccountType.CREDIT_CARD to card }
                                )
                                if (limit > 0.0) {
                                    LinearProgressIndicator(
                                        progress = { util },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp)),
                                        color = if (util > 0.7f) rupeeColors.expense else rupeeColors.creditCard,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. SMS Auto-Tracking & Inbox Scan
        item {
            SettingsSectionCard(
                title = "Automatic SMS Tracking",
                icon = Icons.Rounded.Sms
            ) {
                Text(
                    text = if (hasSmsPermission) {
                        "Active • Incoming Indian Bank & UPI DLT SMS alerts are parsed automatically on-device."
                    } else {
                        "Manual Mode • Grant READ_SMS & RECEIVE_SMS anytime for automatic local parsing."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!hasSmsPermission) {
                        Button(
                            onClick = onRequestSmsPermission,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_grant_sms_button")
                        ) {
                            Text("Enable SMS Access")
                        }
                    }
                    OutlinedButton(
                        onClick = onScanRecentSms,
                        enabled = !uiState.isScanningSms,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_scan_sms_button")
                    ) {
                        if (uiState.isScanningSms) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Scan 30-Day Inbox")
                    }
                }
            }
        }

        // 5. Built-in SMS Parser Simulator (for emulator & real SMS testing)
        item {
            SettingsSectionCard(
                title = "Test SMS Parser (Simulator)",
                icon = Icons.Rounded.BugReport
            ) {
                Text(
                    text = "Tap any Indian bank/UPI sample below or paste a real bank SMS to preview regex extraction and test live ledger updates.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                // 4 One-Tap Indian SMS Sample Buttons
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmsSamples.samples.forEach { sample ->
                        AssistChip(
                            onClick = {
                                simSender = sample.sender
                                simBody = sample.body
                                lastPreview = onPreviewSms(sample.sender, sample.body)
                            },
                            label = { Text(sample.label) },
                            modifier = Modifier.testTag("sms_sample_${sample.id}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = simSender,
                    onValueChange = { simSender = it },
                    label = { Text("Sender Header (e.g., AX-HDFCBK, JD-SBIUPI)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sms_sim_sender_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = simBody,
                    onValueChange = {
                        simBody = it
                        lastPreview = if (it.isNotBlank()) onPreviewSms(simSender, it) else null
                    },
                    label = { Text("Paste any Indian Bank / UPI SMS body") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sms_sim_body_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Live Extraction Preview Box
                lastPreview?.let { result ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sms_sim_preview_box")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            when (result) {
                                is SmsParseResult.Ignored -> {
                                    Text(
                                        text = "Ignored by Filter",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = rupeeColors.warning
                                    )
                                    Text(
                                        text = "Reason: ${result.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                is SmsParseResult.Parsed -> {
                                    val tx = result.transaction
                                    Text(
                                        text = "Extracted Successfully",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = rupeeColors.income
                                    )
                                    Text(
                                        text = "Type: ${tx.type.name}  •  Amount: ${IndianCurrencyFormatter.formatInr(tx.amount)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Mode: ${tx.paymentMode.name}  •  Account: ${tx.accountLastFour?.let { "XX$it" } ?: "Default"}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "Merchant: ${tx.merchant}  •  Category: ${tx.category}" +
                                            if (tx.needsCategoryReview) " (Needs Review)" else "",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { lastPreview = onPreviewSms(simSender, simBody) },
                        enabled = simBody.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sms_sim_preview_button")
                    ) {
                        Text("Test Parse")
                    }
                    Button(
                        onClick = {
                            onImportSimulatedSms(simSender, simBody)
                            lastPreview = onPreviewSms(simSender, simBody)
                        },
                        enabled = simBody.isNotBlank(),
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("sms_sim_import_button")
                    ) {
                        Text("Import & Update")
                    }
                }
            }
        }

        // 6. Custom Categories & Learned Merchant Rules
        item {
            SettingsSectionCard(
                title = "Categories & Learned Rules",
                icon = Icons.Rounded.AutoAwesome,
                actionLabel = "Add Category",
                actionTestTag = "add_custom_category_button",
                onAction = { showAddCategoryDialog = true }
            ) {
                Text(
                    text = "Custom Categories (${customCategories.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (customCategories.isEmpty()) {
                    Text(
                        text = "Built-in Indian expense & income categories are active. Add custom ones anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customCategories.forEach { cat ->
                            InputChip(
                                selected = false,
                                onClick = { onDeleteCustomCategory(cat) },
                                label = { Text("${cat.name} (${if (cat.isIncome) "Inc" else "Exp"})") },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete ${cat.name}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Learned Merchant Auto-Rules (${uiState.merchantRules.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (uiState.merchantRules.isEmpty()) {
                    Text(
                        text = "When you categorize an Uncategorized SMS from the Home banner, RupeeLedger remembers the merchant automatically here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.merchantRules.forEach { rule ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = rule.merchantPattern,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "→ ${rule.categoryName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { onDeleteMerchantRule(rule) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete rule ${rule.merchantPattern}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Theme & Data Ownership Export
        item {
            SettingsSectionCard(
                title = "Appearance & Data Export",
                icon = Icons.Rounded.Palette
            ) {
                Text(
                    text = "App Theme",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                val modes = listOf(
                    ThemeMode.SYSTEM to "System",
                    ThemeMode.LIGHT to "Light",
                    ThemeMode.DARK to "Dark"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            selected = uiState.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                            modifier = Modifier.testTag("theme_mode_${mode.name.lowercase()}")
                        ) {
                            Text(label)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Your Data, 100% Owned by You",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Export your entire ledger to CSV (Excel / Sheets) or JSON backup using Android Storage Access Framework.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onExportCsv,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                    OutlinedButton(
                        onClick = onExportJson,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_json_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                }
            }
        }
    }

    editingAccountDialog?.let { (type, existing) ->
        AccountEditorDialog(
            accountType = type,
            existing = existing,
            onSave = onSaveAccount,
            onDelete = onDeleteAccount,
            onDismiss = { editingAccountDialog = null }
        )
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            onSave = onAddCustomCategory,
            onDismiss = { showAddCategoryDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    actionLabel: String? = null,
    actionTestTag: String? = null,
    onAction: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalRupeeColors.current.cardBorder.copy(alpha = 0.65f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (actionLabel != null && onAction != null) {
                    FilterChip(
                        selected = false,
                        onClick = onAction,
                        leadingIcon = {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(actionLabel) },
                        modifier = if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun AccountListTile(
    account: AccountEntity,
    subtitle: String,
    amountText: String,
    accentColor: Color,
    onEdit: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onEdit)
            .testTag("account_tile_${account.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = com.example.ui.components.CategoryIconMapper.iconForAccountType(account.type),
                    contentDescription = account.name,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = amountText,
                style = LedgerTextStyles.rowAmount,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Edit ${account.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
