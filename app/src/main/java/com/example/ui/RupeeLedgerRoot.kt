package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.TransactionEntity
import com.example.ui.components.SmsPermissionRationaleDialog
import com.example.ui.components.UncategorizedReviewDialog
import com.example.ui.screens.AccountsSettingsScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.sheets.QuickAddTransactionSheet
import com.example.ui.theme.RupeeLedgerTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RupeeLedgerRoot(
    viewModel: LedgerViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        )
    }
    var showSmsRationale by remember { mutableStateOf(false) }
    var pendingScanAfterPermission by remember { mutableStateOf(false) }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showQuickAddSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var reviewingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val readGranted = grants[Manifest.permission.READ_SMS] == true
        hasSmsPermission = readGranted
        if (readGranted && pendingScanAfterPermission) {
            pendingScanAfterPermission = false
            viewModel.scanRecentSms()
        } else {
            pendingScanAfterPermission = false
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportCsvToUri(context, uri)
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportJsonToUri(context, uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    fun requestSmsOrScan(scanImmediately: Boolean) {
        if (hasSmsPermission) {
            if (scanImmediately) viewModel.scanRecentSms()
        } else {
            pendingScanAfterPermission = scanImmediately
            showSmsRationale = true
        }
    }

    RupeeLedgerTheme(themeMode = uiState.themeMode) {
        if (!uiState.isInitialized) {
            Box(modifier = Modifier.fillMaxSize())
        } else if (!uiState.onboardingCompleted) {
            OnboardingScreen(
                hasSmsPermission = hasSmsPermission,
                onRequestSmsPermission = { requestSmsOrScan(scanImmediately = false) },
                onComplete = { banks, cash, cards ->
                    viewModel.completeOnboarding(banks, cash, cards)
                }
            )
        } else {
            BackHandler(enabled = currentTab != AppTab.HOME) {
                currentTab = AppTab.HOME
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 680.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        NavigationRail(
                            modifier = Modifier
                                .fillMaxHeight()
                                .statusBarsPadding()
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Scaffold(
                        modifier = Modifier.weight(1f),
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        floatingActionButton = {
                            FloatingActionButton(
                                onClick = {
                                    editingTransaction = null
                                    showQuickAddSheet = true
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("quick_add_fab")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Add transaction"
                                )
                            }
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar {
                                    AppTab.entries.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = tabIcon(tab, selected),
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 720.dp)
                            ) {
                                when (currentTab) {
                                    AppTab.HOME -> HomeScreen(
                                        uiState = uiState,
                                        onToggleHideBalances = viewModel::toggleHideBalances,
                                        onScanRecentSms = { requestSmsOrScan(scanImmediately = true) },
                                        onReviewUncategorized = { reviewingTransaction = it },
                                        onTransactionClick = { tx ->
                                            editingTransaction = tx
                                            showQuickAddSheet = true
                                        },
                                        onViewAllTransactions = { currentTab = AppTab.TRANSACTIONS },
                                        onOpenAccounts = { currentTab = AppTab.ACCOUNTS }
                                    )

                                    AppTab.TRANSACTIONS -> TransactionsScreen(
                                        uiState = uiState,
                                        onTransactionClick = { tx ->
                                            editingTransaction = tx
                                            showQuickAddSheet = true
                                        }
                                    )

                                    AppTab.ANALYTICS -> AnalyticsScreen(
                                        uiState = uiState,
                                        onSelectRange = viewModel::setAnalyticsRange,
                                        onSelectCustomRange = viewModel::setCustomAnalyticsRange
                                    )

                                    AppTab.ACCOUNTS -> AccountsSettingsScreen(
                                        uiState = uiState,
                                        hasSmsPermission = hasSmsPermission,
                                        onRequestSmsPermission = { requestSmsOrScan(scanImmediately = false) },
                                        onScanRecentSms = { requestSmsOrScan(scanImmediately = true) },
                                        onSaveAccount = viewModel::addOrUpdateAccount,
                                        onDeleteAccount = viewModel::deleteAccount,
                                        onAddCustomCategory = { name, isIncome, color ->
                                            viewModel.addCustomCategory(name, isIncome, "category", color)
                                        },
                                        onDeleteCustomCategory = viewModel::deleteCustomCategory,
                                        onDeleteMerchantRule = viewModel::deleteMerchantRule,
                                        onPreviewSms = viewModel::previewSms,
                                        onImportSimulatedSms = viewModel::importSimulatedSms,
                                        onThemeModeChange = viewModel::setThemeMode,
                                        onExportCsv = {
                                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                            csvExportLauncher.launch("RupeeLedger_$stamp.csv")
                                        },
                                        onExportJson = {
                                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                                            jsonExportLauncher.launch("RupeeLedger_Backup_$stamp.json")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showQuickAddSheet) {
                QuickAddTransactionSheet(
                    accounts = uiState.accounts,
                    categories = uiState.categories,
                    editingTransaction = editingTransaction,
                    onSave = { existingId, type, amount, category, merchant, note, mode, accountId, toAccountId, timestamp ->
                        viewModel.saveTransaction(
                            existingId = existingId,
                            type = type,
                            amount = amount,
                            category = category,
                            merchant = merchant,
                            note = note,
                            paymentMode = mode,
                            accountId = accountId,
                            toAccountId = toAccountId,
                            timestamp = timestamp
                        )
                    },
                    onDelete = viewModel::deleteTransaction,
                    onDismiss = {
                        showQuickAddSheet = false
                        editingTransaction = null
                    }
                )
            }

            reviewingTransaction?.let { tx ->
                UncategorizedReviewDialog(
                    transaction = tx,
                    categories = uiState.categories,
                    onAssignCategory = { catName, saveRule ->
                        viewModel.categorizeUncategorized(tx, catName, saveRule)
                        reviewingTransaction = null
                    },
                    onDismiss = { reviewingTransaction = null }
                )
            }
        }

        if (showSmsRationale) {
            SmsPermissionRationaleDialog(
                onGrant = {
                    showSmsRationale = false
                    smsPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_SMS,
                            Manifest.permission.RECEIVE_SMS
                        )
                    )
                },
                onDismiss = {
                    showSmsRationale = false
                    pendingScanAfterPermission = false
                }
            )
        }
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    AppTab.TRANSACTIONS -> if (selected) Icons.Rounded.ReceiptLong else Icons.Outlined.ReceiptLong
    AppTab.ANALYTICS -> if (selected) Icons.Rounded.PieChart else Icons.Outlined.PieChart
    AppTab.ACCOUNTS -> if (selected) Icons.Rounded.AccountBalance else Icons.Outlined.AccountBalance
}
