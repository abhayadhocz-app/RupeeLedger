package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.AccountType
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.LocalRupeeColors
import com.example.util.IndianCurrencyFormatter

private data class DraftBank(
    val name: String,
    val lastFour: String,
    val balance: Double
)

private data class DraftCard(
    val name: String,
    val lastFour: String,
    val outstanding: Double,
    val limit: Double
)

@Composable
fun OnboardingScreen(
    hasSmsPermission: Boolean,
    onRequestSmsPermission: () -> Unit,
    onComplete: (
        bankAccounts: List<AccountEntity>,
        cashBalance: Double,
        creditCards: List<AccountEntity>
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) } // 0: Welcome, 1: Banks, 2: Cash, 3: Credit Cards, 4: SMS & Finish

    val banks = remember { mutableStateListOf<DraftBank>() }
    var bankName by remember { mutableStateOf("HDFC Bank") }
    var bankLastFour by remember { mutableStateOf("") }
    var bankBalanceText by remember { mutableStateOf("") }

    var cashBalanceText by remember { mutableStateOf("") }

    val cards = remember { mutableStateListOf<DraftCard>() }
    var cardName by remember { mutableStateOf("") }
    var cardLastFour by remember { mutableStateOf("") }
    var cardOutstandingText by remember { mutableStateOf("") }
    var cardLimitText by remember { mutableStateOf("") }

    BackHandler(enabled = step > 0) {
        step -= 1
    }

    fun commitPendingBankIfValid() {
        val trimmed = bankName.trim()
        val bal = bankBalanceText.replace(",", "").toDoubleOrNull()
        if (trimmed.isNotEmpty() && (bal != null || banks.isEmpty())) {
            banks.add(
                DraftBank(
                    name = trimmed,
                    lastFour = bankLastFour.filter { it.isDigit() }.take(4),
                    balance = bal ?: 0.0
                )
            )
            bankName = ""
            bankLastFour = ""
            bankBalanceText = ""
        }
    }

    fun commitPendingCardIfValid() {
        val trimmed = cardName.trim()
        if (trimmed.isNotEmpty()) {
            cards.add(
                DraftCard(
                    name = trimmed,
                    lastFour = cardLastFour.filter { it.isDigit() }.take(4),
                    outstanding = cardOutstandingText.replace(",", "").toDoubleOrNull() ?: 0.0,
                    limit = cardLimitText.replace(",", "").toDoubleOrNull() ?: 100000.0
                )
            )
            cardName = ""
            cardLastFour = ""
            cardOutstandingText = ""
            cardLimitText = ""
        }
    }

    fun finishWizard() {
        val finalBanks = banks.mapIndexed { idx, draft ->
            AccountEntity(
                name = draft.name,
                type = AccountType.BANK,
                lastFourDigits = draft.lastFour.ifBlank { null },
                balance = draft.balance,
                colorHex = if (idx % 2 == 0) 0xFF0E7460 else 0xFF0369A1
            )
        }
        val finalCash = cashBalanceText.replace(",", "").toDoubleOrNull() ?: 0.0
        val finalCards = cards.map { draft ->
            AccountEntity(
                name = draft.name,
                type = AccountType.CREDIT_CARD,
                lastFourDigits = draft.lastFour.ifBlank { null },
                balance = draft.outstanding,
                creditLimit = draft.limit,
                colorHex = 0xFFD9922A
            )
        }
        onComplete(finalBanks, finalCash, finalCards)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Top step bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    IconButton(
                        onClick = { step -= 1 },
                        modifier = Modifier.testTag("onboarding_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Previous step"
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Step ${step + 1} of 5",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (step + 1) / 5f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                label = "onboarding_step"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        0 -> {
                            Image(
                                painter = painterResource(id = R.drawable.img_onboarding_vault_1796969895357),
                                contentDescription = "RupeeLedger offline privacy vault",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(24.dp))
                            )
                            Text(
                                text = "Welcome to RupeeLedger",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Your 100% offline, privacy-first personal finance ledger built for Indian Bank Accounts, UPI, Cash, and Credit Cards.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OnboardingFeaturePill(
                                icon = Icons.Rounded.Shield,
                                title = "Zero Cloud, Zero Tracking",
                                subtitle = "All data stays strictly on your phone in a local encrypted-ready Room database."
                            )
                            OnboardingFeaturePill(
                                icon = Icons.Rounded.AccountBalance,
                                title = "True Liquid Balance Math",
                                subtitle = "Transfers & credit card bill payments never double-count as expenses."
                            )
                            OnboardingFeaturePill(
                                icon = Icons.Rounded.Sms,
                                title = "Smart Indian Bank & UPI SMS Parser",
                                subtitle = "Automatically categorizes Swiggy, UPI, Fuel, and Salary alerts locally."
                            )
                        }

                        1 -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalance,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Add Bank Account(s)",
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            }
                            Text(
                                text = "Enter your current bank balance and optional last 4 digits to auto-match bank & UPI SMS alerts. You can edit or add more banks anytime.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = bankName,
                                onValueChange = { bankName = it },
                                label = { Text("Bank Name (e.g., HDFC Bank, SBI)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_bank_name_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = bankLastFour,
                                    onValueChange = { bankLastFour = it.filter { c -> c.isDigit() }.take(4) },
                                    label = { Text("Last 4 Digits (Opt.)") },
                                    placeholder = { Text("1234") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("onboarding_bank_last4_input")
                                )
                                OutlinedTextField(
                                    value = bankBalanceText,
                                    onValueChange = { bankBalanceText = it },
                                    label = { Text("Current Balance (₹)") },
                                    placeholder = { Text("50000") },
                                    prefix = { Text("₹ ") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .testTag("onboarding_bank_balance_input")
                                )
                            }

                            OutlinedButton(
                                onClick = { commitPendingBankIfValid() },
                                enabled = bankName.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_add_bank_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Bank Account to List")
                            }

                            banks.forEachIndexed { idx, bank ->
                                DraftAccountCard(
                                    title = bank.name,
                                    subtitle = bank.lastFour.takeIf { it.isNotBlank() }?.let { "A/c •••• $it" } ?: "Bank Account",
                                    amount = IndianCurrencyFormatter.formatInr(bank.balance),
                                    onRemove = { banks.removeAt(idx) }
                                )
                            }
                        }

                        2 -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = LocalRupeeColors.current.income,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Cash in Hand",
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            }
                            Text(
                                text = "How much physical cash do you currently hold in your wallet? ATM withdrawals will automatically transfer money from Bank into Cash.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = cashBalanceText,
                                onValueChange = { cashBalanceText = it },
                                label = { Text("Current Physical Cash (₹)") },
                                placeholder = { Text("2500") },
                                prefix = { Text("₹ ") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_cash_balance_input")
                            )
                        }

                        3 -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CreditCard,
                                    contentDescription = null,
                                    tint = LocalRupeeColors.current.creditCard,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Credit Card(s) (Optional)",
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            }
                            Text(
                                text = "Track credit card spends accurately. Your current outstanding reduces your True Liquid Balance so you always know what you can truly spend.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedTextField(
                                value = cardName,
                                onValueChange = { cardName = it },
                                label = { Text("Card Name (e.g., ICICI Amazon Pay)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_card_name_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = cardLastFour,
                                    onValueChange = { cardLastFour = it.filter { c -> c.isDigit() }.take(4) },
                                    label = { Text("Last 4 Digits") },
                                    placeholder = { Text("5678") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = cardLimitText,
                                    onValueChange = { cardLimitText = it },
                                    label = { Text("Credit Limit (₹)") },
                                    placeholder = { Text("150000") },
                                    prefix = { Text("₹ ") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1.3f)
                                )
                            }
                            OutlinedTextField(
                                value = cardOutstandingText,
                                onValueChange = { cardOutstandingText = it },
                                label = { Text("Current Outstanding Due (₹)") },
                                placeholder = { Text("0") },
                                prefix = { Text("₹ ") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_card_outstanding_input")
                            )

                            OutlinedButton(
                                onClick = { commitPendingCardIfValid() },
                                enabled = cardName.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_add_card_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Credit Card")
                            }

                            cards.forEachIndexed { idx, card ->
                                DraftAccountCard(
                                    title = card.name,
                                    subtitle = "Limit ${IndianCurrencyFormatter.formatCompact(card.limit)}" +
                                        (card.lastFour.takeIf { it.isNotBlank() }?.let { " • •••• $it" } ?: ""),
                                    amount = "Due ${IndianCurrencyFormatter.formatInr(card.outstanding)}",
                                    onRemove = { cards.removeAt(idx) }
                                )
                            }
                        }

                        4 -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Sms,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Auto-Track UPI & Bank SMS",
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            }
                            Text(
                                text = "Grant local SMS read access so RupeeLedger can detect HDFC, SBI, ICICI, Axis, Kotak, and UPI alerts automatically. You can also skip this and use manual mode.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (hasSmsPermission) "SMS Auto-Tracking Enabled" else "Optional: Enable Offline SMS Parsing",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Personal 10-digit numbers, OTPs, offers, and payment reminders are strictly ignored.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                    if (!hasSmsPermission) {
                                        Button(
                                            onClick = onRequestSmsPermission,
                                            modifier = Modifier.testTag("onboarding_grant_sms_button")
                                        ) {
                                            Icon(Icons.Rounded.Sms, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Allow SMS Permission")
                                        }
                                    } else {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = LocalRupeeColors.current.income
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Permission granted",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = LocalRupeeColors.current.income
                                            )
                                        }
                                    }
                                }
                            }

                            // Opening Summary Preview
                            val totalBank = banks.sumOf { it.balance }
                            val cash = cashBalanceText.replace(",", "").toDoubleOrNull() ?: 0.0
                            val ccDue = cards.sumOf { it.outstanding }
                            val trueLiquid = (totalBank + cash) - ccDue

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, LocalRupeeColors.current.cardBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Opening True Liquid Balance",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = IndianCurrencyFormatter.formatInr(trueLiquid),
                                        style = LedgerTextStyles.heroAmount,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${banks.size} Bank(s) • Cash ${IndianCurrencyFormatter.formatCompact(cash)} • ${cards.size} Card(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Bottom primary CTA
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step == 3) {
                    TextButton(
                        onClick = { step = 4 },
                        modifier = Modifier.testTag("onboarding_skip_cards_button")
                    ) {
                        Text("Skip Cards")
                    }
                }
                Button(
                    onClick = {
                        when (step) {
                            0 -> step = 1
                            1 -> {
                                commitPendingBankIfValid()
                                step = 2
                            }
                            2 -> step = 3
                            3 -> {
                                commitPendingCardIfValid()
                                step = 4
                            }
                            4 -> finishWizard()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("onboarding_next_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = when (step) {
                            0 -> "Get Started"
                            4 -> "Launch RupeeLedger"
                            else -> "Continue"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingFeaturePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, LocalRupeeColors.current.cardBorder.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DraftAccountCard(
    title: String,
    subtitle: String,
    amount: String,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(text = amount, style = LedgerTextStyles.rowAmount)
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove $title",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
