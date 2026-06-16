package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(dynamicColor = false) {
                // Game central ViewModel orchestrating state
                val gameViewModel: GameViewModel = viewModel()
                
                val profile by gameViewModel.userProfile.collectAsState()
                val isShowingAd by gameViewModel.isShowingAd.collectAsState()
                val activeAdType by gameViewModel.activeAdType.collectAsState()

                val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                        when (event) {
                            androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                                gameViewModel.playMusicIfEnabled()
                            }
                            androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                                gameViewModel.stopMusic()
                            }
                            else -> {}
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val navController = rememberNavController()

                Box(modifier = Modifier.fillMaxSize()) {
                    // Central Navigation Host with smooth horizontal slides transitions
                    NavHost(
                        navController = navController,
                        startDestination = "menu",
                        modifier = Modifier.fillMaxSize(),
                        enterTransition = { fadeIn(tween(250)) + slideInHorizontally(tween(250)) { it } },
                        exitTransition = { fadeOut(tween(250)) + slideOutHorizontally(tween(250)) { -it } },
                        popEnterTransition = { fadeIn(tween(250)) + slideInHorizontally(tween(250)) { -it } },
                        popExitTransition = { fadeOut(tween(250)) + slideOutHorizontally(tween(250)) { it } }
                    ) {
                        composable("menu") {
                            MainMenuScreen(
                                profile = profile,
                                onNavigateToPlay = { navController.navigate("play") },
                                onNavigateToDaily = { navController.navigate("daily") },
                                onNavigateToLeaderboard = { navController.navigate("leaderboard") },
                                onNavigateToProfile = { navController.navigate("profile") },
                                onNavigateToSettings = { navController.navigate("settings") }
                            )
                        }

                        composable("play") {
                            // Automatically launch current level or tutorial on entries
                            LaunchedEffect(profile.tutorialCompleted) {
                                if (gameViewModel.playState.value.gameMode !is GameMode.Tutorial) {
                                    if (!profile.tutorialCompleted) {
                                        gameViewModel.startTutorial()
                                    } else {
                                        gameViewModel.loadLevel(profile.currentLevel, profile.rankPoints)
                                    }
                                }
                            }

                            PlayLevelScreen(
                                viewModel = gameViewModel,
                                onBackToMenu = { navController.popBackStack() },
                                onNavigateToSettings = { navController.navigate("settings") }
                            )
                        }

                        composable("daily") {
                            DailyChallengeScreen(
                                viewModel = gameViewModel,
                                onBack = { navController.popBackStack() },
                                onLaunchPuzzle = { 
                                    // Transitions user to active gameplay grid with daily config
                                    navController.navigate("play")
                                }
                            )
                        }

                        composable("leaderboard") {
                            LeaderboardScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("profile") {
                            ProfileScreen(
                                viewModel = gameViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                viewModel = gameViewModel,
                                onBack = { navController.popBackStack() },
                                onReplayTutorial = {
                                    gameViewModel.startTutorial()
                                    navController.navigate("play")
                                }
                            )
                        }
                    }

                    // --- GLOBAL INTERACTIVE AD OVERLAY DISPATCHER ---
                    if (isShowingAd && activeAdType != null) {
                        AdSimulationOverlay(
                            adType = activeAdType!!,
                            onComplete = { success ->
                                gameViewModel.handleAdCompletion(success)
                            }
                        )
                    }
                }
            }
        }
    }
}
