// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.core.solver

import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face
import com.rubiktutor.app.core.model.MoveOp
import com.rubiktutor.app.core.model.SolveStage
import com.rubiktutor.app.core.model.SolveStep
import com.rubiktutor.app.core.model.StickerRef

class BeginnerSolver {

    private class Builder(start: CubeState) {
        var cube: CubeState = start
        val steps = mutableListOf<SolveStep>()
        var orientationTip: String = "Blanco arriba · Verde al frente"

        fun addMove(
            op: MoveOp,
            stage: SolveStage,
            quickReason: String,
            detailedReason: String,
            algorithmName: String? = null,
            sequenceIndex: Int = 1,
            sequenceTotal: Int = 1,
            sequenceDisplay: String? = null,
            highlight: Set<StickerRef> = emptySet(),
            relativeFace: Face? = null
        ) {
            val before = cube
            val after = cube.apply(op)
            val title = when {
                op.isFlipZ2 -> "¡Voltea el cubo! (${op.notation})"
                else -> "${op.directionLabelEs} (${op.notation})"
            }
            steps.add(
                SolveStep(
                    index = steps.size,
                    op = op,
                    stage = stage,
                    title = title,
                    quickReason = quickReason,
                    detailedReason = detailedReason,
                    algorithmName = algorithmName,
                    sequenceIndex = sequenceIndex,
                    sequenceTotal = sequenceTotal,
                    sequenceDisplay = sequenceDisplay,
                    orientationTip = orientationTip,
                    highlightStickers = highlight,
                    cubeBefore = before,
                    cubeAfter = after,
                    relativeFace = relativeFace
                )
            )
            cube = after
        }

        fun addSequence(
            ops: List<MoveOp>,
            stage: SolveStage,
            algorithmName: String,
            sequenceDisplay: String,
            quickByIndex: (Int, MoveOp) -> String,
            detailByIndex: (Int, MoveOp) -> String,
            highlightProvider: (CubeState) -> Set<StickerRef> = { emptySet() },
            relativeFace: Face? = null
        ) {
            ops.forEachIndexed { idx, op ->
                addMove(
                    op = op,
                    stage = stage,
                    quickReason = quickByIndex(idx, op),
                    detailedReason = detailByIndex(idx, op),
                    algorithmName = algorithmName,
                    sequenceIndex = idx + 1,
                    sequenceTotal = ops.size,
                    sequenceDisplay = sequenceDisplay,
                    highlight = highlightProvider(cube),
                    relativeFace = relativeFace
                )
            }
        }
    }

    /**
     * Generates a complete pedagogical Layer-by-Layer (Beginner) solution.
     * Throws IllegalArgumentException if the cube state fails mathematical validation.
     */
    fun solve(initialCube: CubeState): List<SolveStep> {
        val validation = CubeValidator.validate(initialCube)
        require(validation.isValid) {
            validation.errors.firstOrNull() ?: "El estado del cubo no es válido."
        }
        val normalizedStart = validation.reorientedCube ?: initialCube
        if (normalizedStart.isSolved()) return emptyList()

        val b = Builder(normalizedStart)

        // Stage 1 & 2: White on TOP (U)
        b.orientationTip = "Blanco arriba · Verde al frente"
        solveWhiteCross(b)
        solveWhiteCorners(b)

        // Flip cube upside down so Yellow is on TOP (U) and White is on BOTTOM (D)
        if (!b.cube.isSolved()) {
            val needsFlip = needsYellowLayerWork(b.cube)
            if (needsFlip) {
                b.addMove(
                    op = MoveOp.Z2,
                    stage = SolveStage.FLIP_CUBE,
                    quickReason = "Pasa la capa blanca abajo y la amarilla arriba para armar las últimas dos capas.",
                    detailedReason = "Ya completaste la primera capa blanca. Ahora volteamos todo el cubo 180° " +
                        "(manteniendo la cara Verde hacia ti) para dejar la blanca como base protegida abajo y " +
                        "tener la amarilla arriba, que es la posición clásica de todos los tutoriales.",
                    algorithmName = "Cambio de orientación",
                    sequenceIndex = 1,
                    sequenceTotal = 1,
                    sequenceDisplay = "Capa Blanca → Abajo · Amarilla → Arriba"
                )
                b.orientationTip = "Amarillo arriba · Blanco abajo"

                solveMiddleLayer(b)
                solveYellowCross(b)
                alignYellowCross(b)
                positionYellowCorners(b)
                orientYellowCorners(b)
            }
        }

        val simplified = simplifyBoundaryMoves(b.steps)
        val finalCube = simplified.lastOrNull()?.cubeAfter ?: normalizedStart
        check(finalCube.isSolved()) {
            "Error interno: el resolvedor LBL no llegó al estado resuelto. Estado final: $finalCube"
        }
        return simplified
    }

    private fun faceTag(cube: CubeState, face: Face): String =
        "${cube.center(face).displayName.lowercase()} (${face.name})"

    private fun seqDisplay(ops: List<MoveOp>): String =
        if (ops.size == 8) {
            ops.take(4).joinToString(" ") { it.notation } + " · " + ops.drop(4).joinToString(" ") { it.notation }
        } else {
            ops.joinToString(" ") { it.notation }
        }

    /**
     * Cancels or merges consecutive same-face moves ONLY at sequence/stage boundaries
     * (never touching moves inside a named pedagogical pattern).
     */
    private fun simplifyBoundaryMoves(raw: List<SolveStep>): List<SolveStep> {
        val out = mutableListOf<SolveStep>()
        for (step in raw) {
            val prev = out.lastOrNull()
            val canMerge = prev != null &&
                !prev.op.isFlipZ2 &&
                !step.op.isFlipZ2 &&
                prev.op.face == step.op.face &&
                prev.sequenceIndex == prev.sequenceTotal &&
                step.sequenceIndex == 1 &&
                prev.sequenceTotal == 1 &&
                step.sequenceTotal == 1

            if (canMerge) {
                val combined = (prev.op.turns + step.op.turns) % 4
                out.removeAt(out.lastIndex)
                if (combined != 0) {
                    val mergedOp = MoveOp.of(prev.op.face!!, combined)
                    out.add(
                        step.copy(
                            op = mergedOp,
                            title = "${mergedOp.directionLabelEs} (${mergedOp.notation})",
                            cubeBefore = prev.cubeBefore,
                            cubeAfter = prev.cubeBefore.apply(mergedOp),
                            quickReason = "${step.quickReason} (combinado con ${prev.op.notation} → ${mergedOp.notation})."
                        )
                    )
                }
            } else {
                out.add(step)
            }
        }
        return out.mapIndexed { idx, s -> s.copy(index = idx) }
    }

    private fun needsYellowLayerWork(cube: CubeState): Boolean = !cube.isSolved()

    // =========================================================================
    // Helpers for mapping relative moves (U, D, R, L, F, B) given a front face
    // =========================================================================
    private fun relFace(front: Face, symbolic: Face): Face = when (symbolic) {
        Face.U -> Face.U
        Face.D -> Face.D
        Face.F -> front
        Face.R -> Face.rightOf(front)
        Face.L -> Face.leftOf(front)
        Face.B -> Face.backOf(front)
    }

