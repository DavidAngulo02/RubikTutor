// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rubiktutor.app.core.audio.SpanishTtsHelper
import com.rubiktutor.app.core.model.BeginnerGuide
import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.FaceLabelMode
import com.rubiktutor.app.core.model.HandSlot
import com.rubiktutor.app.core.model.SolveStage
import com.rubiktutor.app.core.model.SolveStep
import com.rubiktutor.app.core.model.StageCheckpointInfo
import com.rubiktutor.app.ui.components.RubikCube3D
import com.rubiktutor.app.ui.theme.AccentCyan
import com.rubiktutor.app.ui.theme.AccentIndigo
import com.rubiktutor.app.ui.theme.BgDark
import com.rubiktutor.app.ui.theme.BorderDark
import com.rubiktutor.app.ui.theme.CardDark
import com.rubiktutor.app.ui.theme.SuccessGreen
import com.rubiktutor.app.ui.theme.TextPrimary
import com.rubiktutor.app.ui.theme.TextSecondary
import com.rubiktutor.app.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun SolverScreen(
    steps: List<SolveStep>,
    currentStepIndex: Int,
    focusMode: Boolean,
    showSymbols: Boolean,
    showDetailedWhy: Boolean,
    playSpeed: Float,
    voiceEnabled: Boolean,
    faceLabelMode: FaceLabelMode,
    onBackHome: () -> Unit,
    onOpenEditor: () -> Unit,
    onStepChange: (Int) -> Unit,
    onJumpStage: (SolveStage) -> Unit,
    onToggleFocus: () -> Unit,
    onToggleSymbols: () -> Unit,
    onToggleDetailed: () -> Unit,
    onToggleVoice: () -> Unit,
    onCycleLabelMode: () -> Unit,
    onCycleSpeed: () -> Unit,
    onNewScramble: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val animProgress = remember { Animatable(0f) }

    val tts = remember(context) { SpanishTtsHelper(context) }
    DisposableEffect(tts) {
        onDispose { tts.shutdown() }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var isLoopingMove by remember { mutableStateOf(false) }
    var isAnimatingStep by remember { mutableStateOf(false) }
    var showAfterPeek by remember { mutableStateOf(false) }
    var showCompassDialog by remember { mutableStateOf(false) }
    var flashedFace by remember { mutableStateOf<Face?>(null) }
    var manualCompassYaw by remember { mutableStateOf<Float?>(null) }
    var manualCompassPitch by remember { mutableStateOf<Float?>(null) }
    var activeCheckpoint by remember { mutableStateOf<StageCheckpointInfo?>(null) }
    var phaseLabel by remember { mutableStateOf<String?>(null) }
    var resetCamKey by remember { mutableIntStateOf(0) }

    val total = steps.size
    val isFinished = currentStepIndex >= total
    val activeStep = if (!isFinished) steps[currentStepIndex] else null
    val displayedCube: CubeState = when {
        steps.isEmpty() -> CubeState.solved()
        isFinished -> steps.last().cubeAfter
        showAfterPeek -> activeStep!!.cubeAfter
        else -> activeStep!!.cubeBefore
    }

    // Determine the working front face that both camera AND hand instructions agree on
    val viewingFront: Face = remember(activeStep?.index) {
        when {
            activeStep?.relativeFace in listOf(Face.F, Face.R, Face.B, Face.L) -> activeStep!!.relativeFace!!
            activeStep?.op?.face in listOf(Face.F, Face.R, Face.B, Face.L) -> activeStep!!.op.face!!
            else -> Face.F
        }
    }

    val handAction = remember(activeStep?.index, viewingFront) {
        activeStep?.let { BeginnerGuide.describeHandAction(it.cubeBefore, it.op, viewingFront) }
    }

    // Compute exact contiguous stage sub-progress (e.g., "Paso 2 de 7 en esta etapa")
    val stageStats = remember(steps, currentStepIndex) {
        if (activeStep == null) null
        else {
            val st = activeStep.stage
            val first = steps.indexOfFirst { it.stage == st }.coerceAtLeast(0)
            val last = steps.indexOfLast { it.stage == st }.coerceAtLeast(first)
            Pair(currentStepIndex - first + 1, last - first + 1)
        }
    }

    // Compute contiguous pattern steps so user sees clickable chips [1] [2] [3] [4]
    val patternRange = remember(steps, currentStepIndex) {
        val st = activeStep ?: return@remember null
        if (st.sequenceTotal <= 1) return@remember null
        val start = (currentStepIndex - (st.sequenceIndex - 1)).coerceAtLeast(0)
        val end = (start + st.sequenceTotal - 1).coerceAtMost(steps.lastIndex)
        start..end
    }

    val baseYaw = when (viewingFront) {
        Face.F -> -34f
        Face.R -> -124f
        Face.B -> 146f
        Face.L -> 56f
        else -> -34f
    }
    val basePitch = if (activeStep?.op?.face == Face.D) -24f else 27f
    val defaultYaw = manualCompassYaw ?: baseYaw
    val defaultPitch = manualCompassPitch ?: basePitch

    var prevTargetYaw by remember { mutableFloatStateOf(defaultYaw) }
    var prevTargetPitch by remember { mutableFloatStateOf(defaultPitch) }
    var lastAutoYaw by remember { mutableFloatStateOf(defaultYaw) }
    var lastAutoPitch by remember { mutableFloatStateOf(defaultPitch) }
    var cameraChangingBanner by remember { mutableStateOf<String?>(null) }
    val cameraDurationMs = (650f / playSpeed.coerceAtLeast(0.5f)).toInt().coerceIn(400, 950)

    // Speak step guidance automatically when Voice is ON
    LaunchedEffect(currentStepIndex, voiceEnabled) {
        if (voiceEnabled && handAction != null && activeCheckpoint == null) {
            tts.speak(handAction.voiceLineEs)
        } else if (!voiceEnabled) {
            tts.stop()
        }
    }

    // Clear peek / compass override when stepping to a new move
    LaunchedEffect(currentStepIndex) {
        showAfterPeek = false
        manualCompassYaw = null
        manualCompassPitch = null
        if (!isAnimatingStep && !isPlaying && !isLoopingMove) {
            animProgress.snapTo(0f)
            phaseLabel = null
            lastAutoYaw = defaultYaw
            lastAutoPitch = defaultPitch
        }
    }

    // Clear flash after 1.6s
    LaunchedEffect(flashedFace) {
        if (flashedFace != null) {
            delay(1600L)
            flashedFace = null
        }
    }

    LaunchedEffect(defaultYaw, defaultPitch) {
        val yawDelta = abs(((defaultYaw - prevTargetYaw + 540f) % 360f) - 180f)
        val pitchDelta = abs(defaultPitch - prevTargetPitch)
        if (yawDelta > 10f || pitchDelta > 10f) {
            val targetFace = viewingFront
            if (activeStep != null) {
                val centerName = activeStep.cubeBefore.center(targetFace).displayName
                cameraChangingBanner = "Girando vista → Cara $centerName al frente"
            }
            prevTargetYaw = defaultYaw
            prevTargetPitch = defaultPitch
            delay(cameraDurationMs.toLong() + 180L)
            cameraChangingBanner = null
        } else {
            prevTargetYaw = defaultYaw
            prevTargetPitch = defaultPitch
        }
    }

    fun sliceDurationMs(step: SolveStep, speedOverride: Float = playSpeed): Int {
        val baseMs = when {
            step.op.isFlipZ2 -> 1350
            step.op.turns == 2 -> 1100
            else -> 950
        }
        return (baseMs / speedOverride).toInt().coerceIn(550, 2200)
    }

    fun advanceWithCheckpointCheck(targetIdx: Int) {
        val prevStage = activeStep?.stage
        val nextStage = steps.getOrNull(targetIdx)?.stage
        onStepChange(targetIdx)
        if (prevStage != null && nextStage != null && prevStage != nextStage) {
            val cp = BeginnerGuide.checkpointAfter(prevStage)
            if (cp != null) {
                isPlaying = false
                isLoopingMove = false
                activeCheckpoint = cp
                if (voiceEnabled) tts.speak("${cp.title} ${cp.verifyPrompt}")
            }
        }
    }

    fun animateAndAdvance() {
        val step = activeStep ?: return
        if (isFinished || isAnimatingStep) return
        isLoopingMove = false
        showAfterPeek = false
        scope.launch {
            isAnimatingStep = true
            phaseLabel = "Girando…"
            animProgress.snapTo(0f)
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = sliceDurationMs(step), easing = FastOutSlowInEasing)
            )
            phaseLabel = "Listo"
            delay(320L)
            animProgress.snapTo(0f)
            phaseLabel = null
            isAnimatingStep = false
            advanceWithCheckpointCheck(currentStepIndex + 1)
        }
    }

    fun replayCurrentMove() {
        val step = activeStep ?: return
        if (isFinished || isAnimatingStep) return
        isPlaying = false
        isLoopingMove = false
        showAfterPeek = false
        scope.launch {
            isAnimatingStep = true
            if (voiceEnabled && handAction != null) tts.speak(handAction.voiceLineEs)
            phaseLabel = "Repitiendo giro…"
            animProgress.snapTo(0f)
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = sliceDurationMs(step, minOf(playSpeed, 0.85f)), easing = FastOutSlowInEasing)
            )
            delay(700L)
            animProgress.snapTo(0f)
            phaseLabel = null
            isAnimatingStep = false
        }
    }

    fun replayCurrentPattern() {
        val range = patternRange ?: return
        if (isAnimatingStep) return
        isPlaying = false
        isLoopingMove = false
        showAfterPeek = false
        scope.launch {
            isAnimatingStep = true
            for (idx in range) {
                onStepChange(idx)
                val step = steps[idx]
                phaseLabel = "Patrón ${step.sequenceIndex}/${step.sequenceTotal}"
                animProgress.snapTo(0f)
                delay(420L)
                animProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = sliceDurationMs(step, 0.9f), easing = FastOutSlowInEasing)
                )
                delay(550L)
            }
            animProgress.snapTo(0f)
            phaseLabel = null
            isAnimatingStep = false
        }
    }

    // Continuous slow loop on the CURRENT move until user taps again or advances
    LaunchedEffect(isLoopingMove, currentStepIndex) {
        if (!isLoopingMove) return@LaunchedEffect
        val step = activeStep ?: run {
            isLoopingMove = false
            return@LaunchedEffect
        }
        try {
            showAfterPeek = false
            while (isLoopingMove) {
                phaseLabel = "Bucle lento · observa el giro"
                animProgress.snapTo(0f)
                delay(500L)
                animProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = sliceDurationMs(step, 0.55f), easing = FastOutSlowInEasing)
                )
                delay(900L)
            }
        } finally {
            animProgress.snapTo(0f)
            if (!isPlaying && !isAnimatingStep) phaseLabel = null
        }
    }

    // Choreographed, unhurried Auto-play loop
    LaunchedEffect(isPlaying, currentStepIndex, playSpeed) {
        if (!isPlaying) return@LaunchedEffect
        val step = activeStep
        if (step == null || activeCheckpoint != null) {
            isPlaying = false
            phaseLabel = null
            return@LaunchedEffect
        }
        try {
            isLoopingMove = false
            showAfterPeek = false
            isAnimatingStep = true
            animProgress.snapTo(0f)

            val autoYawDelta = abs(((defaultYaw - lastAutoYaw + 540f) % 360f) - 180f)
            val autoPitchDelta = abs(defaultPitch - lastAutoPitch)
            if (autoYawDelta > 10f || autoPitchDelta > 10f) {
                lastAutoYaw = defaultYaw
                lastAutoPitch = defaultPitch
                phaseLabel = "Cambiando vista…"
                delay((cameraDurationMs + 200).toLong())
            } else {
                lastAutoYaw = defaultYaw
                lastAutoPitch = defaultPitch
            }

            phaseLabel = "Observa la capa…"
            delay((780L / playSpeed).toLong().coerceIn(450L, 1600L))

            phaseLabel = "Girando…"
            animProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = sliceDurationMs(step), easing = FastOutSlowInEasing)
            )

            phaseLabel = "Listo · siguiente en un momento"
            delay((1150L / playSpeed).toLong().coerceIn(650L, 2200L))

            animProgress.snapTo(0f)
            phaseLabel = null
            isAnimatingStep = false
            advanceWithCheckpointCheck(currentStepIndex + 1)
        } finally {
            isAnimatingStep = false
            if (!isPlaying) {
                animProgress.snapTo(0f)
                phaseLabel = null
            }
        }
    }

    // Interactive ? Caras Compass Dialog
    if (showCompassDialog) {
        val refCube = displayedCube
        AlertDialog(
            onDismissRequest = { showCompassDialog = false },
            containerColor = CardDark,
            title = {
                Text(
                    text = "Guía rápida de caras",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Toca cualquier cara para girarla y resaltarla en el cubo 3D (relativo a cómo lo sostienes ahora):",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                    HandSlot.entries.forEach { slot ->
                        val face = BeginnerGuide.faceForSlot(viewingFront, slot)
                        val color = refCube.center(face)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF121826))
                                .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                                .clickable {
                                    showCompassDialog = false
                                    flashedFace = face
                                    when (face) {
                                        Face.U -> { manualCompassYaw = baseYaw; manualCompassPitch = 52f }
                                        Face.D -> { manualCompassYaw = baseYaw; manualCompassPitch = -48f }
                                        Face.F -> { manualCompassYaw = -16f; manualCompassPitch = 16f }
                                        Face.R -> { manualCompassYaw = -90f; manualCompassPitch = 16f }
                                        Face.B -> { manualCompassYaw = 180f; manualCompassPitch = 16f }
                                        Face.L -> { manualCompassYaw = 90f; manualCompassPitch = 16f }
                                    }
                                    resetCamKey++
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(color.argb))
                                    .border(1.dp, Color(0x66000000), CircleShape)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${slot.fullNameEs} (${slot.shortBadgeEs}) · ${color.displayName}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = slot.relativeTipEs,
                                    fontSize = 11.sp,
                                    color = TextSecondary
                                )
                            }
                            Text(
                                text = face.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AccentCyan
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCompassDialog = false }) {
                    Text("Cerrar", color = AccentCyan, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Visual Orientation Anchor (always shows exact TOP & FRONT center colors!)
    val orientationAnchor: @Composable () -> Unit = {
        val topCol = displayedCube.center(Face.U)
        val frontCol = displayedCube.center(viewingFront)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF131B2A))
                .border(1.dp, BorderDark, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text("↑ Arriba:", fontSize = 11.sp, color = TextSecondary)
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(topCol.argb))
                    .border(0.8.dp, Color(0x66000000), CircleShape)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(topCol.displayName, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            Spacer(modifier = Modifier.width(12.dp))
            Text("·", color = TextSecondary)
            Spacer(modifier = Modifier.width(12.dp))
            Text("◉ Frente:", fontSize = 11.sp, color = TextSecondary)
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(frontCol.argb))
                    .border(0.8.dp, Color(0x66000000), CircleShape)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(frontCol.displayName, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
        }
    }

    val stagePills: @Composable () -> Unit = {
        val presentStages = remember(steps) { steps.map { it.stage }.distinct() }
        val activeStage = activeStep?.stage
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            presentStages.forEach { st ->
                val stageLastIdx = steps.indexOfLast { it.stage == st }
                val isCurrent = activeStage == st
                val isDone = currentStepIndex > stageLastIdx
                val pillBg = when {
                    isCurrent -> AccentCyan
                    isDone -> Color(0xFF123025)
                    else -> CardDark
                }
                val pillText = when {
                    isCurrent -> Color(0xFF062033)
                    isDone -> SuccessGreen
                    else -> TextSecondary
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(pillBg)
                        .border(
                            1.dp,
                            when {
                                isCurrent -> AccentCyan
                                isDone -> SuccessGreen.copy(alpha = 0.5f)
                                else -> BorderDark
                            },
                            RoundedCornerShape(50)
                        )
                        .clickable {
                            isPlaying = false
                            isLoopingMove = false
                            activeCheckpoint = null
                            if (!isAnimatingStep) onJumpStage(st)
                        }
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (isDone) "✓ ${st.shortTitle}" else "${st.badgeNumber} ${st.shortTitle}",
                        fontSize = 11.5.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                        color = pillText
                    )
                }
            }
        }
    }

    val cubeViewport: @Composable (Modifier) -> Unit = { mod ->
        Box(
            modifier = mod
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF121826))
                .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
        ) {
            RubikCube3D(
                cube = displayedCube,
                modifier = Modifier.fillMaxSize(),
                activeMove = if (showAfterPeek) null else activeStep?.op,
                animationProgress = if (showAfterPeek) 0f else animProgress.value,
                highlightStickers = if (isFinished) emptySet() else activeStep?.highlightStickers.orEmpty(),
                focusMode = focusMode,
                showSymbols = showSymbols,
                showArrow = !isFinished && !showAfterPeek && animProgress.value < 0.88f,
                showFaceLabels = true,
                highlightSlice = !showAfterPeek,
                labelMode = faceLabelMode,
                viewingFront = viewingFront,
                flashFace = flashedFace,
                initialYawDeg = defaultYaw,
                initialPitchDeg = defaultPitch,
                cameraTransitionMs = cameraDurationMs,
                resetKey = resetCamKey
            )

            // Top-right view controls: Face Label Mode + Recenter
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xCC0F172A))
                        .border(1.dp, BorderDark, RoundedCornerShape(50))
                        .clickable { onCycleLabelMode() }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(faceLabelMode.labelEs, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AccentCyan)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xCC0F172A))
                        .clickable {
                            manualCompassYaw = null
                            manualCompassPitch = null
                            resetCamKey++
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text("Centrar", fontSize = 10.sp, color = TextSecondary)
                }
            }

            // Status / camera transition banner (top-left)
            val topNotice = when {
                showAfterPeek -> "Viendo: DESPUÉS del giro"
                cameraChangingBanner != null -> cameraChangingBanner
                else -> phaseLabel
            }
            if (topNotice != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (showAfterPeek) Color(0xDD14532D) else Color(0xDD172554))
                        .border(
                            1.dp,
                            if (showAfterPeek) SuccessGreen.copy(alpha = 0.8f) else AccentCyan.copy(alpha = 0.7f),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = topNotice,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (showAfterPeek) Color(0xFFDCFCE7) else Color(0xFFE0F2FE)
                    )
                }
            }

            // Bottom-left compact visual color legend
            if (!isFinished && activeStep != null && !showAfterPeek) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xCC0F172A))
                        .border(1.dp, BorderDark, RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Capa: amarillo · Pieza: azul",
                        fontSize = 9.5.sp,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }

            // Bottom-right Antes / Después compare toggle
            if (!isFinished && activeStep != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (showAfterPeek) SuccessGreen else Color(0xDD0F172A))
                        .border(1.dp, if (showAfterPeek) SuccessGreen else AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .clickable(enabled = !isAnimatingStep) {
                            isPlaying = false
                            isLoopingMove = false
                            showAfterPeek = !showAfterPeek
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.CompareArrows,
                        contentDescription = null,
                        tint = if (showAfterPeek) Color(0xFF052E16) else AccentCyan,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (showAfterPeek) "Ver ANTES" else "Ver DESPUÉS",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (showAfterPeek) Color(0xFF052E16) else AccentCyan
                    )
                }
            }
        }
    }

    val stepCardArea: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (activeCheckpoint != null) {
                val cp = activeCheckpoint!!
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0E291D))
                        .border(1.dp, SuccessGreen.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(38.dp))
                    Text(cp.title, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFDCFCE7))
                    Text(
                        text = cp.verifyPrompt,
                        fontSize = 13.sp,
                        color = Color(0xFFBBF7D0),
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val backStage = cp.completedStage
                                activeCheckpoint = null
                                onJumpStage(backStage)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Revisar etapa", fontSize = 12.5.sp)
                        }
                        Button(
                            onClick = {
                                activeCheckpoint = null
                                if (voiceEnabled && handAction != null) tts.speak(handAction.voiceLineEs)
                            },
                            modifier = Modifier.weight(1.2f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color(0xFF052E16))
                        ) {
                            Text("¡Sí, seguir!", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            } else if (isFinished) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF0E291D))
                        .border(1.dp, SuccessGreen.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(44.dp))
                    Text("¡Felicidades! Cubo armado", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFDCFCE7))
                    Text(
                        text = "Completaste los $total movimientos guiados. Vuelve a intentarlo para ganar velocidad y memoria muscular.",
                        fontSize = 13.sp,
                        color = Color(0xFF86EFAC),
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onStepChange(0) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Repetir", fontSize = 13.sp)
                        }
                        Button(
                            onClick = onNewScramble,
                            modifier = Modifier.weight(1.2f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen, contentColor = Color(0xFF052E16))
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Mezclar otro", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            } else if (activeStep != null && handAction != null) {
                val isFlip = activeStep.op.isFlipZ2
                val targetCol = handAction.targetColor ?: CubeColor.WHITE

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardDark)
                        .border(1.dp, if (isFlip) WarningAmber.copy(alpha = 0.65f) else BorderDark, RoundedCornerShape(18.dp))
                        .padding(13.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    // Sub-goal header + notation pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val subGoal = if (stageStats != null) {
                            "${activeStep.stage.title} · Paso ${stageStats.first}/${stageStats.second}"
                        } else {
                            activeStep.stage.title
                        }
                        Text(
                            text = subGoal,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFlip) WarningAmber else AccentCyan
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isFlip) WarningAmber.copy(alpha = 0.2f) else Color(0xFF121826))
                                .border(1.dp, if (isFlip) WarningAmber else BorderDark, RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Notación: ${handAction.notation}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFlip) WarningAmber else TextSecondary
                            )
                        }
                    }

                    // PRIMARY COLOR + HAND INSTRUCTION (zero English jargon needed!)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(targetCol.argb))
                                .border(2.5.dp, Color(0xAA0F172A), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isFlip) "↻" else (handAction.handSlot?.shortBadgeEs ?: ""),
                                fontSize = if (isFlip) 22.sp else 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (targetCol == CubeColor.WHITE || targetCol == CubeColor.YELLOW) {
                                    Color(0xFF0F172A)
                                } else Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = handAction.primaryInstruction,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = TextPrimary,
                                lineHeight = 20.sp
                            )
                            Text(
                                text = "${handAction.faceTitleEs} · ${handAction.turnCountLabel}",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    // Practice action buttons: Repetir | Bucle lento | Repetir patrón
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF121826))
                                .border(1.dp, BorderDark, RoundedCornerShape(10.dp))
                                .clickable(enabled = !isAnimatingStep) { replayCurrentMove() }
                                .padding(vertical = 7.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Replay, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Repetir", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = AccentCyan)
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isLoopingMove) AccentIndigo else Color(0xFF121826))
                                .border(1.dp, if (isLoopingMove) AccentIndigo else BorderDark, RoundedCornerShape(10.dp))
                                .clickable {
                                    isPlaying = false
                                    isLoopingMove = !isLoopingMove
                                }
                                .padding(vertical = 7.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Default.Repeat,
                                contentDescription = null,
                                tint = if (isLoopingMove) Color.White else Color(0xFFC7D2FE),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isLoopingMove) "Parar bucle" else "Bucle lento",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isLoopingMove) Color.White else Color(0xFFC7D2FE)
                            )
                        }

                        if (patternRange != null) {
                            Row(
                                modifier = Modifier
                                    .weight(1.1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF121826))
                                    .border(1.dp, BorderDark, RoundedCornerShape(10.dp))
                                    .clickable(enabled = !isAnimatingStep) { replayCurrentPattern() }
                                    .padding(vertical = 7.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Ver patrón", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = WarningAmber)
                            }
                        }
                    }

                    // Clickable interactive pattern chip strip
                    if (patternRange != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (idx in patternRange) {
                                val st = steps[idx]
                                val isCur = idx == currentStepIndex
                                val isDone = idx < currentStepIndex
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                isCur -> AccentCyan
                                                isDone -> Color(0xFF123025)
                                                else -> Color(0xFF121826)
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            when {
                                                isCur -> AccentCyan
                                                isDone -> SuccessGreen.copy(alpha = 0.5f)
                                                else -> BorderDark
                                            },
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable(enabled = !isAnimatingStep) {
                                            isPlaying = false
                                            isLoopingMove = false
                                            onStepChange(idx)
                                        }
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = if (isDone) "✓ ${st.op.notation}" else st.op.notation,
                                        fontSize = 11.sp,
                                        fontWeight = if (isCur) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = when {
                                            isCur -> Color(0xFF062033)
                                            isDone -> SuccessGreen
                                            else -> TextSecondary
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = activeStep.quickReason,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary,
                        lineHeight = 19.sp
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF172235))
                            .clickable { onToggleDetailed() }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.School, contentDescription = null, tint = AccentIndigo, modifier = Modifier.size(18.dp))
                            Text(
                                text = "¿Por qué este paso? (Modo Profe)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFC7D2FE)
                            )
                        }
                        Icon(
                            imageVector = if (showDetailedWhy) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = Color(0xFFC7D2FE)
                        )
                    }

                    AnimatedVisibility(visible = showDetailedWhy) {
                        Text(
                            text = activeStep.detailedReason,
                            fontSize = 12.5.sp,
                            color = Color(0xFFCBD5E1),
                            lineHeight = 18.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF101724))
                                .padding(12.dp)
                        )
                    }
                }
            }
        }
    }

    val transportControls: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    isPlaying = false
                    isLoopingMove = false
                    activeCheckpoint = null
                    if (!isAnimatingStep && currentStepIndex > 0) {
                        onStepChange(currentStepIndex - 1)
                    }
                },
                enabled = currentStepIndex > 0 && !isAnimatingStep,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = "Anterior")
                Text("Atrás", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) WarningAmber else AccentIndigo)
                    .clickable(enabled = !isFinished && activeCheckpoint == null) {
                        isLoopingMove = false
                        isPlaying = !isPlaying
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pausar" else "Reproducir",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            Button(
                onClick = {
                    if (activeCheckpoint != null) {
                        activeCheckpoint = null
                    } else {
                        isPlaying = false
                        animateAndAdvance()
                    }
                },
                enabled = !isFinished && !isAnimatingStep,
                modifier = Modifier
                    .weight(1.15f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentCyan,
                    contentColor = Color(0xFF062033)
                )
            ) {
                Text(if (activeCheckpoint != null) "Seguir" else "Siguiente", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = "Siguiente")
            }

            Box(
                modifier = Modifier
                    .height(50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardDark)
                    .border(1.dp, BorderDark, RoundedCornerShape(12.dp))
                    .clickable { onCycleSpeed() }
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                val label = when (playSpeed) {
                    0.5f -> "0.5×"
                    0.75f -> "0.75×"
                    1.0f -> "1×"
                    else -> "1.5×"
                }
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AccentCyan)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Compact header with ? Caras, Voz, Foco, Símbolos, Editar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    isPlaying = false
                    isLoopingMove = false
                    tts.stop()
                    onBackHome()
                },
                modifier = Modifier.size(38.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Inicio", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    text = if (isFinished) "¡Cubo armado!" else "Paso ${currentStepIndex + 1} / $total",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
            IconButton(onClick = { showCompassDialog = true }, modifier = Modifier.size(36.dp)) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Guía de caras", tint = AccentCyan)
            }
            IconButton(onClick = onToggleVoice, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (voiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = "Voz",
                    tint = if (voiceEnabled) AccentCyan else TextSecondary
                )
            }
            IconButton(onClick = onToggleFocus, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Default.CenterFocusStrong,
                    contentDescription = "Enfocar pieza",
                    tint = if (focusMode) AccentCyan else TextSecondary
                )
            }
            IconButton(onClick = onToggleSymbols, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Default.Visibility,
                    contentDescription = "Símbolos",
                    tint = if (showSymbols) AccentCyan else TextSecondary
                )
            }
            IconButton(
                onClick = {
                    isPlaying = false
                    isLoopingMove = false
                    tts.stop()
                    onOpenEditor()
                },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = "Editar", tint = TextSecondary)
            }
        }

        val progress = if (total == 0) 1f else currentStepIndex.toFloat() / total.toFloat()
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = if (isFinished) SuccessGreen else AccentCyan,
            trackColor = CardDark
        )

        Spacer(modifier = Modifier.height(6.dp))

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isLandscape = maxWidth > maxHeight
            if (isLandscape) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(0.50f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        orientationAnchor()
                        cubeViewport(Modifier.weight(1f).fillMaxWidth())
                    }
                    Column(
                        modifier = Modifier.weight(0.50f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stagePills()
                        stepCardArea(Modifier.weight(1f).fillMaxWidth())
                        transportControls()
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    stagePills()
                    Spacer(modifier = Modifier.height(6.dp))
                    orientationAnchor()
                    Spacer(modifier = Modifier.height(6.dp))
                    cubeViewport(Modifier.fillMaxWidth().weight(0.45f))
                    Spacer(modifier = Modifier.height(8.dp))
                    stepCardArea(Modifier.fillMaxWidth().weight(0.45f))
                    Spacer(modifier = Modifier.height(6.dp))
                    transportControls()
                }
            }
        }
    }
}
