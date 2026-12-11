package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        AccountEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        MerchantRuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(LedgerConverters::class)
abstract class RupeeLedgerDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantRuleDao(): MerchantRuleDao

    companion object {
        @Volatile
        private var INSTANCE: RupeeLedgerDatabase? = null

        fun getInstance(context: Context): RupeeLedgerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RupeeLedgerDatabase::class.java,
                    "rupee_ledger.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object DefaultCategories {
    val expenseCategories: List<CategoryEntity> = listOf(
        CategoryEntity(name = "Food", isIncome = false, iconKey = "restaurant", colorHex = 0xFFE67E22),
        CategoryEntity(name = "Groceries", isIncome = false, iconKey = "shopping_basket", colorHex = 0xFF27AE60),
        CategoryEntity(name = "Transport", isIncome = false, iconKey = "directions_car", colorHex = 0xFF2980B9),
        CategoryEntity(name = "Shopping", isIncome = false, iconKey = "shopping_bag", colorHex = 0xFF8E44AD),
        CategoryEntity(name = "Bills", isIncome = false, iconKey = "receipt_long", colorHex = 0xFFD35400),
        CategoryEntity(name = "Health", isIncome = false, iconKey = "medical_services", colorHex = 0xFFC0392B),
        CategoryEntity(name = "Entertainment", isIncome = false, iconKey = "movie", colorHex = 0xFF16A085),
        CategoryEntity(name = "Rent & Home", isIncome = false, iconKey = "home", colorHex = 0xFF34495E),
        CategoryEntity(name = "Education", isIncome = false, iconKey = "school", colorHex = 0xFF2C3E50),
        CategoryEntity(name = "Travel", isIncome = false, iconKey = "flight", colorHex = 0xFF0097A7),
        CategoryEntity(name = "Personal Care", isIncome = false, iconKey = "spa", colorHex = 0xFFAD1457),
        CategoryEntity(name = "Subscriptions", isIncome = false, iconKey = "subscriptions", colorHex = 0xFF5C6BC0),
        CategoryEntity(name = "Uncategorized", isIncome = false, iconKey = "help_outline", colorHex = 0xFF7F8C8D),
        CategoryEntity(name = "Other", isIncome = false, iconKey = "category", colorHex = 0xFF607D8B)
    )

    val incomeCategories: List<CategoryEntity> = listOf(
        CategoryEntity(name = "Salary", isIncome = true, iconKey = "payments", colorHex = 0xFF15803D),
        CategoryEntity(name = "Freelance", isIncome = true, iconKey = "work", colorHex = 0xFF0F766E),
        CategoryEntity(name = "Refund", isIncome = true, iconKey = "replay", colorHex = 0xFF0369A1),
        CategoryEntity(name = "Dividend", isIncome = true, iconKey = "trending_up", colorHex = 0xFF4338CA),
        CategoryEntity(name = "Interest", isIncome = true, iconKey = "account_balance", colorHex = 0xFF0E7490),
        CategoryEntity(name = "Gift", isIncome = true, iconKey = "card_giftcard", colorHex = 0xFF9333EA),
        CategoryEntity(name = "Other", isIncome = true, iconKey = "attach_money", colorHex = 0xFF4D7C0F)
    )

    val all: List<CategoryEntity> = expenseCategories + incomeCategories
}
