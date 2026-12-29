// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
package com.rubiktutor.app.core.model

import com.rubiktutor.app.core.vision.CubePalette

enum class CubeColor(
    val displayName: String,
    val shortCode: String,
    val argb: Long,
    val pastelArgb: Long,
    val symbol: String
) {
    WHITE("Blanco", "B", 0xFFF8FAFC, 0xFFF8F6F2, "○"),
    RED("Rojo", "R", 0xFFEF4444, 0xFFEE8692, "▲"),
    GREEN("Verde", "V", 0xFF22C55E, 0xFF86D6A6, "■"),
    YELLOW("Amarillo", "A", 0xFFFACC15, 0xFFF4E88A, "◆"),
    ORANGE("Naranja", "N", 0xFFF97316, 0xFFF5AA7E, "★"),
    BLUE("Azul", "Z", 0xFF3B82F6, 0xFF80B4EA, "●");

    fun argb(palette: CubePalette = CubePalette.SOLID): Long = when (palette) {
        CubePalette.PASTEL -> pastelArgb
        else -> argb
    }

    fun textArgb(palette: CubePalette = CubePalette.SOLID): Long = when (palette) {
        CubePalette.PASTEL -> 0xFF0F172A // Dark slate text ensures WCAG AAA (contrast > 6.5:1) on all light pastel hues
        else -> when (this) {
            WHITE, YELLOW -> 0xFF0F172A
            GREEN -> 0xFF052E16
            RED, ORANGE, BLUE -> 0xFFFFFFFF
        }
    }

    fun opposite(): CubeColor = when (this) {
        WHITE -> YELLOW
        YELLOW -> WHITE
        GREEN -> BLUE
        BLUE -> GREEN
        RED -> ORANGE
        ORANGE -> RED
    }

    companion object {
        fun fromFace(face: Face): CubeColor = when (face) {
            Face.U -> WHITE
            Face.R -> RED
            Face.F -> GREEN
            Face.D -> YELLOW
            Face.L -> ORANGE
            Face.B -> BLUE
        }
    }
}

enum class Face(
    val labelEs: String,
    val shortLabelEs: String,
    val indexOffset: Int
) {
    U("Superior", "Arriba", 0),
    R("Derecha", "Derecha", 9),
    F("Frontal", "Frente", 18),
    D("Inferior", "Abajo", 27),
    L("Izquierda", "Izquierda", 36),
    B("Trasera", "Atrás", 45);

    /** Side faces ordered clockwise when viewed from above (with U on top). */
    companion object {
        val SIDE_RING = listOf(F, L, B, R) // clockwise from above: F -> L -> B -> R
        val SIDE_RING_FROM_F_CCW = listOf(F, R, B, L) // turning cube left: F -> R -> B -> L

        fun rightOf(front: Face): Face = when (front) {
            F -> R
            R -> B
            B -> L
            L -> F
            else -> R
        }

        fun leftOf(front: Face): Face = when (front) {
            F -> L
            L -> B
            B -> R
            R -> F
            else -> L
        }

        fun backOf(front: Face): Face = when (front) {
            F -> B
            B -> F
            R -> L
            L -> R
            else -> B
        }
    }
}