    private fun relOp(front: Face, symbolic: MoveOp): MoveOp {
        if (symbolic.isFlipZ2) return MoveOp.Z2
        return MoveOp.of(relFace(front, symbolic.face!!), symbolic.turns)
    }

    private fun relSeq(front: Face, vararg symbolic: MoveOp): List<MoveOp> =
        symbolic.map { relOp(front, it) }

    /**
     * Exact sticker position of the top edge adjacent to [sideFace] (on U and sideFace).
     */
    private fun uEdgeStickers(sideFace: Face): Pair<StickerRef, StickerRef> = when (sideFace) {
        Face.F -> StickerRef(Face.U, 7) to StickerRef(Face.F, 1)
        Face.R -> StickerRef(Face.U, 5) to StickerRef(Face.R, 1)
        Face.B -> StickerRef(Face.U, 1) to StickerRef(Face.B, 1)
        Face.L -> StickerRef(Face.U, 3) to StickerRef(Face.L, 1)
        else -> error("Invalid sideFace $sideFace")
    }

    private fun dEdgeStickers(sideFace: Face): Pair<StickerRef, StickerRef> = when (sideFace) {
        Face.F -> StickerRef(Face.D, 1) to StickerRef(Face.F, 7)
        Face.R -> StickerRef(Face.D, 5) to StickerRef(Face.R, 7)
        Face.B -> StickerRef(Face.D, 7) to StickerRef(Face.B, 7)
        Face.L -> StickerRef(Face.D, 3) to StickerRef(Face.L, 7)
        else -> error("Invalid sideFace $sideFace")
    }

    /** Middle edge between [front] and [rightOf(front)]. Returns (onFront, onRight). */
    private fun midEdgeStickers(front: Face): Pair<StickerRef, StickerRef> = when (front) {
        Face.F -> StickerRef(Face.F, 5) to StickerRef(Face.R, 3)
        Face.R -> StickerRef(Face.R, 5) to StickerRef(Face.B, 3)
        Face.B -> StickerRef(Face.B, 5) to StickerRef(Face.L, 3)
        Face.L -> StickerRef(Face.L, 5) to StickerRef(Face.F, 3)
        else -> error("Invalid front $front")
    }

    /** Top-front-right corner for given [front]: returns (onU, onFront, onRight). */
    private fun ufrCornerStickers(front: Face): Triple<StickerRef, StickerRef, StickerRef> = when (front) {
        Face.F -> Triple(StickerRef(Face.U, 8), StickerRef(Face.F, 2), StickerRef(Face.R, 0))
        Face.R -> Triple(StickerRef(Face.U, 2), StickerRef(Face.R, 2), StickerRef(Face.B, 0))
        Face.B -> Triple(StickerRef(Face.U, 0), StickerRef(Face.B, 2), StickerRef(Face.L, 0))
        Face.L -> Triple(StickerRef(Face.U, 6), StickerRef(Face.L, 2), StickerRef(Face.F, 0))
        else -> error("Invalid front $front")
    }

    /** Bottom-front-right corner for given [front]: returns (onD, onFront, onRight). */
    private fun dfrCornerStickers(front: Face): Triple<StickerRef, StickerRef, StickerRef> = when (front) {
        Face.F -> Triple(StickerRef(Face.D, 2), StickerRef(Face.F, 8), StickerRef(Face.R, 6))
        Face.R -> Triple(StickerRef(Face.D, 8), StickerRef(Face.R, 8), StickerRef(Face.B, 6))
        Face.B -> Triple(StickerRef(Face.D, 6), StickerRef(Face.B, 8), StickerRef(Face.L, 6))
        Face.L -> Triple(StickerRef(Face.D, 0), StickerRef(Face.L, 8), StickerRef(Face.F, 6))
        else -> error("Invalid front $front")
    }

    /** Calculate CW turns on D needed to move edge/corner at [fromSide] under [toSide]. */
    private fun dTurnsBetween(fromSide: Face, toSide: Face): Int {
        // Looking at D from below, D CW cycles F -> R -> B -> L
        val ring = listOf(Face.F, Face.R, Face.B, Face.L)
        val i = ring.indexOf(fromSide)
        val j = ring.indexOf(toSide)
        return (j - i + 4) % 4
    }

    /** Calculate CW turns on U needed to move edge/corner at [fromSide] to [toSide]. */
    private fun uTurnsBetween(fromSide: Face, toSide: Face): Int {
        // Looking at U from above, U CW cycles F -> L -> B -> R
        val ring = listOf(Face.F, Face.L, Face.B, Face.R)
        val i = ring.indexOf(fromSide)
        val j = ring.indexOf(toSide)
        return (j - i + 4) % 4
    }

    private val sides = listOf(Face.F, Face.R, Face.B, Face.L)

