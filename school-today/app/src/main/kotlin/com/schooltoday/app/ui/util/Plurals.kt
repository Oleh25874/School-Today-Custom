package com.schooltoday.app.ui.util

/**
 * Українське відмінювання після числівника: 1 оцінка, 2 оцінки, 5 оцінок.
 */
fun ukPlural(count: Int, one: String, few: String, many: String): String {
    val mod10 = count % 10
    val mod100 = count % 100
    return when {
        mod10 == 1 && mod100 != 11 -> one
        mod10 in 2..4 && mod100 !in 12..14 -> few
        else -> many
    }
}