enum class MoveOp(
    val notation: String,
    val face: Face?,
    val turns: Int, // 1=CW 90, 2=180, 3=CCW 90
    val isFlipZ2: Boolean = false
) {
    U("U", Face.U, 1),
    U_PRIME("U'", Face.U, 3),
    U2("U2", Face.U, 2),

    R("R", Face.R, 1),
    R_PRIME("R'", Face.R, 3),
    R2("R2", Face.R, 2),

    F("F", Face.F, 1),
    F_PRIME("F'", Face.F, 3),
    F2("F2", Face.F, 2),

    D("D", Face.D, 1),
    D_PRIME("D'", Face.D, 3),
    D2("D2", Face.D, 2),

    L("L", Face.L, 1),
    L_PRIME("L'", Face.L, 3),
    L2("L2", Face.L, 2),

    B("B", Face.B, 1),
    B_PRIME("B'", Face.B, 3),
    B2("B2", Face.B, 2),

    Z2("VOLTEAR", null, 2, isFlipZ2 = true);

    val directionLabelEs: String
        get() = when {
            isFlipZ2 -> "Voltea el cubo boca abajo (180°)"
            turns == 1 -> "Cara ${face!!.labelEs} · 90° horario"
            turns == 3 -> "Cara ${face!!.labelEs} · 90° antihorario"
            else -> "Cara ${face!!.labelEs} · Media vuelta (180°)"
        }

    fun inverse(): MoveOp = when (this) {
        U -> U_PRIME
        U_PRIME -> U
        U2 -> U2
        R -> R_PRIME
        R_PRIME -> R
        R2 -> R2
        F -> F_PRIME
        F_PRIME -> F
        F2 -> F2
        D -> D_PRIME
        D_PRIME -> D
        D2 -> D2
        L -> L_PRIME
        L_PRIME -> L
        L2 -> L2
        B -> B_PRIME
        B_PRIME -> B
        B2 -> B2
        Z2 -> Z2
    }

    companion object {
        fun of(face: Face, turns: Int): MoveOp {
            val norm = ((turns % 4) + 4) % 4
            require(norm in 1..3) { "turns must normalize to 1..3, got $turns" }
            return when (face) {
                Face.U -> when (norm) { 1 -> U; 2 -> U2; else -> U_PRIME }
                Face.R -> when (norm) { 1 -> R; 2 -> R2; else -> R_PRIME }
                Face.F -> when (norm) { 1 -> F; 2 -> F2; else -> F_PRIME }
                Face.D -> when (norm) { 1 -> D; 2 -> D2; else -> D_PRIME }
                Face.L -> when (norm) { 1 -> L; 2 -> L2; else -> L_PRIME }
                Face.B -> when (norm) { 1 -> B; 2 -> B2; else -> B_PRIME }
            }
        }

        val FACE_MOVES = entries.filter { !it.isFlipZ2 }
    }
}

enum class SolveStage(
    val shortTitle: String,
    val title: String,
    val summary: String,
    val badgeNumber: String
) {
    WHITE_CROSS(
        shortTitle = "Cruz B.",
        title = "Cruz blanca",
        summary = "Forma un '+' blanco arriba haciendo coincidir cada arista con el color del centro lateral.",
        badgeNumber = "1"
    ),
    WHITE_CORNERS(
        shortTitle = "Esq. B.",
        title = "Esquinas blancas",
        summary = "Completa toda la cara blanca y el primer cinturón de colores alrededor del cubo.",
        badgeNumber = "2"
    ),
    FLIP_CUBE(
        shortTitle = "Voltear",
        title = "Voltea el cubo",
        summary = "La capa blanca ya está lista: pásala abajo para trabajar cómodamente con el amarillo arriba.",
        badgeNumber = "↻"
    ),
    MIDDLE_LAYER(
        shortTitle = "Media",
        title = "Capa media",
        summary = "Coloca las 4 aristas sin amarillo en los laterales del segundo piso sin desarmar lo blanco.",
        badgeNumber = "3"
    ),
    YELLOW_CROSS(
        shortTitle = "Cruz A.",
        title = "Cruz amarilla",
        summary = "Orienta las 4 aristas superiores para formar la cruz amarilla (pasando por punto, L o línea).",
        badgeNumber = "4"
    ),
    ALIGN_YELLOW_CROSS(
        shortTitle = "Alinear",
        title = "Alinear cruz amarilla",
        summary = "Haz que los colores laterales de la cruz amarilla coincidan con los centros de cada cara.",
        badgeNumber = "5"
    ),
    POSITION_YELLOW_CORNERS(
        shortTitle = "Ubicar",
        title = "Ubicar esquinas amarillas",
        summary = "Mueve cada esquina amarilla a su posición correcta (sin importar todavía hacia dónde mire el amarillo).",
        badgeNumber = "6"
    ),
    ORIENT_YELLOW_CORNERS(
        shortTitle = "Final",
        title = "Orientar esquinas amarillas",
        summary = "Gira cada esquina amarilla en su sitio usando R' D' R D hasta completar todo el cubo.",
        badgeNumber = "7"
    );

    companion object {
        val LEARNING_STAGES = listOf(
            WHITE_CROSS,
            WHITE_CORNERS,
            MIDDLE_LAYER,
            YELLOW_CROSS,
            ALIGN_YELLOW_CROSS,
            POSITION_YELLOW_CORNERS,
            ORIENT_YELLOW_CORNERS
        )
    }
}

