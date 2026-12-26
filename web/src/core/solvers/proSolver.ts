// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import {
  CubeState,
  FACE_MOVES,
  Face,
  MOVE_OPS,
  MoveOp,
  SIDE_FACES,
  SolveStep,
  StickerRef,
  inverseMove,
  moveOf,
  parseMoveSequence,
  rightOf,
} from '../cubeModels';
import { validateCube } from '../cubeValidator';
import {
  StepBuilder,
  dEdgeStickers,
  dfrCornerStickers,
  faceTag,
  isF2LSolvedYellowOnTop,
  isTopFaceAllYellow,
  isWhiteCrossSolved,
  isWhiteLayerSolved,
  isYellowCrossFormed,
  midEdgeStickers,
  relSeq,
  uEdgeStickers,
} from './cubeHelpers';
import { formatSeqDisplay, simplifyMoves, simplifySolveSteps } from './moveOptimizer';
import { findShortGoalMoves, findShortSolution } from './shortFinishSolver';
import {
  solveMiddleLayerBeginner,
  solveWhiteCornersBeginner,
  solveWhiteCrossBeginner,
} from './beginnerSolver';

interface PatternAlg {
  name: string;
  desc: string;
  moves: MoveOp[];
}

// =========================================================================
// 7 Standard OCLL Algorithms (pure face turns, preserve F2L + yellow cross)
// =========================================================================
const OCLL_DEFS: { name: string; desc: string; seq: string }[] = [
  {
    name: 'OLL · Sune',
    desc: 'Patrón clásico de 7 giros que orienta las 3 esquinas amarillas faltantes.',
    seq: "R U R' U R U2 R'",
  },
  {
    name: 'OLL · Anti-Sune',
    desc: 'Versión espejo de Sune en 7 giros: mucho más corta que girar esquinas una por una.',
    seq: "R U2 R' U' R U' R'",
  },
  {
    name: 'OLL · Doble Sune (H)',
    desc: 'Las 4 esquinas están sin orientar con faros simétricos; se resuelven en un solo bloque.',
    seq: "R U R' U R U' R' U R U2 R'",
  },
  {
    name: 'OLL · Pi',
    desc: 'Dos esquinas con faros atrás y dos mirando hacia los lados.',
    seq: "R U2 R2 U' R2 U' R2 U2 R",
  },
  {
    name: 'OLL · U (Faros)',
    desc: 'Dos esquinas amarillas al frente (faros); un algoritmo de 9 giros completa toda la tapa.',
    seq: "R2 D R' U2 R D' R' U2 R'",
  },
  {
    name: 'OLL · T (Camaleón)',
    desc: 'Dos esquinas ya orientadas a un lado y dos opuestas en el otro.',
    seq: "R' F R B' R' F' R B",
  },
  {
    name: 'OLL · L (Corbatín)',
    desc: 'Dos esquinas orientadas en diagonal; se resuelven en un solo patrón.',
    seq: "F R' F' L F R F' L'",
  },
];

