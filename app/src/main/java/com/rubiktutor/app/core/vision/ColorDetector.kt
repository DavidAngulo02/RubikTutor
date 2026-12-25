// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.core.vision

import android.graphics.Bitmap
import android.graphics.Color
import androidx.camera.core.ImageProxy
import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.StickerRef

/**
 * Android sampling adapter (supports zero-copy YUV_420_888 [ImageProxy] from CameraX ImageAnalysis
 * as well as [Bitmap] fallback), delegating color math to pure-Kotlin [ColorClassifier].
 */
object ColorDetector {

    /**
     * Samples the centered 3x3 grid directly from a CameraX YUV_420_888 [ImageProxy] matching
     * a PreviewView configured with FILL_CENTER at size [viewWidth] x [viewHeight].
     * Runs safely on a background executor with zero full-frame Bitmap allocations.
     */
    fun sampleImageProxy(
        image: ImageProxy,
        viewWidth: Int,
        viewHeight: Int,
        face: Face,
        palette: CubePalette = CubePalette.AUTO,
        gridFraction: Float = 0.68f
    ): SampledFace? {
        if (viewWidth <= 0 || viewHeight <= 0 || image.planes.size < 3) return null
        val imgW = image.width
        val imgH = image.height
        val rot = ((image.imageInfo.rotationDegrees % 360) + 360) % 360
        val upW = if (rot == 90 || rot == 270) imgH else imgW
        val upH = if (rot == 90 || rot == 270) imgW else imgH

        // Match PreviewView FILL_CENTER scaling and crop
        val scale = maxOf(viewWidth.toFloat() / upW.toFloat(), viewHeight.toFloat() / upH.toFloat())
        val visW = viewWidth / scale
        val visH = viewHeight / scale
        val cropX = (upW - visW) / 2f
        val cropY = (upH - visH) / 2f

        val gridSizeView = minOf(viewWidth, viewHeight) * gridFraction
        val startXView = (viewWidth - gridSizeView) / 2f
        val startYView = (viewHeight - gridSizeView) / 2f
        val cellView = gridSizeView / 3f
        val halfPatchImg = (cellView * 0.16f / scale).toInt().coerceAtLeast(2)

        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        val uRowStride = uPlane.rowStride
        val uPixStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixStride = vPlane.pixelStride

        val labs = mutableListOf<LabColor>()
        val rgbs = mutableListOf<Int>()
        val colors = mutableListOf<CubeColor>()
        val samples = ArrayList<RgbColor>(81)

        fun readRgb(rxRaw: Int, ryRaw: Int): RgbColor {
            val rx = rxRaw.coerceIn(0, imgW - 1)
            val ry = ryRaw.coerceIn(0, imgH - 1)
            val yIdx = ry * yRowStride + rx * yPixStride
            val uvX = rx / 2
            val uvY = ry / 2
            val uIdx = uvY * uRowStride + uvX * uPixStride
            val vIdx = uvY * vRowStride + uvX * vPixStride
            if (yIdx !in 0 until yBuf.limit() ||
                uIdx !in 0 until uBuf.limit() ||
                vIdx !in 0 until vBuf.limit()
            ) {
                return RgbColor(128, 128, 128)
            }
            val yv = yBuf.get(yIdx).toInt() and 0xFF
            val uv = (uBuf.get(uIdx).toInt() and 0xFF) - 128
            val vv = (vBuf.get(vIdx).toInt() and 0xFF) - 128
            val r = (yv + 1.402f * vv).toInt().coerceIn(0, 255)
            val g = (yv - 0.344136f * uv - 0.714136f * vv).toInt().coerceIn(0, 255)
            val b = (yv + 1.772f * uv).toInt().coerceIn(0, 255)
            return RgbColor(r, g, b)
        }

        for (row in 0..2) {
            for (col in 0..2) {
                val vx = startXView + (col + 0.5f) * cellView
                val vy = startYView + (row + 0.5f) * cellView
                val ux = cropX + vx / scale
                val uy = cropY + vy / scale
                val rxCenter: Int
                val ryCenter: Int
                when (rot) {
                    90 -> {
                        rxCenter = uy.toInt()
                        ryCenter = (imgH - 1 - ux).toInt()
                    }
                    180 -> {
                        rxCenter = (imgW - 1 - ux).toInt()
                        ryCenter = (imgH - 1 - uy).toInt()
                    }
                    270 -> {
                        rxCenter = (imgW - 1 - uy).toInt()
                        ryCenter = ux.toInt()
                    }
                    else -> {
                        rxCenter = ux.toInt()
                        ryCenter = uy.toInt()
                    }
                }

                samples.clear()
                val step = maxOf(1, (halfPatchImg * 2) / 6)
                var dy = -halfPatchImg
                while (dy <= halfPatchImg) {
                    var dx = -halfPatchImg
                    while (dx <= halfPatchImg) {
                        samples.add(readRgb(rxCenter + dx, ryCenter + dy))
                        dx += step
                    }
                    dy += step
                }

                val avg = ColorClassifier.trimmedMeanRgb(samples)
                val lab = ColorClassifier.rgbToLab(avg.r, avg.g, avg.b)
                labs.add(lab)
                rgbs.add(Color.rgb(avg.r, avg.g, avg.b))
                colors.add(ColorClassifier.classifyInitial(avg.r, avg.g, avg.b, lab, palette))
            }
        }

        return SampledFace(face, labs, colors, rgbs)
    }

