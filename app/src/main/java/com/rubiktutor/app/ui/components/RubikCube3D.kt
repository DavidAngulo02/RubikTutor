// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import com.rubiktutor.app.core.model.BeginnerGuide
import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.FaceLabelMode
import com.rubiktutor.app.core.model.MoveOp
import com.rubiktutor.app.core.model.StickerRef
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Returns the target angle closest to [currentDeg] modulo 360° so camera rotations
 * always travel along the shortest arc (e.g. +90° instead of -270°).
 */
internal fun shortestAngleTarget(currentDeg: Float, targetDeg: Float): Float {
    var diff = (targetDeg - currentDeg) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return currentDeg + diff
}

private data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
        return Vec3(x / len, y / len, z / len)
    }

    fun rotateX(rad: Float): Vec3 {
        val c = cos(rad); val s = sin(rad)
        return Vec3(x, y * c - z * s, y * s + z * c)
    }

    fun rotateY(rad: Float): Vec3 {
        val c = cos(rad); val s = sin(rad)
        return Vec3(x * c + z * s, y, -x * s + z * c)
    }

    fun rotateAround(axis: Vec3, rad: Float): Vec3 {
        val k = axis.normalized()
        val c = cos(rad); val s = sin(rad)
        val cross = Vec3(
            k.y * z - k.z * y,
            k.z * x - k.x * z,
            k.x * y - k.y * x
        )
        val dot = k.dot(this)
        return this * c + cross * s + k * (dot * (1f - c))
    }
}

private data class StickerGeom(
    val ref: StickerRef,
    val center: Vec3,
    val right: Vec3,
    val down: Vec3,
    val normal: Vec3
)

private val STICKER_GEOMS: List<StickerGeom> = buildList {
    for (face in Face.entries) {
        for (idx in 0..8) {
            val cu = (idx % 3 - 1).toFloat()
            val cv = (idx / 3 - 1).toFloat()
            val geom = when (face) {
                Face.F -> StickerGeom(
                    StickerRef(face, idx),
                    Vec3(cu, -cv, 1.5f),
                    Vec3(1f, 0f, 0f),
                    Vec3(0f, -1f, 0f),
                    Vec3(0f, 0f, 1f)
                )
                Face.B -> StickerGeom(
                    StickerRef(face, idx),
                    Vec3(-cu, -cv, -1.5f),
                    Vec3(-1f, 0f, 0f),
                    Vec3(0f, -1f, 0f),
                    Vec3(0f, 0f, -1f)
                )
                Face.R -> StickerGeom(
                    StickerRef(face, idx),
                    Vec3(1.5f, -cv, -cu),
                    Vec3(0f, 0f, -1f),
                    Vec3(0f, -1f, 0f),
                    Vec3(1f, 0f, 0f)
                )
                Face.L -> StickerGeom(
                    StickerRef(face, idx),
                    Vec3(-1.5f, -cv, cu),
                    Vec3(0f, 0f, 1f),
                    Vec3(0f, -1f, 0f),
                    Vec3(-1f, 0f, 0f)
                )
                Face.U -> StickerGeom(
                    StickerRef(face, idx),
                    Vec3(cu, 1.5f, cv),
                    Vec3(1f, 0f, 0f),
                    Vec3(0f, 0f, 1f),
                    Vec3(0f, 1f, 0f)
                )
                Face.D -> StickerGeom(
                    StickerRef(face, idx),
                    Vec3(cu, -1.5f, -cv),
                    Vec3(1f, 0f, 0f),
                    Vec3(0f, 0f, -1f),
                    Vec3(0f, -1f, 0f)
                )
            }
            add(geom)
        }
    }
}

private class RenderQuad(
    var x0: Float = 0f, var y0: Float = 0f,
    var x1: Float = 0f, var y1: Float = 0f,
    var x2: Float = 0f, var y2: Float = 0f,
    var x3: Float = 0f, var y3: Float = 0f,
    var avgZ: Float = 0f,
    var fill: Color = Color.Black,
    var stroke: Color? = null,
    var strokeWidth: Float = 1f,
    var symbol: String? = null,
    var cx: Float = 0f, var cy: Float = 0f,
    var symbolColor: Color = Color.Black
)