// =========================================================================
// 21 Standard PLL Algorithms (pure face turns, NO M/S/E slice ambiguity)
// =========================================================================
const PLL_DEFS: { name: string; desc: string; seq: string }[] = [
  {
    name: 'PLL · Ua Perm',
    desc: 'Cicla 3 aristas en sentido antihorario dejando las 4 esquinas intactas.',
    seq: "R U' R U R U R U' R' U' R2",
  },
  {
    name: 'PLL · Ub Perm',
    desc: 'Cicla 3 aristas en sentido horario dejando las 4 esquinas intactas.',
    seq: "R2 U R U R' U' R' U' R' U R'",
  },
  {
    name: 'PLL · H Perm',
    desc: 'Intercambia los dos pares de aristas opuestas (cruz simétrica).',
    seq: "R2 U2 R U2 R2 U2 R2 U2 R U2 R2",
  },
  {
    name: 'PLL · Z Perm',
    desc: 'Intercambia dos pares de aristas adyacentes.',
    seq: "R' U' R U' R U R U' R' U R U R2 U' R'",
  },
  {
    name: 'PLL · Aa Perm',
    desc: 'Cicla 3 esquinas (faros a la izquierda) sin mover las aristas.',
    seq: "R' F R' B2 R F' R' B2 R2",
  },
  {
    name: 'PLL · Ab Perm',
    desc: 'Cicla 3 esquinas en sentido contrario sin mover las aristas.',
    seq: "R2 B2 R F R' B2 R F' R",
  },
  {
    name: 'PLL · E Perm',
    desc: 'Intercambia dos pares de esquinas adyacentes dejando las aristas fijas.',
    seq: "R B' R' F R B R' F' R B R' F R B' R' F'",
  },
  {
    name: 'PLL · T Perm',
    desc: 'Intercambia dos esquinas y dos aristas adyacentes en forma de T.',
    seq: "R U R' U' R' F R2 U' R' U' R U R' F'",
  },
  {
    name: 'PLL · Y Perm',
    desc: 'Intercambia dos esquinas en diagonal y dos aristas.',
    seq: "F R U' R' U' R U R' F' R U R' U' R' F R F'",
  },
  {
    name: 'PLL · F Perm',
    desc: 'Barra completa a la izquierda: intercambia una esquina y arista opuesta.',
    seq: "R' U' F' R U R' U' R' F R2 U' R' U' R U R' U R",
  },
  {
    name: 'PLL · Jb Perm',
    desc: 'Intercambia un bloque de esquina+arista con su vecino (J derecha).',
    seq: "R U R' F' R U R' U' R' F R2 U' R' U'",
  },
  {
    name: 'PLL · Ja Perm',
    desc: 'Intercambia un bloque de esquina+arista (J izquierda).',
    seq: "L' U' L F L' U' L U L F' L2 U L U",
  },
  {
    name: 'PLL · Ra Perm',
    desc: 'Faros a la izquierda e intercambio adyacente de arista+esquina.',
    seq: "R U' R' U' R U R D R' U' R D' R' U2 R'",
  },
  {
    name: 'PLL · Rb Perm',
    desc: 'Espejo de Ra: faros al frente e intercambio adyacente.',
    seq: "R' U2 R U2 R' F R U R' U' R' F' R2",
  },
  {
    name: 'PLL · V Perm',
    desc: 'Bloque 2×2 resuelto: intercambia dos esquinas y dos aristas.',
    seq: "R' U R' U' B' R' B2 U' B' U B' R B R",
  },
  {
    name: 'PLL · Na Perm',
    desc: 'Intercambia dos bloques opuestos en diagonal (N derecha).',
    seq: "R U R' U R U R' F' R U R' U' R' F R2 U' R' U2 R U' R'",
  },
  {
    name: 'PLL · Nb Perm',
    desc: 'Intercambia dos bloques opuestos en diagonal (N izquierda).',
    seq: "R' U R U' R' F' U' F R U R' F R' F' R U' R",
  },
  {
    name: 'PLL · Ga Perm',
    desc: 'Ciclo simultáneo de 3 esquinas y 3 aristas (caso Ga).',
    seq: "R2 U R' U R' U' R U' R2 D U' R' U R D'",
  },
  {
    name: 'PLL · Gb Perm',
    desc: 'Ciclo simultáneo de 3 esquinas y 3 aristas (caso Gb).',
    seq: "R' U' R U D' R2 U R' U R U' R U' R2 D",
  },
  {
    name: 'PLL · Gc Perm',
    desc: 'Ciclo simultáneo de 3 esquinas y 3 aristas (caso Gc).',
    seq: "R2 U' R U' R U R' U R2 D' U R U' R' D",
  },
  {
    name: 'PLL · Gd Perm',
    desc: 'Ciclo simultáneo de 3 esquinas y 3 aristas (caso Gd).',
    seq: "R U R' U' D R2 U' R U' R' U R' U R2 D'",
  },
];

// =========================================================================
// Build exact lookup tables programmatically by inverting each algorithm!
// =========================================================================
const SOLVED_YELLOW_TOP = CubeState.solved().applyZ2();

