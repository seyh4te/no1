package com.example.utils

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R
import com.example.domain.model.WalletType

object WalletIconMapper {

    val availableIconKeys: List<String> = listOf(
        "cash",
        "bank",
        "mobile",
        "card",
        "wallet"
    )

    val availableColorPalette: List<Long> = listOf(
        0xFFE5E5E5,
        0xFFC4C4C4,
        0xFFA3A3A3,
        0xFF858585,
        0xFF696969,
        0xFFD6D6D6
    )

    fun iconFor(key: String): ImageVector = when (key) {
        "cash" -> Icons.Rounded.Payments
        "bank" -> Icons.Rounded.AccountBalance
        "mobile" -> Icons.Rounded.PhoneAndroid
        "card" -> Icons.Rounded.CreditCard
        else -> Icons.Rounded.AccountBalanceWallet
    }

    fun localizedWalletName(
        context: Context,
        fallbackName: String,
        localizationKey: String?
    ): String {
        val resId = when (localizationKey) {
            "wallet_cash_usd" -> R.string.wallet_cash_usd
            "wallet_cash_khr" -> R.string.wallet_cash_khr
            "wallet_bank" -> R.string.wallet_bank
            "wallet_mobile" -> R.string.wallet_mobile
            else -> 0
        }
        return if (resId != 0) context.getString(resId) else fallbackName
    }

    fun localizedWalletType(context: Context, type: WalletType): String {
        val resId = when (type) {
            WalletType.CASH -> R.string.wallet_type_cash
            WalletType.BANK -> R.string.wallet_type_bank
            WalletType.MOBILE -> R.string.wallet_type_mobile
            WalletType.CARD -> R.string.wallet_type_card
            WalletType.OTHER -> R.string.wallet_type_other
        }
        return context.getString(resId)
    }
}