    // =========================================================================
    // STAGE 1: WHITE CROSS (White on U)
    // =========================================================================
    private fun solveWhiteCross(b: Builder) {
        val white = CubeColor.WHITE
        val targets = listOf(Face.F, Face.R, Face.B, Face.L)

        for (targetSide in targets) {
            val sideColor = b.cube.center(targetSide)
            val pieceHighlight: (CubeState) -> Set<StickerRef> = { c ->
                c.findEdgeStickers(white, sideColor)
            }

            // Already solved?
            val (uRef, sRef) = uEdgeStickers(targetSide)
            if (b.cube[uRef.face, uRef.index] == white && b.cube[sRef.face, sRef.index] == sideColor) {
                continue
            }

            var safety = 0
            while (safety++ < 6) {
                val (tu, ts) = uEdgeStickers(targetSide)
                if (b.cube[tu.face, tu.index] == white && b.cube[ts.face, ts.index] == sideColor) {
                    break
                }

                // 1) Check if edge is in bottom layer (D)
                val dPos = sides.firstOrNull { sf ->
                    val (dRef, sideRef) = dEdgeStickers(sf)
                    setOf(b.cube[dRef.face, dRef.index], b.cube[sideRef.face, sideRef.index]) == setOf(white, sideColor)
                }
                if (dPos != null) {
                    val turns = dTurnsBetween(dPos, targetSide)
                    if (turns != 0) {
                        val dOp = MoveOp.of(Face.D, turns)
                        b.addMove(
                            op = dOp,
                            stage = SolveStage.WHITE_CROSS,
                            quickReason = "Alinea la arista blanca-${sideColor.displayName.lowercase()} debajo de su centro ${sideColor.displayName.lowercase()}.",
                            detailedReason = "Antes de subir la arista blanca-${sideColor.displayName.lowercase()} a la cruz, " +
                                "la llevamos por la capa inferior (donde no molesta ninguna pieza ya armada) " +
                                "hasta quedar justo debajo de la cara ${sideColor.displayName.lowercase()}.",
                            highlight = pieceHighlight(b.cube),
                            relativeFace = targetSide
                        )
                    }

                    val (dRef, sideRef) = dEdgeStickers(targetSide)
                    if (b.cube[dRef.face, dRef.index] == white) {
                        // White facing D -> straight 180° up!
                        val upOp = MoveOp.of(targetSide, 2)
                        b.addMove(
                            op = upOp,
                            stage = SolveStage.WHITE_CROSS,
                            quickReason = "Sube la arista blanca-${sideColor.displayName.lowercase()} con media vuelta (180°) directo a la cruz.",
                            detailedReason = "Como el lado blanco mira hacia abajo y el color ${sideColor.displayName.lowercase()} ya " +
                                "está alineado con su centro, un giro de 180° en la cara ${targetSide.labelEs.lowercase()} la coloca " +
                                "perfecta en la cruz superior sin romper las otras aristas blancas.",
                            highlight = pieceHighlight(b.cube),
                            relativeFace = targetSide
                        )
                    } else {
                        // White facing targetSide -> target' U' right U (4-move flip & insert without disturbing other U edges!)
                        val rightFace = Face.rightOf(targetSide)
                        val seq = listOf(
                            MoveOp.of(targetSide, 3), // t'
                            MoveOp.U_PRIME,
                            MoveOp.of(rightFace, 1),  // r
                            MoveOp.U
                        )
                        val display = "${targetSide.name}' U' ${rightFace.name} U"
                        b.addSequence(
                            ops = seq,
                            stage = SolveStage.WHITE_CROSS,
                            algorithmName = "Voltear arista de la cruz",
                            sequenceDisplay = display,
                            quickByIndex = { i, _ ->
                                when (i) {
                                    0 -> "Sube la arista a la capa media para poder voltear el lado blanco."
                                    1 -> "Desplaza un momento la cruz arriba para preparar la ranura."
                                    2 -> "Coloca la arista blanca-${sideColor.displayName.lowercase()} con el blanco mirando arriba."
                                    else -> "Regresa la cruz superior a su alineación original."
                                }
                            },
                            detailByIndex = { i, _ ->
                                when (i) {
                                    0 -> "Esta arista está invertida (blanco al frente en lugar de abajo). Girando la cara " +
                                        "${targetSide.labelEs.lowercase()} 90° antihorario la ponemos de lado para insertarla bien."
                                    1 -> "Giramos U' para acercar la ranura ${targetSide.name} hacia el lado derecho, manteniendo " +
                                        "protegidas las demás aristas de la cruz."
                                    2 -> "Subimos la cara ${rightFace.labelEs.lowercase()} para encajar la arista con el blanco " +
                                        "hacia arriba y el color ${sideColor.displayName.lowercase()} bien orientado."
                                    else -> "Devolvemos la capa superior (U) para que todas las aristas blancas ya armadas " +
                                        "vuelvan a alinearse con sus centros."
                                }
                            },
                            highlightProvider = pieceHighlight,
                            relativeFace = targetSide
                        )
                    }
                    continue
                }

                // 2) Check if edge is in middle layer
                val midPos = sides.firstOrNull { sf ->
                    val (fRef, rRef) = midEdgeStickers(sf)
                    setOf(b.cube[fRef.face, fRef.index], b.cube[rRef.face, rRef.index]) == setOf(white, sideColor)
                }
                if (midPos != null) {
                    val (fRef, rRef) = midEdgeStickers(midPos)
                    val rightFace = Face.rightOf(midPos)
                    val whiteOnFront = b.cube[fRef.face, fRef.index] == white

                    if (whiteOnFront) {
                        // Moving rightFace CW puts FR edge onto U-rightFace with white on U!
                        val uTurns = uTurnsBetween(targetSide, rightFace)
                        if (uTurns != 0) {
                            b.addMove(
                                op = MoveOp.of(Face.U, uTurns),
                                stage = SolveStage.WHITE_CROSS,
                                quickReason = "Acerca el hueco de la cruz para recibir la arista blanca-${sideColor.displayName.lowercase()}.",
                                detailedReason = "Al subir la cara ${rightFace.labelEs.lowercase()}, la arista caerá en esa ranura. " +
                                    "Primero giramos la capa superior para mover allí el hueco libre y no desplazar una arista ya hecha.",
                                highlight = pieceHighlight(b.cube),
                                relativeFace = midPos
                            )
                        }
                        b.addMove(
                            op = MoveOp.of(rightFace, 1),
                            stage = SolveStage.WHITE_CROSS,
                            quickReason = "Sube la arista blanca-${sideColor.displayName.lowercase()} directamente a la cara blanca.",
                            detailedReason = "Al tener el blanco de lado en la capa media, un solo cuarto de vuelta de la cara " +
                                "${rightFace.labelEs.lowercase()} la coloca en la parte superior con el blanco apuntando hacia arriba.",
                            highlight = pieceHighlight(b.cube),
                            relativeFace = midPos
                        )
                        if (uTurns != 0) {
                            b.addMove(
                                op = MoveOp.of(Face.U, 4 - uTurns),
                                stage = SolveStage.WHITE_CROSS,
                                quickReason = "Regresa la capa superior para realinear toda la cruz con sus centros.",
                                detailedReason = "Deshacemos el giro previo de U para que tanto las aristas anteriores como la nueva " +
                                    "queden exactamente sobre sus centros de color.",
                                highlight = pieceHighlight(b.cube),
                                relativeFace = midPos
                            )
                        }
                    } else {
                        // White is on rightFace: moving midPos CCW puts FR edge onto U-midPos with white on U!
                        val uTurns = uTurnsBetween(targetSide, midPos)
                        if (uTurns != 0) {
                            b.addMove(
                                op = MoveOp.of(Face.U, uTurns),
                                stage = SolveStage.WHITE_CROSS,
                                quickReason = "Coloca el hueco de la cruz sobre la cara ${midPos.labelEs.lowercase()}.",
                                detailedReason = "Como el blanco está en el costado derecho de la capa media, subiremos usando la cara " +
                                    "${midPos.labelEs.lowercase()} en sentido antihorario. Antes movemos el hueco libre para proteger la cruz.",
                                highlight = pieceHighlight(b.cube),
                                relativeFace = midPos
                            )
                        }
                        b.addMove(
                            op = MoveOp.of(midPos, 3),
                            stage = SolveStage.WHITE_CROSS,
                            quickReason = "Sube la arista blanca-${sideColor.displayName.lowercase()} a la cruz superior.",
                            detailedReason = "Girar ${midPos.name}' lleva la pieza de la capa media a la superior dejando el sticker blanco hacia arriba.",
                            highlight = pieceHighlight(b.cube),
                            relativeFace = midPos
                        )
                        if (uTurns != 0) {
                            b.addMove(
                                op = MoveOp.of(Face.U, 4 - uTurns),
                                stage = SolveStage.WHITE_CROSS,
                                quickReason = "Regresa la capa superior para realinear la cruz blanca.",
                                detailedReason = "Devolvemos el giro de U para restaurar las aristas anteriores y dejar alineada la nueva.",
                                highlight = pieceHighlight(b.cube),
                                relativeFace = midPos
                            )
                        }
                    }
                    continue
                }

                // 3) Edge is in the top layer (U) either flipped or in wrong slot -> kick it down to D!
                val uPos = sides.first { sf ->
                    val (ur, sr) = uEdgeStickers(sf)
                    setOf(b.cube[ur.face, ur.index], b.cube[sr.face, sr.index]) == setOf(white, sideColor)
                }
                val kickOp = MoveOp.of(uPos, 2)
                b.addMove(
                    op = kickOp,
                    stage = SolveStage.WHITE_CROSS,
                    quickReason = "Baja la arista blanca-${sideColor.displayName.lowercase()} abajo para acomodarla sin romper lo hecho.",
                    detailedReason = "La arista estaba arriba pero ${if (uPos == targetSide) "invertida" else "en otra posición"}. " +
                        "Con media vuelta (180°) la bajamos a la capa inferior D para luego alinearla fácilmente con su centro " +
                        "${sideColor.displayName.lowercase()}.",
                    highlight = pieceHighlight(b.cube),
                    relativeFace = uPos
                )
            }
        }
    }

