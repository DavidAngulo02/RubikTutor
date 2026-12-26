// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.

export type CubeColor = 'W' | 'R' | 'G' | 'Y' | 'O' | 'B';
export type Face = 'U' | 'R' | 'F' | 'D' | 'L' | 'B';
export type SolverMode = 'pro' | 'optimal' | 'beginner';
export type FaceLabelMode = 'hands' | 'colors' | 'notation';
export type CubePalette = 'auto' | 'solid' | 'pastel';

export interface ColorMeta {
  id: CubeColor;
  displayName: string;
  shortCode: string; // B, R, V, A, N, Z (Spanish codes matching Android app)
  hex: string;
  pastelHex: string;
  textOnColor: string;
  symbol: string;
  opposite: CubeColor;
  solvedFace: Face;
}

export const CUBE_COLORS: readonly CubeColor[] = ['W', 'R', 'G', 'Y', 'O', 'B'];

export const COLOR_META: Record<CubeColor, ColorMeta> = {
  W: {
    id: 'W',
    displayName: 'Blanco',
    shortCode: 'B',
    hex: '#F8FAFC',
    pastelHex: '#F8F6F2',
    textOnColor: '#0F172A',
    symbol: '○',
    opposite: 'Y',
    solvedFace: 'U',
  },
  R: {
    id: 'R',
    displayName: 'Rojo',
    shortCode: 'R',
    hex: '#EF4444',
    pastelHex: '#EE8692',
    textOnColor: '#FFFFFF',
    symbol: '▲',
    opposite: 'O',
    solvedFace: 'R',
  },
  G: {
    id: 'G',
    displayName: 'Verde',
    shortCode: 'V',
    hex: '#22C55E',
    pastelHex: '#86D6A6',
    textOnColor: '#052E16',
    symbol: '■',
    opposite: 'B',
    solvedFace: 'F',
  },
  Y: {
    id: 'Y',
    displayName: 'Amarillo',
    shortCode: 'A',
    hex: '#FACC15',
    pastelHex: '#F4E88A',
    textOnColor: '#0F172A',
    symbol: '◆',
    opposite: 'W',
    solvedFace: 'D',
  },
  O: {
    id: 'O',
    displayName: 'Naranja',
    shortCode: 'N',
    hex: '#F97316',
    pastelHex: '#F5AA7E',
    textOnColor: '#FFFFFF',
    symbol: '★',
    opposite: 'R',
    solvedFace: 'L',
  },
  B: {
    id: 'B',
    displayName: 'Azul',
    shortCode: 'Z',
    hex: '#3B82F6',
    pastelHex: '#80B4EA',
    textOnColor: '#FFFFFF',
    symbol: '●',
    opposite: 'G',
    solvedFace: 'B',
  },
};

export const COLOR_BY_SPANISH_CODE: Record<string, CubeColor> = {
  B: 'W',
  R: 'R',
  V: 'G',
  A: 'Y',
  N: 'O',
  Z: 'B',
};

export const FACES: readonly Face[] = ['U', 'R', 'F', 'D', 'L', 'B'];
export const SIDE_FACES: readonly Face[] = ['F', 'R', 'B', 'L'];

export const FACE_META: Record<
  Face,
  { id: Face; labelEs: string; shortLabelEs: string; indexOffset: number; defaultColor: CubeColor }
> = {
  U: { id: 'U', labelEs: 'Superior', shortLabelEs: 'Arriba', indexOffset: 0, defaultColor: 'W' },
  R: { id: 'R', labelEs: 'Derecha', shortLabelEs: 'Derecha', indexOffset: 9, defaultColor: 'R' },
  F: { id: 'F', labelEs: 'Frontal', shortLabelEs: 'Frente', indexOffset: 18, defaultColor: 'G' },
  D: { id: 'D', labelEs: 'Inferior', shortLabelEs: 'Abajo', indexOffset: 27, defaultColor: 'Y' },
  L: { id: 'L', labelEs: 'Izquierda', shortLabelEs: 'Izquierda', indexOffset: 36, defaultColor: 'O' },
  B: { id: 'B', labelEs: 'Trasera', shortLabelEs: 'Atrás', indexOffset: 45, defaultColor: 'B' },
};

