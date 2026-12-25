package com.harikrishnarao.financetracker.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.harikrishnarao.financetracker.domain.Category

/** Icon and colour for each category: a tinted rounded tile like in the design. */
@Suppress("DEPRECATION") // ReceiptLong moved to AutoMirrored in newer icon sets
fun Category.icon(): ImageVector = when (this) {
    Category.FOOD -> Icons.Filled.Restaurant
    Category.TRAVEL -> Icons.Filled.DirectionsCar
    Category.SHOPPING -> Icons.Filled.ShoppingBag
    Category.BILLS -> Icons.Filled.ReceiptLong
    Category.HEALTH -> Icons.Filled.LocalHospital
    Category.ENTERTAINMENT -> Icons.Filled.SportsEsports
    Category.PEOPLE -> Icons.Filled.People
    Category.OTHER -> Icons.Filled.Category
    Category.UNCATEGORISED -> Icons.Filled.QuestionMark
    Category.INCOME -> Icons.Filled.Payments
    Category.TRANSFER -> Icons.Filled.SwapHoriz
}

fun Category.color(): Color = when (this) {
    // Muted mid-tones: distinct in charts, calm on both light and dark backgrounds.
    Category.FOOD -> Color(0xFFD08C60)
    Category.TRAVEL -> Color(0xFF6E9BC9)
    Category.SHOPPING -> Color(0xFFA48BC4)
    Category.BILLS -> Color(0xFFC9A64E)
    Category.HEALTH -> Color(0xFFCC7A86)
    Category.ENTERTAINMENT -> Color(0xFF5FAFA2)
    Category.PEOPLE -> Color(0xFFC788A8)
    Category.OTHER -> Color(0xFF8E98A6)
    Category.UNCATEGORISED -> Color(0xFF8C8E99)
    Category.INCOME -> Color(0xFF6DB3A3)
    Category.TRANSFER -> Color(0xFF8C93C4)
}
