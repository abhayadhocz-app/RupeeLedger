package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.data.local.CategoryEntity
import com.example.data.local.MerchantRuleEntity
import com.example.data.local.PaymentMode
import com.example.data.local.ThemeMode
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.AppPreferences
import com.example.data.repository.LedgerRepository
import com.example.domain.AnalyticsReport
import com.example.domain.AnalyticsTimeRange
import com.example.domain.DashboardSummary
import com.example.domain.LedgerAnalyticsCalculator
import com.example.sms.SmsImporter
import com.example.sms.SmsInboxScanner
import com.example.sms.SmsParseResult
import com.example.sms.SmsParserEngine
import com.example.util.ExportManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    HOME("Home"),
    TRANSACTIONS("Ledger"),
    ANALYTICS("Analytics"),
    ACCOUNTS("Accounts")
}

data class LedgerUiState(
    val isInitialized: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hideBalances: Boolean = false,
    val lastSmsScanAt: Long = 0L,
    val isScanningSms: Boolean = false,
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val uncategorizedTransactions: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val merchantRules: List<MerchantRuleEntity> = emptyList(),
    val dashboard: DashboardSummary = DashboardSummary(),
    val selectedAnalyticsRange: AnalyticsTimeRange = AnalyticsTimeRange.THIS_MONTH,
    val customStartMs: Long? = null,
    val customEndMs: Long? = null,
    val analytics: AnalyticsReport = LedgerAnalyticsCalculator.calculateAnalytics(
        transactions = emptyList(),
        categories = emptyList(),
        timeRange = AnalyticsTimeRange.THIS_MONTH
    )
)