export function rightOf(front: Face): Face {
  switch (front) {
    case 'F': return 'R';
    case 'R': return 'B';
    case 'B': return 'L';
    case 'L': return 'F';
    default: return 'R';
  }
}

export function leftOf(front: Face): Face {
  switch (front) {
    case 'F': return 'L';
    case 'L': return 'B';
    case 'B': return 'R';
    case 'R': return 'F';
    default: return 'L';
  }
}

export function backOf(front: Face): Face {
  switch (front) {
    case 'F': return 'B';
    case 'B': return 'F';
    case 'R': return 'L';
    case 'L': return 'R';
    default: return 'B';
  }
}

export type MoveNotation =
  | 'U' | "U'" | 'U2'
  | 'R' | "R'" | 'R2'
  | 'F' | "F'" | 'F2'
  | 'D' | "D'" | 'D2'
  | 'L' | "L'" | 'L2'
  | 'B' | "B'" | 'B2'
  | 'Z2';

export interface MoveOp {
  notation: MoveNotation;
  face: Face | null;
  turns: 1 | 2 | 3; // 1=CW 90, 2=180, 3=CCW 90
  isFlipZ2: boolean;
}

export const MOVE_OPS: Record<MoveNotation, MoveOp> = {
  U: { notation: 'U', face: 'U', turns: 1, isFlipZ2: false },
  "U'": { notation: "U'", face: 'U', turns: 3, isFlipZ2: false },
  U2: { notation: 'U2', face: 'U', turns: 2, isFlipZ2: false },
  R: { notation: 'R', face: 'R', turns: 1, isFlipZ2: false },
  "R'": { notation: "R'", face: 'R', turns: 3, isFlipZ2: false },
  R2: { notation: 'R2', face: 'R', turns: 2, isFlipZ2: false },
  F: { notation: 'F', face: 'F', turns: 1, isFlipZ2: false },
  "F'": { notation: "F'", face: 'F', turns: 3, isFlipZ2: false },
  F2: { notation: 'F2', face: 'F', turns: 2, isFlipZ2: false },
  D: { notation: 'D', face: 'D', turns: 1, isFlipZ2: false },
  "D'": { notation: "D'", face: 'D', turns: 3, isFlipZ2: false },
  D2: { notation: 'D2', face: 'D', turns: 2, isFlipZ2: false },
  L: { notation: 'L', face: 'L', turns: 1, isFlipZ2: false },
  "L'": { notation: "L'", face: 'L', turns: 3, isFlipZ2: false },
  L2: { notation: 'L2', face: 'L', turns: 2, isFlipZ2: false },
  B: { notation: 'B', face: 'B', turns: 1, isFlipZ2: false },
  "B'": { notation: "B'", face: 'B', turns: 3, isFlipZ2: false },
  B2: { notation: 'B2', face: 'B', turns: 2, isFlipZ2: false },
  Z2: { notation: 'Z2', face: null, turns: 2, isFlipZ2: true },
};

export const FACE_MOVES: readonly MoveOp[] = [
  MOVE_OPS.U, MOVE_OPS["U'"], MOVE_OPS.U2,
  MOVE_OPS.R, MOVE_OPS["R'"], MOVE_OPS.R2,
  MOVE_OPS.F, MOVE_OPS["F'"], MOVE_OPS.F2,
  MOVE_OPS.D, MOVE_OPS["D'"], MOVE_OPS.D2,
  MOVE_OPS.L, MOVE_OPS["L'"], MOVE_OPS.L2,
  MOVE_OPS.B, MOVE_OPS["B'"], MOVE_OPS.B2,
];

export function moveOf(face: Face, turns: number): MoveOp {
  const norm = ((turns % 4) + 4) % 4;
  if (norm === 0) throw new Error('turns must normalize to 1..3');
  const suffix = norm === 1 ? '' : norm === 2 ? '2' : "'";
  return MOVE_OPS[`${face}${suffix}` as MoveNotation];
}

export function inverseMove(op: MoveOp): MoveOp {
  if (op.isFlipZ2) return MOVE_OPS.Z2;
  return moveOf(op.face!, (4 - op.turns) % 4);
}

export function moveLabelEs(op: MoveOp): string {
  if (op.isFlipZ2) return 'Voltea el cubo boca abajo (180°)';
  const faceName = FACE_META[op.face!].labelEs;
  if (op.turns === 1) return `Cara ${faceName} · 90° horario`;
  if (op.turns === 3) return `Cara ${faceName} · 90° antihorario`;
  return `Cara ${faceName} · Media vuelta (180°)`;
}

