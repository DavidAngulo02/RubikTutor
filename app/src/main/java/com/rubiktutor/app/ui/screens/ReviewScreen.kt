// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.StickerRef
import com.rubiktutor.app.core.solver.ValidationResult
import com.rubiktutor.app.core.vision.CubePalette
import com.rubiktutor.app.ui.components.CubeNet2D
import com.rubiktutor.app.ui.components.RubikCube3D
import com.rubiktutor.app.ui.theme.AccentCyan
import com.rubiktutor.app.ui.theme.BgDark
import com.rubiktutor.app.ui.theme.BorderDark
import com.rubiktutor.app.ui.theme.CardDark
import com.rubiktutor.app.ui.theme.ErrorRed
import com.rubiktutor.app.ui.theme.SuccessGreen
import com.rubiktutor.app.ui.theme.TextPrimary
import com.rubiktutor.app.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewScreen(
    cube: CubeState,
    validation: ValidationResult,
    hasScannedSamples: Boolean,
    manualOverrideCount: Int = 0,
    palette: CubePalette = CubePalette.AUTO,
    detectedIsPastel: Boolean = false,
    useAdaptiveCalibration: Boolean,
    showSymbols: Boolean,
    solveError: String?,
    onBack: () -> Unit,
    onStickerChange: (Face, Int, CubeColor) -> Unit,
    onToggleCalibration: () -> Unit,
    onPaletteChange: (CubePalette) -> Unit = {},
    onBalanceNow: () -> Unit = {},
    onToggleSymbols: () -> Unit,
    onRescanFace: (Face) -> Unit,
    onSolve: () -> Unit,
    onUseScramble: () -> Unit
) {
    var selectedSticker by remember { mutableStateOf<StickerRef?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = TextPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Revisa y corrige tu cubo",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Toca cualquier cuadro (excepto centros) para cambiar su color",
                    fontSize = 11.5.sp,
                    color = TextSecondary
                )
            }
            IconButton(onClick = onToggleSymbols) {
                Icon(
                    Icons.Default.Visibility,
                    contentDescription = "Símbolos",
                    tint = if (showSymbols) AccentCyan else TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Compact live 3D preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(CardDark)
                .border(1.dp, BorderDark, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            RubikCube3D(
                cube = cube,
                modifier = Modifier.fillMaxSize(),
                showArrow = false,
                showSymbols = showSymbols,
                showFaceLabels = true,
                interactive = true
            )
        }

        if (hasScannedSamples) {
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CubePalette.entries.forEach { pal ->
                        val selected = pal == palette
                        FilterChip(
                            selected = selected,
                            onClick = { onPaletteChange(pal) },
                            label = { Text(pal.labelEs, fontSize = 11.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF16324F),
                                selectedLabelColor = AccentCyan
                            )
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = onBalanceNow,
                        label = { Text("Balancear 9×6", fontSize = 11.5.sp) }
                    )
                }
                val modeTag = if (detectedIsPastel) " · Pastel detectado" else " · Sólido"
                val chipLabel = when {
                    useAdaptiveCalibration && manualOverrideCount > 0 ->
                        "Centros + 9×6 (respeta $manualOverrideCount editados)$modeTag"
                    useAdaptiveCalibration ->
                        "Calibración centros + 9×6$modeTag"
                    else ->
                        "Activar calibración con 6 centros"
                }
                FilterChip(
                    selected = useAdaptiveCalibration,
                    onClick = onToggleCalibration,
                    label = { Text(chipLabel, fontSize = 11.5.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color(0xFF16324F),
                        selectedLabelColor = AccentCyan,
                        selectedLeadingIconColor = AccentCyan
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2D Unfolded Net Editor
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(CardDark)
                .border(1.dp, BorderDark, RoundedCornerShape(18.dp))
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            CubeNet2D(
                cube = cube,
                selectedSticker = selectedSticker,
                onStickerClick = { face, idx ->
                    selectedSticker = StickerRef(face, idx)
                },
                cellSize = 22.dp,
                showSymbols = showSymbols,
                palette = if (detectedIsPastel || palette == CubePalette.PASTEL) CubePalette.PASTEL else CubePalette.SOLID
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Color picker palette for selected sticker
        if (selectedSticker != null) {
            val sel = selectedSticker!!
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF172235))
                    .border(1.dp, AccentCyan.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Cara ${sel.face.name} · Cuadro ${sel.index + 1}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "Re-tomar cara ${sel.face.name}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AccentCyan,
                        modifier = Modifier.clickable { onRescanFace(sel.face) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    CubeColor.entries.forEach { color ->
                        val isCurrent = cube[sel.face, sel.index] == color
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable { onStickerChange(sel.face, sel.index, color) }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(color.argb))
                                    .border(
                                        width = if (isCurrent) 3.dp else 1.dp,
                                        color = if (isCurrent) AccentCyan else Color(0x55000000),
                                        shape = RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (showSymbols) {
                                    Text(
                                        color.symbol,
                                        fontSize = 14.sp,
                                        color = if (color == CubeColor.WHITE || color == CubeColor.YELLOW) {
                                            Color(0xFF0F172A)
                                        } else Color.White
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = color.displayName.take(3),
                                fontSize = 10.sp,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Color counts pills (must be 9 each)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CubeColor.entries.forEach { c ->
                val count = validation.colorCounts[c] ?: 0
                val ok = count == 9
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (ok) Color(0xFF13261F) else Color(0xFF33181C))
                        .border(
                            1.dp,
                            if (ok) SuccessGreen.copy(alpha = 0.5f) else ErrorRed.copy(alpha = 0.7f),
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(c.argb))
                    )
                    Text(
                        text = "${c.shortCode}: $count",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (ok) Color(0xFFBBF7D0) else Color(0xFFFECACA)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Validation status card
        val displayErrors = if (solveError != null && validation.isValid) listOf(solveError) else validation.errors
        val isReady = validation.isValid && solveError == null
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (isReady) Color(0xFF0F291E) else Color(0xFF2D161A))
                .border(
                    1.dp,
                    if (isReady) SuccessGreen.copy(alpha = 0.5f) else ErrorRed.copy(alpha = 0.6f),
                    RoundedCornerShape(14.dp)
                )
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isReady) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = if (isReady) SuccessGreen else ErrorRed,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = if (isReady) {
                        if (cube.isSolved()) "¡Este cubo ya está armado!" else "¡Cubo válido y listo para armar!"
                    } else {
                        "Falta corregir el estado del cubo"
                    },
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isReady) Color(0xFFBBF7D0) else Color(0xFFFECACA)
                )
                if (isReady) {
                    Text(
                        text = when {
                            cube.isSolved() -> "Puedes mezclar uno de prueba o cambiar stickers para practicar."
                            validation.reorientedCube != null ->
                                "Pasó todas las pruebas. Los centros estaban girados; se reorientará automáticamente al resolver."
                            else -> "Pasó las pruebas de conteo, aristas, esquinas y paridad."
                        },
                        fontSize = 12.sp,
                        color = Color(0xFF86EFAC)
                    )
                } else {
                    displayErrors.forEach { err ->
                        Text(text = err, fontSize = 12.sp, color = Color(0xFFFCA5A5), lineHeight = 16.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Main CTA
        Button(
            onClick = onSolve,
            enabled = validation.isValid && !cube.isSolved(),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AccentCyan,
                contentColor = Color(0xFF062033)
            )
        ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Resolver y aprender paso a paso", fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onRescanFace(Face.F) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Volver a fotos", fontSize = 12.5.sp)
            }
            OutlinedButton(
                onClick = onUseScramble,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Mezcla de prueba", fontSize = 12.5.sp)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
    }
}