data class StickerRef(val face: Face, val index: Int)

data class SolveStep(
    val index: Int,
    val op: MoveOp,
    val stage: SolveStage,
    val title: String,
    val quickReason: String,
    val detailedReason: String,
    val algorithmName: String? = null,
    val sequenceIndex: Int = 1,
    val sequenceTotal: Int = 1,
    val sequenceDisplay: String? = null,
    val orientationTip: String,
    val highlightStickers: Set<StickerRef> = emptySet(),
    val cubeBefore: CubeState,
    val cubeAfter: CubeState,
    val relativeFace: Face? = null
)

class CubeState private constructor(private val stickers: Array<CubeColor>) {

    init {
        require(stickers.size == 54) { "CubeState requires 54 stickers, got ${stickers.size}" }
    }

    operator fun get(face: Face, index: Int): CubeColor = stickers[face.indexOffset + index]

    fun center(face: Face): CubeColor = get(face, 4)

    fun faceStickers(face: Face): List<CubeColor> =
        (0..8).map { stickers[face.indexOffset + it] }

    fun allStickers(): List<CubeColor> = stickers.toList()

    fun serialize(): String = stickers.joinToString("") { it.shortCode }

    /** Whole-cube 90° clockwise rotation around Y axis (looking down from U: F -> L -> B -> R). */
    fun rotateWholeY(): CubeState {
        val out = stickers.copyOf()
        fun copyFace(src: Face, dst: Face) {
            System.arraycopy(stickers, src.indexOffset, out, dst.indexOffset, 9)
        }
        rotateFaceCW(out, Face.U)
        // D rotates CCW when whole cube rotates Y CW
        repeat(3) { rotateFaceCW(out, Face.D) }
        copyFace(Face.F, Face.L)
        copyFace(Face.L, Face.B)
        copyFace(Face.B, Face.R)
        copyFace(Face.R, Face.F)
        return CubeState(out)
    }

    /** Whole-cube 90° clockwise rotation around X axis (tilting F -> U -> B -> D). */
    fun rotateWholeX(): CubeState {
        val out = stickers.copyOf()
        fun copyRot(src: Face, dst: Face, cwTurns: Int) {
            val tmp = Array(9) { stickers[src.indexOffset + it] }
            repeat(cwTurns) {
                val c0 = tmp[0]; val c1 = tmp[1]; val c2 = tmp[2]
                val c3 = tmp[3]; val c5 = tmp[5]
                val c6 = tmp[6]; val c7 = tmp[7]; val c8 = tmp[8]
                tmp[0] = c6; tmp[1] = c3; tmp[2] = c0
                tmp[3] = c7; tmp[5] = c1
                tmp[6] = c8; tmp[7] = c5; tmp[8] = c2
            }
            for (i in 0..8) out[dst.indexOffset + i] = tmp[i]
        }
        // R turns CW, L turns CCW
        copyRot(Face.R, Face.R, 1)
        copyRot(Face.L, Face.L, 3)
        // F -> U (0 rot), U -> B (180 rot), B -> D (180 rot), D -> F (0 rot)
        copyRot(Face.F, Face.U, 0)
        copyRot(Face.U, Face.B, 2)
        copyRot(Face.B, Face.D, 2)
        copyRot(Face.D, Face.F, 0)
        return CubeState(out)
    }