    fun sampleGrid(
        bitmap: Bitmap,
        face: Face,
        palette: CubePalette = CubePalette.AUTO,
        gridFraction: Float = 0.68f,
        verticalOffsetFraction: Float = 0f
    ): SampledFace {
        val w = bitmap.width
        val h = bitmap.height
        val gridSize = (minOf(w, h) * gridFraction).toInt().coerceAtLeast(9)
        val startX = (w - gridSize) / 2
        val startY = ((h - gridSize) / 2 + (h * verticalOffsetFraction).toInt())
            .coerceIn(0, (h - gridSize).coerceAtLeast(0))
        val cellSize = gridSize / 3f

        val labs = mutableListOf<LabColor>()
        val rgbs = mutableListOf<Int>()
        val colors = mutableListOf<CubeColor>()

        for (row in 0..2) {
            for (col in 0..2) {
                val cx = startX + ((col + 0.5f) * cellSize).toInt()
                val cy = startY + ((row + 0.5f) * cellSize).toInt()
                val halfPatch = (cellSize * 0.16f).toInt().coerceAtLeast(2)
                val avg = sampleTrimmedRgb(bitmap, cx, cy, halfPatch)
                val lab = ColorClassifier.rgbToLab(avg.r, avg.g, avg.b)
                labs.add(lab)
                rgbs.add(Color.rgb(avg.r, avg.g, avg.b))
                colors.add(ColorClassifier.classifyInitial(avg.r, avg.g, avg.b, lab, palette))
            }
        }

        return SampledFace(face, labs, colors, rgbs)
    }

    fun reclassifyAllWithCenters(
        sampledFaces: Map<Face, SampledFace>,
        currentColors: Map<Face, List<CubeColor>> = emptyMap(),
        manualOverrides: Set<StickerRef> = emptySet(),
        palette: CubePalette = CubePalette.AUTO,
        balanced: Boolean = true
    ): Map<Face, List<CubeColor>> = ColorClassifier.reclassifyAllWithCenters(
        sampledFaces = sampledFaces,
        currentColors = currentColors,
        manualOverrides = manualOverrides,
        palette = palette,
        balanced = balanced
    )

    private fun sampleTrimmedRgb(
        bitmap: Bitmap,
        cx: Int,
        cy: Int,
        halfPatch: Int
    ): RgbColor {
        val minX = (cx - halfPatch).coerceIn(0, bitmap.width - 1)
        val maxX = (cx + halfPatch).coerceIn(0, bitmap.width - 1)
        val minY = (cy - halfPatch).coerceIn(0, bitmap.height - 1)
        val maxY = (cy + halfPatch).coerceIn(0, bitmap.height - 1)
        val step = maxOf(1, (maxX - minX) / 8)

        val samples = mutableListOf<RgbColor>()
        var y = minY
        while (y <= maxY) {
            var x = minX
            while (x <= maxX) {
                val p = bitmap.getPixel(x, y)
                samples.add(RgbColor(Color.red(p), Color.green(p), Color.blue(p)))
                x += step
            }
            y += step
        }
        return ColorClassifier.trimmedMeanRgb(samples)
    }
}
