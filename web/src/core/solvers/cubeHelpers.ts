// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import {
  COLOR_META,
  CubeState,
  Face,
  MOVE_OPS,
  MoveOp,
  SIDE_FACES,
  SolveStage,
  SolveStep,
  StickerRef,
  backOf,
  leftOf,
  moveLabelEs,
  moveOf,
  rightOf,
} from '../cubeModels';

export class StepBuilder {
  cube: CubeState;
  steps: SolveStep[] = [];
  orientationTip = 'Blanco arriba · Verde al frente';

  constructor(start: CubeState) {
    this.cube = start;
  }

  addMove(
    op: MoveOp,
    stage: SolveStage,
    quickReason: string,
    detailedReason: string,
    opts?: {
      algorithmName?: string;
      sequenceIndex?: number;
      sequenceTotal?: number;
      sequenceDisplay?: string;
      highlight?: StickerRef[];
      relativeFace?: Face;
    }
  ): void {
    const before = this.cube;
    const after = this.cube.apply(op);
    const title = op.isFlipZ2
      ? `¡Voltea el cubo! (${op.notation})`
      : `${moveLabelEs(op)} (${op.notation})`;
    this.steps.push({
      index: this.steps.length,
      op,
      stage,
      title,
      quickReason,
      detailedReason,
      algorithmName: opts?.algorithmName,
      sequenceIndex: opts?.sequenceIndex ?? 1,
      sequenceTotal: opts?.sequenceTotal ?? 1,
      sequenceDisplay: opts?.sequenceDisplay,
      orientationTip: this.orientationTip,
      highlightStickers: opts?.highlight ?? [],
      cubeBefore: before,
      cubeAfter: after,
      relativeFace: opts?.relativeFace,
    });
    this.cube = after;
  }

  addSequence(
    ops: readonly MoveOp[],
    stage: SolveStage,
    algorithmName: string,
    sequenceDisplay: string,
    quickByIndex: (idx: number, op: MoveOp) => string,
    detailByIndex: (idx: number, op: MoveOp) => string,
    highlightProvider?: (cube: CubeState) => StickerRef[],
    relativeFace?: Face
  ): void {
    ops.forEach((op, idx) => {
      this.addMove(op, stage, quickByIndex(idx, op), detailByIndex(idx, op), {
        algorithmName,
        sequenceIndex: idx + 1,
        sequenceTotal: ops.length,
        sequenceDisplay,
        highlight: highlightProvider ? highlightProvider(this.cube) : [],
        relativeFace,
      });
    });
  }
}

export function faceTag(cube: CubeState, face: Face): string {
  return `${COLOR_META[cube.center(face)].displayName.toLowerCase()} (${face})`;
}

export function relFace(front: Face, symbolic: Face): Face {
  switch (symbolic) {
    case 'U': return 'U';
    case 'D': return 'D';
    case 'F': return front;
    case 'R': return rightOf(front);
    case 'L': return leftOf(front);
    case 'B': return backOf(front);
  }
}

export function relOp(front: Face, symbolic: MoveOp): MoveOp {
  if (symbolic.isFlipZ2) return MOVE_OPS.Z2;
  return moveOf(relFace(front, symbolic.face!), symbolic.turns);
}

export function relSeq(front: Face, symbolic: readonly MoveOp[]): MoveOp[] {
  return symbolic.map((op) => relOp(front, op));
}

export function uEdgeStickers(side: Face): [StickerRef, StickerRef] {
  switch (side) {
    case 'F': return [{ face: 'U', index: 7 }, { face: 'F', index: 1 }];
    case 'R': return [{ face: 'U', index: 5 }, { face: 'R', index: 1 }];
    case 'B': return [{ face: 'U', index: 1 }, { face: 'B', index: 1 }];
    case 'L': return [{ face: 'U', index: 3 }, { face: 'L', index: 1 }];
    default: throw new Error(`Invalid side face: ${side}`);
  }
}

export function dEdgeStickers(side: Face): [StickerRef, StickerRef] {
  switch (side) {
    case 'F': return [{ face: 'D', index: 1 }, { face: 'F', index: 7 }];
    case 'R': return [{ face: 'D', index: 5 }, { face: 'R', index: 7 }];
    case 'B': return [{ face: 'D', index: 7 }, { face: 'B', index: 7 }];
    case 'L': return [{ face: 'D', index: 3 }, { face: 'L', index: 7 }];
    default: throw new Error(`Invalid side face: ${side}`);
  }
}