class LedgerViewModel(
    private val repository: LedgerRepository,
    private val preferences: AppPreferences,
    private val smsImporter: SmsImporter,
    private val smsInboxScanner: SmsInboxScanner
) : ViewModel() {

    private val selectedRangeFlow = MutableStateFlow(AnalyticsTimeRange.THIS_MONTH)
    private val customRangeFlow = MutableStateFlow<Pair<Long?, Long?>>(null to null)
    private val isScanningSmsFlow = MutableStateFlow(false)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureSeedData()
        }
    }

    private data class PrefsBundle(
        val onboardingCompleted: Boolean,
        val themeMode: ThemeMode,
        val hideBalances: Boolean,
        val lastSmsScanAt: Long
    )

    private data class DbBundle(
        val accounts: List<AccountEntity>,
        val transactions: List<TransactionEntity>,
        val uncategorized: List<TransactionEntity>,
        val categories: List<CategoryEntity>,
        val rules: List<MerchantRuleEntity>
    )

    private val prefsFlow = combine(
        preferences.onboardingCompleted,
        preferences.themeMode,
        preferences.hideBalances,
        preferences.lastSmsScanAt
    ) { onboarding, theme, hide, lastScan ->
        PrefsBundle(onboarding, theme, hide, lastScan)
    }

    private val dbFlow = combine(
        repository.accounts,
        repository.transactions,
        repository.uncategorizedTransactions,
        repository.categories,
        repository.merchantRules
    ) { accounts, transactions, uncategorized, categories, rules ->
        DbBundle(accounts, transactions, uncategorized, categories, rules)
    }

    val uiState: StateFlow<LedgerUiState> = combine(
        prefsFlow,
        dbFlow,
        selectedRangeFlow,
        customRangeFlow,
        isScanningSmsFlow
    ) { prefs, db, range, customRange, scanning ->
        val dashboard = LedgerAnalyticsCalculator.calculateDashboardSummary(
            accounts = db.accounts,
            transactions = db.transactions
        )
        val analytics = LedgerAnalyticsCalculator.calculateAnalytics(
            transactions = db.transactions,
            categories = db.categories,
            timeRange = range,
            customStartMs = customRange.first,
            customEndMs = customRange.second
        )
        LedgerUiState(
            isInitialized = true,
            onboardingCompleted = prefs.onboardingCompleted,
            themeMode = prefs.themeMode,
            hideBalances = prefs.hideBalances,
            lastSmsScanAt = prefs.lastSmsScanAt,
            isScanningSms = scanning,
            accounts = db.accounts,
            transactions = db.transactions,
            uncategorizedTransactions = db.uncategorized,
            categories = db.categories,
            merchantRules = db.rules,
            dashboard = dashboard,
            selectedAnalyticsRange = range,
            customStartMs = customRange.first,
            customEndMs = customRange.second,
            analytics = analytics
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LedgerUiState()
    )

    fun completeOnboarding(
        bankAccounts: List<AccountEntity>,
        cashBalance: Double,
        creditCards: List<AccountEntity>
    ) {
        viewModelScope.launch {
            val safeBanks = bankAccounts.ifEmpty {
                listOf(
                    AccountEntity(
                        name = "Primary Bank",
                        type = AccountType.BANK,
                        balance = 0.0,
                        colorHex = 0xFF0E7460
                    )
                )
            }
            repository.saveInitialAccounts(safeBanks, cashBalance, creditCards)
            preferences.setOnboardingCompleted(true)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun toggleHideBalances() {
        viewModelScope.launch {
            preferences.setHideBalances(!uiState.value.hideBalances)
        }
    }

    fun setAnalyticsRange(range: AnalyticsTimeRange) {
        selectedRangeFlow.value = range
    }

    fun setCustomAnalyticsRange(startMs: Long, endMs: Long) {
        customRangeFlow.value = startMs to endMs
        selectedRangeFlow.value = AnalyticsTimeRange.CUSTOM
    }

    fun addOrUpdateAccount(account: AccountEntity) {
        viewModelScope.launch {
            if (account.id == 0L) {
                repository.addAccount(account)
                _events.tryEmit("Added ${account.name}")
            } else {
                repository.updateAccount(account)
                _events.tryEmit("Updated ${account.name}")
            }
        }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch {
            repository.deleteAccount(account)
            _events.tryEmit("Deleted ${account.name}")
        }
    }

    fun saveTransaction(
        existingId: Long? = null,
        type: TransactionType,
        amount: Double,
        category: String,
        merchant: String,
        note: String,
        paymentMode: PaymentMode,
        accountId: Long,
        toAccountId: Long? = null,
        timestamp: Long = System.currentTimeMillis()
    ) {
        if (amount <= 0.0) {
            _events.tryEmit("Enter an amount greater than ₹0")
            return
        }
        viewModelScope.launch {
            val existing = existingId?.let { id -> uiState.value.transactions.firstOrNull { it.id == id } }
            if (existing != null) {
                repository.updateTransaction(
                    existing.copy(
                        type = type,
                        amount = amount,
                        category = category,
                        merchant = merchant.ifBlank { category },
                        note = note.trim(),
                        paymentMode = paymentMode,
                        accountId = accountId,
                        toAccountId = toAccountId,
                        timestamp = timestamp,
                        needsCategoryReview = false
                    )
                )
                _events.tryEmit("Transaction updated & balances recalculated")
            } else {
                repository.recordTransaction(
                    TransactionEntity(
                        type = type,
                        amount = amount,
                        category = category,
                        merchant = merchant.ifBlank { category },
                        note = note.trim(),
                        paymentMode = paymentMode,
                        accountId = accountId,
                        toAccountId = toAccountId,
                        timestamp = timestamp,
                        isFromSms = false,
                        needsCategoryReview = false
                    )
                )
                _events.tryEmit("Transaction saved")
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
            _events.tryEmit("Transaction deleted & balance reversed")
        }
    }

    fun categorizeUncategorized(tx: TransactionEntity, newCategory: String, saveRule: Boolean = true) {
        viewModelScope.launch {
            repository.categorizeUncategorizedTransaction(tx, newCategory, saveRule)
            val suffix = if (saveRule) " & rule learned for ${tx.merchant}" else ""
            _events.tryEmit("Marked as $newCategory$suffix")
        }
    }

    fun addCustomCategory(name: String, isIncome: Boolean, iconKey: String, colorHex: Long) {
        viewModelScope.launch {
            repository.addCustomCategory(name, isIncome, iconKey, colorHex)
            _events.tryEmit("Category \"$name\" added")
        }
    }

    fun deleteCustomCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCustomCategory(category)
            _events.tryEmit("Deleted category \"${category.name}\"")
        }
    }

    fun addMerchantRule(pattern: String, categoryName: String, isIncome: Boolean) {
        viewModelScope.launch {
            repository.addMerchantRule(pattern, categoryName, isIncome)
            _events.tryEmit("Saved auto-rule for ${pattern.trim().uppercase()}")
        }
    }

    fun deleteMerchantRule(rule: MerchantRuleEntity) {
        viewModelScope.launch {
            repository.deleteMerchantRule(rule)
            _events.tryEmit("Removed rule for ${rule.merchantPattern}")
        }
    }

    fun scanRecentSms() {
        if (isScanningSmsFlow.value) return
        viewModelScope.launch {
            isScanningSmsFlow.value = true
            val result = smsInboxScanner.scanLastDays(30)
            isScanningSmsFlow.value = false
            result.onSuccess { summary ->
                preferences.setLastSmsScanAt(System.currentTimeMillis())
                val msg = when {
                    summary.importedCount > 0 ->
                        "Imported ${summary.importedCount} SMS transaction(s) (${summary.duplicateCount} duplicates skipped)"
                    summary.scannedMessages == 0 ->
                        "No inbox SMS found from the last 30 days"
                    else ->
                        "Scanned ${summary.scannedMessages} SMS • All caught up (${summary.duplicateCount} already imported)"
                }
                _events.tryEmit(msg)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Unable to read SMS inbox")
            }
        }
    }

    fun previewSms(sender: String, body: String): SmsParseResult {
        return SmsParserEngine.parseSms(
            sender = sender,
            body = body,
            timestampMs = System.currentTimeMillis(),
            learnedRules = uiState.value.merchantRules
        )
    }

    fun importSimulatedSms(sender: String, body: String) {
        viewModelScope.launch {
            val outcome = smsImporter.processIncomingSms(
                sender = sender,
                body = body,
                timestampMs = System.currentTimeMillis()
            )
            when {
                outcome.importedTransactionId != null -> {
                    val parsed = (outcome.parseResult as SmsParseResult.Parsed).transaction
                    _events.tryEmit("Parsed & added ${parsed.type.name}: ${parsed.merchant} (${parsed.category})")
                }
                outcome.isDuplicate -> _events.tryEmit("Duplicate SMS ignored (already in ledger)")
                outcome.parseResult is SmsParseResult.Ignored ->
                    _events.tryEmit("SMS ignored: ${outcome.parseResult.reason}")
            }
        }
    }

    fun exportCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val accounts = repository.getAllAccountsOnce()
            val transactions = repository.getAllTransactionsOnce()
            val csv = ExportManager.buildCsv(transactions, accounts)
            ExportManager.writeToUri(context, uri, csv)
                .onSuccess { _events.tryEmit("Exported ${transactions.size} transactions to CSV") }
                .onFailure { _events.tryEmit("CSV export failed: ${it.message}") }
        }
    }

    fun exportJsonToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val accounts = repository.getAllAccountsOnce()
            val transactions = repository.getAllTransactionsOnce()
            val categories = repository.getAllCategoriesOnce()
            val rules = repository.getAllMerchantRulesOnce()
            val json = ExportManager.buildJson(accounts, transactions, categories, rules)
            ExportManager.writeToUri(context, uri, json)
                .onSuccess { _events.tryEmit("Exported full ledger backup to JSON") }
                .onFailure { _events.tryEmit("JSON export failed: ${it.message}") }
        }
    }

    class Factory(
        private val repository: LedgerRepository,
        private val preferences: AppPreferences,
        private val smsImporter: SmsImporter,
        private val smsInboxScanner: SmsInboxScanner
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LedgerViewModel(repository, preferences, smsImporter, smsInboxScanner) as T
        }
    }
}
