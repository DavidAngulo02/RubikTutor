// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rubiktutor.app.ui.AppScreen
import com.rubiktutor.app.ui.MainViewModel
import com.rubiktutor.app.ui.screens.HomeScreen
import com.rubiktutor.app.ui.screens.ReviewScreen
import com.rubiktutor.app.ui.screens.ScanScreen
import com.rubiktutor.app.ui.screens.SolverScreen
import com.rubiktutor.app.ui.theme.RubikTutorTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            RubikTutorTheme {
                val vm: MainViewModel = viewModel()
                val state by vm.uiState.collectAsState()

                BackHandler(enabled = state.screen != AppScreen.HOME) {
                    when (state.screen) {
                        AppScreen.SCAN -> vm.goHome()
                        AppScreen.REVIEW -> vm.goBackFromReview()
                        AppScreen.SOLVER -> vm.goHome()
                        AppScreen.HOME -> Unit
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                ) {
                    Crossfade(targetState = state.screen, label = "screenTransition") { screen ->
                        when (screen) {
                            AppScreen.HOME -> HomeScreen(
                                showSymbols = state.showSymbols,
                                hasSavedResume = state.hasSavedResume,
                                savedStepIndex = state.savedStepIndex,
                                savedStepTotal = state.savedStepTotal,
                                onResumeSaved = { vm.resumeSavedSession() },
                                onStartScan = { vm.startScan(resetFaces = true) },
                                onStartScrambleDemo = { vm.startRandomScramble() },
                                onStartManual = { vm.startManualEditor() }
                            )

                            AppScreen.SCAN -> ScanScreen(
                                draftCube = state.draftCube,
                                scannedFaces = state.scannedFaces,
                                currentScanIdx = state.currentScanIdx,
                                palette = state.palette,
                                showSymbols = state.showSymbols,
                                onBack = { vm.goHome() },
                                onPaletteChange = { vm.setPalette(it) },
                                onFaceConfirmed = { sample, colors ->
                                    vm.saveScannedFace(sample, colors)
                                },
                                onJumpToFace = { face -> vm.jumpToScanFace(face) },
                                onOpenManual = { vm.startManualEditor() },
                                onUseScramble = { vm.startRandomScramble() }
                            )

                            AppScreen.REVIEW -> ReviewScreen(
                                cube = state.draftCube,
                                validation = state.validation,
                                hasScannedSamples = state.sampledFaces.size == 6,
                                manualOverrideCount = state.manualOverrides.size,
                                palette = state.palette,
                                detectedIsPastel = state.detectedIsPastel,
                                useAdaptiveCalibration = state.useAdaptiveCalibration,
                                showSymbols = state.showSymbols,
                                solveError = state.solveError,
                                onBack = { vm.goBackFromReview() },
                                onStickerChange = { f, idx, c -> vm.updateDraftSticker(f, idx, c) },
                                onToggleCalibration = { vm.toggleAdaptiveCalibration() },
                                onPaletteChange = { vm.setPalette(it) },
                                onBalanceNow = { vm.applyBalancedAssignment() },
                                onToggleSymbols = { vm.toggleSymbols() },
                                onRescanFace = { face -> vm.jumpToScanFace(face) },
                                onSolve = { vm.solveAndOpenTutor() },
                                onUseScramble = { vm.startRandomScramble() }
                            )

                            AppScreen.SOLVER -> SolverScreen(
                                steps = state.solutionSteps,
                                currentStepIndex = state.currentStepIndex,
                                focusMode = state.focusMode,
                                showSymbols = state.showSymbols,
                                showDetailedWhy = state.showDetailedWhy,
                                playSpeed = state.playSpeed,
                                voiceEnabled = state.voiceEnabled,
                                faceLabelMode = state.faceLabelMode,
                                onBackHome = { vm.goHome() },
                                onOpenEditor = { vm.openReviewFromSolver() },
                                onStepChange = { vm.setStepIndex(it) },
                                onJumpStage = { vm.jumpToStage(it) },
                                onToggleFocus = { vm.toggleFocusMode() },
                                onToggleSymbols = { vm.toggleSymbols() },
                                onToggleDetailed = { vm.toggleDetailedWhy() },
                                onToggleVoice = { vm.toggleVoice() },
                                onCycleLabelMode = { vm.cycleFaceLabelMode() },
                                onCycleSpeed = { vm.cycleSpeed() },
                                onNewScramble = { vm.startRandomScramble() }
                            )
                        }
                    }
                }
            }
        }
    }
}
