package com.example

import android.os.Bundle
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.JamabandiApp
import com.example.ui.JamabandiViewModel
import com.example.ui.theme.JamabandiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { WebView.enableSlowWholeDocumentDraw() }
        enableEdgeToEdge()
        setContent {
            val jamabandiViewModel: JamabandiViewModel = viewModel(
                factory = JamabandiViewModel.factory(applicationContext)
            )
            JamabandiTheme {
                JamabandiApp(viewModel = jamabandiViewModel)
            }
        }
    }
}