export function parseMoveToken(token: string): MoveOp | null {
  const t = token.trim();
  if (t in MOVE_OPS) return MOVE_OPS[t as MoveNotation];
  if (t === 'VOLTEAR' || t === 'z2') return MOVE_OPS.Z2;
  return null;
}

export function parseMoveSequence(seq: string): MoveOp[] {
  return seq
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .map((tok) => {
      const op = parseMoveToken(tok);
      if (!op) throw new Error(`Unknown move token: ${tok}`);
      return op;
    });
}

export type SolveStage =
  | 'DIRECT_FINISH'
  | 'WHITE_CROSS'
  | 'WHITE_CORNERS'
  | 'FLIP_CUBE'
  | 'MIDDLE_LAYER'
  | 'F2L_PRO'
  | 'YELLOW_CROSS'
  | 'OLL_PRO'
  | 'ALIGN_YELLOW_CROSS'
  | 'POSITION_YELLOW_CORNERS'
  | 'ORIENT_YELLOW_CORNERS'
  | 'PLL_PRO'
  | 'OPTIMAL';

export interface StageMeta {
  id: SolveStage;
  shortTitle: string;
  title: string;
  summary: string;
  badge: string;
}

export const STAGE_META: Record<SolveStage, StageMeta> = {
  DIRECT_FINISH: {
    id: 'DIRECT_FINISH',
    shortTitle: 'Atajo',
    title: 'Atajo directo',
    summary: '¡El cubo está muy cerca de quedar listo! Solo se necesitan los movimientos mínimos.',
    badge: '⚡',
  },
  WHITE_CROSS: {
    id: 'WHITE_CROSS',
    shortTitle: 'Cruz B.',
    title: 'Cruz blanca',
    summary: "Forma un '+' blanco arriba haciendo coincidir cada arista con el color del centro lateral.",
    badge: '1',
  },
  WHITE_CORNERS: {
    id: 'WHITE_CORNERS',
    shortTitle: 'Esq. B.',
    title: 'Esquinas blancas',
    summary: 'Completa toda la cara blanca y el primer cinturón de colores alrededor del cubo.',
    badge: '2',
  },
  FLIP_CUBE: {
    id: 'FLIP_CUBE',
    shortTitle: 'Voltear',
    title: 'Voltea el cubo',
    summary: 'La capa blanca ya está lista: pásala abajo para trabajar cómodamente con el amarillo arriba.',
    badge: '↻',
  },
  MIDDLE_LAYER: {
    id: 'MIDDLE_LAYER',
    shortTitle: 'Media',
    title: 'Capa media',
    summary: 'Coloca las 4 aristas sin amarillo en los laterales del segundo piso sin desarmar lo blanco.',
    badge: '3',
  },
  F2L_PRO: {
    id: 'F2L_PRO',
    shortTitle: 'F2L',
    title: 'Pares F2L (2 capas)',
    summary: 'Inserta esquina y arista juntas en una sola operación, ahorrando decenas de giros.',
    badge: '2',
  },
  YELLOW_CROSS: {
    id: 'YELLOW_CROSS',
    shortTitle: 'Cruz A.',
    title: 'Cruz amarilla',
    summary: 'Orienta las 4 aristas superiores para formar la cruz amarilla.',
    badge: '4',
  },
  OLL_PRO: {
    id: 'OLL_PRO',
    shortTitle: 'OLL',
    title: 'OLL · Cara amarilla',
    summary: 'Orienta la cara amarilla completa usando patrones profesionales (Sune, Anti-Sune, OLL).',
    badge: '3',
  },
  ALIGN_YELLOW_CROSS: {
    id: 'ALIGN_YELLOW_CROSS',
    shortTitle: 'Alinear',
    title: 'Alinear cruz amarilla',
    summary: 'Haz que los colores laterales de la cruz amarilla coincidan con los centros de cada cara.',
    badge: '5',
  },
  POSITION_YELLOW_CORNERS: {
    id: 'POSITION_YELLOW_CORNERS',
    shortTitle: 'Ubicar',
    title: 'Ubicar esquinas amarillas',
    summary: 'Mueve cada esquina amarilla a su posición correcta.',
    badge: '6',
  },
  ORIENT_YELLOW_CORNERS: {
    id: 'ORIENT_YELLOW_CORNERS',
    shortTitle: 'Final',
    title: 'Orientar esquinas amarillas',
    summary: "Gira cada esquina amarilla en su sitio usando R' D' R D hasta completar el cubo.",
    badge: '7',
  },
  PLL_PRO: {
    id: 'PLL_PRO',
    shortTitle: 'PLL',
    title: 'PLL · Permutar última capa',
    summary: 'Resuelve toda la última capa con un único patrón profesional (21 casos PLL).',
    badge: '4',
  },
  OPTIMAL: {
    id: 'OPTIMAL',
    shortTitle: 'Óptimo',
    title: 'Solución óptima',
    summary: 'Secuencia mínima calculada con el algoritmo de dos fases de Kociemba.',
    badge: '★',
  },
};

