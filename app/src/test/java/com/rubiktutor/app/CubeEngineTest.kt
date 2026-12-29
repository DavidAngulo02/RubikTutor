// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app

import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.MoveOp
import com.rubiktutor.app.core.solver.BeginnerSolver
import com.rubiktutor.app.core.solver.CubeValidator
import com.rubiktutor.app.core.vision.CubePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CubeEngineTest {

    @Test
    fun faceTurnsAndInversesReturnToSolved() {
        val solved = CubeState.solved()
        for (op in MoveOp.FACE_MOVES) {
            assertEquals("Op ${op.notation} * inverse", solved, solved.apply(op).apply(op.inverse()))
            if (op.turns == 1) {
                assertEquals("Op ${op.notation}^4", solved, solved.applyAll(List(4) { op }))
            }
        }
        assertEquals("Z2^2", solved, solved.apply(MoveOp.Z2).apply(MoveOp.Z2))
    }

    @Test
    fun groupTheoryOrdersHold() {
        val solved = CubeState.solved()
        // (R U R' U')^6 == identity
        val sexy = listOf(MoveOp.R, MoveOp.U, MoveOp.R_PRIME, MoveOp.U_PRIME)
        assertEquals(solved, solved.applyAll(List(6) { sexy }.flatten()))

        // (R U)^105 == identity
        val ru = listOf(MoveOp.R, MoveOp.U)
        assertEquals(solved, solved.applyAll(List(105) { ru }.flatten()))

        // Sune^6 == identity
        val sune = listOf(MoveOp.R, MoveOp.U, MoveOp.R_PRIME, MoveOp.U, MoveOp.R, MoveOp.U2, MoveOp.R_PRIME)
        assertEquals(solved, solved.applyAll(List(6) { sune }.flatten()))

        // Niklas preserves bottom two layers and all U edges (cycles 3 corners, order 3)
        val niklas = listOf(
            MoveOp.U, MoveOp.R, MoveOp.U_PRIME, MoveOp.L_PRIME,
            MoveOp.U, MoveOp.R_PRIME, MoveOp.U_PRIME, MoveOp.L
        )
        assertEquals(solved, solved.applyAll(List(3) { niklas }.flatten()))
    }

    @Test
    fun validatorRejectsImpossibleStates() {
        val solved = CubeState.solved()
        assertTrue(CubeValidator.validate(solved).isValid)

        // Wrong color count
        val badCount = solved.withSticker(Face.U, 0, CubeColor.RED)
        assertFalse(CubeValidator.validate(badCount).isValid)

        // Single flipped edge (swap U7 with F1)
        val flippedEdge = solved
            .withSticker(Face.U, 7, CubeColor.GREEN)
            .withSticker(Face.F, 1, CubeColor.WHITE)
        val flipRes = CubeValidator.validate(flippedEdge)
        assertFalse(flipRes.isValid)
        assertTrue(flipRes.errors.any { it.contains("paridad", ignoreCase = true) })

        // Single twisted corner (U8=R, R0=F, F2=W)
        val twistedCorner = solved
            .withSticker(Face.U, 8, CubeColor.RED)
            .withSticker(Face.R, 0, CubeColor.GREEN)
            .withSticker(Face.F, 2, CubeColor.WHITE)
        val twistRes = CubeValidator.validate(twistedCorner)
        assertFalse(twistRes.isValid)
        assertTrue(twistRes.errors.any { it.contains("paridad", ignoreCase = true) })
    }

    @Test
    fun beginnerSolverSolves250RandomScrambles() {
        val solver = BeginnerSolver()
        var maxMoves = 0
        var totalMoves = 0
        for (seed in 1L..250L) {
            val (scrambled, _) = CubeState.scrambled(seed, moveCount = 25)
            val validation = CubeValidator.validate(scrambled)
            assertTrue("Seed $seed should be valid: ${validation.errors}", validation.isValid)

            val steps = solver.solve(scrambled)
            if (!scrambled.isSolved()) {
                assertTrue("Seed $seed should produce steps", steps.isNotEmpty())
                // Verify chain continuity
                var cur = scrambled
                for (s in steps) {
                    assertEquals("Step ${s.index} cubeBefore mismatch (seed $seed)", cur, s.cubeBefore)
                    assertEquals("Step ${s.index} cubeAfter mismatch (seed $seed)", cur.apply(s.op), s.cubeAfter)
                    assertTrue("Quick reason non-empty", s.quickReason.isNotBlank())
                    assertTrue("Detailed reason non-empty", s.detailedReason.isNotBlank())
                    cur = s.cubeAfter
                }
                assertTrue("Seed $seed must end solved! Got: $cur", cur.isSolved())
                maxMoves = maxOf(maxMoves, steps.size)
                totalMoves += steps.size
            }
        }
        println("Solved 250 random scrambles! Avg steps: ${totalMoves / 250.0}, Max steps: $maxMoves")
    }

    @Test
    fun beginnerSolverHandlesSolvedCube() {
        val solver = BeginnerSolver()
        assertTrue(solver.solve(CubeState.solved()).isEmpty())
    }

    @Test
    fun beginnerSolverHandlesSingleMoveScrambles() {
        val solver = BeginnerSolver()
        val solved = CubeState.solved()
        for (op in MoveOp.FACE_MOVES) {
            val state = solved.apply(op)
            val steps = solver.solve(state)
            assertTrue("Single move ${op.notation} must end solved", steps.last().cubeAfter.isSolved())
        }
    }

    @Test
    fun reorientToStandardCentersNormalizesRigidRotations() {
        val (scrambled, _) = CubeState.scrambled(seed = 99L, moveCount = 15)
        val rotated = scrambled.rotateWholeY().rotateWholeX()
        val validation = CubeValidator.validate(rotated)
        assertTrue("Rigidly rotated cube must validate: ${validation.errors}", validation.isValid)
        val normalized = validation.reorientedCube
        assertTrue("Reoriented cube must not be null", normalized != null)
        assertEquals(CubeColor.WHITE, normalized!!.center(Face.U))
        assertEquals(CubeColor.GREEN, normalized.center(Face.F))
        assertEquals(CubeColor.RED, normalized.center(Face.R))
        val steps = BeginnerSolver().solve(rotated)
        assertTrue("Solver must solve rigidly rotated cube", steps.last().cubeAfter.isSolved())
    }

    @Test
    fun sequenceDisplayUsesActualExecutedMoves() {
        val solver = BeginnerSolver()
        val (scrambled, _) = CubeState.scrambled(seed = 77L, moveCount = 22)
        val steps = solver.solve(scrambled)
        val middleInsertSteps = steps.filter {
            it.sequenceTotal == 8 && it.sequenceDisplay != null
        }
        assertTrue("Expected at least one 8-move sequence in test scramble", middleInsertSteps.isNotEmpty())
        for (step in middleInsertSteps) {
            val cleanTokens = step.sequenceDisplay!!.replace("·", " ").trim().split(Regex("\\s+"))
            val expectedToken = cleanTokens[step.sequenceIndex - 1]
            assertEquals(
                "Step ${step.index} (${step.algorithmName}) sequenceDisplay must match real move notation",
                expectedToken,
                step.op.notation
            )
        }
    }

    @Test
    fun serializationRoundTripPreservesState() {
        val (scrambled, _) = CubeState.scrambled(seed = 123L, moveCount = 20)
        val encoded = scrambled.serialize()
        assertEquals(54, encoded.length)
        assertEquals(scrambled, CubeState.deserialize(encoded))
    }

    @Test
    fun cubeColorPaletteAndContrastProperties() {
        // Pastel ARGB checks
        assertEquals(0xFFF8F6F2, CubeColor.WHITE.argb(CubePalette.PASTEL))
        assertEquals(0xFFEE8692, CubeColor.RED.argb(CubePalette.PASTEL))
        assertEquals(0xFF86D6A6, CubeColor.GREEN.argb(CubePalette.PASTEL))
        assertEquals(0xFFF4E88A, CubeColor.YELLOW.argb(CubePalette.PASTEL))
        assertEquals(0xFFF5AA7E, CubeColor.ORANGE.argb(CubePalette.PASTEL))
        assertEquals(0xFF80B4EA, CubeColor.BLUE.argb(CubePalette.PASTEL))

        // In pastel palette, every color has high luminance and must use dark slate text for WCAG AAA contrast
        for (color in CubeColor.entries) {
            assertEquals("Pastel text for $color must be dark slate", 0xFF0F172A, color.textArgb(CubePalette.PASTEL))
        }

        // In solid palette, white and yellow use dark text; green uses dark green; red, orange and blue use white
        assertEquals(0xFF0F172A, CubeColor.WHITE.textArgb(CubePalette.SOLID))
        assertEquals(0xFF0F172A, CubeColor.YELLOW.textArgb(CubePalette.SOLID))
        assertEquals(0xFF052E16, CubeColor.GREEN.textArgb(CubePalette.SOLID))
        assertEquals(0xFFFFFFFF, CubeColor.RED.textArgb(CubePalette.SOLID))
        assertEquals(0xFFFFFFFF, CubeColor.ORANGE.textArgb(CubePalette.SOLID))
        assertEquals(0xFFFFFFFF, CubeColor.BLUE.textArgb(CubePalette.SOLID))
    }
}