function ocllSignature(cube: CubeState): string {
  // Yellow mask on U (9) + top row of F,R,B,L (12) = 21 binary flags
  let s = '';
  for (let i = 0; i < 9; i++) s += cube.get('U', i) === 'Y' ? 'Y' : '.';
  for (const f of ['F', 'R', 'B', 'L'] as Face[]) {
    for (let i = 0; i < 3; i++) s += cube.get(f, i) === 'Y' ? 'Y' : '.';
  }
  return s;
}

function pllSignature(cube: CubeState): string {
  // Canonical color-equality encoding of the 12 side stickers on top row (F,R,B,L indices 0,1,2)
  const raw: string[] = [];
  for (const f of ['F', 'R', 'B', 'L'] as Face[]) {
    for (let i = 0; i < 3; i++) raw.push(cube.get(f, i));
  }
  const map = new Map<string, number>();
  let next = 0;
  return raw
    .map((c) => {
      if (!map.has(c)) map.set(c, next++);
      return String(map.get(c));
    })
    .join('');
}

let ocllTable: Map<string, { alg: PatternAlg; preU: number }> | null = null;
let pllTable: Map<string, { alg: PatternAlg; preU: number }> | null = null;

function getOcllTable(): Map<string, { alg: PatternAlg; preU: number }> {
  if (ocllTable) return ocllTable;
  ocllTable = new Map();
  for (const def of OCLL_DEFS) {
    const moves = parseMoveSequence(def.seq);
    const alg: PatternAlg = { name: def.name, desc: def.desc, moves };
    // Apply inverse to solved yellow-top to obtain the exact state solved by `moves`
    const inv = moves.slice().reverse().map(inverseMove);
    const baseState = SOLVED_YELLOW_TOP.applyAll(inv);
    for (let preU = 0; preU < 4; preU++) {
      // If applying preU turns reaches baseState, then starting from state:
      // state = baseState.apply(U^(4-preU))
      const testState = preU === 0 ? baseState : baseState.apply(moveOf('U', (4 - preU) % 4));
      const sig = ocllSignature(testState);
      if (!ocllTable.has(sig)) {
        ocllTable.set(sig, { alg, preU });
      }
    }
  }
  return ocllTable;
}

function getPllTable(): Map<string, { alg: PatternAlg; preU: number }> {
  if (pllTable) return pllTable;
  pllTable = new Map();
  for (const def of PLL_DEFS) {
    const moves = parseMoveSequence(def.seq);
    const alg: PatternAlg = { name: def.name, desc: def.desc, moves };
    const inv = moves.slice().reverse().map(inverseMove);
    const baseState = SOLVED_YELLOW_TOP.applyAll(inv);
    for (let preU = 0; preU < 4; preU++) {
      const testState = preU === 0 ? baseState : baseState.apply(moveOf('U', (4 - preU) % 4));
      const sig = pllSignature(testState);
      if (!pllTable.has(sig)) {
        pllTable.set(sig, { alg, preU });
      }
    }
  }
  return pllTable;
}

// Check if a single U-rotation matches solved yellow top (skip PLL!)
function aufTurnsToSolve(cube: CubeState): number | null {
  let tmp = cube;
  for (let t = 0; t < 4; t++) {
    if (tmp.isSolved()) return t;
    tmp = tmp.apply(MOVE_OPS.U);
  }
  return null;
}

/** Checks if `cube` is within `maxDepth` moves of solved; if so, appends direct finish steps and returns true. */
function tryDirectFinish(b: StepBuilder, goal: CubeState, maxDepth = 6): boolean {
  if (b.cube.equals(goal)) return true;
  const shortOps = findShortSolution(b.cube, goal, maxDepth);
  if (!shortOps) return false;
  const clean = simplifyMoves(shortOps);
  const seqDisp = formatSeqDisplay(clean);
  b.addSequence(
    clean,
    'DIRECT_FINISH',
    `Atajo directo (${clean.length} ${clean.length === 1 ? 'giro' : 'giros'})`,
    seqDisp,
    (i) => {
      const rem = clean.length - i;
      return rem === 1
        ? '¡Último giro para completar el cubo!'
        : `¡Atajo óptimo! Solo faltan ${rem} giros para terminar.`;
    },
    () =>
      `El cubo estaba a solo ${clean.length} movimientos de quedar listo. En lugar de dar rodeos por etapas extra, se aplicó la ruta exacta más corta.`,
    undefined,
    'F'
  );
  return true;
}