export interface StickerRef {
  face: Face;
  index: number; // 0..8
}

export function stickerKey(ref: StickerRef): string {
  return `${ref.face}:${ref.index}`;
}

export interface SolveStep {
  index: number;
  op: MoveOp;
  stage: SolveStage;
  title: string;
  quickReason: string;
  detailedReason: string;
  algorithmName?: string;
  sequenceIndex: number;
  sequenceTotal: number;
  sequenceDisplay?: string;
  orientationTip: string;
  highlightStickers: StickerRef[];
  cubeBefore: CubeState;
  cubeAfter: CubeState;
  relativeFace?: Face;
}

export const ALL_EDGES: readonly [StickerRef, StickerRef][] = [
  [{ face: 'U', index: 7 }, { face: 'F', index: 1 }], // UF
  [{ face: 'U', index: 5 }, { face: 'R', index: 1 }], // UR
  [{ face: 'U', index: 1 }, { face: 'B', index: 1 }], // UB
  [{ face: 'U', index: 3 }, { face: 'L', index: 1 }], // UL
  [{ face: 'F', index: 5 }, { face: 'R', index: 3 }], // FR
  [{ face: 'R', index: 5 }, { face: 'B', index: 3 }], // RB
  [{ face: 'B', index: 5 }, { face: 'L', index: 3 }], // BL
  [{ face: 'L', index: 5 }, { face: 'F', index: 3 }], // LF
  [{ face: 'D', index: 1 }, { face: 'F', index: 7 }], // DF
  [{ face: 'D', index: 5 }, { face: 'R', index: 7 }], // DR
  [{ face: 'D', index: 7 }, { face: 'B', index: 7 }], // DB
  [{ face: 'D', index: 3 }, { face: 'L', index: 7 }], // DL
];

export const ALL_CORNERS: readonly [StickerRef, StickerRef, StickerRef][] = [
  [{ face: 'U', index: 8 }, { face: 'R', index: 0 }, { face: 'F', index: 2 }], // URF
  [{ face: 'U', index: 6 }, { face: 'F', index: 0 }, { face: 'L', index: 2 }], // UFL
  [{ face: 'U', index: 0 }, { face: 'L', index: 0 }, { face: 'B', index: 2 }], // ULB
  [{ face: 'U', index: 2 }, { face: 'B', index: 0 }, { face: 'R', index: 2 }], // UBR
  [{ face: 'D', index: 2 }, { face: 'F', index: 8 }, { face: 'R', index: 6 }], // DFR
  [{ face: 'D', index: 0 }, { face: 'L', index: 8 }, { face: 'F', index: 6 }], // DLF
  [{ face: 'D', index: 6 }, { face: 'B', index: 8 }, { face: 'L', index: 6 }], // DBL
  [{ face: 'D', index: 8 }, { face: 'R', index: 8 }, { face: 'B', index: 6 }], // DRB
];

function rotateArrayFaceCW(s: CubeColor[], face: Face): void {
  const o = FACE_META[face].indexOffset;
  const c0 = s[o], c1 = s[o + 1], c2 = s[o + 2];
  const c3 = s[o + 3], c5 = s[o + 5];
  const c6 = s[o + 6], c7 = s[o + 7], c8 = s[o + 8];
  s[o] = c6; s[o + 1] = c3; s[o + 2] = c0;
  s[o + 3] = c7; s[o + 5] = c1;
  s[o + 6] = c8; s[o + 7] = c5; s[o + 8] = c2;
}