    // =========================================================================
    // STAGE 2: WHITE CORNERS (White on U)
    // =========================================================================
    private fun solveWhiteCorners(b: Builder) {
        val white = CubeColor.WHITE
        for (front in sides) {
            val right = Face.rightOf(front)
            val cFront = b.cube.center(front)
            val cRight = b.cube.center(right)
            val highlight: (CubeState) -> Set<StickerRef> = { c ->
                c.findCornerStickers(white, cFront, cRight)
            }

            var safety = 0
            while (safety++ < 6) {
                val (uR, fR, rR) = ufrCornerStickers(front)
                if (b.cube[uR.face, uR.index] == white &&
                    b.cube[fR.face, fR.index] == cFront &&
                    b.cube[rR.face, rR.index] == cRight
                ) {
                    break
                }

                // 1) Check if target corner is trapped in U layer (wrong slot or twisted)
                val uSlot = sides.firstOrNull { sf ->
                    val (ur, fr, rr) = ufrCornerStickers(sf)
                    setOf(b.cube[ur.face, ur.index], b.cube[fr.face, fr.index], b.cube[rr.face, rr.index]) ==
                        setOf(white, cFront, cRight)
                }
                if (uSlot != null) {
                    val slotRight = Face.rightOf(uSlot)
                    val seq = listOf(MoveOp.of(slotRight, 3), MoveOp.D_PRIME, MoveOp.of(slotRight, 1))
                    b.addSequence(
                        ops = seq,
                        stage = SolveStage.WHITE_CORNERS,
                        algorithmName = "Liberar esquina superior",
                        sequenceDisplay = "${slotRight.name}' D' ${slotRight.name}",
                        quickByIndex = { i, _ ->
                            when (i) {
                                0 -> "Baja esta esquina para liberarla de la capa superior."
                                1 -> "Apártala abajo para que no vuelva a subir."
                                else -> "Regresa la arista blanca de la cruz a su lugar."
                            }
                        },
                        detailByIndex = { i, _ ->
                            when (i) {
                                0 -> "La esquina blanca-${cFront.displayName.lowercase()}-${cRight.displayName.lowercase()} " +
                                    "está arriba pero mal colocada o torcida. Bajamos ese lado para sacarla."
                                1 -> "Giramos D' para mover la esquina hacia un lado antes de subir la cara derecha."
                                else -> "Subimos inmediatamente la cara ${slotRight.labelEs.lowercase()} para proteger intacta la cruz blanca."
                            }
                        },
                        highlightProvider = highlight,
                        relativeFace = uSlot
                    )
                    continue
                }

                // 2) Target corner is in bottom layer (D) -> align directly beneath target slot (front-right)
                val dSlot = sides.first { sf ->
                    val (dr, fr, rr) = dfrCornerStickers(sf)
                    setOf(b.cube[dr.face, dr.index], b.cube[fr.face, fr.index], b.cube[rr.face, rr.index]) ==
                        setOf(white, cFront, cRight)
                }
                val dTurns = dTurnsBetween(dSlot, front)
                if (dTurns != 0) {
                    b.addMove(
                        op = MoveOp.of(Face.D, dTurns),
                        stage = SolveStage.WHITE_CORNERS,
                        quickReason = "Coloca la esquina blanca-${cFront.displayName.lowercase()}-${cRight.displayName.lowercase()} justo debajo de su lugar.",
                        detailedReason = "Giramos solo la capa inferior (D) para situar esta esquina debajo del encuentro " +
                            "entre las caras ${cFront.displayName.lowercase()} y ${cRight.displayName.lowercase()}, sin afectar " +
                            "la cruz ni las esquinas blancas ya colocadas.",
                        highlight = highlight(b.cube),
                        relativeFace = front
                    )
                }

                val (dr, fr, rr) = dfrCornerStickers(front)
                when {
                    // Case A: White faces FRONT -> D' R' D R (relative to front)
                    b.cube[fr.face, fr.index] == white -> {
                        val seq = relSeq(front, MoveOp.D_PRIME, MoveOp.R_PRIME, MoveOp.D, MoveOp.R)
                        b.addSequence(
                            ops = seq,
                            stage = SolveStage.WHITE_CORNERS,
                            algorithmName = "Insertar esquina (blanco al frente)",
                            sequenceDisplay = seq.joinToString(" ") { it.notation },
                            quickByIndex = { i, _ ->
                                when (i) {
                                    0 -> "Aparta la esquina hacia la izquierda para dejar libre su bajada."
                                    1 -> "Baja la ranura derecha donde va a encajar la esquina."
                                    2 -> "Trae de regreso la esquina para unirla con la arista blanca."
                                    else -> "Sube todo el bloque ya armado a la capa blanca."
                                }
                            },
                            detailByIndex = { i, _ ->
                                when (i) {
                                    0 -> "El sticker blanco mira al frente. Si bajáramos la derecha sin apartar primero la esquina, " +
                                        "la perderíamos hacia atrás; por eso la escondemos con D'."
                                    1 -> "Bajamos la cara ${right.labelEs.lowercase()} para traer la ranura superior hasta abajo."
                                    2 -> "Giramos D para encajar la esquina justo en la ranura abierta, dejando el blanco orientado para subir arriba."
                                    else -> "Subimos la cara ${right.labelEs.lowercase()} y la esquina encaja con sus tres colores correctos, " +
                                        "manteniendo la cruz blanca intacta."
                                }
                            },
                            highlightProvider = highlight,
                            relativeFace = front
                        )
                    }
                    // Case B: White faces RIGHT -> D F D' F' (relative to front)
                    b.cube[rr.face, rr.index] == white -> {
                        val seq = relSeq(front, MoveOp.D, MoveOp.F, MoveOp.D_PRIME, MoveOp.F_PRIME)
                        b.addSequence(
                            ops = seq,
                            stage = SolveStage.WHITE_CORNERS,
                            algorithmName = "Insertar esquina (blanco a la derecha)",
                            sequenceDisplay = seq.joinToString(" ") { it.notation },
                            quickByIndex = { i, _ ->
                                when (i) {
                                    0 -> "Aparta la esquina hacia atrás para abrir espacio."
                                    1 -> "Baja la cara frontal para abrir la ranura."
                                    2 -> "Encaja la esquina en la cara frontal."
                                    else -> "Sube la cara frontal con la esquina ya colocada."
                                }
                            },
                            detailByIndex = { i, _ ->
                                when (i) {
                                    0 -> "El blanco mira hacia la derecha (${right.labelEs.lowercase()}). Escondemos la esquina con D " +
                                        "antes de abrir la ranura con la cara frontal."
                                    1 -> "Bajamos la ranura desde la cara ${front.labelEs.lowercase()}."
                                    2 -> "Regresamos la esquina con D' para acoplarla con la cara blanca orientada correctamente."
                                    else -> "Devolvemos la cara ${front.labelEs.lowercase()} hacia arriba y la esquina queda resuelta."
                                }
                            },
                            highlightProvider = highlight,
                            relativeFace = front
                        )
                    }
                    // Case C: White faces BOTTOM (D) -> R' D2 R D turns it into Case B (white on RIGHT)!
                    else -> {
                        val seq = relSeq(front, MoveOp.R_PRIME, MoveOp.D2, MoveOp.R, MoveOp.D)
                        b.addSequence(
                            ops = seq,
                            stage = SolveStage.WHITE_CORNERS,
                            algorithmName = "Voltear esquina (blanco abajo)",
                            sequenceDisplay = seq.joinToString(" ") { it.notation },
                            quickByIndex = { i, _ ->
                                when (i) {
                                    0 -> "Baja la ranura para girar el blanco de abajo hacia el costado."
                                    1 -> "Mueve la esquina dos posiciones para voltear su orientación."
                                    2 -> "Regresa la arista blanca arriba para no romper la cruz."
                                    else -> "Devuelve la esquina bajo su ranura, ahora con el blanco de lado."
                                }
                            },
                            detailByIndex = { i, _ ->
                                when (i) {
                                    0 -> "Cuando el blanco apunta directo hacia abajo, primero debemos 'acostarlo' en un costado. " +
                                        "Bajamos la cara ${right.labelEs.lowercase()} para rotar esa esquina."
                                    1 -> "Media vuelta abajo (D2) saca la esquina con el blanco apuntando ahora lateralmente."
                                    2 -> "Restauramos la cara ${right.labelEs.lowercase()} para proteger la cruz blanca."
                                    else -> "Regresamos la esquina bajo su destino: ahora verás el blanco en el costado listo para insertarlo."
                                }
                            },
                            highlightProvider = highlight,
                            relativeFace = front
                        )
                    }
                }
            }
        }
    }

