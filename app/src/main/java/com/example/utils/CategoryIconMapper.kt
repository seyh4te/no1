package com.example.utils

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.R

object CategoryIconMapper {

    val availableIconKeys: List<String> = listOf(
        "food",
        "shopping",
        "transport",
        "entertainment",
        "education",
        "bills",
        "health",
        "travel",
        "salary",
        "business",
        "freelance",
        "allowance",
        "gift",
        "coffee",
        "home",
        "savings",
        "other"
    )

    val availableColorPalette: List<Long> = listOf(
        0xFFE5E5E5, // Crisp Chalk
        0xFFC4C4C4, // Brushed Silver
        0xFFA3A3A3, // Pewter Gray
        0xFF858585, // Slate Gray
        0xFF696969, // Charcoal Ash
        0xFFD6D6D6, // Platinum
        0xFFB0B0B0, // Mist Gray
        0xFF787878, // Graphite
        0xFF949494, // Steel
        0xFF575757  // Onyx Gray
    )

    /**
     * Ensures pale monochrome chalk/silver category swatches maintain legible contrast
     * against Light mode card surfaces while keeping slice shades distinct.
     */
    fun adaptiveColor(colorHex: Long, isDark: Boolean): Color {
        val base = Color(colorHex)
        if (isDark) return base
        val lum = 0.299f * base.red + 0.587f * base.green + 0.114f * base.blue
        return if (lum > 0.45f) {
            val factor = (1f - lum) * 0.55f + 0.16f
            Color(
                red = (base.red * factor).coerceIn(0.08f, 0.52f),
                green = (base.green * factor).coerceIn(0.08f, 0.52f),
                blue = (base.blue * factor).coerceIn(0.08f, 0.52f),
                alpha = base.alpha
            )
        } else {
            base
        }
    }

    fun iconFor(key: String): ImageVector = when (key) {
        "food" -> Icons.Rounded.Restaurant
        "shopping" -> Icons.Rounded.ShoppingBag
        "transport" -> Icons.Rounded.DirectionsCar
        "entertainment" -> Icons.Rounded.Movie
        "education" -> Icons.Rounded.School
        "bills" -> Icons.AutoMirrored.Rounded.ReceiptLong
        "health" -> Icons.Rounded.MedicalServices
        "travel" -> Icons.Rounded.Flight
        "salary" -> Icons.Rounded.Payments
        "business" -> Icons.Rounded.Work
        "freelance" -> Icons.Rounded.LaptopMac
        "allowance" -> Icons.Rounded.AccountBalance
        "gift" -> Icons.Rounded.CardGiftcard
        "coffee" -> Icons.Rounded.LocalCafe
        "home" -> Icons.Rounded.Home
        "savings" -> Icons.Rounded.Savings
        "money" -> Icons.Rounded.AttachMoney
        else -> Icons.Rounded.Category
    }

    fun localizedCategoryName(context: Context, fallbackName: String, localizationKey: String?): String {
        val resId = when (localizationKey) {
            "cat_food" -> R.string.cat_food
            "cat_shopping" -> R.string.cat_shopping
            "cat_transportation" -> R.string.cat_transportation
            "cat_entertainment" -> R.string.cat_entertainment
            "cat_education" -> R.string.cat_education
            "cat_bills" -> R.string.cat_bills
            "cat_health" -> R.string.cat_health
            "cat_travel" -> R.string.cat_travel
            "cat_other_expense" -> R.string.cat_other_expense
            "cat_salary" -> R.string.cat_salary
            "cat_business" -> R.string.cat_business
            "cat_freelance" -> R.string.cat_freelance
            "cat_allowance" -> R.string.cat_allowance
            "cat_gift" -> R.string.cat_gift
            "cat_other_income" -> R.string.cat_other_income
            else -> 0
        }
        return if (resId != 0) context.getString(resId) else fallbackName
    }
}
