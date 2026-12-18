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
                        SystemBarStyle.light(AndroidColor.WHITE, AndroidColor.BLACK)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.BLACK)
                    } else {
                        SystemBarStyle.light(AndroidColor.WHITE, AndroidColor.BLACK)
                    }
                )
                onDispose { }
            }
            SiftTheme(darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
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
        primary = androidx.compose.ui.graphics.Color(0xFF22C8F5),
        onPrimary = androidx.compose.ui.graphics.Color(0xFF001018),
        secondary = androidx.compose.ui.graphics.Color(0xFF8AE8FF),
        background = androidx.compose.ui.graphics.Color(0xFF000000),
        onBackground = androidx.compose.ui.graphics.Color(0xFFF5F7FA),
        surface = androidx.compose.ui.graphics.Color(0xFF080A0C),
        onSurface = androidx.compose.ui.graphics.Color(0xFFF5F7FA),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFF111519),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFADB7BE),
        outline = androidx.compose.ui.graphics.Color(0xFF364148),
        outlineVariant = androidx.compose.ui.graphics.Color(0xFF20282D)
    ) else androidx.compose.material3.lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF00677F),
        onPrimary = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        secondary = androidx.compose.ui.graphics.Color(0xFF315F6C),
        background = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        onBackground = androidx.compose.ui.graphics.Color(0xFF11191D),
        surface = androidx.compose.ui.graphics.Color(0xFFFFFFFF),
        onSurface = androidx.compose.ui.graphics.Color(0xFF11191D),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFFE9EFF2),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF43535B),
        outline = androidx.compose.ui.graphics.Color(0xFF71828A),
        outlineVariant = androidx.compose.ui.graphics.Color(0xFFD8E1E5)
    )
    MaterialTheme(colorScheme = colors, content = content)
}

private const val PREFERENCES_NAME = "sift_preferences"
private const val THEME_MODE_KEY = "theme_mode"
private const val THEME_SYSTEM = "system"
private const val THEME_LIGHT = "light"
private const val THEME_DARK = "dark"