    // =========================================================================
    // STAGE 3: MIDDLE LAYER EDGES (Yellow on U, White on D)
    // =========================================================================
    private fun solveMiddleLayer(b: Builder) {
        val yellow = CubeColor.YELLOW

        var outerSafety = 0
        while (outerSafety++ < 12) {
            // Find an unsolved middle-layer edge slot
            val unsolvedSlot = sides.firstOrNull { sf ->
                val rf = Face.rightOf(sf)
                val (fRef, rRef) = midEdgeStickers(sf)
                b.cube[fRef.face, fRef.index] != b.cube.center(sf) ||
                    b.cube[rRef.face, rRef.index] != b.cube.center(rf)
            } ?: break // All 4 middle edges solved!

            // First prefer any non-yellow edge currently in U
            val uEdgeSide = sides.firstOrNull { sf ->
                val (uRef, sRef) = uEdgeStickers(sf)
                b.cube[uRef.face, uRef.index] != yellow && b.cube[sRef.face, sRef.index] != yellow
            }

            if (uEdgeSide != null) {
                val (uRef, sRef) = uEdgeStickers(uEdgeSide)
                val sideCol = b.cube[sRef.face, sRef.index]
                val topCol = b.cube[uRef.face, uRef.index]
                val highlight: (CubeState) -> Set<StickerRef> = { c ->
                    c.findEdgeStickers(sideCol, topCol)
                }

                // Target front face is the center matching sideCol
                val front = sides.first { b.cube.center(it) == sideCol }
                val uTurns = uTurnsBetween(uEdgeSide, front)
                if (uTurns != 0) {
                    b.addMove(
                        op = MoveOp.of(Face.U, uTurns),
                        stage = SolveStage.MIDDLE_LAYER,
                        quickReason = "Alinea la arista ${sideCol.displayName.lowercase()}-${topCol.displayName.lowercase()} con su centro ${sideCol.displayName.lowercase()} formando una 'T'.",
                        detailedReason = "Para saber si esta arista baja a la derecha o a la izquierda, primero unimos su color lateral " +
                            "(${sideCol.displayName.lowercase()}) con su centro correspondiente en la capa media.",
                        highlight = highlight(b.cube),
                        relativeFace = front
                    )
                }

                val right = Face.rightOf(front)
                val left = Face.leftOf(front)
                val frontLabel = faceTag(b.cube, front)
                val rightLabel = faceTag(b.cube, right)
                val leftLabel = faceTag(b.cube, left)
                if (topCol == b.cube.center(right)) {
                    // Insert RIGHT: U R U' R' U' F' U F relative to front
                    val seq = relSeq(
                        front,
                        MoveOp.U, MoveOp.R, MoveOp.U_PRIME, MoveOp.R_PRIME,
                        MoveOp.U_PRIME, MoveOp.F_PRIME, MoveOp.U, MoveOp.F
                    )
                    b.addSequence(
                        ops = seq,
                        stage = SolveStage.MIDDLE_LAYER,
                        algorithmName = "Insertar a la derecha (frente $frontLabel)",
                        sequenceDisplay = seqDisplay(seq),
                        quickByIndex = { i, op ->
                            when (i) {
                                0 -> "Desde la cara $frontLabel: aparta la arista hacia la izquierda (${op.notation})."
                                1 -> "Sube la cara $rightLabel (${op.notation}) para sacar la esquina blanca."
                                2 -> "Acerca la arista hacia la esquina blanca (${op.notation})."
                                3 -> "Baja la cara $rightLabel (${op.notation}) formando el par esquina + arista."
                                4 -> "Gira arriba (${op.notation}) preparando la entrada del par."
                                5 -> "Abre la cara $frontLabel (${op.notation}) para recibir el par."
                                6 -> "Encaja el par blanco + arista en su sitio (${op.notation})."
                                else -> "Cierra la cara $frontLabel (${op.notation}) y protege la capa blanca."
                            }
                        },
                        detailByIndex = { i, op ->
                            when (i) {
                                0 -> "Mira el cubo con la cara $frontLabel al frente. El color de arriba (${topCol.displayName.lowercase()}) " +
                                    "coincide con la cara $rightLabel (tu derecha), así que primero apartamos la arista con ${op.notation}."
                                1 -> "Giramos ${op.notation} en $rightLabel para levantar la esquina blanca que comparte esa ranura."
                                2 -> "${op.notation} empieza a juntar la esquina blanca con nuestra arista."
                                3 -> "${op.notation} termina de unir la arista y la esquina formando un par limpio."
                                4 -> "Desplazamos el par (${op.notation}) para poder insertarlo sin romper el resto del piso blanco."
                                5 -> "Giramos ${op.notation} en la cara $frontLabel abriendo la ranura."
                                6 -> "Devolvemos el par con ${op.notation} para encajar esquina y arista juntas."
                                else -> "Cerramos con ${op.notation}: la esquina blanca vuelve abajo y la arista queda perfecta en la capa media."
                            }
                        },
                        highlightProvider = highlight,
                        relativeFace = front
                    )
                } else {
                    // Insert LEFT: U' L' U L U F U' F' relative to front
                    val seq = relSeq(
                        front,
                        MoveOp.U_PRIME, MoveOp.L_PRIME, MoveOp.U, MoveOp.L,
                        MoveOp.U, MoveOp.F, MoveOp.U_PRIME, MoveOp.F_PRIME
                    )
                    b.addSequence(
                        ops = seq,
                        stage = SolveStage.MIDDLE_LAYER,
                        algorithmName = "Insertar a la izquierda (frente $frontLabel)",
                        sequenceDisplay = seqDisplay(seq),
                        quickByIndex = { i, op ->
                            when (i) {
                                0 -> "Desde la cara $frontLabel: aparta la arista hacia la derecha (${op.notation})."
                                1 -> "Sube la cara $leftLabel (${op.notation}) para sacar la esquina blanca."
                                2 -> "Acerca la arista hacia la esquina blanca (${op.notation})."
                                3 -> "Baja la cara $leftLabel (${op.notation}) formando el par."
                                4 -> "Gira arriba (${op.notation}) preparando la inserción."
                                5 -> "Abre la cara $frontLabel (${op.notation}) para encajar el par."
                                6 -> "Introduce el par blanco + arista (${op.notation})."
                                else -> "Cierra la cara $frontLabel (${op.notation}) restaurando la base blanca."
                            }
                        },
                        detailByIndex = { i, op ->
                            when (i) {
                                0 -> "Mira el cubo con la cara $frontLabel al frente. El color superior (${topCol.displayName.lowercase()}) " +
                                    "coincide con la cara $leftLabel (tu izquierda): apartamos la arista con ${op.notation}."
                                1 -> "Giramos ${op.notation} en $leftLabel para sacar la esquina blanca."
                                2 -> "Giramos ${op.notation} para aproximar la arista a su esquina compañera."
                                3 -> "Bajamos $leftLabel con ${op.notation} formando un par esquina + arista."
                                4 -> "Desplazamos el par (${op.notation}) para proteger las demás piezas."
                                5 -> "Abrimos la ranura en la cara $frontLabel con ${op.notation}."
                                6 -> "Acoplamos el par en su destino con ${op.notation}."
                                else -> "Cerramos con ${op.notation} devolviendo la base blanca intacta con la arista ya colocada."
                            }
                        },
                        highlightProvider = highlight,
                        relativeFace = front
                    )
                }
            } else {
                // All U edges contain yellow, so eject the unsolved middle edge using right-insert!
                val (fRef, rRef) = midEdgeStickers(unsolvedSlot)
                val c1 = b.cube[fRef.face, fRef.index]
                val c2 = b.cube[rRef.face, rRef.index]
                val slotLabel = faceTag(b.cube, unsolvedSlot)
                val highlight: (CubeState) -> Set<StickerRef> = { c ->
                    c.findEdgeStickers(c1, c2)
                }
                val seq = relSeq(
                    unsolvedSlot,
                    MoveOp.U, MoveOp.R, MoveOp.U_PRIME, MoveOp.R_PRIME,
                    MoveOp.U_PRIME, MoveOp.F_PRIME, MoveOp.U, MoveOp.F
                )
                b.addSequence(
                    ops = seq,
                    stage = SolveStage.MIDDLE_LAYER,
                    algorithmName = "Sacar arista atascada (frente $slotLabel)",
                    sequenceDisplay = seqDisplay(seq),
                    quickByIndex = { i, op ->
                        when (i) {
                            0 -> "Arriba solo hay aristas amarillas: sacamos la arista atascada desde $slotLabel (${op.notation})."
                            in 1..6 -> "Reemplaza la arista errónea por una amarilla sin romper lo blanco (${op.notation})."
                            else -> "Cerramos con ${op.notation}: la arista atrapada ya subió a U."
                        }
                    },
                    detailByIndex = { _, op ->
                        "Ninguna arista libre está en la capa superior (todas tienen amarillo). " +
                            "Con la cara $slotLabel al frente ejecutamos ${op.notation} dentro del patrón ${seqDisplay(seq)} " +
                            "para empujar fuera la arista ${c1.displayName.lowercase()}-${c2.displayName.lowercase()} hacia arriba " +
                            "sin dañar la capa blanca."
                    },
                    highlightProvider = highlight,
                    relativeFace = unsolvedSlot
                )
            }
        }
    }

