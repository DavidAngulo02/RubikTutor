// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.core.solver

import com.rubiktutor.app.core.model.CubeColor
import com.rubiktutor.app.core.model.CubeState
import com.rubiktutor.app.core.model.Face

data class ValidationResult(
    val isValid: Boolean,
    val colorCounts: Map<CubeColor, Int>,
    val errors: List<String>,
    val reorientedCube: CubeState? = null
)

object CubeValidator {

    fun validate(cube: CubeState): ValidationResult {
        val errors = mutableListOf<String>()
        val counts = CubeColor.entries.associateWith { 0 }.toMutableMap()
        for (color in cube.allStickers()) {
            counts[color] = (counts[color] ?: 0) + 1
        }

        // 1. Check 9 stickers per color
        val wrongCounts = counts.filter { it.value != 9 }
        if (wrongCounts.isNotEmpty()) {
            val detail = wrongCounts.entries.joinToString(", ") { (c, n) ->
                "${c.displayName}: $n"
            }
            errors.add("Cada color debe aparecer exactamente 9 veces. Revisa: $detail.")
            return ValidationResult(false, counts, errors)
        }

        // 2. Check 6 distinct centers
        val centers = Face.entries.map { cube.center(it) }
        if (centers.toSet().size != 6) {
            errors.add("Los 6 centros deben tener colores distintos entre sí. Verifica las caras escaneadas.")
            return ValidationResult(false, counts, errors)
        }

        // 3. Check standard solver center requirement (auto-reorient if valid 3D rotation!)
        val cU = cube.center(Face.U)
        val cD = cube.center(Face.D)
        val cF = cube.center(Face.F)
        val cB = cube.center(Face.B)
        val cR = cube.center(Face.R)
        val cL = cube.center(Face.L)
        if (cU != CubeColor.WHITE || cD != CubeColor.YELLOW ||
            cF != CubeColor.GREEN || cB != CubeColor.BLUE ||
            cR != CubeColor.RED || cL != CubeColor.ORANGE
        ) {
            val reoriented = cube.reorientToStandardCenters()
            if (reoriented != null) {
                val res = validate(reoriented)
                return res.copy(reorientedCube = reoriented)
            }
            errors.add(
                "Los centros no coinciden con la orientación estándar de un cubo 3×3 " +
                    "(Blanco opuesto a Amarillo, Verde a Azul, Rojo a Naranja). Revisa el orden de escaneo."
            )
            return ValidationResult(false, counts, errors)
        }

        // 4. Validate all 12 edges (existence, uniqueness, flip parity, permutation)
        val solvedEdges = CubeState.ALL_EDGES.map { (a, b) ->
            Pair(cube.center(a.face), cube.center(b.face))
        }
        val solvedEdgeSets = solvedEdges.map { setOf(it.first, it.second) }
        val edgePerm = IntArray(12) { -1 }
        var edgeFlipSum = 0

        for ((i, edge) in CubeState.ALL_EDGES.withIndex()) {
            val colA = cube[edge.first.face, edge.first.index]
            val colB = cube[edge.second.face, edge.second.index]
            if (colA == colB || colA.opposite() == colB) {
                errors.add(
                    "Se detectó una arista imposible (${colA.displayName}-${colB.displayName}). " +
                        "Probablemente un sticker se leyó con el color equivocado."
                )
                return ValidationResult(false, counts, errors)
            }
            val matchIdx = solvedEdgeSets.indexOf(setOf(colA, colB))
            if (matchIdx == -1 || edgePerm.contains(matchIdx)) {
                errors.add(
                    "La arista ${colA.displayName}-${colB.displayName} está repetida o falta otra. " +
                        "Revisa las fotos de esas caras."
                )
                return ValidationResult(false, counts, errors)
            }
            edgePerm[i] = matchIdx
            // First sticker of solved edge is ref color (U/D if present, else F/B)
            val refPrimary = solvedEdges[matchIdx].first
            if (colA != refPrimary) edgeFlipSum++
        }

        // 5. Validate all 8 corners (existence, uniqueness, chirality, twist parity, permutation)
        val solvedCorners = CubeState.ALL_CORNERS.map { (a, b, c) ->
            Triple(cube.center(a.face), cube.center(b.face), cube.center(c.face))
        }
        val solvedCornerSets = solvedCorners.map { setOf(it.first, it.second, it.third) }
        val cornerPerm = IntArray(8) { -1 }
        var cornerTwistSum = 0

        for ((i, corner) in CubeState.ALL_CORNERS.withIndex()) {
            val colA = cube[corner.first.face, corner.first.index]
            val colB = cube[corner.second.face, corner.second.index]
            val colC = cube[corner.third.face, corner.third.index]
            val matchIdx = solvedCornerSets.indexOf(setOf(colA, colB, colC))
            if (matchIdx == -1 || cornerPerm.contains(matchIdx)) {
                errors.add(
                    "La esquina ${colA.displayName}-${colB.displayName}-${colC.displayName} no es válida o está repetida. " +
                        "Revisa las esquinas donde haya colores parecidos (como rojo/naranja o blanco/amarillo)."
                )
                return ValidationResult(false, counts, errors)
            }
            cornerPerm[i] = matchIdx

            val ref = solvedCorners[matchIdx]
            val refList = listOf(ref.first, ref.second, ref.third)
            val curList = listOf(colA, colB, colC)
            val twist = curList.indexOf(ref.first)
            // Verify cyclic order matches solved chirality
            val expectedB = refList[1]
            val actualB = curList[(twist + 1) % 3]
            val expectedC = refList[2]
            val actualC = curList[(twist + 2) % 3]
            if (actualB != expectedB || actualC != expectedC) {
                errors.add(
                    "La esquina ${colA.displayName}-${colB.displayName}-${colC.displayName} tiene dos stickers invertidos. " +
                        "Verifica esa esquina en el editor."
                )
                return ValidationResult(false, counts, errors)
            }
            cornerTwistSum += twist
        }

        // 6. Parity checks
        if (edgeFlipSum % 2 != 0) {
            errors.add(
                "Error de paridad de aristas: una sola arista quedó volteada. " +
                    "Revisa el escaneo o verifica si el cubo físico se desarmó y volvió a armar al revés."
            )
        }
        if (cornerTwistSum % 3 != 0) {
            errors.add(
                "Error de paridad de esquinas: una esquina quedó torcida. " +
                    "Si el cubo es físico, revisa si una esquina está girada o si un sticker se leyó mal."
            )
        }
        val edgeParity = permutationParity(edgePerm)
        val cornerParity = permutationParity(cornerPerm)
        if (edgeParity != cornerParity) {
            errors.add(
                "Error de paridad de permutación: dos piezas están intercambiadas de forma imposible. " +
                    "Revisa el escaneo o si el cubo fue reensamblado físicamente."
            )
        }

        return ValidationResult(errors.isEmpty(), counts, errors)
    }

    private fun permutationParity(perm: IntArray): Int {
        var inversions = 0
        for (i in perm.indices) {
            for (j in i + 1 until perm.size) {
                if (perm[i] > perm[j]) inversions++
            }
        }
        return inversions % 2
    }
}
