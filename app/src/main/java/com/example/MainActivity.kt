package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.GoogleAuthManager
import com.example.data.preferences.AppThemeMode
import com.example.ui.JamabandiApp
import com.example.ui.JamabandiViewModel
import com.example.ui.theme.JamabandiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { GoogleAuthManager.ensureInitialized(applicationContext) }
        runCatching { WebView.enableSlowWholeDocumentDraw() }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            val jamabandiViewModel: JamabandiViewModel = viewModel(
                factory = JamabandiViewModel.factory(applicationContext)
            )
            val themeMode by jamabandiViewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            JamabandiTheme(darkTheme = darkTheme) {
                JamabandiApp(viewModel = jamabandiViewModel)
            }
        }
    }
}