function cycle4(
  s: CubeColor[],
  fA: Face, a0: number, a1: number, a2: number,
  fB: Face, b0: number, b1: number, b2: number,
  fC: Face, c0: number, c1: number, c2: number,
  fD: Face, d0: number, d1: number, d2: number
): void {
  const oA = FACE_META[fA].indexOffset;
  const oB = FACE_META[fB].indexOffset;
  const oC = FACE_META[fC].indexOffset;
  const oD = FACE_META[fD].indexOffset;
  const t0 = s[oD + d0], t1 = s[oD + d1], t2 = s[oD + d2];
  s[oD + d0] = s[oC + c0]; s[oD + d1] = s[oC + c1]; s[oD + d2] = s[oC + c2];
  s[oC + c0] = s[oB + b0]; s[oC + c1] = s[oB + b1]; s[oC + c2] = s[oB + b2];
  s[oB + b0] = s[oA + a0]; s[oB + b1] = s[oA + a1]; s[oB + b2] = s[oA + a2];
  s[oA + a0] = t0; s[oA + a1] = t1; s[oA + a2] = t2;
}

export class CubeState {
  readonly stickers: readonly CubeColor[];
  private _key: string | null = null;

  constructor(stickers: readonly CubeColor[]) {
    if (stickers.length !== 54) {
      throw new Error(`CubeState requires 54 stickers, got ${stickers.length}`);
    }
    this.stickers = stickers.slice();
  }

  get(face: Face, index: number): CubeColor {
    return this.stickers[FACE_META[face].indexOffset + index];
  }

  center(face: Face): CubeColor {
    return this.get(face, 4);
  }

  faceStickers(face: Face): CubeColor[] {
    const o = FACE_META[face].indexOffset;
    return this.stickers.slice(o, o + 9) as CubeColor[];
  }

  /** Fast compact string key using W,R,G,Y,O,B (54 chars). */
  get key(): string {
    if (this._key === null) {
      this._key = this.stickers.join('');
    }
    return this._key;
  }

  /** Spanish short code string (B,R,V,A,N,Z) compatible with Android CubeState.serialize(). */
  serialize(): string {
    return this.stickers.map((c) => COLOR_META[c].shortCode).join('');
  }

  /** Kociemba facelet string (U,R,F,D,L,B) derived from the 6 center colors. */
  toKociembaString(): string {
    const faceByColor = new Map<CubeColor, Face>();
    for (const f of FACES) {
      faceByColor.set(this.center(f), f);
    }
    return this.stickers.map((c) => faceByColor.get(c) ?? 'U').join('');
  }

  withSticker(face: Face, index: number, color: CubeColor): CubeState {
    const copy = this.stickers.slice();
    copy[FACE_META[face].indexOffset + index] = color;
    return new CubeState(copy);
  }

  withFace(face: Face, colors: readonly CubeColor[]): CubeState {
    if (colors.length !== 9) throw new Error('Each face must have 9 stickers');
    const copy = this.stickers.slice();
    const o = FACE_META[face].indexOffset;
    for (let i = 0; i < 9; i++) {
      copy[o + i] = colors[i];
    }
    return new CubeState(copy);
  }

  /** Rotate a single face's stickers visually CW (turns=1), 180 (2), or CCW (3). */
  rotateFaceStickers(face: Face, cwTurns: number): CubeState {
    const copy = this.stickers.slice();
    const n = ((cwTurns % 4) + 4) % 4;
    for (let i = 0; i < n; i++) {
      rotateArrayFaceCW(copy, face);
    }
    return new CubeState(copy);
  }

  isSolved(): boolean {
    for (const face of FACES) {
      const c = this.center(face);
      const o = FACE_META[face].indexOffset;
      for (let i = 0; i < 9; i++) {
        if (this.stickers[o + i] !== c) return false;
      }
    }
    return true;
  }

  equals(other: CubeState): boolean {
    return this.key === other.key;
  }

