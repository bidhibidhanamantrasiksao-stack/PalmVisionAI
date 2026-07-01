package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.example.navigation.Screen
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                val currentScreen by viewModel.currentScreen.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }

                // Dynamic Hardware Back Button interceptor
                BackHandler(enabled = currentScreen != Screen.HOME && currentScreen != Screen.AUTH && currentScreen != Screen.SPLASH) {
                    if (!viewModel.navigateBack()) {
                        viewModel.navigateTo(Screen.HOME, clearStack = true)
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    AnimatedContent(
                        targetState = currentScreen,
                        transitionSpec = {
                            slideInHorizontally(
                                initialOffsetX = { width -> width },
                                animationSpec = tween(450, easing = EaseInOutQuart)
                            ) + fadeIn(animationSpec = tween(450)) togetherWith
                                    slideOutHorizontally(
                                        targetOffsetX = { width -> -width },
                                        animationSpec = tween(450, easing = EaseInOutQuart)
                                    ) + fadeOut(animationSpec = tween(450))
                        },
                        label = "screen_transition",
                        modifier = Modifier.fillMaxSize()
                    ) { screen ->
                        when (screen) {
                            Screen.SPLASH -> SplashView(viewModel)
                            Screen.ONBOARDING -> OnboardingView(viewModel)
                            Screen.AUTH -> AuthView(viewModel)
                            Screen.HOME -> HomeView(viewModel)
                            Screen.SCANNING -> ScanningView(viewModel)
                            Screen.REPORT -> ReportView(viewModel)
                            Screen.CELESTIAL -> CelestialView(viewModel)
                            Screen.DAILY_COSMIC -> DailyCosmicView(viewModel)
                            Screen.HISTORY -> HistoryView(viewModel)
                            Screen.FAVORITES -> FavoritesView(viewModel)
                            Screen.SETTINGS -> SettingsView(viewModel)
                        }
                    }
                }
            }
        }
    }
}