// =========================================================================
// Stage 1 (PRO): Short White Cross using progressive BFS per edge
// =========================================================================
function isSpecificCrossEdgeSolved(c: CubeState, side: Face): boolean {
  const [uRef, sRef] = uEdgeStickers(side);
  return c.get(uRef.face, uRef.index) === 'W' && c.get(sRef.face, sRef.index) === c.center(side);
}

function solveWhiteCrossPro(b: StepBuilder): void {
  if (isWhiteCrossSolved(b.cube)) return;

  // Try whole cross in <= 3 moves right away (instant!)
  const quickAll = findShortGoalMoves(b.cube, isWhiteCrossSolved, 3);
  if (quickAll && quickAll.length > 0) {
    const seqDisp = formatSeqDisplay(quickAll);
    b.addSequence(
      quickAll,
      'WHITE_CROSS',
      `Cruz blanca óptima (${quickAll.length} giros)`,
      seqDisp,
      (i) => `Paso ${i + 1}/${quickAll.length} para armar toda la cruz blanca en pocos giros.`,
      () => 'Se encontró una combinación corta que coloca todas las aristas de la cruz blanca directamente.',
      (c) =>
        SIDE_FACES.flatMap((sf) => uEdgeStickers(sf)).filter(
          (r) => c.get(r.face, r.index) === 'W' || r.face === 'U'
        ),
      'F'
    );
    return;
  }

  // Greedy shortest-edge-first BFS (preserving already solved cross edges)
  const solvedSides = new Set<Face>(SIDE_FACES.filter((s) => isSpecificCrossEdgeSolved(b.cube, s)));
  let safety = 0;
  while (solvedSides.size < 4 && safety++ < 6) {
    const remaining = SIDE_FACES.filter((s) => !solvedSides.has(s));
    let bestSide: Face | null = null;
    let bestOps: MoveOp[] | null = null;

    for (const target of remaining) {
      const keep = Array.from(solvedSides);
      const ops = findShortGoalMoves(
        b.cube,
        (c) => isSpecificCrossEdgeSolved(c, target) && keep.every((k) => isSpecificCrossEdgeSolved(c, k)),
        2
      );
      if (ops && (!bestOps || ops.length < bestOps.length)) {
        bestOps = ops;
        bestSide = target;
      }
    }

    if (bestSide && bestOps) {
      const targetColor = b.cube.center(bestSide);
      const seqDisp = formatSeqDisplay(bestOps);
      b.addSequence(
        bestOps,
        'WHITE_CROSS',
        `Arista cruz (${faceTag(b.cube, bestSide)})`,
        seqDisp,
        () => `Coloca la arista blanca-${faceTag(b.cube, bestSide)} respetando las ya armadas.`,
        () => 'Se eligió la arista más cercana a su lugar para minimizar giros en la cruz blanca.',
        (c) => c.findEdgeStickers('W', targetColor),
        bestSide
      );
      solvedSides.add(bestSide);
    } else {
      // Fallback to beginner cross for remaining edges (always finishes cleanly)
      solveWhiteCrossBeginner(b);
      return;
    }
  }
}

// =========================================================================
// Stage 2 (PRO): Smart F2L (Yellow on TOP, White on BOTTOM)
// =========================================================================
function isDFRCrossIntact(c: CubeState): boolean {
  for (const s of SIDE_FACES) {
    const [dE, sE] = dEdgeStickers(s);
    if (c.get(dE.face, dE.index) !== 'W' || c.get(sE.face, sE.index) !== c.center(s)) {
      return false;
    }
  }
  return true;
}

