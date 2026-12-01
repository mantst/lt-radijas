package lt.radijas.app.ui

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

private val LtYellow = Color(0xFFFDB913)
private val LtGreen = Color(0xFF006A44)
private val LtRed = Color(0xFFC1272D)

private val LightColors = lightColorScheme(
    primary = LtGreen,
    secondary = Color(0xFF8A6D00),
    tertiary = LtRed,
)

private val DarkColors = darkColorScheme(
    primary = LtYellow,
    secondary = Color(0xFF7DD8A8),
    tertiary = Color(0xFFFFB3AE),
)

@Composable
fun RadioTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}
