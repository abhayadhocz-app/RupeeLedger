package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.PaymentMode
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.theme.LedgerTextStyles
import com.example.ui.theme.LocalRupeeColors
import com.example.util.IndianCurrencyFormatter

@Composable
fun TransactionRow(
    transaction: TransactionEntity,
    accountName: String,
    toAccountName: String? = null,
    hideAmount: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rupeeColors = LocalRupeeColors.current
    val (accentColor, amountText) = when (transaction.type) {
        TransactionType.EXPENSE -> rupeeColors.expense to "-${
            IndianCurrencyFormatter.formatInr(transaction.amount, hideAmount = hideAmount)
        }"
        TransactionType.INCOME -> rupeeColors.income to "+${
            IndianCurrencyFormatter.formatInr(transaction.amount, hideAmount = hideAmount)
        }"
        TransactionType.SELF_TRANSFER -> rupeeColors.transfer to IndianCurrencyFormatter.formatInr(
            transaction.amount,
            hideAmount = hideAmount
        )
        TransactionType.CC_BILL_PAYMENT -> rupeeColors.creditCard to IndianCurrencyFormatter.formatInr(
            transaction.amount,
            hideAmount = hideAmount
        )
    }

    val subtitle = when (transaction.type) {
        TransactionType.SELF_TRANSFER -> {
            val dest = toAccountName ?: "Cash"
            "$accountName → $dest • Transfer"
        }
        TransactionType.CC_BILL_PAYMENT -> {
            val dest = toAccountName ?: "Credit Card"
            "$accountName → $dest • CC Bill"
        }
        else -> {
            val modeLabel = when (transaction.paymentMode) {
                PaymentMode.UPI -> "UPI"
                PaymentMode.BANK_TRANSFER -> "Bank"
                PaymentMode.CASH -> "Cash"
                PaymentMode.CREDIT_CARD -> "Credit Card"
            }
            "${transaction.category} • $modeLabel ($accountName)"
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("transaction_item_${transaction.id}"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (transaction.needsCategoryReview) {
                rupeeColors.warning.copy(alpha = 0.55f)
            } else {
                rupeeColors.cardBorder.copy(alpha = 0.55f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = CategoryIconMapper.iconForTransactionType(
                        transaction.type,
                        transaction.category
                    ),
                    contentDescription = transaction.category,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = transaction.merchant.ifBlank { transaction.category },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (transaction.isFromSms) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sms,
                                    contentDescription = "Auto-parsed SMS",
                                    modifier = Modifier.size(11.dp),
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "SMS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (transaction.note.isNotBlank() && !transaction.note.startsWith("Auto-imported")) {
                    Text(
                        text = transaction.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountText,
                    style = LedgerTextStyles.rowAmount,
                    color = accentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = IndianCurrencyFormatter.formatShortDate(transaction.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun SmsPermissionRationaleDialog(
    onGrant: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "100% Offline Privacy",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.sms_permission_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sms_permission_rationale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "• Only alphanumeric bank/UPI DLT senders (e.g. AX-HDFCBK, JD-SBIUPI)\n• 10-digit personal numbers, OTPs & promos ignored\n• Zero internet permission — 100% offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onGrant,
                modifier = Modifier.testTag("sms_permission_allow_button")
            ) {
                Text(stringResource(R.string.grant_sms_permission))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("sms_permission_manual_button")
            ) {
                Text(stringResource(R.string.continue_manual_mode))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UncategorizedReviewDialog(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    onAssignCategory: (categoryName: String, saveRule: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val applicableCategories = remember(categories, transaction.type) {
        val isIncome = transaction.type == TransactionType.INCOME
        categories.filter { it.isIncome == isIncome && it.name != "Uncategorized" }
    }
    var selectedCategory by remember(transaction.id) {
        mutableStateOf(applicableCategories.firstOrNull()?.name ?: "Other")
    }
    var saveRule by remember(transaction.id) { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Categorize SMS",
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = {
            Text(
                text = "Categorize Merchant",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Text(
                            text = transaction.merchant,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = IndianCurrencyFormatter.formatInr(transaction.amount),
                            style = LedgerTextStyles.cardAmount,
                            color = LocalRupeeColors.current.expense
                        )
                        if (!transaction.rawSmsBody.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = transaction.rawSmsBody,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    applicableCategories.forEach { cat ->
                        val isSelected = selectedCategory == cat.name
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedCategory = cat.name },
                            label = { Text(cat.name) },
                            leadingIcon = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            modifier = Modifier.testTag("review_cat_${cat.name.lowercase()}")
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { saveRule = !saveRule }
                        .padding(vertical = 4.dp)
                ) {
                    Checkbox(
                        checked = saveRule,
                        onCheckedChange = { saveRule = it }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Always categorize \"${transaction.merchant}\" as $selectedCategory",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAssignCategory(selectedCategory, saveRule) },
                modifier = Modifier.testTag("confirm_categorize_button")
            ) {
                Text("Save Category")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Later")
            }
        }
    )
}

fun findAccountName(accounts: List<AccountEntity>, id: Long?): String {
    if (id == null) return ""
    return accounts.firstOrNull { it.id == id }?.name ?: "Account"
}