export function midEdgeStickers(front: Face): [StickerRef, StickerRef] {
  switch (front) {
    case 'F': return [{ face: 'F', index: 5 }, { face: 'R', index: 3 }];
    case 'R': return [{ face: 'R', index: 5 }, { face: 'B', index: 3 }];
    case 'B': return [{ face: 'B', index: 5 }, { face: 'L', index: 3 }];
    case 'L': return [{ face: 'L', index: 5 }, { face: 'F', index: 3 }];
    default: throw new Error(`Invalid front face: ${front}`);
  }
}

export function ufrCornerStickers(front: Face): [StickerRef, StickerRef, StickerRef] {
  switch (front) {
    case 'F': return [{ face: 'U', index: 8 }, { face: 'F', index: 2 }, { face: 'R', index: 0 }];
    case 'R': return [{ face: 'U', index: 2 }, { face: 'R', index: 2 }, { face: 'B', index: 0 }];
    case 'B': return [{ face: 'U', index: 0 }, { face: 'B', index: 2 }, { face: 'L', index: 0 }];
    case 'L': return [{ face: 'U', index: 6 }, { face: 'L', index: 2 }, { face: 'F', index: 0 }];
    default: throw new Error(`Invalid front face: ${front}`);
  }
}

export function dfrCornerStickers(front: Face): [StickerRef, StickerRef, StickerRef] {
  switch (front) {
    case 'F': return [{ face: 'D', index: 2 }, { face: 'F', index: 8 }, { face: 'R', index: 6 }];
    case 'R': return [{ face: 'D', index: 8 }, { face: 'R', index: 8 }, { face: 'B', index: 6 }];
    case 'B': return [{ face: 'D', index: 6 }, { face: 'B', index: 8 }, { face: 'L', index: 6 }];
    case 'L': return [{ face: 'D', index: 0 }, { face: 'L', index: 8 }, { face: 'F', index: 6 }];
    default: throw new Error(`Invalid front face: ${front}`);
  }
}

export function dTurnsBetween(fromSide: Face, toSide: Face): number {
  const ring: Face[] = ['F', 'R', 'B', 'L'];
  return (ring.indexOf(toSide) - ring.indexOf(fromSide) + 4) % 4;
}

export function uTurnsBetween(fromSide: Face, toSide: Face): number {
  const ring: Face[] = ['F', 'L', 'B', 'R'];
  return (ring.indexOf(toSide) - ring.indexOf(fromSide) + 4) % 4;
}

export function isWhiteCrossSolved(cube: CubeState): boolean {
  for (const s of SIDE_FACES) {
    const [uRef, sRef] = uEdgeStickers(s);
    if (cube.get(uRef.face, uRef.index) !== 'W') return false;
    if (cube.get(sRef.face, sRef.index) !== cube.center(s)) return false;
  }
  return true;
}

export function isWhiteLayerSolved(cube: CubeState): boolean {
  if (!isWhiteCrossSolved(cube)) return false;
  for (const s of SIDE_FACES) {
    const [uR, fR, rR] = ufrCornerStickers(s);
    if (cube.get(uR.face, uR.index) !== 'W') return false;
    if (cube.get(fR.face, fR.index) !== cube.center(s)) return false;
    if (cube.get(rR.face, rR.index) !== cube.center(rightOf(s))) return false;
  }
  return true;
}

/** True when Yellow is on top (U center = Y) and bottom two layers (D + middle ring) are solved. */
export function isF2LSolvedYellowOnTop(cube: CubeState): boolean {
  if (cube.center('U') !== 'Y') return false;
  for (const s of SIDE_FACES) {
    const cS = cube.center(s);
    const cR = cube.center(rightOf(s));
    const [dE, sE] = dEdgeStickers(s);
    if (cube.get(dE.face, dE.index) !== 'W' || cube.get(sE.face, sE.index) !== cS) return false;
    const [dC, fC, rC] = dfrCornerStickers(s);
    if (
      cube.get(dC.face, dC.index) !== 'W' ||
      cube.get(fC.face, fC.index) !== cS ||
      cube.get(rC.face, rC.index) !== cR
    ) {
      return false;
    }
    const [mF, mR] = midEdgeStickers(s);
    if (cube.get(mF.face, mF.index) !== cS || cube.get(mR.face, mR.index) !== cR) return false;
  }
  return true;
}

export function isYellowCrossFormed(cube: CubeState): boolean {
  return (
    cube.get('U', 1) === 'Y' &&
    cube.get('U', 3) === 'Y' &&
    cube.get('U', 5) === 'Y' &&
    cube.get('U', 7) === 'Y'
  );
}

export function isTopFaceAllYellow(cube: CubeState): boolean {
  for (let i = 0; i < 9; i++) {
    if (cube.get('U', i) !== 'Y') return false;
  }
  return true;
}
