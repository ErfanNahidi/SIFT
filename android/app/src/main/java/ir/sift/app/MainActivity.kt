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
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.BLACK),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.BLACK)
        )
        setContent {
            SiftTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SiftApp()
                }
            }
        }
    }
}

@Composable
private fun SiftTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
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
    )
    MaterialTheme(colorScheme = colors, content = content)
}