  apply(op: MoveOp): CubeState {
    if (op.isFlipZ2) return this.applyZ2();
    const s = this.stickers.slice();
    for (let t = 0; t < op.turns; t++) {
      switch (op.face!) {
        case 'U':
          rotateArrayFaceCW(s, 'U');
          cycle4(s, 'F', 0, 1, 2, 'L', 0, 1, 2, 'B', 0, 1, 2, 'R', 0, 1, 2);
          break;
        case 'D':
          rotateArrayFaceCW(s, 'D');
          cycle4(s, 'F', 6, 7, 8, 'R', 6, 7, 8, 'B', 6, 7, 8, 'L', 6, 7, 8);
          break;
        case 'F':
          rotateArrayFaceCW(s, 'F');
          cycle4(s, 'U', 6, 7, 8, 'R', 0, 3, 6, 'D', 2, 1, 0, 'L', 8, 5, 2);
          break;
        case 'B':
          rotateArrayFaceCW(s, 'B');
          cycle4(s, 'U', 2, 1, 0, 'L', 0, 3, 6, 'D', 6, 7, 8, 'R', 8, 5, 2);
          break;
        case 'R':
          rotateArrayFaceCW(s, 'R');
          cycle4(s, 'F', 2, 5, 8, 'U', 2, 5, 8, 'B', 6, 3, 0, 'D', 2, 5, 8);
          break;
        case 'L':
          rotateArrayFaceCW(s, 'L');
          cycle4(s, 'U', 0, 3, 6, 'F', 0, 3, 6, 'D', 0, 3, 6, 'B', 8, 5, 2);
          break;
      }
    }
    return new CubeState(s);
  }

  applyAll(ops: readonly MoveOp[]): CubeState {
    let cur: CubeState = this;
    for (const op of ops) cur = cur.apply(op);
    return cur;
  }

  applyZ2(): CubeState {
    const out = this.stickers.slice();
    const rot180 = (srcFace: Face, dstFace: Face) => {
      const so = FACE_META[srcFace].indexOffset;
      const dso = FACE_META[dstFace].indexOffset;
      for (let i = 0; i < 9; i++) {
        out[dso + i] = this.stickers[so + (8 - i)];
      }
    };
    rot180('U', 'D');
    rot180('D', 'U');
    rot180('R', 'L');
    rot180('L', 'R');
    rot180('F', 'F');
    rot180('B', 'B');
    return new CubeState(out);
  }

  rotateWholeY(): CubeState {
    const out = this.stickers.slice();
    const copyFace = (src: Face, dst: Face) => {
      const so = FACE_META[src].indexOffset;
      const dso = FACE_META[dst].indexOffset;
      for (let i = 0; i < 9; i++) out[dso + i] = this.stickers[so + i];
    };
    rotateArrayFaceCW(out, 'U');
    rotateArrayFaceCW(out, 'D');
    rotateArrayFaceCW(out, 'D');
    rotateArrayFaceCW(out, 'D');
    copyFace('F', 'L');
    copyFace('L', 'B');
    copyFace('B', 'R');
    copyFace('R', 'F');
    return new CubeState(out);
  }

  rotateWholeX(): CubeState {
    const out = this.stickers.slice();
    const copyRot = (src: Face, dst: Face, cwTurns: number) => {
      const so = FACE_META[src].indexOffset;
      const tmp = this.stickers.slice(so, so + 9);
      for (let t = 0; t < cwTurns; t++) {
        const c0 = tmp[0], c1 = tmp[1], c2 = tmp[2];
        const c3 = tmp[3], c5 = tmp[5];
        const c6 = tmp[6], c7 = tmp[7], c8 = tmp[8];
        tmp[0] = c6; tmp[1] = c3; tmp[2] = c0;
        tmp[3] = c7; tmp[5] = c1;
        tmp[6] = c8; tmp[7] = c5; tmp[8] = c2;
      }
      const dso = FACE_META[dst].indexOffset;
      for (let i = 0; i < 9; i++) out[dso + i] = tmp[i];
    };
    copyRot('R', 'R', 1);
    copyRot('L', 'L', 3);
    copyRot('F', 'U', 0);
    copyRot('U', 'B', 2);
    copyRot('B', 'D', 2);
    copyRot('D', 'F', 0);
    return new CubeState(out);
  }