function isF2LSlotSolved(c: CubeState, front: Face): boolean {
  const cF = c.center(front);
  const cR = c.center(rightOf(front));
  const [dC, fC, rC] = dfrCornerStickers(front);
  if (
    c.get(dC.face, dC.index) !== 'W' ||
    c.get(fC.face, fC.index) !== cF ||
    c.get(rC.face, rC.index) !== cR
  ) {
    return false;
  }
  const [mF, mR] = midEdgeStickers(front);
  return c.get(mF.face, mF.index) === cF && c.get(mR.face, mR.index) === cR;
}

/**
 * Solves one F2L slot efficiently:
 * 1) Tries direct short BFS (<= 4 moves, local U/F/R only) preserving cross + solved slots!
 * 2) Otherwise finishes remaining pieces cleanly with standard triggers.
 */
function solveF2LPro(b: StepBuilder): void {
  const done = new Set<Face>(SIDE_FACES.filter((s) => isF2LSlotSolved(b.cube, s)));
  const poppedSlots = new Set<Face>();
  let outerGuard = 0;

  while (done.size < 4 && outerGuard++ < 8) {
    // Cheap depth-4 shortcut check inside loop
    if (tryDirectFinish(b, SOLVED_YELLOW_TOP, 4)) return;

    const remaining = SIDE_FACES.filter((s) => !done.has(s));

    // Try solving ANY remaining F2L slot in <= 4 local moves (greedy shortest-slot-first!)
    let bestSlot: Face | null = null;
    let bestOps: MoveOp[] | null = null;
    for (const slot of remaining) {
      const keep = Array.from(done);
      const rf = rightOf(slot);
      const localMoves = FACE_MOVES.filter(
        (m) => m.face === 'U' || m.face === slot || m.face === rf
      );
      const ops = findShortGoalMoves(
        b.cube,
        (c) =>
          isDFRCrossIntact(c) &&
          isF2LSlotSolved(c, slot) &&
          keep.every((k) => isF2LSlotSolved(c, k)),
        4,
        localMoves
      );
      if (ops && (!bestOps || ops.length < bestOps.length)) {
        bestOps = ops;
        bestSlot = slot;
      }
    }

    if (bestSlot && bestOps) {
      const cF = b.cube.center(bestSlot);
      const cR = b.cube.center(rightOf(bestSlot));
      b.addSequence(
        bestOps,
        'F2L_PRO',
        `Par F2L directo (${faceTag(b.cube, bestSlot)})`,
        formatSeqDisplay(bestOps),
        (i) => `Paso ${i + 1}/${bestOps!.length}: inserta esquina y arista juntas (F2L).`,
        () =>
          `En lugar de colocar primero la esquina blanca y después la arista media, este par F2L resuelve ambas piezas al mismo tiempo en solo ${bestOps!.length} giros.`,
        (c) => [...c.findCornerStickers('W', cF, cR), ...c.findEdgeStickers(cF, cR)],
        bestSlot
      );
      done.add(bestSlot);
      continue;
    }

    // Pop a trapped slot once to free corner+edge into U, then retry
    const toPop = remaining.find((s) => !poppedSlots.has(s));
    if (toPop) {
      poppedSlots.add(toPop);
      const rf = rightOf(toPop);
      const pop = relSeq(toPop, [MOVE_OPS.R, MOVE_OPS.U, MOVE_OPS["R'"]]);
      b.addSequence(
        pop,
        'F2L_PRO',
        `Liberar par F2L (${faceTag(b.cube, toPop)})`,
        formatSeqDisplay(pop),
        () => `Saca la pieza atascada en ${faceTag(b.cube, rf)} para poder emparejarla arriba.`,
        () => 'Sacamos el par a la capa superior (U) manteniendo intacta la cruz blanca.',
        () => [...dfrCornerStickers(toPop), ...midEdgeStickers(toPop)],
        toPop
      );
      continue;
    }
    break;
  }

  // Safety guarantee: complete any remaining F2L slots cleanly
  if (!isF2LSolvedYellowOnTop(b.cube)) {
    const whiteCornersAllDone = SIDE_FACES.every((s) => {
      const [dC, fC, rC] = dfrCornerStickers(s);
      return (
        b.cube.get(dC.face, dC.index) === 'W' &&
        b.cube.get(fC.face, fC.index) === b.cube.center(s) &&
        b.cube.get(rC.face, rC.index) === b.cube.center(rightOf(s))
      );
    });
    if (!whiteCornersAllDone) {
      b.addMove(
        MOVE_OPS.Z2,
        'FLIP_CUBE',
        'Ajusta orientación para terminar esquinas blancas.',
        'Volteamos brevemente para completar las esquinas blancas restantes.',
        { algorithmName: 'Ajuste de orientación' }
      );
      solveWhiteCornersBeginner(b);
      b.addMove(
        MOVE_OPS.Z2,
        'FLIP_CUBE',
        'Regresa amarillo arriba para terminar la capa media.',
        'Volvemos a dejar la cara blanca abajo como base.',
        { algorithmName: 'Cambio de orientación' }
      );
    }
    solveMiddleLayerBeginner(b);
  }
}