    // =========================================================================
    // STAGE 4: YELLOW CROSS (Yellow on U)
    // =========================================================================
    private fun solveYellowCross(b: Builder) {
        val yellow = CubeColor.YELLOW
        fun yellowCrossHighlight(c: CubeState): Set<StickerRef> = setOf(
            StickerRef(Face.U, 1),
            StickerRef(Face.U, 3),
            StickerRef(Face.U, 5),
            StickerRef(Face.U, 7)
        )

        var safety = 0
        while (safety++ < 4) {
            val uTop = b.cube[Face.U, 1] == yellow
            val uRight = b.cube[Face.U, 5] == yellow
            val uBottom = b.cube[Face.U, 7] == yellow
            val uLeft = b.cube[Face.U, 3] == yellow
            val count = listOf(uTop, uRight, uBottom, uLeft).count { it }
            if (count == 4) break

            val shapeLabel = when {
                count == 0 -> "Punto amarillo"
                (uTop && uBottom) || (uLeft && uRight) -> "Línea amarilla"
                else -> "L (ángulo) amarilla"
            }

            // Orient before applying F R U R' U' F':
            // - Line must be horizontal (uLeft && uRight)
            // - L must be at 9 & 12 o'clock (uTop && uLeft)
            if (count == 2) {
                val isLine = (uTop && uBottom) || (uLeft && uRight)
                if (isLine && uTop && uBottom) {
                    b.addMove(
                        op = MoveOp.U,
                        stage = SolveStage.YELLOW_CROSS,
                        quickReason = "Gira la línea amarilla para dejarla horizontal frente a ti.",
                        detailedReason = "La fórmula F R U R' U' F' transforma una línea HORIZONTAL directamente en la cruz amarilla. " +
                            "Si la dejaras vertical, volverías al ángulo.",
                        highlight = yellowCrossHighlight(b.cube)
                    )
                } else if (!isLine) {
                    var uFix = 0
                    while (!(b.cube[Face.U, 1] == yellow && b.cube[Face.U, 3] == yellow) && uFix++ < 3) {
                        b.addMove(
                            op = MoveOp.U,
                            stage = SolveStage.YELLOW_CROSS,
                            quickReason = "Coloca la 'L' amarilla en las 9 y las 12 del reloj (izquierda y atrás).",
                            detailedReason = "Orientando el ángulo amarillo en la esquina superior izquierda (9 y 12), " +
                                "la fórmula F R U R' U' F' lo convertirá en una línea lista para el siguiente paso.",
                            highlight = yellowCrossHighlight(b.cube)
                        )
                    }
                }
            }

            val seq = listOf(
                MoveOp.F, MoveOp.R, MoveOp.U, MoveOp.R_PRIME, MoveOp.U_PRIME, MoveOp.F_PRIME
            )
            b.addSequence(
                ops = seq,
                stage = SolveStage.YELLOW_CROSS,
                algorithmName = "Cruz amarilla ($shapeLabel)",
                sequenceDisplay = "F R U R' U' F'",
                quickByIndex = { i, _ ->
                    when (i) {
                        0 -> "Abre la capa frontal para reorientar las aristas amarillas."
                        1 -> "Ejecuta R dentro del patrón R U R' U' (Sexy Move)."
                        2 -> "Ejecuta U para girar los stickers amarillos."
                        3 -> "Ejecuta R' manteniendo el control de las capas de abajo."
                        4 -> "Ejecuta U' cerrando el mini-patrón."
                        else -> "Cierra F' y deja toda la capa blanca y media intactas."
                    }
                },
                detailByIndex = { i, _ ->
                    when (i) {
                        0 -> "Tenemos un patrón de '$shapeLabel'. Giramos F para subir la capa frontal a trabajar en U."
                        in 1..4 -> "Los cuatro giros centrales (R U R' U') son el famoso 'Sexy Move': " +
                            "cambian la orientación de las aristas superiores sin desarmar lo que ya resolviste abajo."
                        else -> "Deshacemos la apertura inicial con F' para que la capa media y la blanca vuelvan exactas a su sitio."
                    }
                },
                highlightProvider = ::yellowCrossHighlight,
                relativeFace = Face.F
            )
        }
    }

