// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.core.vision

import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.StickerRef
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sqrt

enum class CubePalette(val labelEs: String) {
    AUTO("Auto"),
    SOLID("Sólido"),
    PASTEL("Pastel")
}

data class RgbColor(val r: Int, val g: Int, val b: Int) {
    val luminance: Int get() = (299 * r + 587 * g + 114 * b) / 1000
}

data class LabColor(val l: Double, val a: Double, val b: Double) {
    val chroma: Double get() = sqrt(a * a + b * b)
    val hueRad: Double get() = atan2(b, a)

    fun distanceTo(other: LabColor): Double {
        val dl = l - other.l
        val da = a - other.a
        val db = b - other.b
        return sqrt(dl * dl + da * da + db * db)
    }

    /**
     * Weighted perceptual distance tuned for Rubik stickers across both solid and pastel sets:
     * down-weights luminance (L*) so shadows do not flip colors, and compares chroma/hue carefully
     * so low-chroma pastel colors remain separated from white and from neighboring hues (red/orange, mint/sky).
     */
    fun weightedDistanceTo(other: LabColor, isPastelMode: Boolean = false): Double {
        val dl = (l - other.l) * (if (isPastelMode) 0.40 else 0.42)
        val chromaWeight = if (isPastelMode) 1.65 else 1.25
        val da = (a - other.a) * chromaWeight
        val db = (b - other.b) * chromaWeight

        var base = sqrt(dl * dl + da * da + db * db)

        // Add subtle hue-angle penalty when both stickers carry meaningful color (helps pastel red/orange & mint/sky)
        val minChroma = minOf(chroma, other.chroma)
        val hueThreshold = if (isPastelMode) 8.0 else 14.0
        if (minChroma > hueThreshold) {
            var dHue = abs(hueRad - other.hueRad)
            if (dHue > PI) dHue = 2.0 * PI - dHue
            // Convert angle difference into perceptual penalty scaled by chroma strength
            val hueWeight = if (isPastelMode) 28.0 else 18.0
            base += hueWeight * (1.0 - cos(dHue))
        }
        return base
    }
}

data class SampledFace(
    val face: Face,
    val labSamples: List<LabColor>,
    val detectedColors: List<CubeColor>,
    val rgbPreviews: List<Int>
)

/**
 * Pure-Kotlin color math and classification logic (no Android SDK imports, fully JVM-testable).
 * Supports both classic solid/stickerless cubes and low-saturation pastel/macaron cubes.
 */
object ColorClassifier {

    /** Classic vibrant / solid Rubik references under neutral-warm indoor lighting. */
    private val solidRefs: Map<CubeColor, LabColor> = mapOf(
        CubeColor.WHITE to rgbToLab(240, 240, 236),
        CubeColor.YELLOW to rgbToLab(235, 200, 28),
        CubeColor.RED to rgbToLab(196, 36, 40),
        CubeColor.ORANGE to rgbToLab(234, 114, 30),
        CubeColor.GREEN to rgbToLab(28, 162, 74),
        CubeColor.BLUE to rgbToLab(32, 88, 198)
    )

    /** Pastel / macaron Rubik references (lower saturation, higher luminance). */
    private val pastelRefs: Map<CubeColor, LabColor> = mapOf(
        CubeColor.WHITE to rgbToLab(244, 242, 238),
        CubeColor.YELLOW to rgbToLab(244, 232, 138),   // butter / cream yellow
        CubeColor.RED to rgbToLab(232, 128, 138),      // rose / salmon pink-red
        CubeColor.ORANGE to rgbToLab(245, 168, 124),   // peach orange
        CubeColor.GREEN to rgbToLab(138, 214, 168),    // mint green
        CubeColor.BLUE to rgbToLab(128, 178, 232)      // sky blue
    )

    fun trimmedMeanRgb(samples: List<RgbColor>): RgbColor {
        if (samples.isEmpty()) return RgbColor(128, 128, 128)
        val sorted = samples.sortedBy { it.luminance }
        val from = (sorted.size * 0.20).toInt()
        val to = (sorted.size * 0.80).toInt().coerceAtLeast(from + 1)
        var sr = 0L; var sg = 0L; var sb = 0L
        var count = 0
        for (i in from until to) {
            sr += sorted[i].r
            sg += sorted[i].g
            sb += sorted[i].b
            count++
        }
        return RgbColor((sr / count).toInt(), (sg / count).toInt(), (sb / count).toInt())
    }

