// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.vision.ColorDetector
import com.rubiktutor.app.core.vision.CubePalette
import com.rubiktutor.app.core.vision.SampledFace
import com.rubiktutor.app.ui.SCAN_ORDER
import com.rubiktutor.app.ui.components.CubeNet2D
import com.rubiktutor.app.ui.components.EditableFaceGrid
import com.rubiktutor.app.ui.theme.AccentCyan
import com.rubiktutor.app.ui.theme.BgDark
import com.rubiktutor.app.ui.theme.BorderDark
import com.rubiktutor.app.ui.theme.CardDark
import com.rubiktutor.app.ui.theme.SuccessGreen
import com.rubiktutor.app.ui.theme.TextPrimary
import com.rubiktutor.app.ui.theme.TextSecondary
import com.rubiktutor.app.ui.theme.WarningAmber
import java.util.concurrent.Executors

@Composable
fun ScanScreen(
    draftCube: CubeState,
    scannedFaces: Set<Face>,
    currentScanIdx: Int,
    palette: CubePalette,
    showSymbols: Boolean,
    onBack: () -> Unit,
    onPaletteChange: (CubePalette) -> Unit,
    onFaceConfirmed: (SampledFace, List<CubeColor>) -> Unit,
    onJumpToFace: (Face) -> Unit,
    onOpenManual: () -> Unit,
    onUseScramble: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val guide = SCAN_ORDER[currentScanIdx.coerceIn(0, SCAN_ORDER.lastIndex)]
    val currentPalette by rememberUpdatedState(palette)
    val currentFace by rememberUpdatedState(guide.face)

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    var cameraUnavailable by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var liveSample by remember(guide.face) { mutableStateOf<SampledFace?>(null) }
    var pendingCapture by remember(guide.face) { mutableStateOf<SampledFace?>(null) }
    var editedColors by remember(guide.face) { mutableStateOf<List<CubeColor>>(List(9) { guide.expectedCenter }) }
    var selectedEditCell by remember(guide.face) { mutableIntStateOf(0) }

    val badgePaint = remember {
        android.graphics.Paint().apply {
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
        }
    }

    BackHandler(enabled = pendingCapture != null) {
        pendingCapture = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Foto ${currentScanIdx + 1} de 6 · ${guide.expectedCenter.displayName} (${scannedFaces.size}/6)",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = guide.instruction,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AccentCyan
                )
            }
            IconButton(onClick = onOpenManual) {
                Icon(Icons.Default.GridView, contentDescription = "Editar manual", tint = TextSecondary)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Palette selector (Auto / Sólido / Pastel) + neighbor orientation badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CubePalette.entries.forEach { pal ->
                val selected = pal == palette
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) AccentCyan else CardDark)
                        .border(
                            1.dp,
                            if (selected) AccentCyan else BorderDark,
                            RoundedCornerShape(50)
                        )
                        .clickable { onPaletteChange(pal) }
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = pal.labelEs,
                        fontSize = 11.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (selected) Color(0xFF062033) else TextSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (palette == CubePalette.PASTEL) "Modo pastel/macaron" else "Ajusta con 6 centros",
                fontSize = 10.5.sp,
                color = TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Neighbor orientation strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(CardDark)
                .border(1.dp, BorderDark, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(guide.expectedCenter.argb))
                    .border(1.dp, Color(0x66000000), CircleShape)
            )
            Text(
                text = guide.rotationHint,
                fontSize = 11.5.sp,
                color = TextSecondary,
                lineHeight = 14.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        when {
            !hasPermission -> {
                CameraFallbackCard(
                    title = "Necesitamos acceso a la cámara",
                    description = "Con la cámara escaneas las 6 caras del cubo en segundos. Todo ocurre en tu teléfono, sin subir fotos a internet.",
                    primaryLabel = "Permitir cámara",
                    onPrimary = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onManual = onOpenManual,
                    onScramble = onUseScramble,
                    modifier = Modifier.weight(1f)
                )
            }

            cameraUnavailable -> {
                CameraFallbackCard(
                    title = "Cámara no disponible en este dispositivo",
                    description = "Puedes ingresar los colores manualmente tocando la red del cubo o probar la app al instante con una mezcla aleatoria.",
                    primaryLabel = "Reintentar cámara",
                    onPrimary = { cameraUnavailable = false },
                    onManual = onOpenManual,
                    onScramble = onUseScramble,
                    modifier = Modifier.weight(1f)
                )
            }

            pendingCapture != null -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    Text(
                        text = "¿Se ven bien los colores? Toca cualquier casilla si alguno falló.",
                        fontSize = 12.5.sp,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )

                    EditableFaceGrid(
                        colors = editedColors,
                        face = guide.face,
                        selectedIndex = selectedEditCell,
                        onSelectIndex = { selectedEditCell = it },
                        modifier = Modifier.fillMaxWidth(0.76f),
                        showSymbols = showSymbols,
                        palette = palette
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CardDark)
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        CubeColor.entries.forEach { color ->
                            val isSelected = editedColors.getOrNull(selectedEditCell) == color
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(color.argb))
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) AccentCyan else Color(0x44000000),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        if (selectedEditCell != 4) {
                                            editedColors = editedColors.toMutableList().also {
                                                it[selectedEditCell] = color
                                            }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (showSymbols) color.symbol else color.shortCode,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (color == CubeColor.WHITE || color == CubeColor.YELLOW) {
                                        Color(0xFF0F172A)
                                    } else Color.White
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pendingCapture = null },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Re-tomar")
                        }
                        Button(
                            onClick = {
                                val cap = pendingCapture!!
                                pendingCapture = null
                                onFaceConfirmed(cap, editedColors)
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SuccessGreen,
                                contentColor = Color(0xFF052E16)
                            )
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Confirmar cara", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            else -> {
                val previewView = remember(context, guide.face) {
                    PreviewView(context).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                }
                val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
                var boundCamera by remember { mutableStateOf<Camera?>(null) }

                DisposableEffect(Unit) {
                    onDispose {
                        analysisExecutor.shutdown()
                    }
                }

                // Bind CameraX Preview + zero-copy background ImageAnalysis
                DisposableEffect(lifecycleOwner, previewView) {
                    val providerFuture = ProcessCameraProvider.getInstance(context)
                    val mainExecutor = ContextCompat.getMainExecutor(context)
                    var cameraProvider: ProcessCameraProvider? = null
                    var disposed = false
                    var lastSampleMs = 0L

                    providerFuture.addListener({
                        if (disposed) return@addListener
                        runCatching {
                            cameraProvider = providerFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                                .build()

                            analysis.setAnalyzer(analysisExecutor) { image ->
                                try {
                                    val now = android.os.SystemClock.elapsedRealtime()
                                    if (!disposed && now - lastSampleMs >= 180L) {
                                        val vw = previewView.width
                                        val vh = previewView.height
                                        if (vw > 0 && vh > 0) {
                                            val sampled = ColorDetector.sampleImageProxy(
                                                image = image,
                                                viewWidth = vw,
                                                viewHeight = vh,
                                                face = currentFace,
                                                palette = currentPalette,
                                                gridFraction = 0.68f
                                            )
                                            if (sampled != null) {
                                                lastSampleMs = now
                                                mainExecutor.execute {
                                                    if (!disposed) liveSample = sampled
                                                }
                                            }
                                        }
                                    }
                                } catch (err: Exception) {
                                    Log.w("ScanScreen", "ImageAnalysis sample error", err)
                                } finally {
                                    image.close()
                                }
                            }

                            cameraProvider?.unbindAll()
                            val cam = cameraProvider?.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                            boundCamera = cam
                            if (torchEnabled && cam?.cameraInfo?.hasFlashUnit() == true) {
                                cam.cameraControl.enableTorch(true)
                            }
                        }.onFailure { err ->
                            Log.e("ScanScreen", "Camera bind failed", err)
                            cameraUnavailable = true
                        }
                    }, mainExecutor)

                    onDispose {
                        disposed = true
                        boundCamera = null
                        cameraProvider?.unbindAll()
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black)
                        .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
                ) {
                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Torch toggle (top right) for uniform lighting with minimal shadows
                    val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
                    if (hasFlash) {
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                boundCamera?.cameraControl?.enableTorch(next)
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clip(CircleShape)
                                .background(if (torchEnabled) WarningAmber else Color(0xAA0F172A))
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = "Linterna",
                                tint = if (torchEnabled) Color(0xFF0F172A) else Color.White
                            )
                        }
                    }

                    // 3x3 Reticle + neighbor bars + live detected dot + color letter badge
                    val liveColors = liveSample?.detectedColors
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gridSize = minOf(size.width, size.height) * 0.68f
                        val startX = (size.width - gridSize) / 2f
                        val startY = (size.height - gridSize) / 2f
                        val cell = gridSize / 3f

                        val mask = Color(0x88000000)
                        drawRect(mask, Offset.Zero, Size(size.width, startY))
                        drawRect(mask, Offset(0f, startY + gridSize), Size(size.width, size.height - startY - gridSize))
                        drawRect(mask, Offset(0f, startY), Size(startX, gridSize))
                        drawRect(mask, Offset(startX + gridSize, startY), Size(size.width - startX - gridSize, gridSize))

                        val barThick = 10f
                        val barGap = 22f
                        val barLen = gridSize * 0.42f
                        drawRoundRect(
                            color = Color(guide.topNeighbor.argb),
                            topLeft = Offset((size.width - barLen) / 2f, startY - barThick - barGap),
                            size = Size(barLen, barThick),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                        drawRoundRect(
                            color = Color(guide.bottomNeighbor.argb),
                            topLeft = Offset((size.width - barLen) / 2f, startY + gridSize + barGap),
                            size = Size(barLen, barThick),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                        drawRoundRect(
                            color = Color(guide.leftNeighbor.argb),
                            topLeft = Offset(startX - barThick - barGap, (size.height - barLen) / 2f),
                            size = Size(barThick, barLen),
                            cornerRadius = CornerRadius(5f, 5f)
                        )
                        drawRoundRect(
                            color = Color(guide.rightNeighbor.argb),
                            topLeft = Offset(startX + gridSize + barGap, (size.height - barLen) / 2f),
                            size = Size(barThick, barLen),
                            cornerRadius = CornerRadius(5f, 5f)
                        )

                        drawRoundRect(
                            color = AccentCyan,
                            topLeft = Offset(startX, startY),
                            size = Size(gridSize, gridSize),
                            cornerRadius = CornerRadius(18f, 18f),
                            style = Stroke(width = 4f)
                        )

                        for (row in 0..2) {
                            for (col in 0..2) {
                                val idx = row * 3 + col
                                val rx = startX + col * cell
                                val ry = startY + row * cell
                                drawRect(
                                    color = Color(0x99FFFFFF),
                                    topLeft = Offset(rx + 6f, ry + 6f),
                                    size = Size(cell - 12f, cell - 12f),
                                    style = Stroke(width = if (idx == 4) 3.5f else 1.8f)
                                )
                                val dotColor = liveColors?.getOrNull(idx)
                                if (dotColor != null) {
                                    val centerPt = Offset(rx + cell / 2f, ry + cell / 2f)
                                    val outerR = cell * 0.19f
                                    drawCircle(color = Color(0xDD0F172A), radius = outerR, center = centerPt)
                                    drawCircle(color = Color(dotColor.argb), radius = outerR * 0.82f, center = centerPt)
                                    badgePaint.textSize = outerR * 1.05f
                                    badgePaint.color = if (dotColor == CubeColor.WHITE || dotColor == CubeColor.YELLOW) {
                                        android.graphics.Color.rgb(15, 23, 42)
                                    } else {
                                        android.graphics.Color.WHITE
                                    }
                                    drawContext.canvas.nativeCanvas.drawText(
                                        dotColor.shortCode,
                                        centerPt.x,
                                        centerPt.y + outerR * 0.36f,
                                        badgePaint
                                    )
                                }
                            }
                        }
                    }

                    val currentSample = liveSample
                    val isCameraReady = currentSample != null
                    Button(
                        enabled = isCameraReady,
                        onClick = {
                            val cap = currentSample ?: return@Button
                            pendingCapture = cap
                            editedColors = cap.detectedColors.mapIndexed { i, c ->
                                if (i == 4) guide.expectedCenter else c
                            }
                            selectedEditCell = 0
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                            .height(50.dp),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentCyan,
                            contentColor = Color(0xFF062033)
                        )
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isCameraReady) "Capturar cara ${guide.expectedCenter.displayName}" else "Iniciando cámara...",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CardDark)
                .border(1.dp, BorderDark, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CubeNet2D(
                cube = draftCube,
                scannedFaces = scannedFaces,
                onFaceClick = { face ->
                    if (face == guide.face) {
                        pendingCapture = null
                    } else {
                        onJumpToFace(face)
                    }
                },
                cellSize = 12.dp,
                palette = palette
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "${scannedFaces.size} / 6 caras listas",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Al completar las 6 caras se calibra automáticamente (9 por color) usando los centros reales de tu cubo.",
                    fontSize = 10.5.sp,
                    color = TextSecondary,
                    lineHeight = 13.5.sp
                )
            }
        }
    }
}

@Composable
private fun CameraFallbackCard(
    title: String,
    description: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    onManual: () -> Unit,
    onScramble: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardDark)
            .border(1.dp, BorderDark, RoundedCornerShape(20.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.CameraAlt,
            contentDescription = null,
            tint = AccentCyan,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(8.dp))
        Text(description, fontSize = 13.sp, color = TextSecondary, textAlign = TextAlign.Center, lineHeight = 18.sp)
        Spacer(modifier = Modifier.height(20.dp))
        Button(
            onClick = onPrimary,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color(0xFF062033))
        ) {
            Text(primaryLabel, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onManual,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.GridView, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ingresar colores manualmente")
        }
        Spacer(modifier = Modifier.height(6.dp))
        OutlinedButton(
            onClick = onScramble,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Probar con cubo mezclado")
        }
    }
}