  reorientToStandardCenters(): CubeState | null {
    const seen = new Set<string>();
    const queue: CubeState[] = [this];
    seen.add(this.key);
    while (queue.length > 0) {
      const cur = queue.shift()!;
      if (
        cur.center('U') === 'W' &&
        cur.center('D') === 'Y' &&
        cur.center('F') === 'G' &&
        cur.center('B') === 'B' &&
        cur.center('R') === 'R' &&
        cur.center('L') === 'O'
      ) {
        return cur;
      }
      const nx = cur.rotateWholeX();
      if (!seen.has(nx.key)) {
        seen.add(nx.key);
        queue.push(nx);
      }
      const ny = cur.rotateWholeY();
      if (!seen.has(ny.key)) {
        seen.add(ny.key);
        queue.push(ny);
      }
    }
    return null;
  }

  findEdgeStickers(c1: CubeColor, c2: CubeColor): StickerRef[] {
    for (const [a, b] of ALL_EDGES) {
      const ca = this.get(a.face, a.index);
      const cb = this.get(b.face, b.index);
      if ((ca === c1 && cb === c2) || (ca === c2 && cb === c1)) {
        return [a, b];
      }
    }
    return [];
  }

  findCornerStickers(c1: CubeColor, c2: CubeColor, c3: CubeColor): StickerRef[] {
    const want = [c1, c2, c3].sort().join('');
    for (const [a, b, c] of ALL_CORNERS) {
      const got = [
        this.get(a.face, a.index),
        this.get(b.face, b.index),
        this.get(c.face, c.index),
      ]
        .sort()
        .join('');
      if (got === want) return [a, b, c];
    }
    return [];
  }

  static solved(): CubeState {
    const arr: CubeColor[] = [];
    for (const f of FACES) {
      const c = FACE_META[f].defaultColor;
      for (let i = 0; i < 9; i++) arr.push(c);
    }
    return new CubeState(arr);
  }

  static deserialize(encoded: string): CubeState | null {
    const clean = encoded.trim().toUpperCase().replace(/[^A-Z]/g, '');
    if (clean.length !== 54) return null;
    const out: CubeColor[] = [];
    for (const ch of clean) {
      if (ch in COLOR_BY_SPANISH_CODE) {
        out.push(COLOR_BY_SPANISH_CODE[ch]);
      } else {
        return null;
      }
    }
    return new CubeState(out);
  }

  static scramble(moveCount = 20, seed?: number): { cube: CubeState; moves: MoveOp[] } {
    let s = seed ?? Math.floor(Math.random() * 2147483647);
    const rand = () => {
      s = (s * 1664525 + 1013904223) >>> 0;
      return s / 0x100000000;
    };
    const moves: MoveOp[] = [];
    let lastFace: Face | null = null;
    let prevFace: Face | null = null;
    for (let i = 0; i < moveCount; i++) {
      const allowed = FACES.filter((f) => {
        if (f === lastFace) return false;
        if (
          prevFace &&
          ((f === 'U' && lastFace === 'D' && prevFace === 'U') ||
            (f === 'D' && lastFace === 'U' && prevFace === 'D') ||
            (f === 'R' && lastFace === 'L' && prevFace === 'R') ||
            (f === 'L' && lastFace === 'R' && prevFace === 'L') ||
            (f === 'F' && lastFace === 'B' && prevFace === 'F') ||
            (f === 'B' && lastFace === 'F' && prevFace === 'B'))
        ) {
          return false;
        }
        return true;
      });
      const f = allowed[Math.floor(rand() * allowed.length)];
      const turns = 1 + Math.floor(rand() * 3);
      moves.push(moveOf(f, turns));
      prevFace = lastFace;
      lastFace = f;
    }
    return { cube: CubeState.solved().applyAll(moves), moves };
  }
}

export function rotateFaceArrayCW(colors: readonly CubeColor[], cwTurns: number): CubeColor[] {
  const tmp = colors.slice();
  const n = ((cwTurns % 4) + 4) % 4;
  for (let t = 0; t < n; t++) {
    const c0 = tmp[0], c1 = tmp[1], c2 = tmp[2];
    const c3 = tmp[3], c5 = tmp[5];
    const c6 = tmp[6], c7 = tmp[7], c8 = tmp[8];
    tmp[0] = c6; tmp[1] = c3; tmp[2] = c0;
    tmp[3] = c7; tmp[5] = c1;
    tmp[6] = c8; tmp[7] = c5; tmp[8] = c2;
  }
  return tmp;
}
