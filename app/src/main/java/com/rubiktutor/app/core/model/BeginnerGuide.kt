// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.core.model

enum class FaceLabelMode(val labelEs: String) {
    HANDS("Esp."),
    COLORS("Color"),
    NOTATION("U/F/R")
}

enum class HandSlot(
    val fullNameEs: String,
    val shortBadgeEs: String,
    val relativeTipEs: String,
    val notationLetter: String
) {
    TOP("Arriba", "ARR", "La tapa de arriba (U)", "U"),
    BOTTOM("Abajo", "ABA", "La base de abajo (D)", "D"),
    FRONT("Frente", "FRE", "La cara que te mira (F)", "F"),
    RIGHT("Derecha", "DER", "Tu lado derecho (R)", "R"),
    LEFT("Izquierda", "IZQ", "Tu lado izquierdo (L)", "L"),
    BACK("Atrás", "ATR", "La cara opuesta a ti (B)", "B")
}

data class HandAction(
    val primaryInstruction: String,
    val turnCountLabel: String,
    val faceTitleEs: String,
    val targetColor: CubeColor?,
    val handSlot: HandSlot?,
    val notation: String,
    val voiceLineEs: String
)

data class StageCheckpointInfo(
    val completedStage: SolveStage,
    val title: String,
    val verifyPrompt: String
)

object BeginnerGuide {

    /** Maps a cube face to its spatial slot relative to [viewingFront] (with U always on top). */
    fun handSlotOf(viewingFront: Face, targetFace: Face): HandSlot = when {
        targetFace == Face.U -> HandSlot.TOP
        targetFace == Face.D -> HandSlot.BOTTOM
        targetFace == viewingFront -> HandSlot.FRONT
        targetFace == Face.rightOf(viewingFront) -> HandSlot.RIGHT
        targetFace == Face.leftOf(viewingFront) -> HandSlot.LEFT
        else -> HandSlot.BACK
    }

    /** Returns the face currently occupying [slot] when holding [viewingFront] facing you. */
    fun faceForSlot(viewingFront: Face, slot: HandSlot): Face = when (slot) {
        HandSlot.TOP -> Face.U
        HandSlot.BOTTOM -> Face.D
        HandSlot.FRONT -> viewingFront
        HandSlot.RIGHT -> Face.rightOf(viewingFront)
        HandSlot.LEFT -> Face.leftOf(viewingFront)
        HandSlot.BACK -> Face.backOf(viewingFront)
    }

    /**
     * Converts any [MoveOp] into an intuitive physical hand movement seen from [viewingFront],
     * eliminating the need to memorize English notation letters (U/F/R/L/B/D).
     */
    fun describeHandAction(
        cubeBefore: CubeState,
        op: MoveOp,
        viewingFront: Face
    ): HandAction {
        if (op.isFlipZ2) {
            return HandAction(
                primaryInstruction = "Voltea el cubo boca abajo",
                turnCountLabel = "Deja la blanca abajo y la amarilla arriba",
                faceTitleEs = "Todo el cubo (Verde al frente)",
                targetColor = CubeColor.YELLOW,
                handSlot = null,
                notation = op.notation,
                voiceLineEs = "Voltea el cubo boca abajo, dejando la cara blanca abajo y la amarilla arriba."
            )
        }

        val targetFace = op.face!!
        val slot = handSlotOf(viewingFront, targetFace)
        val centerColor = cubeBefore.center(targetFace)
        val turns = op.turns

        val turnCountLabel = when (turns) {
            2 -> "Media vuelta (2 clics)"
            else -> "1 cuarto de vuelta (1 clic)"
        }

        val primaryInstruction = when (slot) {
            HandSlot.TOP -> when (turns) {
                1 -> "Empuja la fila de arriba hacia la izquierda"
                3 -> "Empuja la fila de arriba hacia la derecha"
                else -> "Gira la fila de arriba media vuelta"
            }
            HandSlot.BOTTOM -> when (turns) {
                1 -> "Empuja la fila de abajo hacia la derecha"
                3 -> "Empuja la fila de abajo hacia la izquierda"
                else -> "Gira la fila de abajo media vuelta"
            }
            HandSlot.RIGHT -> when (turns) {
                1 -> "Sube la columna derecha"
                3 -> "Baja la columna derecha"
                else -> "Gira la columna derecha media vuelta"
            }
            HandSlot.LEFT -> when (turns) {
                1 -> "Baja la columna izquierda"
                3 -> "Sube la columna izquierda"
                else -> "Gira la columna izquierda media vuelta"
            }
            HandSlot.FRONT -> when (turns) {
                1 -> "Gira el frente como volante → derecha"
                3 -> "Gira el frente como volante ← izquierda"
                else -> "Gira el frente media vuelta"
            }
            HandSlot.BACK -> when (turns) {
                1 -> "Gira la cara de atrás → izquierda"
                3 -> "Gira la cara de atrás → derecha"
                else -> "Gira la cara de atrás media vuelta"
            }
        }

        val faceTitleEs = "Cara ${centerColor.displayName} · ${slot.fullNameEs}"
        val voiceLineEs = "Cara ${centerColor.displayName}. $primaryInstruction."

        return HandAction(
            primaryInstruction = primaryInstruction,
            turnCountLabel = turnCountLabel,
            faceTitleEs = faceTitleEs,
            targetColor = centerColor,
            handSlot = slot,
            notation = op.notation,
            voiceLineEs = voiceLineEs
        )
    }

    /** Returns the friendly verification checkpoint shown after completing [stage]. */
    fun checkpointAfter(stage: SolveStage): StageCheckpointInfo? = when (stage) {
        SolveStage.WHITE_CROSS -> StageCheckpointInfo(
            completedStage = stage,
            title = "¡Cruz blanca lista!",
            verifyPrompt = "Revisa tu cubo: debe formar un '+' blanco arriba y cada lado de la cruz debe coincidir con su centro."
        )
        SolveStage.WHITE_CORNERS -> StageCheckpointInfo(
            completedStage = stage,
            title = "¡Primera capa completa!",
            verifyPrompt = "Toda la cara blanca debe estar armada arriba y las 4 caras laterales deben mostrar una línea superior del mismo color."
        )
        SolveStage.MIDDLE_LAYER -> StageCheckpointInfo(
            completedStage = stage,
            title = "¡Dos pisos armados!",
            verifyPrompt = "La capa blanca abajo y toda la segunda fila alrededor del cubo deben estar completas y alineadas."
        )
        SolveStage.YELLOW_CROSS -> StageCheckpointInfo(
            completedStage = stage,
            title = "¡Cruz amarilla formada!",
            verifyPrompt = "En la cara de arriba debes ver una '+' amarilla (aunque las esquinas y los lados aún no coincidan)."
        )
        SolveStage.ALIGN_YELLOW_CROSS -> StageCheckpointInfo(
            completedStage = stage,
            title = "¡Cruz amarilla alineada!",
            verifyPrompt = "Las 4 aristas de la cruz amarilla deben coincidir con los centros de los 4 lados."
        )
        SolveStage.POSITION_YELLOW_CORNERS -> StageCheckpointInfo(
            completedStage = stage,
            title = "¡Esquinas en su lugar!",
            verifyPrompt = "Cada esquina superior ya está entre sus 3 colores correctos (solo falta girar las que tengan el amarillo de lado)."
        )
        else -> null
    }
}