    /**
     * If the 6 centers match standard Western chirality in another global orientation,
     * returns the reoriented CubeState with White=U, Yellow=D, Green=F, Red=R, Blue=B, Orange=L.
     * Returns null if centers cannot be mapped by a rigid 3D rotation.
     */
    fun reorientToStandardCenters(): CubeState? {
        // Generate all 24 unique rigid rotations using BFS over wholeX and wholeY
        val seen = mutableSetOf<CubeState>()
        val queue = ArrayDeque<CubeState>()
        queue.add(this)
        seen.add(this)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur.center(Face.U) == CubeColor.WHITE &&
                cur.center(Face.D) == CubeColor.YELLOW &&
                cur.center(Face.F) == CubeColor.GREEN &&
                cur.center(Face.B) == CubeColor.BLUE &&
                cur.center(Face.R) == CubeColor.RED &&
                cur.center(Face.L) == CubeColor.ORANGE
            ) {
                return cur
            }
            val nx = cur.rotateWholeX()
            if (seen.add(nx)) queue.add(nx)
            val ny = cur.rotateWholeY()
            if (seen.add(ny)) queue.add(ny)
        }
        return null
    }

    fun withSticker(face: Face, index: Int, color: CubeColor): CubeState {
        val copy = stickers.copyOf()
        copy[face.indexOffset + index] = color
        return CubeState(copy)
    }

    fun withFace(face: Face, colors: List<CubeColor>): CubeState {
        require(colors.size == 9) { "Each face must have 9 stickers" }
        val copy = stickers.copyOf()
        for (i in 0..8) {
            copy[face.indexOffset + i] = colors[i]
        }
        return CubeState(copy)
    }

    fun isSolved(): Boolean {
        for (face in Face.entries) {
            val c = center(face)
            for (i in 0..8) {
                if (get(face, i) != c) return false
            }
        }
        return true
    }

    fun apply(op: MoveOp): CubeState {
        if (op.isFlipZ2) return applyZ2()
        val s = stickers.copyOf()
        repeat(op.turns) {
            when (op.face!!) {
                Face.U -> turnU(s)
                Face.D -> turnD(s)
                Face.F -> turnF(s)
                Face.B -> turnB(s)
                Face.R -> turnR(s)
                Face.L -> turnL(s)
            }
        }
        return CubeState(s)
    }

    fun applyAll(ops: Iterable<MoveOp>): CubeState {
        var cur = this
        for (op in ops) cur = cur.apply(op)
        return cur
    }

    /** Whole-cube 180-degree rotation around Z axis: U<->D, R<->L, F & B rotated 180. */
    private fun applyZ2(): CubeState {
        val out = stickers.copyOf()
        fun rot180(srcFace: Face, dstFace: Face) {
            val srcOff = srcFace.indexOffset
            val dstOff = dstFace.indexOffset
            for (i in 0..8) {
                out[dstOff + i] = stickers[srcOff + (8 - i)]
            }
        }
        rot180(Face.U, Face.D)
        rot180(Face.D, Face.U)
        rot180(Face.R, Face.L)
        rot180(Face.L, Face.R)
        rot180(Face.F, Face.F)
        rot180(Face.B, Face.B)
        return CubeState(out)
    }

    /** Find all sticker refs belonging to the edge containing exactly {c1, c2}. */
    fun findEdgeStickers(c1: CubeColor, c2: CubeColor): Set<StickerRef> {
        val target = setOf(c1, c2)
        for ((a, b) in ALL_EDGES) {
            if (setOf(get(a.face, a.index), get(b.face, b.index)) == target) {
                return setOf(a, b)
            }
        }
        return emptySet()
    }

    /** Find all sticker refs belonging to the corner containing exactly {c1, c2, c3}. */
    fun findCornerStickers(c1: CubeColor, c2: CubeColor, c3: CubeColor): Set<StickerRef> {
        val target = setOf(c1, c2, c3)
        for ((a, b, c) in ALL_CORNERS) {
            if (setOf(get(a.face, a.index), get(b.face, b.index), get(c.face, c.index)) == target) {
                return setOf(a, b, c)
            }
        }
        return emptySet()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CubeState) return false
        return stickers.contentEquals(other.stickers)
    }

    override fun hashCode(): Int = stickers.contentHashCode()

    override fun toString(): String = buildString {
        for (face in Face.entries) {
            append(face.name).append(':')
            for (i in 0..8) append(get(face, i).shortCode)
            append(' ')
        }
    }.trim()

    companion object {
        val ALL_EDGES: List<Pair<StickerRef, StickerRef>> = listOf(
            // Top layer (U)
            StickerRef(Face.U, 7) to StickerRef(Face.F, 1), // UF
            StickerRef(Face.U, 5) to StickerRef(Face.R, 1), // UR
            StickerRef(Face.U, 1) to StickerRef(Face.B, 1), // UB
            StickerRef(Face.U, 3) to StickerRef(Face.L, 1), // UL
            // Middle layer
            StickerRef(Face.F, 5) to StickerRef(Face.R, 3), // FR
            StickerRef(Face.R, 5) to StickerRef(Face.B, 3), // RB
            StickerRef(Face.B, 5) to StickerRef(Face.L, 3), // BL
            StickerRef(Face.L, 5) to StickerRef(Face.F, 3), // LF
            // Bottom layer (D)
            StickerRef(Face.D, 1) to StickerRef(Face.F, 7), // DF
            StickerRef(Face.D, 5) to StickerRef(Face.R, 7), // DR
            StickerRef(Face.D, 7) to StickerRef(Face.B, 7), // DB
            StickerRef(Face.D, 3) to StickerRef(Face.L, 7)  // DL
        )

        /**
         * All 8 corners listed in clockwise sticker order (first sticker is always U or D).
         * Standard chirality:
         * Top corners (U first): URF, UFL, ULB, UBR
         * Bottom corners (D first): DFR, DLF, DBL, DRB
         */
        val ALL_CORNERS: List<Triple<StickerRef, StickerRef, StickerRef>> = listOf(
            Triple(StickerRef(Face.U, 8), StickerRef(Face.R, 0), StickerRef(Face.F, 2)), // URF
            Triple(StickerRef(Face.U, 6), StickerRef(Face.F, 0), StickerRef(Face.L, 2)), // UFL
            Triple(StickerRef(Face.U, 0), StickerRef(Face.L, 0), StickerRef(Face.B, 2)), // ULB
            Triple(StickerRef(Face.U, 2), StickerRef(Face.B, 0), StickerRef(Face.R, 2)), // UBR
            Triple(StickerRef(Face.D, 2), StickerRef(Face.F, 8), StickerRef(Face.R, 6)), // DFR
            Triple(StickerRef(Face.D, 0), StickerRef(Face.L, 8), StickerRef(Face.F, 6)), // DLF
            Triple(StickerRef(Face.D, 6), StickerRef(Face.B, 8), StickerRef(Face.L, 6)), // DBL
            Triple(StickerRef(Face.D, 8), StickerRef(Face.R, 8), StickerRef(Face.B, 6))  // DRB
        )

        fun solved(): CubeState {
            val arr = Array(54) { idx ->
                val face = Face.entries[idx / 9]
                CubeColor.fromFace(face)
            }
            return CubeState(arr)
        }

        fun fromStickers(stickers: List<CubeColor>): CubeState {
            require(stickers.size == 54) { "Expected 54 stickers" }
            return CubeState(stickers.toTypedArray())
        }

        fun deserialize(encoded: String): CubeState? {
            if (encoded.length != 54) return null
            val byCode = CubeColor.entries.associateBy { it.shortCode[0] }
            val list = encoded.map { byCode[it] ?: return null }
            return fromStickers(list)
        }

        fun scrambled(seed: Long, moveCount: Int = 20): Pair<CubeState, List<MoveOp>> {
            val rng = java.util.Random(seed)
            val seq = mutableListOf<MoveOp>()
            var lastFace: Face? = null
            repeat(moveCount) {
                val faces = Face.entries.filter { it != lastFace }
                val f = faces[rng.nextInt(faces.size)]
                val turns = 1 + rng.nextInt(3)
                seq.add(MoveOp.of(f, turns))
                lastFace = f
            }
            return solved().applyAll(seq) to seq
        }

        private fun rotateFaceCW(s: Array<CubeColor>, face: Face) {
            val o = face.indexOffset
            val c0 = s[o]; val c1 = s[o + 1]; val c2 = s[o + 2]
            val c3 = s[o + 3]; val c5 = s[o + 5]
            val c6 = s[o + 6]; val c7 = s[o + 7]; val c8 = s[o + 8]
            s[o] = c6; s[o + 1] = c3; s[o + 2] = c0
            s[o + 3] = c7; s[o + 5] = c1
            s[o + 6] = c8; s[o + 7] = c5; s[o + 8] = c2
        }

        private fun cycle4(
            s: Array<CubeColor>,
            fA: Face, a0: Int, a1: Int, a2: Int,
            fB: Face, b0: Int, b1: Int, b2: Int,
            fC: Face, c0: Int, c1: Int, c2: Int,
            fD: Face, d0: Int, d1: Int, d2: Int
        ) {
            // Moves A -> B -> C -> D -> A
            val oA = fA.indexOffset; val oB = fB.indexOffset
            val oC = fC.indexOffset; val oD = fD.indexOffset
            val t0 = s[oD + d0]; val t1 = s[oD + d1]; val t2 = s[oD + d2]
            s[oD + d0] = s[oC + c0]; s[oD + d1] = s[oC + c1]; s[oD + d2] = s[oC + c2]
            s[oC + c0] = s[oB + b0]; s[oC + c1] = s[oB + b1]; s[oC + c2] = s[oB + b2]
            s[oB + b0] = s[oA + a0]; s[oB + b1] = s[oA + a1]; s[oB + b2] = s[oA + a2]
            s[oA + a0] = t0; s[oA + a1] = t1; s[oA + a2] = t2
        }

        private fun turnU(s: Array<CubeColor>) {
            rotateFaceCW(s, Face.U)
            cycle4(s, Face.F, 0, 1, 2, Face.L, 0, 1, 2, Face.B, 0, 1, 2, Face.R, 0, 1, 2)
        }

        private fun turnD(s: Array<CubeColor>) {
            rotateFaceCW(s, Face.D)
            cycle4(s, Face.F, 6, 7, 8, Face.R, 6, 7, 8, Face.B, 6, 7, 8, Face.L, 6, 7, 8)
        }

        private fun turnF(s: Array<CubeColor>) {
            rotateFaceCW(s, Face.F)
            cycle4(s, Face.U, 6, 7, 8, Face.R, 0, 3, 6, Face.D, 2, 1, 0, Face.L, 8, 5, 2)
        }

        private fun turnB(s: Array<CubeColor>) {
            rotateFaceCW(s, Face.B)
            cycle4(s, Face.U, 2, 1, 0, Face.L, 0, 3, 6, Face.D, 6, 7, 8, Face.R, 8, 5, 2)
        }

        private fun turnR(s: Array<CubeColor>) {
            rotateFaceCW(s, Face.R)
            cycle4(s, Face.F, 2, 5, 8, Face.U, 2, 5, 8, Face.B, 6, 3, 0, Face.D, 2, 5, 8)
        }

        private fun turnL(s: Array<CubeColor>) {
            rotateFaceCW(s, Face.L)
            cycle4(s, Face.U, 0, 3, 6, Face.F, 0, 3, 6, Face.D, 0, 3, 6, Face.B, 8, 5, 2)
        }
    }
}
