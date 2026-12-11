package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.local.AccountType
import com.example.data.local.TransactionType

object CategoryIconMapper {
    fun iconForCategory(categoryName: String, iconKey: String? = null): ImageVector {
        val key = (iconKey ?: categoryName).lowercase()
        return when {
            key.contains("restaurant") || key.contains("food") -> Icons.Rounded.Restaurant
            key.contains("basket") || key.contains("grocer") -> Icons.Rounded.ShoppingBasket
            key.contains("car") || key.contains("transport") || key.contains("fuel") -> Icons.Rounded.DirectionsCar
            key.contains("bag") || key.contains("shop") -> Icons.Rounded.ShoppingBag
            key.contains("receipt") || key.contains("bill") -> Icons.Rounded.ReceiptLong
            key.contains("medical") || key.contains("health") -> Icons.Rounded.MedicalServices
            key.contains("movie") || key.contains("entertain") -> Icons.Rounded.Movie
            key.contains("home") || key.contains("rent") -> Icons.Rounded.Home
            key.contains("school") || key.contains("educat") -> Icons.Rounded.School
            key.contains("flight") || key.contains("travel") -> Icons.Rounded.Flight
            key.contains("spa") || key.contains("personal") -> Icons.Rounded.Spa
            key.contains("subscription") -> Icons.Rounded.Subscriptions
            key.contains("help") || key.contains("uncategor") -> Icons.Rounded.HelpOutline
            key.contains("payment") || key.contains("salary") -> Icons.Rounded.Payments
            key.contains("work") || key.contains("freelance") -> Icons.Rounded.Work
            key.contains("replay") || key.contains("refund") -> Icons.Rounded.Replay
            key.contains("trending") || key.contains("dividend") -> Icons.Rounded.TrendingUp
            key.contains("balance") || key.contains("interest") -> Icons.Rounded.AccountBalance
            key.contains("gift") -> Icons.Rounded.CardGiftcard
            key.contains("transfer") -> Icons.Rounded.SwapHoriz
            key.contains("credit card") -> Icons.Rounded.CreditCard
            key.contains("money") -> Icons.Rounded.AttachMoney
            else -> Icons.Rounded.Category
        }
    }

    fun iconForAccountType(type: AccountType): ImageVector = when (type) {
        AccountType.BANK -> Icons.Rounded.AccountBalance
        AccountType.CASH -> Icons.Rounded.AccountBalanceWallet
        AccountType.CREDIT_CARD -> Icons.Rounded.CreditCard
    }

    fun iconForTransactionType(type: TransactionType, category: String): ImageVector = when (type) {
        TransactionType.SELF_TRANSFER -> Icons.Rounded.SwapHoriz
        TransactionType.CC_BILL_PAYMENT -> Icons.Rounded.CreditCard
        else -> iconForCategory(category)
    }
}
