// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app

import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.StickerRef
import com.rubiktutor.app.core.vision.ColorClassifier
import com.rubiktutor.app.core.vision.CubePalette
import com.rubiktutor.app.core.vision.RgbColor
import com.rubiktutor.app.core.vision.SampledFace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorDetectorTest {

    @Test
    fun classifyInitialIdentifiesAllSixStandardColors() {
        assertEquals(CubeColor.WHITE, ColorClassifier.classifyInitial(244, 245, 248))
        assertEquals(CubeColor.YELLOW, ColorClassifier.classifyInitial(242, 208, 25))
        assertEquals(CubeColor.RED, ColorClassifier.classifyInitial(205, 30, 35))
        assertEquals(CubeColor.ORANGE, ColorClassifier.classifyInitial(242, 118, 28))
        assertEquals(CubeColor.GREEN, ColorClassifier.classifyInitial(22, 172, 74))
        assertEquals(CubeColor.BLUE, ColorClassifier.classifyInitial(26, 92, 212))
    }

    @Test
    fun classifyInitialHandlesShadowedWhite() {
        // White under dim/shadowed indoor light
        assertEquals(CubeColor.WHITE, ColorClassifier.classifyInitial(105, 102, 98))
    }

    @Test
    fun trimmedMeanIgnoresSpecularGlareAndDarkBezel() {
        val samples = mutableListOf<RgbColor>()
        // 7 true red pixels
        repeat(7) { samples.add(RgbColor(200, 30, 30)) }
        // 1 black bezel shadow outlier
        samples.add(RgbColor(10, 5, 5))
        // 1 white flash glare outlier
        samples.add(RgbColor(255, 255, 255))

        val mean = ColorClassifier.trimmedMeanRgb(samples)
        assertEquals(200, mean.r)
        assertEquals(30, mean.g)
        assertEquals(30, mean.b)
    }

    @Test
    fun reclassifyWithCentersAdaptsToWarmLightingAndPreservesOverrides() {
        // Simulate warm tungsten bulb shifting every sticker warmer + darker
        val warmLabs = mapOf(
            CubeColor.WHITE to ColorClassifier.rgbToLab(192, 182, 158),
            CubeColor.YELLOW to ColorClassifier.rgbToLab(205, 170, 36),
            CubeColor.RED to ColorClassifier.rgbToLab(178, 42, 34),
            CubeColor.ORANGE to ColorClassifier.rgbToLab(212, 108, 36),
            CubeColor.GREEN to ColorClassifier.rgbToLab(32, 146, 62),
            CubeColor.BLUE to ColorClassifier.rgbToLab(38, 78, 172)
        )

        val sampled = Face.entries.associateWith { face ->
            val centerCol = CubeColor.fromFace(face)
            val labs = MutableList(9) { warmLabs.getValue(centerCol) }
            // Put a shadowed white sticker at index 0 of face F
            if (face == Face.F) {
                labs[0] = ColorClassifier.rgbToLab(130, 122, 106)
            }
            SampledFace(
                face = face,
                labSamples = labs,
                detectedColors = List(9) { centerCol },
                rgbPreviews = List(9) { 0 }
            )
        }

        // User manually overrode F[1] to BLUE
        val overrideRef = StickerRef(Face.F, 1)
        val currentF = List(9) { idx -> if (idx == 1) CubeColor.BLUE else CubeColor.GREEN }
        val result = ColorClassifier.reclassifyAllWithCenters(
            sampledFaces = sampled,
            currentColors = mapOf(Face.F to currentF),
            manualOverrides = setOf(overrideRef),
            balanced = false
        )

        assertEquals("Shadowed warm white should match WHITE", CubeColor.WHITE, result.getValue(Face.F)[0])
        assertEquals("Manual override at F[1] must be preserved", CubeColor.BLUE, result.getValue(Face.F)[1])
        assertTrue(result.getValue(Face.U).all { it == CubeColor.WHITE })
        assertTrue(result.getValue(Face.R).all { it == CubeColor.RED })
        assertTrue(result.getValue(Face.L).all { it == CubeColor.ORANGE })
    }

    @Test
    fun pastelCubeColorsDetectedInAutoAndPastelMode() {
        // Real-world macaron/pastel Rubik colors (low saturation!)
        assertEquals(CubeColor.WHITE, ColorClassifier.classifyInitial(244, 242, 238, palette = CubePalette.PASTEL))
        assertEquals(CubeColor.YELLOW, ColorClassifier.classifyInitial(244, 232, 138, palette = CubePalette.PASTEL))
        assertEquals(CubeColor.RED, ColorClassifier.classifyInitial(232, 128, 138, palette = CubePalette.PASTEL))
        assertEquals(CubeColor.ORANGE, ColorClassifier.classifyInitial(245, 168, 124, palette = CubePalette.PASTEL))
        assertEquals(CubeColor.GREEN, ColorClassifier.classifyInitial(138, 214, 168, palette = CubePalette.PASTEL))
        assertEquals(CubeColor.BLUE, ColorClassifier.classifyInitial(128, 178, 232, palette = CubePalette.PASTEL))

        // AUTO mode must NOT collapse low-saturation pastel stickers into WHITE
        assertEquals(CubeColor.GREEN, ColorClassifier.classifyInitial(138, 214, 168, palette = CubePalette.AUTO))
        assertEquals(CubeColor.BLUE, ColorClassifier.classifyInitial(128, 178, 232, palette = CubePalette.AUTO))
        assertEquals(CubeColor.RED, ColorClassifier.classifyInitial(232, 128, 138, palette = CubePalette.AUTO))
        assertEquals(CubeColor.YELLOW, ColorClassifier.classifyInitial(244, 232, 138, palette = CubePalette.AUTO))
    }

    @Test
    fun balancedAssignmentGuaranteesNinePerColorOnPastelCubeWithAmbiguousStickers() {
        // Pastel centers shifted slightly warm by indoor light
        val pastelCenterLabs = mapOf(
            CubeColor.WHITE to ColorClassifier.rgbToLab(232, 228, 220),
            CubeColor.YELLOW to ColorClassifier.rgbToLab(232, 220, 126),
            CubeColor.RED to ColorClassifier.rgbToLab(222, 118, 130),
            CubeColor.ORANGE to ColorClassifier.rgbToLab(234, 158, 114),
            CubeColor.GREEN to ColorClassifier.rgbToLab(128, 204, 158),
            CubeColor.BLUE to ColorClassifier.rgbToLab(118, 168, 220)
        )

        val sampled = Face.entries.associateWith { face ->
            val centerCol = CubeColor.fromFace(face)
            val labs = MutableList(9) { pastelCenterLabs.getValue(centerCol) }
            // Nudge two orange stickers slightly reddish to simulate glare / warm angle
            if (face == Face.L) {
                labs[0] = ColorClassifier.rgbToLab(226, 136, 118)
                labs[2] = ColorClassifier.rgbToLab(226, 134, 120)
            }
            SampledFace(
                face = face,
                labSamples = labs,
                detectedColors = List(9) { centerCol },
                rgbPreviews = List(9) { 0 }
            )
        }

        assertTrue(ColorClassifier.detectIsPastelFromCenters(sampled))

        val assigned = ColorClassifier.reclassifyAllWithCenters(
            sampledFaces = sampled,
            palette = CubePalette.AUTO,
            balanced = true
        )

        // Must assign EXACTLY 9 stickers of every color across the whole cube
        val counts = CubeColor.entries.associateWith { 0 }.toMutableMap()
        assigned.values.flatten().forEach { counts[it] = (counts[it] ?: 0) + 1 }
        for (color in CubeColor.entries) {
            assertEquals("Expected 9 stickers of ${color.displayName}", 9, counts[color])
        }
    }
}