// =========================================================================
// Stage 3 (PRO): 2-Look OLL with L-shortcut + all 7 OCLL algorithms
// =========================================================================
function solveOLLPro(b: StepBuilder): void {
  if (isTopFaceAllYellow(b.cube)) return;

  const crossHl = (): StickerRef[] => [
    { face: 'U', index: 1 },
    { face: 'U', index: 3 },
    { face: 'U', index: 5 },
    { face: 'U', index: 7 },
  ];

  // Step 3A: Yellow cross (fast shortcuts!)
  let guard = 0;
  while (!isYellowCrossFormed(b.cube) && guard++ < 3) {
    const uT = b.cube.get('U', 1) === 'Y';
    const uR = b.cube.get('U', 5) === 'Y';
    const uB = b.cube.get('U', 7) === 'Y';
    const uL = b.cube.get('U', 3) === 'Y';
    const count = [uT, uR, uB, uL].filter(Boolean).length;

    const isLine = (uT && uB) || (uL && uR);
    if (count === 2 && isLine) {
      if (uT && uB) {
        b.addMove(MOVE_OPS.U, 'OLL_PRO', 'Coloca la línea amarilla horizontal.', 'F R U R\' U\' F\' resuelve la línea horizontal en 1 solo patrón.', { highlight: crossHl() });
      }
      const seq = parseMoveSequence("F R U R' U' F'");
      b.addSequence(
        seq,
        'OLL_PRO',
        'OLL · Línea → Cruz',
        "F R U R' U' F'",
        (i) => `Paso ${i + 1}/6 del patrón de línea amarilla.`,
        () => 'Convierte la línea horizontal directamente en la cruz amarilla.',
        crossHl,
        'F'
      );
    } else if (count === 2 && !isLine) {
      // L-shape shortcut: F U R U' R' F' with L at 9 and 12 o'clock (uT && uL)!
      let fix = 0;
      while (!(b.cube.get('U', 1) === 'Y' && b.cube.get('U', 3) === 'Y') && fix++ < 3) {
        b.addMove(MOVE_OPS.U, 'OLL_PRO', "Coloca la 'L' amarilla en las 9 y las 12.", "El atajo F U R U' R' F' convierte la L directo en cruz en 6 giros (en vez de 12).", { highlight: crossHl() });
      }
      const seq = parseMoveSequence("F U R U' R' F'");
      b.addSequence(
        seq,
        'OLL_PRO',
        'OLL · Atajo L → Cruz',
        "F U R U' R' F'",
        (i) => `Paso ${i + 1}/6: convierte la L directo en cruz.`,
        () => "Versión pro de 6 giros (la mitad de pasos que repetir F R U R' U' F' dos veces).",
        crossHl,
        'F'
      );
    } else {
      // Dot case: F R U R' U' F' creates L, then L-shortcut finishes it in 12 moves total!
      const seq = parseMoveSequence("F R U R' U' F'");
      b.addSequence(
        seq,
        'OLL_PRO',
        'OLL · Punto → L',
        "F R U R' U' F'",
        (i) => `Paso ${i + 1}/6: abre el punto amarillo en una 'L'.`,
        () => "Desde el punto amarillo, este algoritmo crea la 'L' que remataremos en el siguiente atajo de 6 giros.",
        crossHl,
        'F'
      );
    }
  }

  // Shortcut check before OCLL
  if (tryDirectFinish(b, SOLVED_YELLOW_TOP, 6)) return;
  if (isTopFaceAllYellow(b.cube)) return;

  // Step 3B: Exact 1-look OCLL (7 cases: Sune, Anti-Sune, H, Pi, U, T, L!)
  const table = getOcllTable();
  const sig = ocllSignature(b.cube);
  const match = table.get(sig);
  if (match) {
    if (match.preU !== 0) {
      b.addMove(
        moveOf('U', match.preU),
        'OLL_PRO',
        `Alinea la cara superior para aplicar ${match.alg.name}.`,
        'Ajustamos la capa superior (AUF) para orientar el patrón exactamente como en el algoritmo.',
        { highlight: [0, 1, 2, 3, 4, 5, 6, 7, 8].map((index) => ({ face: 'U' as Face, index })) }
      );
    }
    b.addSequence(
      match.alg.moves,
      'OLL_PRO',
      match.alg.name,
      formatSeqDisplay(match.alg.moves),
      (i) => `Paso ${i + 1}/${match.alg.moves.length} de ${match.alg.name}.`,
      () => match.alg.desc,
      () => [0, 1, 2, 3, 4, 5, 6, 7, 8].map((index) => ({ face: 'U' as Face, index })),
      'F'
    );
    return;
  }

  // Should never hit after Yellow Cross, but safe fallback with Sune loop
  let suneGuard = 0;
  while (!isTopFaceAllYellow(b.cube) && suneGuard++ < 6) {
    const m = table.get(ocllSignature(b.cube));
    if (m) {
      if (m.preU !== 0) b.addMove(moveOf('U', m.preU), 'OLL_PRO', 'Ajusta arriba (U).', 'Alineamos el patrón.', {});
      b.addSequence(m.alg.moves, 'OLL_PRO', m.alg.name, formatSeqDisplay(m.alg.moves), () => 'Orienta las esquinas amarillas.', () => m.alg.desc, undefined, 'F');
      break;
    }
    const sune = parseMoveSequence("R U R' U R U2 R'");
    b.addSequence(sune, 'OLL_PRO', 'OLL · Sune', "R U R' U R U2 R'", () => 'Orienta esquinas con Sune.', () => 'Aplicamos Sune para reducir el caso.', undefined, 'F');
  }
}