private val BACKING_FILL = Color(0xFF131720)
private val BACKING_STROKE = Color(0xFF0A0D12)
private val DIM_TARGET = Color(0xFF1E2532)
private val HIGHLIGHT_STROKE = Color(0xFF38BDF8)
private val SLICE_STROKE = Color(0xAAFBBF24)
private val FLASH_STROKE = Color(0xFFFDE047)
private val DEFAULT_STICKER_STROKE = Color(0x33000000)
private val CORE_FILL = Color(0xFF0F131A)
private val SHADOW_FILL = Color(0x33000000)
private val LIGHT_DIR = Vec3(-0.35f, 0.55f, 0.85f).normalized()

@Composable
fun RubikCube3D(
    cube: CubeState,
    modifier: Modifier = Modifier,
    activeMove: MoveOp? = null,
    animationProgress: Float = 0f, // 0..1 smooth progress of activeMove
    highlightStickers: Set<StickerRef> = emptySet(),
    focusMode: Boolean = false,
    showSymbols: Boolean = false,
    showArrow: Boolean = true,
    showFaceLabels: Boolean = true,
    highlightSlice: Boolean = true,
    labelMode: FaceLabelMode = FaceLabelMode.HANDS,
    viewingFront: Face = Face.F,
    flashFace: Face? = null,
    initialYawDeg: Float = -34f,
    initialPitchDeg: Float = 27f,
    cameraTransitionMs: Int = 650,
    resetKey: Int = 0,
    externalYawOffsetDeg: Float = 0f,
    interactive: Boolean = true,
    onYawPitchChange: ((Float, Float) -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val yawAnim = remember { Animatable(initialYawDeg) }
    val pitchAnim = remember { Animatable(initialPitchDeg) }

    // Smooth shortest-arc camera transition whenever target face or resetKey changes (zero hard cuts!)
    LaunchedEffect(initialYawDeg, initialPitchDeg, resetKey) {
        val targetYaw = shortestAngleTarget(yawAnim.value, initialYawDeg)
        val targetPitch = initialPitchDeg.coerceIn(-65f, 65f)
        val needsYaw = abs(targetYaw - yawAnim.value) > 0.5f
        val needsPitch = abs(targetPitch - pitchAnim.value) > 0.5f
        if (!needsYaw && !needsPitch) return@LaunchedEffect

        val spec = tween<Float>(
            durationMillis = cameraTransitionMs.coerceAtLeast(120),
            easing = FastOutSlowInEasing
        )
        launch { if (needsYaw) yawAnim.animateTo(targetYaw, spec) }
        launch { if (needsPitch) pitchAnim.animateTo(targetPitch, spec) }
    }

    // Reusable objects to minimize GC churn at 60 fps
    val quadPool = remember { Array(120) { RenderQuad() } }
    val activeQuads = remember { ArrayList<RenderQuad>(120) }
    val reusablePath = remember { Path() }
    val arrowPath = remember { Path() }
    val headPath = remember { Path() }
    val symbolPaint = remember {
        android.graphics.Paint().apply {
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
        }
    }
    val badgePaint = remember {
        android.graphics.Paint().apply {
            textAlign = android.graphics.Paint.Align.CENTER
            isAntiAlias = true
            isFakeBoldText = true
        }
    }

    val dragModifier = if (interactive) {
        modifier.pointerInput(Unit) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                val nextYaw = yawAnim.value + dragAmount.x * 0.45f
                val nextPitch = (pitchAnim.value + dragAmount.y * 0.35f).coerceIn(-65f, 65f)
                scope.launch {
                    yawAnim.snapTo(nextYaw)
                    pitchAnim.snapTo(nextPitch)
                }
                onYawPitchChange?.invoke(nextYaw, nextPitch)
            }
        }
    } else {
        modifier
    }

    Canvas(modifier = dragModifier) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f
        val fovScale = minDim * 0.165f
        val camDist = 7.4f

        val yawRad = ((yawAnim.value + externalYawOffsetDeg) * PI / 180.0).toFloat()
        val pitchRad = (pitchAnim.value * PI / 180.0).toFloat()

        val moveAxis: Vec3?
        val moveAngleRad: Float
        if (activeMove != null && animationProgress > 0f) {
            if (activeMove.isFlipZ2) {
                moveAxis = Vec3(0f, 0f, 1f)
                moveAngleRad = (-PI * animationProgress).toFloat()
            } else {
                moveAxis = faceNormal(activeMove.face!!)
                val targetAngleDeg = when (activeMove.turns) {
                    1 -> -90f
                    2 -> -180f
                    else -> 90f
                }
                moveAngleRad = (targetAngleDeg * animationProgress * PI / 180.0).toFloat()
            }
        } else {
            moveAxis = null
            moveAngleRad = 0f
        }

        fun transformPoint(v: Vec3, inMovingSlice: Boolean): Vec3 {
            val moved = if (inMovingSlice && moveAxis != null && moveAngleRad != 0f) {
                v.rotateAround(moveAxis, moveAngleRad)
            } else {
                v
            }
            return moved.rotateY(yawRad).rotateX(pitchRad)
        }

        fun projX(v: Vec3): Float {
            val zFactor = camDist / (camDist - v.z).coerceAtLeast(1.2f)
            return cx + v.x * fovScale * zFactor
        }

        fun projY(v: Vec3): Float {
            val zFactor = camDist / (camDist - v.z).coerceAtLeast(1.2f)
            return cy - v.y * fovScale * zFactor
        }

        drawCircle(
            color = SHADOW_FILL,
            radius = minDim * 0.36f,
            center = Offset(cx, cy + minDim * 0.08f)
        )

        activeQuads.clear()
        var poolIdx = 0

        for (i in STICKER_GEOMS.indices) {
            val sg = STICKER_GEOMS[i]
            val inSlice = activeMove != null && (
                activeMove.isFlipZ2 || isInSlice(sg.center, activeMove.face!!)
            )

            val nCam = transformPoint(sg.normal, inSlice).normalized()
            if (nCam.z < -0.05f) continue

            val shading = (0.72f + 0.28f * nCam.dot(LIGHT_DIR)).coerceIn(0.55f, 1.08f)

            // 1) Backing black tile
            val bHalf = 0.495f
            val bCenter = sg.center - sg.normal * 0.01f
            val bp0 = transformPoint(bCenter - sg.right * bHalf - sg.down * bHalf, inSlice)
            val bp1 = transformPoint(bCenter + sg.right * bHalf - sg.down * bHalf, inSlice)
            val bp2 = transformPoint(bCenter + sg.right * bHalf + sg.down * bHalf, inSlice)
            val bp3 = transformPoint(bCenter - sg.right * bHalf + sg.down * bHalf, inSlice)

            val bQuad = quadPool[poolIdx++]
            bQuad.x0 = projX(bp0); bQuad.y0 = projY(bp0)
            bQuad.x1 = projX(bp1); bQuad.y1 = projY(bp1)
            bQuad.x2 = projX(bp2); bQuad.y2 = projY(bp2)
            bQuad.x3 = projX(bp3); bQuad.y3 = projY(bp3)
            bQuad.avgZ = (bp0.z + bp1.z + bp2.z + bp3.z) * 0.25f - 0.015f
            bQuad.fill = BACKING_FILL
            bQuad.stroke = BACKING_STROKE
            bQuad.strokeWidth = 1.2f
            bQuad.symbol = null
            activeQuads.add(bQuad)

            // 2) Colored sticker
            val sHalf = 0.415f
            val sp0 = transformPoint(sg.center - sg.right * sHalf - sg.down * sHalf, inSlice)
            val sp1 = transformPoint(sg.center + sg.right * sHalf - sg.down * sHalf, inSlice)
            val sp2 = transformPoint(sg.center + sg.right * sHalf + sg.down * sHalf, inSlice)
            val sp3 = transformPoint(sg.center - sg.right * sHalf + sg.down * sHalf, inSlice)

            val cubeColor = cube[sg.ref.face, sg.ref.index]
            val baseCol = Color(cubeColor.argb)
            val isHighlighted = sg.ref in highlightStickers
            val isInMovingSlice = highlightSlice && activeMove != null && !activeMove.isFlipZ2 &&
                isInSlice(sg.center, activeMove.face!!)
            val isFlashed = flashFace != null && sg.ref.face == flashFace
            val shouldDim = focusMode && highlightStickers.isNotEmpty() && !isHighlighted && !isFlashed && !isInMovingSlice

            val shaded = Color(
                red = (baseCol.red * shading).coerceIn(0f, 1f),
                green = (baseCol.green * shading).coerceIn(0f, 1f),
                blue = (baseCol.blue * shading).coerceIn(0f, 1f),
                alpha = 1f
            )
            val finalFill = when {
                isFlashed -> lerp(shaded, Color(0xFFFDE047), 0.35f)
                shouldDim -> lerp(shaded, DIM_TARGET, 0.65f)
                isHighlighted -> lerp(shaded, Color.White, 0.16f)
                isInMovingSlice && focusMode && highlightStickers.isNotEmpty() -> lerp(shaded, DIM_TARGET, 0.25f)
                else -> shaded
            }

            val sQuad = quadPool[poolIdx++]
            val sx0 = projX(sp0); val sy0 = projY(sp0)
            val sx1 = projX(sp1); val sy1 = projY(sp1)
            val sx2 = projX(sp2); val sy2 = projY(sp2)
            val sx3 = projX(sp3); val sy3 = projY(sp3)
            sQuad.x0 = sx0; sQuad.y0 = sy0
            sQuad.x1 = sx1; sQuad.y1 = sy1
            sQuad.x2 = sx2; sQuad.y2 = sy2
            sQuad.x3 = sx3; sQuad.y3 = sy3
            sQuad.avgZ = (sp0.z + sp1.z + sp2.z + sp3.z) * 0.25f
            sQuad.fill = finalFill
            sQuad.stroke = when {
                isFlashed -> FLASH_STROKE
                isHighlighted -> HIGHLIGHT_STROKE
                isInMovingSlice -> SLICE_STROKE
                else -> DEFAULT_STICKER_STROKE
            }
            sQuad.strokeWidth = when {
                isFlashed -> 5.5f
                isHighlighted -> 5f
                isInMovingSlice -> 3.2f
                else -> 1.2f
            }
            sQuad.symbol = if (showSymbols) cubeColor.symbol else null
            sQuad.cx = (sx0 + sx1 + sx2 + sx3) * 0.25f
            sQuad.cy = (sy0 + sy1 + sy2 + sy3) * 0.25f
            sQuad.symbolColor = if (cubeColor == CubeColor.WHITE || cubeColor == CubeColor.YELLOW) {
                Color(0xBB111827)
            } else {
                Color(0xDDFFFFFF)
            }
            activeQuads.add(sQuad)
        }

        if (activeMove != null && animationProgress > 0.02f && animationProgress < 0.98f) {
            drawCircle(
                color = CORE_FILL,
                radius = minDim * 0.25f,
                center = Offset(cx, cy)
            )
        }

        activeQuads.sortBy { it.avgZ }

        symbolPaint.textSize = (minDim * 0.042f).coerceAtLeast(16f)
        for (i in activeQuads.indices) {
            val q = activeQuads[i]
            reusablePath.reset()
            reusablePath.moveTo(q.x0, q.y0)
            reusablePath.lineTo(q.x1, q.y1)
            reusablePath.lineTo(q.x2, q.y2)
            reusablePath.lineTo(q.x3, q.y3)
            reusablePath.close()
            drawPath(path = reusablePath, color = q.fill)
            val strokeCol = q.stroke
            if (strokeCol != null) {
                drawPath(
                    path = reusablePath,
                    color = strokeCol,
                    style = Stroke(width = q.strokeWidth, join = StrokeJoin.Round)
                )
            }
            val sym = q.symbol
            if (sym != null) {
                symbolPaint.color = android.graphics.Color.argb(
                    (q.symbolColor.alpha * 255).toInt(),
                    (q.symbolColor.red * 255).toInt(),
                    (q.symbolColor.green * 255).toInt(),
                    (q.symbolColor.blue * 255).toInt()
                )
                drawContext.canvas.nativeCanvas.drawText(sym, q.cx, q.cy + 8f, symbolPaint)
            }
        }

        if (showFaceLabels && labelMode != FaceLabelMode.COLORS && (activeMove == null || animationProgress < 0.1f)) {
            val arrowFace = if (showArrow) activeMove?.face else null
            fun badgeText(f: Face): String = when (labelMode) {
                FaceLabelMode.HANDS -> BeginnerGuide.handSlotOf(viewingFront, f).shortBadgeEs
                FaceLabelMode.NOTATION -> f.name
                FaceLabelMode.COLORS -> ""
            }
            if (arrowFace != Face.F) drawFaceLabelBadge(badgeText(Face.F), Vec3(0f, 0f, 1.54f), yawRad, pitchRad, cx, cy, fovScale, camDist, minDim, badgePaint)
            if (arrowFace != Face.U) drawFaceLabelBadge(badgeText(Face.U), Vec3(0f, 1.54f, 0f), yawRad, pitchRad, cx, cy, fovScale, camDist, minDim, badgePaint)
            if (arrowFace != Face.R) drawFaceLabelBadge(badgeText(Face.R), Vec3(1.54f, 0f, 0f), yawRad, pitchRad, cx, cy, fovScale, camDist, minDim, badgePaint)
            if (arrowFace != Face.L) drawFaceLabelBadge(badgeText(Face.L), Vec3(-1.54f, 0f, 0f), yawRad, pitchRad, cx, cy, fovScale, camDist, minDim, badgePaint)
            if (arrowFace != Face.B) drawFaceLabelBadge(badgeText(Face.B), Vec3(0f, 0f, -1.54f), yawRad, pitchRad, cx, cy, fovScale, camDist, minDim, badgePaint)
            if (arrowFace != Face.D) drawFaceLabelBadge(badgeText(Face.D), Vec3(0f, -1.54f, 0f), yawRad, pitchRad, cx, cy, fovScale, camDist, minDim, badgePaint)
        }

        if (showArrow && activeMove != null && animationProgress < 0.88f) {
            drawMoveArrow3D(
                op = activeMove,
                yawRad = yawRad,
                pitchRad = pitchRad,
                cx = cx,
                cy = cy,
                fovScale = fovScale,
                camDist = camDist,
                alpha = (1f - animationProgress * 0.65f).coerceIn(0.35f, 1f),
                arrowPath = arrowPath,
                headPath = headPath
            )
        }
    }
}

