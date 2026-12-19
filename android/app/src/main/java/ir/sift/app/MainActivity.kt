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
                        SystemBarStyle.light(AndroidColor.rgb(246, 246, 241), AndroidColor.BLACK)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.BLACK)
                    } else {
                        SystemBarStyle.light(AndroidColor.rgb(246, 246, 241), AndroidColor.BLACK)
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
        primary = androidx.compose.ui.graphics.Color(0xFFB4CCB8),
        onPrimary = androidx.compose.ui.graphics.Color(0xFF243329),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFF29382D),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD0E4D2),
        secondary = androidx.compose.ui.graphics.Color(0xFFD8C39B),
        secondaryContainer = androidx.compose.ui.graphics.Color(0xFF393329),
        onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFE9DCC2),
        tertiary = androidx.compose.ui.graphics.Color(0xFFD9A89D),
        tertiaryContainer = androidx.compose.ui.graphics.Color(0xFF3A2C2A),
        onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFFEAD1CA),
        error = androidx.compose.ui.graphics.Color(0xFFE7A19C),
        errorContainer = androidx.compose.ui.graphics.Color(0xFF3B2524),
        onErrorContainer = androidx.compose.ui.graphics.Color(0xFFF0D0CD),
        background = androidx.compose.ui.graphics.Color(0xFF000000),
        onBackground = androidx.compose.ui.graphics.Color(0xFFE9E9E3),
        surface = androidx.compose.ui.graphics.Color(0xFF000000),
        onSurface = androidx.compose.ui.graphics.Color(0xFFE9E9E3),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFF111311),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFB5B8B1),
        outline = androidx.compose.ui.graphics.Color(0xFF777D75),
        outlineVariant = androidx.compose.ui.graphics.Color(0xFF292D29)
    ) else androidx.compose.material3.lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF496B56),
        onPrimary = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFFE2E9DF),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF203528),
        secondary = androidx.compose.ui.graphics.Color(0xFF76613C),
        secondaryContainer = androidx.compose.ui.graphics.Color(0xFFF0E8D8),
        onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF392E1C),
        tertiary = androidx.compose.ui.graphics.Color(0xFF94685F),
        tertiaryContainer = androidx.compose.ui.graphics.Color(0xFFF1E4DF),
        onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFF442B26),
        error = androidx.compose.ui.graphics.Color(0xFF9C514D),
        errorContainer = androidx.compose.ui.graphics.Color(0xFFF5E4E1),
        onErrorContainer = androidx.compose.ui.graphics.Color(0xFF432724),
        background = androidx.compose.ui.graphics.Color(0xFFF6F6F1),
        onBackground = androidx.compose.ui.graphics.Color(0xFF242923),
        surface = androidx.compose.ui.graphics.Color(0xFFFFFEFA),
        onSurface = androidx.compose.ui.graphics.Color(0xFF242923),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFFEFEEE8),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF61665E),
        outline = androidx.compose.ui.graphics.Color(0xFF777D74),
        outlineVariant = androidx.compose.ui.graphics.Color(0xFFD9D9D0)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

private const val PREFERENCES_NAME = "sift_preferences"
private const val THEME_MODE_KEY = "theme_mode"
private const val THEME_SYSTEM = "system"
private const val THEME_LIGHT = "light"
private const val THEME_DARK = "dark"
