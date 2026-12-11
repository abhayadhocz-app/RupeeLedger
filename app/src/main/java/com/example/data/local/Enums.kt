package com.example.data.local

enum class AccountType {
    BANK,
    CASH,
    CREDIT_CARD
}

enum class TransactionType {
    EXPENSE,
    INCOME,
    SELF_TRANSFER,
    CC_BILL_PAYMENT
}

enum class PaymentMode {
    UPI,
    BANK_TRANSFER,
    CASH,
    CREDIT_CARD
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}
