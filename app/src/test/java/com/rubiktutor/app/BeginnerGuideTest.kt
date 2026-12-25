// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app

import com.rubiktutor.app.core.model.BeginnerGuide
import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.HandSlot
import com.rubiktutor.app.core.model.MoveOp
import com.rubiktutor.app.core.model.SolveStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BeginnerGuideTest {

    @Test
    fun handSlotsMapRelativeToViewingFront() {
        // When looking at Red (R), Red is FRONT, Blue (B) is RIGHT, Green (F) is LEFT, Orange (L) is BACK
        assertEquals(HandSlot.FRONT, BeginnerGuide.handSlotOf(Face.R, Face.R))
        assertEquals(HandSlot.RIGHT, BeginnerGuide.handSlotOf(Face.R, Face.B))
        assertEquals(HandSlot.LEFT, BeginnerGuide.handSlotOf(Face.R, Face.F))
        assertEquals(HandSlot.BACK, BeginnerGuide.handSlotOf(Face.R, Face.L))
        assertEquals(HandSlot.TOP, BeginnerGuide.handSlotOf(Face.R, Face.U))
        assertEquals(HandSlot.BOTTOM, BeginnerGuide.handSlotOf(Face.R, Face.D))

        // Inverse mapping agrees for every front face and slot
        for (front in listOf(Face.F, Face.R, Face.B, Face.L)) {
            for (slot in HandSlot.entries) {
                val face = BeginnerGuide.faceForSlot(front, slot)
                assertEquals(slot, BeginnerGuide.handSlotOf(front, face))
            }
        }
    }

    @Test
    fun handActionsUsePlainSpanishAndDynamicCenterColor() {
        val cube = CubeState.solved()

        val uMove = BeginnerGuide.describeHandAction(cube, MoveOp.U, Face.F)
        assertTrue(uMove.primaryInstruction.contains("izquierda", ignoreCase = true))
        assertEquals(CubeColor.WHITE, uMove.targetColor)

        val rMove = BeginnerGuide.describeHandAction(cube, MoveOp.R, Face.F)
        assertTrue(rMove.primaryInstruction.contains("Sube", ignoreCase = true))
        assertEquals(CubeColor.RED, rMove.targetColor)

        // When looking at Red (Face.R), absolute MoveOp.B is the user's RIGHT column (Blue)!
        val bFromRed = BeginnerGuide.describeHandAction(cube, MoveOp.B, Face.R)
        assertEquals(HandSlot.RIGHT, bFromRed.handSlot)
        assertEquals(CubeColor.BLUE, bFromRed.targetColor)
        assertTrue(bFromRed.primaryInstruction.contains("Sube la columna derecha"))

        val z2Move = BeginnerGuide.describeHandAction(cube, MoveOp.Z2, Face.F)
        assertTrue(z2Move.primaryInstruction.contains("Voltea", ignoreCase = true))
    }

    @Test
    fun checkpointsExistForEveryLearningStageExceptFinal() {
        for (stage in SolveStage.LEARNING_STAGES.dropLast(1)) {
            val cp = BeginnerGuide.checkpointAfter(stage)
            assertNotNull("Checkpoint expected after $stage", cp)
            assertTrue(cp!!.title.isNotBlank())
            assertTrue(cp.verifyPrompt.isNotBlank())
        }
    }
}