    // =========================================================================
    // STAGE 5: ALIGN YELLOW CROSS (Sune: R U R' U R U2 R')
    // =========================================================================
    private fun alignYellowCross(b: Builder) {
        fun matchingSides(c: CubeState): List<Face> = sides.filter { sf ->
            val (_, sRef) = uEdgeStickers(sf)
            c[sRef.face, sRef.index] == c.center(sf)
        }

        fun highlightCross(c: CubeState): Set<StickerRef> =
            sides.flatMap { sf ->
                val (u, s) = uEdgeStickers(sf)
                listOf(u, s)
            }.toSet()

        var safety = 0
        while (safety++ < 6) {
            // Find rotation of U that maximizes matching side edges
            var bestTurns = 0
            var bestMatches = matchingSides(b.cube)
            var test = b.cube
            for (t in 1..3) {
                test = test.apply(MoveOp.U)
                val m = matchingSides(test)
                if (m.size > bestMatches.size) {
                    bestMatches = m
                    bestTurns = t
                }
            }

            if (bestTurns != 0) {
                b.addMove(
                    op = MoveOp.of(Face.U, bestTurns),
                    stage = SolveStage.ALIGN_YELLOW_CROSS,
                    quickReason = "Gira arriba para alinear la mayor cantidad de colores de la cruz amarilla.",
                    detailedReason = "En esta etapa siempre existe un giro de U donde al menos 2 aristas (o las 4) " +
                        "coinciden con su centro. Primero buscamos esa mejor alineación.",
                    highlight = highlightCross(b.cube)
                )
            }

            val matches = matchingSides(b.cube)
            if (matches.size == 4) break

            // Standard Sune (R U R' U R U2 R') followed by U preserves UB and UR?
            // Let's compute exact frontFace dynamically so after Sune + U (or pure Sune), 2 adjacent edges stay fixed!
            val isOpposite = (Face.F in matches && Face.B in matches) || (Face.R in matches && Face.L in matches)
            val chosenFront = if (isOpposite) {
                Face.F
            } else {
                // Find front face whose back & right edges match (or back & left depending on Sune's fixed pair).
                // Let's verify programmatically against current cube!
                sides.firstOrNull { f ->
                    val after = b.cube.applyAll(relSeq(f, MoveOp.R, MoveOp.U, MoveOp.R_PRIME, MoveOp.U, MoveOp.R, MoveOp.U2, MoveOp.R_PRIME))
                    var bestAfter = matchingSides(after).size
                    var tmp = after
                    repeat(3) {
                        tmp = tmp.apply(MoveOp.U)
                        val cnt = matchingSides(tmp).size
                        if (cnt > bestAfter) bestAfter = cnt
                    }
                    bestAfter == 4
                } ?: Face.F
            }

            val seq = relSeq(
                chosenFront,
                MoveOp.R, MoveOp.U, MoveOp.R_PRIME, MoveOp.U, MoveOp.R, MoveOp.U2, MoveOp.R_PRIME
            )
            val suneFrontLabel = faceTag(b.cube, chosenFront)
            val suneRightLabel = faceTag(b.cube, Face.rightOf(chosenFront))
            val matchNames = matches.joinToString(" y ") { faceTag(b.cube, it) }
            val reasonPrefix = if (isOpposite) {
                "Las aristas opuestas $matchNames coinciden: desde la cara $suneFrontLabel aplicamos Sune una vez para convertirlo en dos adyacentes."
            } else {
                "Las aristas vecinas $matchNames coinciden: con la cara $suneFrontLabel al frente aplicamos Sune (${seqDisplay(seq)}) para ciclar las demás."
            }
            b.addSequence(
                ops = seq,
                stage = SolveStage.ALIGN_YELLOW_CROSS,
                algorithmName = "Sune (frente $suneFrontLabel)",
                sequenceDisplay = seqDisplay(seq),
                quickByIndex = { i, op ->
                    when (i) {
                        0 -> "Saca el bloque blanco-amarillo en $suneRightLabel (${op.notation})."
                        1 -> "Avanza una posición en la capa superior (${op.notation})."
                        2 -> "Baja $suneRightLabel dejando el par arriba (${op.notation})."
                        3 -> "Sigue girando el par por la capa superior (${op.notation})."
                        4 -> "Vuelve a subir $suneRightLabel para recoger el par (${op.notation})."
                        5 -> "Media vuelta arriba (${op.notation}) para volver a unir el par."
                        else -> "Baja $suneRightLabel (${op.notation}) para cerrar Sune y alinear la cruz."
                    }
                },
                detailByIndex = { _, _ ->
                    "$reasonPrefix El patrón Sune (${seqDisplay(seq)}) cicla las 3 aristas superiores " +
                        "sin afectar la capa blanca ni la capa media."
                },
                highlightProvider = ::highlightCross,
                relativeFace = chosenFront
            )
        }
    }