    /**
     * Quick single-sticker classification used during live camera preview and before all 6 centers
     * are available. Automatically respects [palette] (SOLID, PASTEL, or AUTO).
     */
    fun classifyInitial(
        r: Int,
        g: Int,
        b: Int,
        lab: LabColor = rgbToLab(r, g, b),
        palette: CubePalette = CubePalette.AUTO
    ): CubeColor {
        val (hue, sat, valB) = rgbToHsv(r, g, b)

        if (palette == CubePalette.PASTEL) {
            // Only very neutral tones count as white so mint/sky/butter/peach/rose stay chromatic
            if (sat < 0.14f && lab.chroma < 10.5 && valB > 0.30f) {
                return CubeColor.WHITE
            }
            return nearestColor(lab, pastelRefs, isPastelMode = true)
        }

        if (palette == CubePalette.SOLID) {
            if ((sat < 0.28f && valB > 0.25f) || (lab.chroma < 15.0 && valB > 0.22f)) {
                return CubeColor.WHITE
            }
            return classifyByHueAndRefs(hue, sat, lab, solidRefs, isPastelMode = false)
        }

        // AUTO: catch pastel tones cleanly instead of blindly turning everything under sat 0.30 into WHITE
        if (sat < 0.14f && lab.chroma < 11.0 && valB > 0.28f) {
            return CubeColor.WHITE
        }
        if (sat in 0.14f..0.42f && valB > 0.45f) {
            // Ambiguous low-saturation bright zone: compare against both pastel and solid references
            val dPastel = minDistance(lab, pastelRefs, isPastelMode = true)
            val dSolid = minDistance(lab, solidRefs, isPastelMode = false)
            if (dPastel.second < dSolid.second) {
                return dPastel.first
            }
        }
        if (sat < 0.26f && lab.chroma < 14.5 && valB > 0.25f) {
            return CubeColor.WHITE
        }
        return classifyByHueAndRefs(hue, sat, lab, solidRefs, isPastelMode = false)
    }

    private fun classifyByHueAndRefs(
        hue: Float,
        sat: Float,
        lab: LabColor,
        refs: Map<CubeColor, LabColor>,
        isPastelMode: Boolean
    ): CubeColor {
        if (sat >= 0.28f) {
            return when {
                hue in 75f..170f -> CubeColor.GREEN
                hue in 180f..275f -> CubeColor.BLUE
                hue in 42f..74f -> CubeColor.YELLOW
                hue in 15f..41f -> CubeColor.ORANGE
                hue >= 330f || hue < 15f -> {
                    val dRed = lab.weightedDistanceTo(refs.getValue(CubeColor.RED), isPastelMode)
                    val dOrg = lab.weightedDistanceTo(refs.getValue(CubeColor.ORANGE), isPastelMode)
                    if (dRed <= dOrg) CubeColor.RED else CubeColor.ORANGE
                }
                else -> nearestColor(lab, refs, isPastelMode)
            }
        }
        return nearestColor(lab, refs, isPastelMode)
    }

    /**
     * Automatically detects whether the scanned 6 center stickers come from a pastel cube
     * (low average chroma across the 5 non-white centers).
     */
    fun detectIsPastelFromCenters(sampledFaces: Map<Face, SampledFace>): Boolean {
        val chromas = Face.entries
            .filter { it != Face.U }
            .mapNotNull { sampledFaces[it]?.labSamples?.getOrNull(4)?.chroma }
        if (chromas.size < 5) return false
        return chromas.average() < 46.0
    }

