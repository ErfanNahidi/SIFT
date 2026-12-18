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
                        SystemBarStyle.dark(AndroidColor.rgb(13, 21, 19))
                    } else {
                        SystemBarStyle.light(AndroidColor.rgb(243, 247, 245), AndroidColor.BLACK)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.rgb(13, 21, 19))
                    } else {
                        SystemBarStyle.light(AndroidColor.rgb(243, 247, 245), AndroidColor.BLACK)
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
        primary = androidx.compose.ui.graphics.Color(0xFF74C8FF),
        onPrimary = androidx.compose.ui.graphics.Color(0xFF092130),
        primaryContainer = androidx.compose.ui.graphics.Color(0xFF16435B),
        onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFB7F1E2),
        secondary = androidx.compose.ui.graphics.Color(0xFFE0BD72),
        secondaryContainer = androidx.compose.ui.graphics.Color(0xFF3A3324),
        onSecondaryContainer = androidx.compose.ui.graphics.Color(0xFFFFDFAD),
        tertiary = androidx.compose.ui.graphics.Color(0xFFFF9D87),
        tertiaryContainer = androidx.compose.ui.graphics.Color(0xFF512C25),
        onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD1),
        error = androidx.compose.ui.graphics.Color(0xFFFF8A83),
        errorContainer = androidx.compose.ui.graphics.Color(0xFF5B2526),
        onErrorContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD7),
        background = androidx.compose.ui.graphics.Color(0xFF111315),
        onBackground = androidx.compose.ui.graphics.Color(0xFFF0F2F3),
        surface = androidx.compose.ui.graphics.Color(0xFF17191B),
        onSurface = androidx.compose.ui.graphics.Color(0xFFF0F2F3),
        surfaceVariant = androidx.compose.ui.graphics.Color(0xFF24282B),
        onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFBCC4C8),
        outline = androidx.compose.ui.graphics.Color(0xFF78858A),
        outlineVariant = androidx.compose.ui.graphics.Color(0xFF343A3D)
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