private fun DrawScope.drawFaceLabelBadge(
    text: String,
    pos: Vec3,
    yawRad: Float,
    pitchRad: Float,
    cx: Float,
    cy: Float,
    fovScale: Float,
    camDist: Float,
    minDim: Float,
    paint: android.graphics.Paint
) {
    val rot = pos.rotateY(yawRad).rotateX(pitchRad)
    if (rot.z < 0.35f) return
    val zFactor = camDist / (camDist - rot.z).coerceAtLeast(1.2f)
    val pt = Offset(cx + rot.x * fovScale * zFactor, cy - rot.y * fovScale * zFactor)
    val alpha = ((rot.z - 0.35f) / 0.7f).coerceIn(0f, 0.90f)
    val isMultiChar = text.length > 1
    val radius = minDim * (if (isMultiChar) 0.050f else 0.036f)
    drawCircle(
        color = Color(0xCC0F172A).copy(alpha = alpha * 0.86f),
        radius = radius,
        center = pt
    )
    paint.color = android.graphics.Color.argb((alpha * 255).toInt(), 241, 245, 249)
    paint.textSize = radius * (if (isMultiChar) 0.62f else 1.15f)
    drawContext.canvas.nativeCanvas.drawText(text, pt.x, pt.y + paint.textSize * 0.35f, paint)
}