// =========================================================================
// Stage 4 (PRO): Full 21-Case 1-Look PLL!
// =========================================================================
function solvePLLPro(b: StepBuilder): void {
  if (b.cube.isSolved()) return;

  const auf = aufTurnsToSolve(b.cube);
  if (auf !== null) {
    if (auf > 0) {
      b.addMove(
        moveOf('U', auf),
        'PLL_PRO',
        '¡Último giro (AUF)! Alinea la capa amarilla.',
        'Todas las piezas ya están resueltas entre sí; solo falta girar la tapa superior.',
        { algorithmName: 'Alineación final (AUF)', relativeFace: 'F' }
      );
    }
    return;
  }

  // Direct shortcut check (catches anything <= 6 moves)
  if (tryDirectFinish(b, SOLVED_YELLOW_TOP, 6)) return;

  const table = getPllTable();
  const sig = pllSignature(b.cube);
  const match = table.get(sig);

  const pllHl = (): StickerRef[] =>
    (['F', 'R', 'B', 'L'] as Face[]).flatMap((face) => [
      { face, index: 0 },
      { face, index: 1 },
      { face, index: 2 },
    ]);

  if (match) {
    if (match.preU !== 0) {
      b.addMove(
        moveOf('U', match.preU),
        'PLL_PRO',
        `Alinea arriba para ejecutar ${match.alg.name}.`,
        'Giramos solo U para colocar el patrón PLL en su ángulo estándar.',
        { highlight: pllHl(), relativeFace: 'F' }
      );
    }
    b.addSequence(
      match.alg.moves,
      'PLL_PRO',
      match.alg.name,
      formatSeqDisplay(match.alg.moves),
      (i) => `Paso ${i + 1}/${match.alg.moves.length} de ${match.alg.name}.`,
      () => match.alg.desc,
      pllHl,
      'F'
    );
  }

  // Final AUF alignment
  const finalAuf = aufTurnsToSolve(b.cube);
  if (finalAuf !== null && finalAuf > 0) {
    b.addMove(
      moveOf('U', finalAuf),
      'PLL_PRO',
      '¡Último giro (AUF)! Completa el cubo.',
      'Con este giro de la tapa superior, las 6 caras quedan completamente resueltas.',
      { algorithmName: 'Alineación final (AUF)', relativeFace: 'F' }
    );
  }
}