    /**
     * Reclassifies all scanned stickers using the 6 captured center stickers (index 4)
     * as lighting- and palette-adapted references, preserving any [manualOverrides].
     *
     * When [balanced] is true and all 6 faces are scanned, runs an EXACT minimum-cost
     * global assignment (Kuhn-Munkres / Hungarian algorithm) guaranteeing 9 stickers per color
     * (1 fixed center + 8 movable stickers, minus any manual overrides).
     */
    fun reclassifyAllWithCenters(
        sampledFaces: Map<Face, SampledFace>,
        currentColors: Map<Face, List<CubeColor>> = emptyMap(),
        manualOverrides: Set<StickerRef> = emptySet(),
        palette: CubePalette = CubePalette.AUTO,
        balanced: Boolean = true
    ): Map<Face, List<CubeColor>> {
        val isPastel = when (palette) {
            CubePalette.PASTEL -> true
            CubePalette.SOLID -> false
            CubePalette.AUTO -> detectIsPastelFromCenters(sampledFaces)
        }

        if (sampledFaces.size < 6) {
            return sampledFaces.mapValues { (f, sf) ->
                val cur = currentColors[f]
                sf.detectedColors.mapIndexed { idx, detected ->
                    if (idx == 4) CubeColor.fromFace(f)
                    else if (StickerRef(f, idx) in manualOverrides && cur != null) cur[idx]
                    else detected
                }
            }
        }

        val calibratedRefs = mutableMapOf<CubeColor, LabColor>()
        for (face in Face.entries) {
            val sf = sampledFaces[face] ?: continue
            calibratedRefs[CubeColor.fromFace(face)] = sf.labSamples[4]
        }

        if (!balanced) {
            return sampledFaces.mapValues { (face, sf) ->
                val cur = currentColors[face]
                sf.labSamples.mapIndexed { idx, lab ->
                    when {
                        idx == 4 -> CubeColor.fromFace(face)
                        StickerRef(face, idx) in manualOverrides && cur != null -> cur[idx]
                        else -> nearestColor(lab, calibratedRefs, isPastel)
                    }
                }
            }
        }

        // Build per-color remaining quotas (8 movable stickers per color minus valid manual overrides)
        val remainingQuota = CubeColor.entries.associateWith { 8 }.toMutableMap()
        val fixedResult = mutableMapOf<Face, MutableList<CubeColor>>()
        val assignable = mutableListOf<Pair<StickerRef, LabColor>>()

        for (face in Face.entries) {
            val sf = sampledFaces.getValue(face)
            val cur = currentColors[face]
            val out = MutableList(9) { CubeColor.fromFace(face) }
            for (idx in 0..8) {
                if (idx == 4) {
                    out[idx] = CubeColor.fromFace(face)
                } else {
                    val ref = StickerRef(face, idx)
                    if (ref in manualOverrides && cur != null) {
                        val locked = cur[idx]
                        out[idx] = locked
                        remainingQuota[locked] = (remainingQuota[locked] ?: 0) - 1
                    } else {
                        assignable.add(ref to sf.labSamples[idx])
                    }
                }
            }
            fixedResult[face] = out
        }

        // Expand exact color slots matching remaining quotas (falls back to greedy if user over-locked a color > 8)
        val canBalanceExactly = remainingQuota.values.all { it >= 0 } &&
            remainingQuota.values.sum() == assignable.size

        if (!canBalanceExactly || assignable.isEmpty()) {
            for ((ref, lab) in assignable) {
                fixedResult.getValue(ref.face)[ref.index] = nearestColor(lab, calibratedRefs, isPastel)
            }
            return fixedResult
        }

        // Optional light per-face white balance softening: nudge each sticker slightly toward global center contrast
        val colorSlots = mutableListOf<CubeColor>()
        for (color in CubeColor.entries) {
            repeat(remainingQuota.getValue(color)) { colorSlots.add(color) }
        }

        val n = assignable.size // <= 48
        val cost = Array(n) { r ->
            val lab = assignable[r].second
            DoubleArray(n) { c ->
                val targetColor = colorSlots[c]
                lab.weightedDistanceTo(calibratedRefs.getValue(targetColor), isPastel)
            }
        }

        val assignment = hungarianMinCost(cost)
        for (r in 0 until n) {
            val ref = assignable[r].first
            val assignedSlot = assignment[r]
            fixedResult.getValue(ref.face)[ref.index] = colorSlots[assignedSlot]
        }
        return fixedResult
    }

