package ir.sift.app

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Modifier
import ir.sift.app.ui.SiftApp

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val language = newBase.getSharedPreferences("sift_preferences", MODE_PRIVATE)
            .getString("app_language", "")
            .orEmpty()
        val localized = if (language.isBlank() || Build.VERSION.SDK_INT >= 33) {
            newBase
        } else {
            val locale = java.util.Locale.forLanguageTag(language)
            val configuration = Configuration(newBase.resources.configuration)
            configuration.setLocale(locale)
            configuration.setLayoutDirection(locale)
            newBase.createConfigurationContext(configuration)
        }
        super.attachBaseContext(localized)
    }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var themeMode by remember {
                mutableStateOf(getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE)
                    .getString(THEME_MODE_KEY, THEME_SYSTEM) ?: THEME_SYSTEM)
            }
            val darkTheme = when (themeMode) {
                THEME_LIGHT -> false
                THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.BLACK)
                    } else {
                        SystemBarStyle.light(AndroidColor.rgb(243, 247, 245), AndroidColor.BLACK)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.BLACK)
                    } else {
                        SystemBarStyle.light(AndroidColor.rgb(243, 247, 245), AndroidColor.BLACK)
                    }
                )
                onDispose { }
            }
            SiftTheme(darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SiftApp(
                        themeMode = themeMode,
                        onThemeModeChange = { selected ->
                            getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE).edit()
                                .putString(THEME_MODE_KEY, selected).apply()
                            themeMode = selected
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SiftTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors = if (darkTheme) darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF67E8F9),
        onPrimary = androidx.compose.ui.graphics.Color(0xFF002027),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFF07343B),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFB8F5FA),
        secondary = androidx.compose.ui.graphics.Color(0xFFFFC857),
        secondaryContainer = androidx.compose.ui.graphics.Color(0xFF382A0B),
        onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFFFE6A8),
        tertiary = androidx.compose.ui.graphics.Color(0xFFFF8A75),
        tertiaryContainer = androidx.compose.ui.graphics.Color(0xFF3A1713),
        onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD2),
        error = androidx.compose.ui.graphics.Color(0xFFFF6B6B),
        errorContainer = androidx.compose.ui.graphics.Color(0xFF3D1115),
        onErrorContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD9),
        background = androidx.compose.ui.graphics.Color(0xFF000000),
        onBackground = androidx.compose.ui.graphics.Color(0xFFF5F7FA),
        surface = androidx.compose.ui.graphics.Color(0xFF000000),
        onSurface = androidx.compose.ui.graphics.Color(0xFFF5F7FA),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFF151A20),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFB5C0CC),
        outline = androidx.compose.ui.graphics.Color(0xFF77838F),
        outlineVariant = androidx.compose.ui.graphics.Color(0xFF252C34)
    ) else androidx.compose.material3.lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF087A67),
        onPrimary = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFFC0EFE3),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF002117),
        secondary = androidx.compose.ui.graphics.Color(0xFF79551F),
        secondaryContainer = androidx.compose.ui.graphics.Color(0xFFF5E3C5),
        onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF291900),
        tertiary = androidx.compose.ui.graphics.Color(0xFFB34F39),
        tertiaryContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD1),
        onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFF3B0900),
        error = androidx.compose.ui.graphics.Color(0xFFBA1A1A),
        errorContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD6),
        onErrorContainer = androidx.compose.ui.graphics.Color(0xFF410002),
        background = androidx.compose.ui.graphics.Color(0xFFF3F7F5),
        onBackground = androidx.compose.ui.graphics.Color(0xFF17241F),
        surface = androidx.compose.ui.graphics.Color(0xFFFBFDFC),
        onSurface = androidx.compose.ui.graphics.Color(0xFF17241F),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE5EEE9),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF46564F),
        outline = androidx.compose.ui.graphics.Color(0xFF71837A),
        outlineVariant = androidx.compose.ui.graphics.Color(0xFFD1DDD6)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

private const val PREFERENCES_NAME = "sift_preferences"
private const val THEME_MODE_KEY = "theme_mode"
private const val THEME_SYSTEM = "system"
private const val THEME_LIGHT = "light"
private const val THEME_DARK = "dark"