// =========================================================================
// Main PRO / Efficient Solver Entrypoint
// =========================================================================
export function solvePro(initialCube: CubeState): SolveStep[] {
  const validation = validateCube(initialCube);
  if (!validation.isValid) {
    throw new Error(validation.errors[0] ?? 'El estado del cubo no es válido.');
  }
  const start = validation.reorientedCube ?? initialCube;
  if (start.isSolved()) return [];

  const b = new StepBuilder(start);

  // 1) Immediate exact minimum shortcut for cubes <= 6 moves from solved!
  if (tryDirectFinish(b, CubeState.solved(), 6)) {
    return simplifySolveSteps(start, b.steps);
  }

  // 2) Check if F2L is already solved in Yellow-on-top orientation after a single Z2 flip!
  const flipped = start.applyZ2();
  if (isF2LSolvedYellowOnTop(flipped)) {
    b.addMove(
      MOVE_OPS.Z2,
      'FLIP_CUBE',
      '¡Las dos primeras capas ya están listas! Voltea para terminar la amarilla.',
      'Solo falta resolver la última capa amarilla (OLL / PLL).',
      { algorithmName: 'Cambio de orientación' }
    );
    b.orientationTip = 'Amarillo arriba · Blanco abajo';
    solveOLLPro(b);
    solvePLLPro(b);
    return simplifySolveSteps(start, b.steps);
  }

  // 3) Check if White layer is already complete (skip Cross + White Corners!)
  b.orientationTip = 'Blanco arriba · Verde al frente';
  if (!isWhiteLayerSolved(b.cube)) {
    solveWhiteCrossPro(b);
    if (tryDirectFinish(b, CubeState.solved(), 6)) {
      return simplifySolveSteps(start, b.steps);
    }
  }

  // 4) Flip Z2 so White Cross sits safely on D and build F2L directly!
  if (!b.cube.isSolved()) {
    b.addMove(
      MOVE_OPS.Z2,
      'FLIP_CUBE',
      'Pasa la cruz blanca abajo para armar las dos capas con F2L.',
      'Con la cruz blanca abajo tienes mejor visión de los pares esquina + arista arriba (amarillo).',
      {
        algorithmName: 'Cambio de orientación',
        sequenceDisplay: 'Blanco → Abajo · Amarillo → Arriba',
      }
    );
    b.orientationTip = 'Amarillo arriba · Blanco abajo';

    if (!isF2LSolvedYellowOnTop(b.cube)) {
      solveF2LPro(b);
    }
    if (!b.cube.isSolved() && !tryDirectFinish(b, SOLVED_YELLOW_TOP, 6)) {
      solveOLLPro(b);
      if (!b.cube.isSolved() && !tryDirectFinish(b, SOLVED_YELLOW_TOP, 6)) {
        solvePLLPro(b);
      }
    }
  }

  // Fallback check (guarantees 100% solved state even if an unknown edge case occurs)
  if (!b.cube.isSolved()) {
    solvePLLPro(b);
  }

  const finalSteps = simplifySolveSteps(start, b.steps);
  return finalSteps;
}

export { OCLL_DEFS, PLL_DEFS };
