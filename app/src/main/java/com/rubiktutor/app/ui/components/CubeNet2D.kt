// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.StickerRef
import com.rubiktutor.app.core.vision.CubePalette

@Composable
fun CubeNet2D(
    cube: CubeState,
    modifier: Modifier = Modifier,
    scannedFaces: Set<Face> = Face.entries.toSet(),
    selectedSticker: StickerRef? = null,
    onStickerClick: ((Face, Int) -> Unit)? = null,
    onFaceClick: ((Face) -> Unit)? = null,
    cellSize: Dp = 18.dp,
    showSymbols: Boolean = false,
    palette: CubePalette = CubePalette.SOLID
) {
    val faceGap = 4.dp
    val faceBoxWidth = cellSize * 3 + 6.dp

    Column(
        modifier = modifier.semantics {
            contentDescription = "Red 2D desplegada del cubo de Rubik"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(faceGap)
    ) {
        // Row 1: U
        Row(horizontalArrangement = Arrangement.spacedBy(faceGap)) {
            Spacer(modifier = Modifier.size(faceBoxWidth))
            MiniFaceGrid(cube, Face.U, Face.U in scannedFaces, selectedSticker, onStickerClick, onFaceClick, cellSize, showSymbols, palette)
            Spacer(modifier = Modifier.size(faceBoxWidth))
            Spacer(modifier = Modifier.size(faceBoxWidth))
        }
        // Row 2: L, F, R, B
        Row(horizontalArrangement = Arrangement.spacedBy(faceGap)) {
            MiniFaceGrid(cube, Face.L, Face.L in scannedFaces, selectedSticker, onStickerClick, onFaceClick, cellSize, showSymbols, palette)
            MiniFaceGrid(cube, Face.F, Face.F in scannedFaces, selectedSticker, onStickerClick, onFaceClick, cellSize, showSymbols, palette)
            MiniFaceGrid(cube, Face.R, Face.R in scannedFaces, selectedSticker, onStickerClick, onFaceClick, cellSize, showSymbols, palette)
            MiniFaceGrid(cube, Face.B, Face.B in scannedFaces, selectedSticker, onStickerClick, onFaceClick, cellSize, showSymbols, palette)
        }
        // Row 3: D
        Row(horizontalArrangement = Arrangement.spacedBy(faceGap)) {
            Spacer(modifier = Modifier.size(faceBoxWidth))
            MiniFaceGrid(cube, Face.D, Face.D in scannedFaces, selectedSticker, onStickerClick, onFaceClick, cellSize, showSymbols, palette)
            Spacer(modifier = Modifier.size(faceBoxWidth))
            Spacer(modifier = Modifier.size(faceBoxWidth))
        }
    }
}

@Composable
private fun MiniFaceGrid(
    cube: CubeState,
    face: Face,
    isScanned: Boolean,
    selectedSticker: StickerRef?,
    onStickerClick: ((Face, Int) -> Unit)?,
    onFaceClick: ((Face) -> Unit)?,
    cellSize: Dp,
    showSymbols: Boolean,
    palette: CubePalette = CubePalette.SOLID
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isScanned) Color(0xFF131926) else Color(0xFF0F141F))
            .border(
                width = 1.dp,
                color = if (isScanned) Color(0xFF334155) else Color(0xFF1E293B),
                shape = RoundedCornerShape(6.dp)
            )
            .let {
                if (onFaceClick != null) it.clickable { onFaceClick(face) } else it
            }
            .semantics(mergeDescendants = false) {
                if (onFaceClick != null && onStickerClick == null) {
                    contentDescription = "Cara ${face.labelEs} (${if (isScanned) "escaneada" else "pendiente"})"
                    role = Role.Button
                }
            }
            .padding(2.dp),
        verticalArrangement = Arrangement.spacedBy(1.5.dp)
    ) {
        for (row in 0..2) {
            Row(horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                for (col in 0..2) {
                    val idx = row * 3 + col
                    val ref = StickerRef(face, idx)
                    val color = cube[face, idx]
                    val isSelected = selectedSticker == ref
                    val isCenter = idx == 4
                    val fill = if (isScanned || isCenter) Color(color.argb(palette)) else Color(0xFF1F2937)
                    val isClickable = onStickerClick != null && !isCenter

                    val cellDescription = buildString {
                        append("Cara ${face.labelEs}, casilla ${idx + 1}")
                        if (isCenter) append(" (centro fijo)")
                        if (isScanned || isCenter) {
                            append(": ${color.displayName}")
                        } else {
                            append(": sin escanear")
                        }
                        if (isSelected) append(", seleccionada")
                    }

                    Box(
                        modifier = Modifier
                            .size(cellSize)
                            .clip(RoundedCornerShape(3.dp))
                            .background(fill)
                            .border(
                                width = if (isSelected) 2.dp else if (isCenter) 1.dp else 0.dp,
                                color = when {
                                    isSelected -> Color(0xFF38BDF8)
                                    isCenter -> Color(0xAA0F172A)
                                    else -> Color.Transparent
                                },
                                shape = RoundedCornerShape(3.dp)
                            )
                            .semantics {
                                contentDescription = cellDescription
                                if (isClickable) {
                                    role = Role.Button
                                }
                            }
                            .let {
                                if (isClickable) {
                                    it.clickable { onStickerClick(face, idx) }
                                } else {
                                    it
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val textColor = Color(color.textArgb(palette))
                        if (isCenter && cellSize >= 16.dp) {
                            Text(
                                text = face.name,
                                fontSize = (cellSize.value * 0.48f).sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        } else if (showSymbols && isScanned) {
                            Text(
                                text = color.symbol,
                                fontSize = (cellSize.value * 0.42f).sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditableFaceGrid(
    colors: List<CubeColor>,
    face: Face,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showSymbols: Boolean = false,
    palette: CubePalette = CubePalette.SOLID
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0F172A))
            .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (row in 0..2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (col in 0..2) {
                    val idx = row * 3 + col
                    val c = colors[idx]
                    val isCenter = idx == 4
                    val isSel = selectedIndex == idx
                    val cellDescription = if (isCenter) {
                        "Cara ${face.labelEs}, centro fijo: ${c.displayName}"
                    } else {
                        "Cara ${face.labelEs}, casilla ${idx + 1}: ${c.displayName}${if (isSel) ", seleccionada" else ""}"
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(c.argb(palette)))
                            .border(
                                width = if (isSel) 3.5.dp else if (isCenter) 2.dp else 1.dp,
                                color = when {
                                    isSel -> Color(0xFF38BDF8)
                                    isCenter -> Color(0xCC0F172A)
                                    else -> Color(0x33000000)
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                            .semantics {
                                contentDescription = cellDescription
                                if (!isCenter) {
                                    role = Role.Button
                                }
                            }
                            .let {
                                if (!isCenter) it.clickable { onSelectIndex(idx) } else it
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        val textColor = Color(c.textArgb(palette))
                        if (isCenter) {
                            Text(
                                text = "${face.name}\n(Fijo)",
                                fontSize = 11.sp,
                                lineHeight = 12.sp,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        } else if (showSymbols) {
                            Text(
                                text = c.symbol,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}
