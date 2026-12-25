package com.harikrishnarao.financetracker

import android.os.Bundle
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.harikrishnarao.financetracker.ui.AppViewModelFactory
import com.harikrishnarao.financetracker.ui.MainScaffold
import com.harikrishnarao.financetracker.ui.RootViewModel
import com.harikrishnarao.financetracker.ui.onboarding.OnboardingScreen
import com.harikrishnarao.financetracker.ui.theme.FinanceTheme
import com.harikrishnarao.financetracker.ui.theme.isDark

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val root: RootViewModel = viewModel(factory = AppViewModelFactory)
            val settings by root.settings.collectAsStateWithLifecycle()
            val s = settings
            if (s != null) {
                // Status bar icons: light on a dark theme, dark on a light theme.
                val dark = s.themeMode.isDark()
                LaunchedEffect(dark) {
                    val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                        else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                }
                FinanceTheme(theme = s.theme, mode = s.themeMode) {
                    if (s.onboardingDone) MainScaffold() else OnboardingScreen()
                }
            }
        }
    }
}
