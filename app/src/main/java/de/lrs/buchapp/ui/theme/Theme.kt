package de.lrs.buchapp.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val Flame = Color(0xFFF2711C)
val Gold = Color(0xFFE5A50A)

private val Light = lightColorScheme(
    primary = Color(0xFF2F5DA8),
    secondary = Color(0xFF6A5ACD),
    tertiary = Flame,
    background = Color(0xFFFBF8F1),
    surface = Color(0xFFFBF8F1),
)
private val Dark = darkColorScheme(
    primary = Color(0xFF9DB8F0),
    secondary = Color(0xFFBDB2FF),
    tertiary = Color(0xFFFFA866),
)

@Composable
fun LrsTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> Dark
        else -> Light
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