private fun DrawScope.drawMoveArrow3D(
    op: MoveOp,
    yawRad: Float,
    pitchRad: Float,
    cx: Float,
    cy: Float,
    fovScale: Float,
    camDist: Float,
    alpha: Float,
    arrowPath: Path,
    headPath: Path
) {
    fun proj(v: Vec3): Offset {
        val r = v.rotateY(yawRad).rotateX(pitchRad)
        val zFactor = camDist / (camDist - r.z).coerceAtLeast(1.2f)
        return Offset(cx + r.x * fovScale * zFactor, cy - r.y * fovScale * zFactor)
    }

    val arrowColor = Color(0xFF38BDF8).copy(alpha = alpha)
    val outlineColor = Color(0xFF0B1120).copy(alpha = alpha * 0.9f)

    if (op.isFlipZ2) {
        val pts = (0..22).map { i ->
            val angle = (-0.15f + (i / 22f) * 1.1f) * PI.toFloat()
            proj(Vec3(cos(angle) * 2.05f, sin(angle) * 2.05f, 1.4f))
        }
        drawArrowPolyline(pts, outlineColor, arrowColor, strokeWidth = 12f, arrowPath, headPath)
        return
    }

    val face = op.face!!
    val (normal, uAxis, vAxis) = when (face) {
        Face.F -> Triple(Vec3(0f, 0f, 1f), Vec3(1f, 0f, 0f), Vec3(0f, 1f, 0f))
        Face.B -> Triple(Vec3(0f, 0f, -1f), Vec3(-1f, 0f, 0f), Vec3(0f, 1f, 0f))
        Face.R -> Triple(Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f), Vec3(0f, 1f, 0f))
        Face.L -> Triple(Vec3(-1f, 0f, 0f), Vec3(0f, 0f, 1f), Vec3(0f, 1f, 0f))
        Face.U -> Triple(Vec3(0f, 1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, -1f))
        Face.D -> Triple(Vec3(0f, -1f, 0f), Vec3(1f, 0f, 0f), Vec3(0f, 0f, 1f))
    }

    val center = normal * 1.68f
    val radius = 0.82f
    val isCW = op.turns == 1 || op.turns == 2
    val sweepDeg = when (op.turns) {
        2 -> -210f
        1 -> -125f
        else -> 125f
    }
    val startDeg = if (isCW) 140f else 40f
    val steps = 18
    val pts = (0..steps).map { i ->
        val a = ((startDeg + (i.toFloat() / steps) * sweepDeg) * PI / 180.0).toFloat()
        proj(center + uAxis * (cos(a) * radius) + vAxis * (sin(a) * radius))
    }

    drawArrowPolyline(pts, outlineColor, arrowColor, strokeWidth = 10f, arrowPath, headPath)
}

