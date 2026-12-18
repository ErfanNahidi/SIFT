package ir.sift.app

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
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
        enableEdgeToEdge()
        setContent {
            var darkTheme by remember {
                mutableStateOf(getSharedPreferences("sift_preferences", MODE_PRIVATE)
                    .getBoolean("dark_theme", false))
            }
            SiftTheme(darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SiftApp(darkTheme = darkTheme, onDarkThemeChange = { enabled ->
                        getSharedPreferences("sift_preferences", MODE_PRIVATE).edit()
                            .putBoolean("dark_theme", enabled).apply()
                        darkTheme = enabled
                    })
                }
            }
        }
    }
}

@Composable
private fun SiftTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors = if (darkTheme) darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF42C6FF),
        secondary = androidx.compose.ui.graphics.Color(0xFF9CCBFF),
        background = androidx.compose.ui.graphics.Color(0xFF07111F),
        surface = androidx.compose.ui.graphics.Color(0xFF101D2D)
    ) else lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF075DA8),
        secondary = androidx.compose.ui.graphics.Color(0xFF356581),
        background = androidx.compose.ui.graphics.Color(0xFFF5F8FC),
        surface = androidx.compose.ui.graphics.Color(0xFFFFFFFF)
    )
    MaterialTheme(colorScheme = colors, content = content)
}