    /**
     * Exact Kuhn-Munkres (Hungarian) algorithm for square n x n cost matrix.
     * Runs in O(n^3); for n = 48 that is < 1 ms on Android/JVM.
     * Returns array `ans` where row `i` is matched to column `ans[i]`.
     */
    internal fun hungarianMinCost(cost: Array<DoubleArray>): IntArray {
        val n = cost.size
        val u = DoubleArray(n + 1)
        val v = DoubleArray(n + 1)
        val p = IntArray(n + 1)
        val way = IntArray(n + 1)

        for (i in 1..n) {
            p[0] = i
            var j0 = 0
            val minv = DoubleArray(n + 1) { Double.POSITIVE_INFINITY }
            val used = BooleanArray(n + 1)
            do {
                used[j0] = true
                val i0 = p[j0]
                var delta = Double.POSITIVE_INFINITY
                var j1 = 0
                for (j in 1..n) {
                    if (!used[j]) {
                        val cur = cost[i0 - 1][j - 1] - u[i0] - v[j]
                        if (cur < minv[j]) {
                            minv[j] = cur
                            way[j] = j0
                        }
                        if (minv[j] < delta) {
                            delta = minv[j]
                            j1 = j
                        }
                    }
                }
                for (j in 0..n) {
                    if (used[j]) {
                        u[p[j]] += delta
                        v[j] -= delta
                    } else {
                        minv[j] -= delta
                    }
                }
                j0 = j1
            } while (p[j0] != 0)

            do {
                val j1 = way[j0]
                p[j0] = p[j1]
                j0 = j1
            } while (j0 != 0)
        }

        val ans = IntArray(n)
        for (j in 1..n) {
            if (p[j] > 0) ans[p[j] - 1] = j - 1
        }
        return ans
    }

    private fun minDistance(
        lab: LabColor,
        refs: Map<CubeColor, LabColor>,
        isPastelMode: Boolean
    ): Pair<CubeColor, Double> {
        var best = CubeColor.WHITE
        var bestDist = Double.MAX_VALUE
        for ((color, refLab) in refs) {
            val d = lab.weightedDistanceTo(refLab, isPastelMode)
            if (d < bestDist) {
                bestDist = d
                best = color
            }
        }
        return best to bestDist
    }

    private fun nearestColor(
        lab: LabColor,
        refs: Map<CubeColor, LabColor>,
        isPastelMode: Boolean
    ): CubeColor = minDistance(lab, refs, isPastelMode).first

    fun rgbToHsv(r: Int, g: Int, b: Int): Triple<Float, Float, Float> {
        val rf = r.coerceIn(0, 255) / 255f
        val gf = g.coerceIn(0, 255) / 255f
        val bf = b.coerceIn(0, 255) / 255f
        val max = maxOf(rf, gf, bf)
        val min = minOf(rf, gf, bf)
        val delta = max - min

        val hue = when {
            delta < 1e-6f -> 0f
            max == rf -> 60f * (((gf - bf) / delta) % 6f)
            max == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val sat = if (max < 1e-6f) 0f else delta / max
        return Triple(hue, sat, max)
    }

    fun rgbToLab(r: Int, g: Int, b: Int): LabColor {
        fun lin(c: Int): Double {
            val v = c.coerceIn(0, 255) / 255.0
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        val rl = lin(r)
        val gl = lin(g)
        val bl = lin(b)

        val x = (rl * 0.4124 + gl * 0.3576 + bl * 0.1805) / 0.95047
        val y = (rl * 0.2126 + gl * 0.7152 + bl * 0.0722) / 1.00000
        val z = (rl * 0.0193 + gl * 0.1192 + bl * 0.9505) / 1.08883

        fun f(t: Double): Double =
            if (t > 0.008856) cbrt(t) else (7.787 * t) + (16.0 / 116.0)

        val fx = f(x)
        val fy = f(y)
        val fz = f(z)

        return LabColor(
            l = (116.0 * fy) - 16.0,
            a = 500.0 * (fx - fy),
            b = 200.0 * (fy - fz)
        )
    }

    fun labDistanceApprox(c1: CubeColor, c2: CubeColor): Double {
        val l1 = solidRefs[c1] ?: return 0.0
        val l2 = solidRefs[c2] ?: return 0.0
        return abs(l1.weightedDistanceTo(l2))
    }
}