private fun DrawScope.drawArrowPolyline(
    pts: List<Offset>,
    outlineColor: Color,
    arrowColor: Color,
    strokeWidth: Float,
    arrowPath: Path,
    headPath: Path
) {
    if (pts.size < 3) return
    arrowPath.reset()
    arrowPath.moveTo(pts.first().x, pts.first().y)
    for (i in 1 until pts.size) arrowPath.lineTo(pts[i].x, pts[i].y)

    drawPath(arrowPath, color = outlineColor, style = Stroke(width = strokeWidth + 6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(arrowPath, color = arrowColor, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))

    val end = pts.last()
    val prev = pts[pts.size - 2]
    val dx = end.x - prev.x
    val dy = end.y - prev.y
    val len = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
    val ux = dx / len
    val uy = dy / len
    val headLen = strokeWidth * 2.4f
    val wing = strokeWidth * 1.45f
    val left = Offset(end.x - ux * headLen - uy * wing, end.y - uy * headLen + ux * wing)
    val right = Offset(end.x - ux * headLen + uy * wing, end.y - uy * headLen - ux * wing)
    val tip = Offset(end.x + ux * (strokeWidth * 0.6f), end.y + uy * (strokeWidth * 0.6f))

    headPath.reset()
    headPath.moveTo(left.x, left.y)
    headPath.lineTo(tip.x, tip.y)
    headPath.lineTo(right.x, right.y)
    drawPath(headPath, color = outlineColor, style = Stroke(width = strokeWidth + 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(headPath, color = arrowColor, style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun faceNormal(face: Face): Vec3 = when (face) {
    Face.U -> Vec3(0f, 1f, 0f)
    Face.D -> Vec3(0f, -1f, 0f)
    Face.R -> Vec3(1f, 0f, 0f)
    Face.L -> Vec3(-1f, 0f, 0f)
    Face.F -> Vec3(0f, 0f, 1f)
    Face.B -> Vec3(0f, 0f, -1f)
}

private fun isInSlice(center: Vec3, face: Face): Boolean = when (face) {
    Face.R -> center.x > 0.5f
    Face.L -> center.x < -0.5f
    Face.U -> center.y > 0.5f
    Face.D -> center.y < -0.5f
    Face.F -> center.z > 0.5f
    Face.B -> center.z < -0.5f
}
