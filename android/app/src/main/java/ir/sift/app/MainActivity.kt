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
        primary = androidx.compose.ui.graphics.Color(0xFF67B8FF),
        onPrimary = androidx.compose.ui.graphics.Color(0xFF00213A),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFF0B3155),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD4E9FF),
        secondary = androidx.compose.ui.graphics.Color(0xFFFFC45C),
        secondaryContainer = androidx.compose.ui.graphics.Color(0xFF49320A),
        onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFFFE3A7),
        tertiary = androidx.compose.ui.graphics.Color(0xFFC5A0FF),
        tertiaryContainer = androidx.compose.ui.graphics.Color(0xFF321A52),
        onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFFEBDFFF),
        error = androidx.compose.ui.graphics.Color(0xFFFF8A80),
        errorContainer = androidx.compose.ui.graphics.Color(0xFF541B18),
        onErrorContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD5),
        background = androidx.compose.ui.graphics.Color(0xFF000000),
        onBackground = androidx.compose.ui.graphics.Color(0xFFF5F7FA),
        surface = androidx.compose.ui.graphics.Color(0xFF000000),
        onSurface = androidx.compose.ui.graphics.Color(0xFFF5F7FA),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFF101318),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFD0D7E2),
        outline = androidx.compose.ui.graphics.Color(0xFF929BA9),
        outlineVariant = androidx.compose.ui.graphics.Color(0xFF444C58)
    ) else androidx.compose.material3.lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF005FAF),
        onPrimary = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFFD7E9FF),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF0A2B4B),
        secondary = androidx.compose.ui.graphics.Color(0xFF855000),
        secondaryContainer = androidx.compose.ui.graphics.Color(0xFFFFE3B1),
        onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF382000),
        tertiary = androidx.compose.ui.graphics.Color(0xFF7048B8),
        tertiaryContainer = androidx.compose.ui.graphics.Color(0xFFEBDDFF),
        onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFF28124B),
        error = androidx.compose.ui.graphics.Color(0xFFB3261E),
        errorContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD5),
        onErrorContainer = androidx.compose.ui.graphics.Color(0xFF410002),
        background = androidx.compose.ui.graphics.Color(0xFFF5F7FB),
        onBackground = androidx.compose.ui.graphics.Color(0xFF171B22),
        surface = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        onSurface = androidx.compose.ui.graphics.Color(0xFF171B22),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE9EDF3),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF414B59),
        outline = androidx.compose.ui.graphics.Color(0xFF626D7B),
        outlineVariant = androidx.compose.ui.graphics.Color(0xFFB5BFCC)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

private const val PREFERENCES_NAME = "sift_preferences"
private const val THEME_MODE_KEY = "theme_mode"
private const val THEME_SYSTEM = "system"
private const val THEME_LIGHT = "light"
private const val THEME_DARK = "dark"