    // =========================================================================
    // STAGE 6: POSITION YELLOW CORNERS (Niklas: U R U' L' U R' U' L)
    // =========================================================================
    private fun positionYellowCorners(b: Builder) {
        fun cornerInRightSlot(c: CubeState, front: Face): Boolean {
            val right = Face.rightOf(front)
            val (uR, fR, rR) = ufrCornerStickers(front)
            val actual = setOf(c[uR.face, uR.index], c[fR.face, fR.index], c[rR.face, rR.index])
            val expected = setOf(CubeColor.YELLOW, c.center(front), c.center(right))
            return actual == expected
        }

        fun highlightAllYellowCorners(c: CubeState): Set<StickerRef> =
            sides.flatMap { sf ->
                val (u, f, r) = ufrCornerStickers(sf)
                listOf(u, f, r)
            }.toSet()

        var safety = 0
        while (safety++ < 5) {
            val correct = sides.filter { cornerInRightSlot(b.cube, it) }
            if (correct.size == 4) break

            // Niklas (U R U' L' U R' U' L) keeps UFR fixed and cycles the other 3 corners.
            val front = correct.firstOrNull() ?: Face.F
            val highlight: (CubeState) -> Set<StickerRef> = if (correct.isNotEmpty()) {
                { c ->
                    val (u, f, r) = ufrCornerStickers(front)
                    setOf(u, f, r)
                }
            } else {
                ::highlightAllYellowCorners
            }

            val seq = relSeq(
                front,
                MoveOp.U, MoveOp.R, MoveOp.U_PRIME, MoveOp.L_PRIME,
                MoveOp.U, MoveOp.R_PRIME, MoveOp.U_PRIME, MoveOp.L
            )
            val nFrontLabel = faceTag(b.cube, front)
            val nRightLabel = faceTag(b.cube, Face.rightOf(front))
            val nLeftLabel = faceTag(b.cube, Face.leftOf(front))
            val note = if (correct.isEmpty()) {
                "Ninguna esquina está en su sitio todavía: con la cara $nFrontLabel al frente aplicamos Niklas para crear al menos una esquina correcta."
            } else {
                "Mantenemos protegida la esquina correcta entre $nFrontLabel y $nRightLabel y rotamos las otras tres con Niklas (${seqDisplay(seq)})."
            }
            b.addSequence(
                ops = seq,
                stage = SolveStage.POSITION_YELLOW_CORNERS,
                algorithmName = "Niklas (frente $nFrontLabel)",
                sequenceDisplay = seqDisplay(seq),
                quickByIndex = { i, op ->
                    when (i) {
                        0 -> "Prepara la esquina protegida (${op.notation})."
                        1 -> "Levanta el bloque en $nRightLabel (${op.notation})."
                        2 -> "Desplaza la capa superior (${op.notation})."
                        3 -> "Levanta el bloque en $nLeftLabel para intercambiar (${op.notation})."
                        4 -> "Regresa la capa superior (${op.notation})."
                        5 -> "Devuelve $nRightLabel a la base blanca (${op.notation})."
                        6 -> "Vuelve arriba preparando el cierre (${op.notation})."
                        else -> "Devuelve $nLeftLabel (${op.notation}) completando el ciclo de 3 esquinas."
                    }
                },
                detailByIndex = { _, _ ->
                    "$note No importa si el sticker amarillo todavía apunta a un lado; primero solo ubicamos cada " +
                        "esquina entre sus tres centros correspondientes."
                },
                highlightProvider = highlight,
                relativeFace = front
            )
        }
    }

    // =========================================================================
    // STAGE 7: ORIENT YELLOW CORNERS (R' D' R D on UFR)
    // =========================================================================
    private fun orientYellowCorners(b: Builder) {
        val yellow = CubeColor.YELLOW
        val front = Face.F
        val highlightSlot: (CubeState) -> Set<StickerRef> = { _ ->
            val (u, f, r) = ufrCornerStickers(front)
            setOf(u, f, r)
        }

        // Process all 4 corners rotating ONLY U to bring each unsolved corner to UFR.
        for (cornerStep in 0..3) {
            var twists = 0
            while (b.cube[Face.U, 8] != yellow && twists < 6) {
                val seq = listOf(MoveOp.R_PRIME, MoveOp.D_PRIME, MoveOp.R, MoveOp.D)
                b.addSequence(
                    ops = seq,
                    stage = SolveStage.ORIENT_YELLOW_CORNERS,
                    algorithmName = "Orientar esquina (R' D' R D)",
                    sequenceDisplay = "R' D' R D",
                    quickByIndex = { i, _ ->
                        when (i) {
                            0 -> "Baja la esquina amarilla para empezar a girarla."
                            1 -> "Mueve abajo hacia la izquierda."
                            2 -> "Vuelve a subir la derecha."
                            else -> "¡Importante! Completa el último giro D aunque lo blanco se vea desordenado."
                        }
                    },
                    detailByIndex = { i, _ ->
                        val base = "Aplicamos R' D' R D repetidamente hasta que el amarillo de esta esquina quede arriba. " +
                            "¡NO TE ASUSTES si la base blanca parece desarmarse! Es totalmente normal: cuando completes " +
                            "todas las esquinas amarillas, todo el cubo encajará mágicamente."
                        if (i == 3) "$base Recuerda NO olvidar este último D." else base
                    },
                    highlightProvider = highlightSlot,
                    relativeFace = front
                )
                twists++
            }

            if (cornerStep < 3) {
                // Only spin U if there is still an unoriented corner remaining
                val anyLeft = sides.any { sf ->
                    val (u, _, _) = ufrCornerStickers(sf)
                    b.cube[u.face, u.index] != yellow
                }
                if (anyLeft) {
                    b.addMove(
                        op = MoveOp.U,
                        stage = SolveStage.ORIENT_YELLOW_CORNERS,
                        quickReason = "¡Esquina lista! Gira SOLO la capa de arriba (U) para traer la siguiente esquina.",
                        detailedReason = "Muy importante: NO gires todo el cubo en tus manos. Mantén la misma cara frontal " +
                            "y gira únicamente U para colocar la próxima esquina amarilla sin orientar en la posición " +
                            "delantera-derecha, donde repetirás R' D' R D.",
                        highlight = highlightSlot(b.cube),
                        relativeFace = front
                    )
                } else {
                    break
                }
            }
        }

        // Final U alignment
        var alignTurns = 0
        var check = b.cube
        while (!check.isSolved() && alignTurns < 4) {
            check = check.apply(MoveOp.U)
            alignTurns++
        }
        if (alignTurns in 1..3) {
            b.addMove(
                op = MoveOp.of(Face.U, alignTurns),
                stage = SolveStage.ORIENT_YELLOW_CORNERS,
                quickReason = "¡Último giro! Alinea la capa amarilla con las demás caras.",
                detailedReason = "Todas las caras ya están orientadas. Solo falta girar la capa superior (U) para " +
                    "hacer coincidir los colores y completar el cubo Rubik.",
                highlight = emptySet(),
                relativeFace = front
            )
        }
    }
}
