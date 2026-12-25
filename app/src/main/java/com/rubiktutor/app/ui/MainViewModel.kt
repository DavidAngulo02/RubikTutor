// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.FaceLabelMode
import com.rubiktutor.app.core.model.SolveStage
import com.rubiktutor.app.core.model.SolveStep
import com.rubiktutor.app.core.model.StickerRef
import com.rubiktutor.app.core.solver.BeginnerSolver
import com.rubiktutor.app.core.solver.CubeValidator
import com.rubiktutor.app.core.solver.ValidationResult
import com.rubiktutor.app.core.vision.ColorClassifier
import com.rubiktutor.app.core.vision.ColorDetector
import com.rubiktutor.app.core.vision.CubePalette
import com.rubiktutor.app.core.vision.SampledFace
import com.rubiktutor.app.data.CubePreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

enum class AppScreen {
    HOME,
    SCAN,
    REVIEW,
    SOLVER
}

data class ScanFaceGuide(
    val face: Face,
    val expectedCenter: CubeColor,
    val instruction: String,
    val rotationHint: String,
    val topNeighbor: CubeColor,
    val bottomNeighbor: CubeColor,
    val leftNeighbor: CubeColor,
    val rightNeighbor: CubeColor
)

val SCAN_ORDER: List<ScanFaceGuide> = listOf(
    ScanFaceGuide(
        face = Face.F,
        expectedCenter = CubeColor.GREEN,
        instruction = "Pon la cara VERDE frente a la cámara",
        rotationHint = "Blanco arriba · Amarillo abajo · Naranja izquierda · Rojo derecha",
        topNeighbor = CubeColor.WHITE,
        bottomNeighbor = CubeColor.YELLOW,
        leftNeighbor = CubeColor.ORANGE,
        rightNeighbor = CubeColor.RED
    ),
    ScanFaceGuide(
        face = Face.R,
        expectedCenter = CubeColor.RED,
        instruction = "Gira el cubo a la izquierda → cara ROJA",
        rotationHint = "Mantén el centro Blanco siempre arriba",
        topNeighbor = CubeColor.WHITE,
        bottomNeighbor = CubeColor.YELLOW,
        leftNeighbor = CubeColor.GREEN,
        rightNeighbor = CubeColor.BLUE
    ),
    ScanFaceGuide(
        face = Face.B,
        expectedCenter = CubeColor.BLUE,
        instruction = "Gira otra vez a la izquierda → cara AZUL",
        rotationHint = "Mantén el centro Blanco siempre arriba",
        topNeighbor = CubeColor.WHITE,
        bottomNeighbor = CubeColor.YELLOW,
        leftNeighbor = CubeColor.RED,
        rightNeighbor = CubeColor.ORANGE
    ),
    ScanFaceGuide(
        face = Face.L,
        expectedCenter = CubeColor.ORANGE,
        instruction = "Gira otra vez a la izquierda → cara NARANJA",
        rotationHint = "Mantén el centro Blanco siempre arriba",
        topNeighbor = CubeColor.WHITE,
        bottomNeighbor = CubeColor.YELLOW,
        leftNeighbor = CubeColor.BLUE,
        rightNeighbor = CubeColor.GREEN
    ),
    ScanFaceGuide(
        face = Face.U,
        expectedCenter = CubeColor.WHITE,
        instruction = "Regresa a VERDE y baja la parte de arriba → BLANCA",
        rotationHint = "Azul debe quedar arriba · Verde abajo · Naranja izquierda · Rojo derecha",
        topNeighbor = CubeColor.BLUE,
        bottomNeighbor = CubeColor.GREEN,
        leftNeighbor = CubeColor.ORANGE,
        rightNeighbor = CubeColor.RED
    ),
    ScanFaceGuide(
        face = Face.D,
        expectedCenter = CubeColor.YELLOW,
        instruction = "Voltea media vuelta vertical → cara AMARILLA",
        rotationHint = "Verde debe quedar arriba · Azul abajo · Naranja izquierda · Rojo derecha",
        topNeighbor = CubeColor.GREEN,
        bottomNeighbor = CubeColor.BLUE,
        leftNeighbor = CubeColor.ORANGE,
        rightNeighbor = CubeColor.RED
    )
)

