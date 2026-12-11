package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType,
    val lastFourDigits: String? = null,
    /**
     * For BANK and CASH: current available balance.
     * For CREDIT_CARD: current outstanding amount owed.
     */
    val balance: Double = 0.0,
    val creditLimit: Double? = null,
    val colorHex: Long = 0xFF0E7460,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["smsHash"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["accountId"]),
        Index(value = ["type"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    val amount: Double,
    val category: String,
    val merchant: String,
    val note: String = "",
    val paymentMode: PaymentMode,
    val accountId: Long,
    val toAccountId: Long? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val isFromSms: Boolean = false,
    val smsHash: String? = null,
    val rawSmsBody: String? = null,
    val needsCategoryReview: Boolean = false
)

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name", "isIncome"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isIncome: Boolean,
    val iconKey: String,
    val colorHex: Long,
    val isCustom: Boolean = false
)

@Entity(
    tableName = "merchant_rules",
    indices = [Index(value = ["merchantPattern"], unique = true)]
)
data class MerchantRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val merchantPattern: String,
    val categoryName: String,
    val isIncome: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
