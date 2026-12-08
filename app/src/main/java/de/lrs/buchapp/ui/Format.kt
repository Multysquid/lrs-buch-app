package de.lrs.buchapp.ui

import java.text.NumberFormat
import java.util.Locale

private val de = Locale.GERMANY

fun Int.deFormat(): String = NumberFormat.getIntegerInstance(de).format(this)

fun Double.wpmText(): String = "${Math.round(this)} WPM"

fun formatDuration(millis: Long): String {
    val totalMin = millis / 60_000
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        h > 0 -> "$h Std. $m Min."
        totalMin > 0 -> "$m Min."
        else -> "${millis / 1000} Sek."
    }
}