data class RubikUiState(
    val screen: AppScreen = AppScreen.HOME,
    val reviewReturnScreen: AppScreen = AppScreen.HOME,
    val draftCube: CubeState = CubeState.solved(),
    val sampledFaces: Map<Face, SampledFace> = emptyMap(),
    val scannedFaces: Set<Face> = emptySet(),
    val manualOverrides: Set<StickerRef> = emptySet(),
    val currentScanIdx: Int = 0,
    val palette: CubePalette = CubePalette.AUTO,
    val detectedIsPastel: Boolean = false,
    val useAdaptiveCalibration: Boolean = true,
    val useBalancedAssignment: Boolean = true,
    val validation: ValidationResult = CubeValidator.validate(CubeState.solved()),
    val solutionSteps: List<SolveStep> = emptyList(),
    val currentStepIndex: Int = 0,
    val focusMode: Boolean = true,
    val showSymbols: Boolean = false,
    val showDetailedWhy: Boolean = false,
    val playSpeed: Float = 1.0f,
    val voiceEnabled: Boolean = false,
    val faceLabelMode: FaceLabelMode = FaceLabelMode.HANDS,
    val isFromScramble: Boolean = false,
    val solveError: String? = null,
    val hasSavedResume: Boolean = false,
    val savedStepIndex: Int = 0,
    val savedStepTotal: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val solver = BeginnerSolver()
    private val prefs = CubePreferences(application)
    private val _uiState = MutableStateFlow(RubikUiState())
    val uiState: StateFlow<RubikUiState> = _uiState.asStateFlow()

    init {
        val saved = prefs.loadSession()
        if (saved != null) {
            val validation = CubeValidator.validate(saved.cube)
            if (validation.isValid && !saved.cube.isSolved()) {
                val steps = runCatching { solver.solve(saved.cube) }.getOrNull()
                if (!steps.isNullOrEmpty() && saved.stepIndex < steps.size) {
                    _uiState.update {
                        it.copy(
                            draftCube = saved.cube,
                            scannedFaces = Face.entries.toSet(),
                            validation = validation,
                            solutionSteps = steps,
                            currentStepIndex = saved.stepIndex,
                            focusMode = saved.focusMode,
                            showSymbols = saved.showSymbols,
                            showDetailedWhy = saved.showDetailedWhy,
                            playSpeed = saved.playSpeed,
                            voiceEnabled = saved.voiceEnabled,
                            faceLabelMode = saved.faceLabelMode,
                            hasSavedResume = true,
                            savedStepIndex = saved.stepIndex,
                            savedStepTotal = steps.size
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            focusMode = saved.focusMode,
                            showSymbols = saved.showSymbols,
                            showDetailedWhy = saved.showDetailedWhy,
                            playSpeed = saved.playSpeed,
                            voiceEnabled = saved.voiceEnabled,
                            faceLabelMode = saved.faceLabelMode
                        )
                    }
                }
            } else {
                _uiState.update {
                    it.copy(
                        focusMode = saved.focusMode,
                        showSymbols = saved.showSymbols,
                        showDetailedWhy = saved.showDetailedWhy,
                        playSpeed = saved.playSpeed,
                        voiceEnabled = saved.voiceEnabled,
                        faceLabelMode = saved.faceLabelMode
                    )
                }
            }
        }
    }

    private fun persistCurrent(state: RubikUiState = _uiState.value) {
        if (state.solutionSteps.isNotEmpty() && state.currentStepIndex < state.solutionSteps.size) {
            prefs.saveSession(
                cube = state.draftCube,
                stepIndex = state.currentStepIndex,
                focusMode = state.focusMode,
                showSymbols = state.showSymbols,
                showDetailedWhy = state.showDetailedWhy,
                playSpeed = state.playSpeed,
                voiceEnabled = state.voiceEnabled,
                faceLabelMode = state.faceLabelMode
            )
        } else if (state.currentStepIndex >= state.solutionSteps.size && state.solutionSteps.isNotEmpty()) {
            prefs.clearSession()
        }
    }

    fun goHome() {
        _uiState.update { state ->
            val canResume = state.solutionSteps.isNotEmpty() && state.currentStepIndex < state.solutionSteps.size
            val updated = state.copy(
                screen = AppScreen.HOME,
                solveError = null,
                hasSavedResume = canResume,
                savedStepIndex = state.currentStepIndex,
                savedStepTotal = state.solutionSteps.size
            )
            persistCurrent(updated)
            updated
        }
    }

    fun resumeSavedSession() {
        _uiState.update { state ->
            if (state.solutionSteps.isEmpty()) state
            else state.copy(screen = AppScreen.SOLVER, solveError = null)
        }
    }

    fun startScan(resetFaces: Boolean = true) {
        _uiState.update { state ->
            val freshCube = if (resetFaces) CubeState.solved() else state.draftCube
            state.copy(
                screen = AppScreen.SCAN,
                draftCube = freshCube,
                sampledFaces = if (resetFaces) emptyMap() else state.sampledFaces,
                scannedFaces = if (resetFaces) emptySet() else state.scannedFaces,
                manualOverrides = if (resetFaces) emptySet() else state.manualOverrides,
                currentScanIdx = if (resetFaces) 0 else state.currentScanIdx,
                validation = CubeValidator.validate(freshCube),
                solveError = null,
                isFromScramble = false
            )
        }
    }

    fun startManualEditor() {
        _uiState.update { state ->
            state.copy(
                screen = AppScreen.REVIEW,
                reviewReturnScreen = AppScreen.HOME,
                scannedFaces = Face.entries.toSet(),
                validation = CubeValidator.validate(state.draftCube),
                solveError = null
            )
        }
    }

    fun goBackFromReview() {
        _uiState.update { state ->
            val target = if (state.reviewReturnScreen == AppScreen.SOLVER && state.solutionSteps.isNotEmpty()) {
                AppScreen.SOLVER
            } else {
                AppScreen.HOME
            }
            val canResume = state.solutionSteps.isNotEmpty() && state.currentStepIndex < state.solutionSteps.size
            state.copy(
                screen = target,
                solveError = null,
                hasSavedResume = canResume,
                savedStepIndex = state.currentStepIndex,
                savedStepTotal = state.solutionSteps.size
            )
        }
    }

    fun jumpToScanFace(face: Face) {
        val idx = SCAN_ORDER.indexOfFirst { it.face == face }.coerceAtLeast(0)
        _uiState.update { it.copy(screen = AppScreen.SCAN, currentScanIdx = idx) }
    }

    fun setPalette(palette: CubePalette) {
        _uiState.update { state ->
            var updatedCube = state.draftCube
            var isPastel = palette == CubePalette.PASTEL
            if (state.sampledFaces.size == 6 && state.useAdaptiveCalibration) {
                val currentByFace = Face.entries.associateWith { updatedCube.faceStickers(it) }
                val calibrated = ColorDetector.reclassifyAllWithCenters(
                    sampledFaces = state.sampledFaces,
                    currentColors = currentByFace,
                    manualOverrides = state.manualOverrides,
                    palette = palette,
                    balanced = state.useBalancedAssignment
                )
                for ((f, cols) in calibrated) updatedCube = updatedCube.withFace(f, cols)
                isPastel = if (palette == CubePalette.AUTO) {
                    ColorClassifier.detectIsPastelFromCenters(state.sampledFaces)
                } else {
                    palette == CubePalette.PASTEL
                }
            }
            state.copy(
                palette = palette,
                detectedIsPastel = isPastel,
                draftCube = updatedCube,
                validation = CubeValidator.validate(updatedCube),
                solveError = null
            )
        }
    }

    fun applyBalancedAssignment() {
        _uiState.update { state ->
            if (state.sampledFaces.size < 6) return@update state
            val currentByFace = Face.entries.associateWith { state.draftCube.faceStickers(it) }
            val calibrated = ColorDetector.reclassifyAllWithCenters(
                sampledFaces = state.sampledFaces,
                currentColors = currentByFace,
                manualOverrides = state.manualOverrides,
                palette = state.palette,
                balanced = true
            )
            var updatedCube = state.draftCube
            for ((f, cols) in calibrated) updatedCube = updatedCube.withFace(f, cols)
            state.copy(
                useAdaptiveCalibration = true,
                useBalancedAssignment = true,
                detectedIsPastel = when (state.palette) {
                    CubePalette.PASTEL -> true
                    CubePalette.SOLID -> false
                    CubePalette.AUTO -> ColorClassifier.detectIsPastelFromCenters(state.sampledFaces)
                },
                draftCube = updatedCube,
                validation = CubeValidator.validate(updatedCube),
                solveError = null
            )
        }
    }

    fun saveScannedFace(sampled: SampledFace, confirmedColors: List<CubeColor>) {
        _uiState.update { state ->
            val updatedSamples = state.sampledFaces.toMutableMap().apply {
                put(sampled.face, sampled)
            }
            val updatedScanned = state.scannedFaces + sampled.face

            // Track ONLY stickers the user manually changed away from the raw detection
            val remainingOverrides = state.manualOverrides.filterNot { it.face == sampled.face }.toMutableSet()
            confirmedColors.forEachIndexed { idx, color ->
                if (idx != 4 && color != sampled.detectedColors.getOrNull(idx)) {
                    remainingOverrides.add(StickerRef(sampled.face, idx))
                }
            }

            // Keep center fixed to expected face color
            val fixedColors = confirmedColors.mapIndexed { idx, color ->
                if (idx == 4) CubeColor.fromFace(sampled.face) else color
            }
            var updatedCube = state.draftCube.withFace(sampled.face, fixedColors)
            var isPastel = state.detectedIsPastel

            // When all 6 faces are captured, run lighting- & palette-adapted 9x6 balanced calibration
            // (always respecting manualOverrides).
            if (updatedScanned.size == 6 && updatedSamples.size == 6 && state.useAdaptiveCalibration) {
                val currentByFace = Face.entries.associateWith { updatedCube.faceStickers(it) }
                val calibrated = ColorDetector.reclassifyAllWithCenters(
                    sampledFaces = updatedSamples,
                    currentColors = currentByFace,
                    manualOverrides = remainingOverrides,
                    palette = state.palette,
                    balanced = state.useBalancedAssignment
                )
                for ((f, cols) in calibrated) {
                    updatedCube = updatedCube.withFace(f, cols)
                }
                isPastel = when (state.palette) {
                    CubePalette.PASTEL -> true
                    CubePalette.SOLID -> false
                    CubePalette.AUTO -> ColorClassifier.detectIsPastelFromCenters(updatedSamples)
                }
            }

            val nextIdx = SCAN_ORDER.indexOfFirst { it.face !in updatedScanned }
            val nextScreen = if (nextIdx == -1) AppScreen.REVIEW else AppScreen.SCAN

            state.copy(
                draftCube = updatedCube,
                sampledFaces = updatedSamples,
                scannedFaces = updatedScanned,
                manualOverrides = remainingOverrides,
                detectedIsPastel = isPastel,
                currentScanIdx = if (nextIdx == -1) state.currentScanIdx else nextIdx,
                reviewReturnScreen = if (nextIdx == -1) AppScreen.HOME else state.reviewReturnScreen,
                screen = nextScreen,
                validation = CubeValidator.validate(updatedCube),
                solveError = null
            )
        }
    }

    fun toggleAdaptiveCalibration() {
        _uiState.update { state ->
            val newEnabled = !state.useAdaptiveCalibration
            var cube = state.draftCube
            if (state.sampledFaces.size == 6) {
                if (newEnabled) {
                    val currentByFace = Face.entries.associateWith { cube.faceStickers(it) }
                    val calibrated = ColorDetector.reclassifyAllWithCenters(
                        sampledFaces = state.sampledFaces,
                        currentColors = currentByFace,
                        manualOverrides = state.manualOverrides,
                        palette = state.palette,
                        balanced = state.useBalancedAssignment
                    )
                    for ((f, cols) in calibrated) cube = cube.withFace(f, cols)
                } else {
                    for ((f, sf) in state.sampledFaces) {
                        val currentFace = cube.faceStickers(f)
                        val restored = sf.detectedColors.mapIndexed { i, detected ->
                            when {
                                i == 4 -> CubeColor.fromFace(f)
                                StickerRef(f, i) in state.manualOverrides -> currentFace[i]
                                else -> detected
                            }
                        }
                        cube = cube.withFace(f, restored)
                    }
                }
            }
            state.copy(
                useAdaptiveCalibration = newEnabled,
                draftCube = cube,
                validation = CubeValidator.validate(cube),
                solveError = null
            )
        }
    }

    fun updateDraftSticker(face: Face, index: Int, color: CubeColor) {
        if (index == 4) return
        _uiState.update { state ->
            val updated = state.draftCube.withSticker(face, index, color)
            state.copy(
                draftCube = updated,
                manualOverrides = state.manualOverrides + StickerRef(face, index),
                validation = CubeValidator.validate(updated),
                solveError = null
            )
        }
    }

    fun startRandomScramble() {
        val seed = Random.nextLong()
        val (scrambled, _) = CubeState.scrambled(seed, moveCount = 18)
        val steps = solver.solve(scrambled)
        val updated = _uiState.value.copy(
            draftCube = scrambled,
            sampledFaces = emptyMap(),
            scannedFaces = Face.entries.toSet(),
            manualOverrides = emptySet(),
            validation = CubeValidator.validate(scrambled),
            solutionSteps = steps,
            currentStepIndex = 0,
            screen = AppScreen.SOLVER,
            reviewReturnScreen = AppScreen.HOME,
            isFromScramble = true,
            solveError = null,
            hasSavedResume = steps.isNotEmpty(),
            savedStepIndex = 0,
            savedStepTotal = steps.size
        )
        _uiState.value = updated
        persistCurrent(updated)
    }

    fun solveAndOpenTutor() {
        val state = _uiState.value
        val validation = CubeValidator.validate(state.draftCube)
        if (!validation.isValid) {
            _uiState.update { it.copy(validation = validation, solveError = validation.errors.firstOrNull()) }
            return
        }
        val normalizedCube = validation.reorientedCube ?: state.draftCube
        try {
            val steps = solver.solve(normalizedCube)
            val updated = state.copy(
                draftCube = normalizedCube,
                validation = CubeValidator.validate(normalizedCube),
                solutionSteps = steps,
                currentStepIndex = 0,
                screen = AppScreen.SOLVER,
                reviewReturnScreen = AppScreen.HOME,
                solveError = null,
                hasSavedResume = steps.isNotEmpty(),
                savedStepIndex = 0,
                savedStepTotal = steps.size
            )
            _uiState.value = updated
            persistCurrent(updated)
        } catch (e: Exception) {
            _uiState.update {
                it.copy(solveError = e.message ?: "No se pudo calcular la solución.")
            }
        }
    }

    fun openReviewFromSolver() {
        _uiState.update {
            it.copy(
                screen = AppScreen.REVIEW,
                reviewReturnScreen = AppScreen.SOLVER,
                validation = CubeValidator.validate(it.draftCube),
                solveError = null
            )
        }
    }

    fun setStepIndex(idx: Int) {
        _uiState.update { state ->
            val clamped = idx.coerceIn(0, state.solutionSteps.size)
            val updated = state.copy(
                currentStepIndex = clamped,
                hasSavedResume = clamped < state.solutionSteps.size,
                savedStepIndex = clamped,
                savedStepTotal = state.solutionSteps.size
            )
            persistCurrent(updated)
            updated
        }
    }

    fun jumpToStage(stage: SolveStage) {
        _uiState.update { state ->
            val idx = state.solutionSteps.indexOfFirst { it.stage == stage }
            if (idx >= 0) {
                val updated = state.copy(
                    currentStepIndex = idx,
                    savedStepIndex = idx,
                    hasSavedResume = idx < state.solutionSteps.size
                )
                persistCurrent(updated)
                updated
            } else state
        }
    }

    fun toggleFocusMode() {
        _uiState.update {
            val u = it.copy(focusMode = !it.focusMode)
            persistCurrent(u)
            u
        }
    }

    fun toggleSymbols() {
        _uiState.update {
            val u = it.copy(showSymbols = !it.showSymbols)
            persistCurrent(u)
            u
        }
    }

    fun toggleDetailedWhy() {
        _uiState.update {
            val u = it.copy(showDetailedWhy = !it.showDetailedWhy)
            persistCurrent(u)
            u
        }
    }

    fun cycleSpeed() {
        _uiState.update { state ->
            val next = when (state.playSpeed) {
                0.5f -> 0.75f
                0.75f -> 1.0f
                1.0f -> 1.5f
                else -> 0.5f
            }
            val u = state.copy(playSpeed = next)
            persistCurrent(u)
            u
        }
    }

    fun toggleVoice() {
        _uiState.update {
            val u = it.copy(voiceEnabled = !it.voiceEnabled)
            persistCurrent(u)
            u
        }
    }

    fun cycleFaceLabelMode() {
        _uiState.update { state ->
            val next = when (state.faceLabelMode) {
                FaceLabelMode.HANDS -> FaceLabelMode.COLORS
                FaceLabelMode.COLORS -> FaceLabelMode.NOTATION
                FaceLabelMode.NOTATION -> FaceLabelMode.HANDS
            }
            val u = state.copy(faceLabelMode = next)
            persistCurrent(u)
            u
        }
    }
}
