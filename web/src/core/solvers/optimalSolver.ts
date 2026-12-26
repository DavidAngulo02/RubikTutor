// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import { CubeState, MoveOp, SolveStep, moveLabelEs, parseMoveSequence } from '../cubeModels';
import { validateCube } from '../cubeValidator';
import { findShortSolution } from './shortFinishSolver';
import { formatSeqDisplay, simplifyMoves } from './moveOptimizer';

interface CubeJsInstance {
  solve(): string;
}
interface CubeJsStatic {
  new (): CubeJsInstance;
  initSolver(): void;
  fromString(facelets: string): CubeJsInstance;
}

let cachedCubeJs: CubeJsStatic | null = null;
let initDone = false;

export async function ensureKociembaReady(): Promise<CubeJsStatic> {
  if (!cachedCubeJs) {
    // Dynamic import so initial bundle stays tiny and snappy
    const mod = await import('cubejs');
    cachedCubeJs = ((mod as unknown as { default?: CubeJsStatic }).default ?? mod) as CubeJsStatic;
  }
  if (!initDone) {
    await new Promise<void>((resolve) => {
      setTimeout(() => {
        cachedCubeJs!.initSolver();
        initDone = true;
        resolve();
      }, 16);
    });
  }
  return cachedCubeJs;
}

/**
 * Computes a near-optimal (~18–22 move) solution using Kociemba's two-phase algorithm.
 * Checks exact <=6 move bidirectional BFS first for instant minimum-move finishes.
 */
export async function solveOptimal(initialCube: CubeState): Promise<SolveStep[]> {
  const validation = validateCube(initialCube);
  if (!validation.isValid) {
    throw new Error(validation.errors[0] ?? 'El estado del cubo no es válido.');
  }
  const start = validation.reorientedCube ?? initialCube;
  if (start.isSolved()) return [];

  // Instant exact minimum for <=6 moves
  const shortOps = findShortSolution(start, CubeState.solved(), 6);
  let ops: MoveOp[];
  let algoName: string;
  let stage: SolveStep['stage'];

  if (shortOps !== null) {
    ops = simplifyMoves(shortOps);
    algoName = `Atajo directo (${ops.length} ${ops.length === 1 ? 'giro' : 'giros'})`;
    stage = 'DIRECT_FINISH';
  } else {
    const CubeJs = await ensureKociembaReady();
    const kStr = start.toKociembaString();
    const rawSolution = CubeJs.fromString(kStr).solve();
    ops = simplifyMoves(parseMoveSequence(rawSolution));
    algoName = `Óptimo Kociemba (${ops.length} giros)`;
    stage = 'OPTIMAL';
  }

  // Verify mathematically that ops solve the cube
  const verify = start.applyAll(ops);
  if (!verify.isSolved()) {
    throw new Error('Error interno al verificar la solución óptima.');
  }

  const seqDisplay = formatSeqDisplay(ops);
  const steps: SolveStep[] = [];
  let cursor = start;
  ops.forEach((op, idx) => {
    const after = cursor.apply(op);
    steps.push({
      index: idx,
      op,
      stage,
      title: `${moveLabelEs(op)} (${op.notation})`,
      quickReason:
        stage === 'DIRECT_FINISH'
          ? `¡Solo faltan ${ops.length - idx} ${ops.length - idx === 1 ? 'giro' : 'giros'} para completar el cubo!`
          : `Paso ${idx + 1} de ${ops.length} hacia el cubo resuelto.`,
      detailedReason:
        stage === 'DIRECT_FINISH'
          ? `El cubo estaba a solo ${ops.length} movimientos del estado resuelto. Se aplicó búsqueda bidireccional exacta para no dar rodeos.`
          : 'El algoritmo de dos fases de Kociemba encuentra una de las rutas matemáticas más cortas posibles (~20 giros). Ideal si buscas resolver rápido con el mínimo esfuerzo.',
      algorithmName: algoName,
      sequenceIndex: idx + 1,
      sequenceTotal: ops.length,
      sequenceDisplay: seqDisplay,
      orientationTip: 'Blanco arriba · Verde al frente',
      highlightStickers: [],
      cubeBefore: cursor,
      cubeAfter: after,
      relativeFace: 'F',
    });
    cursor = after;
  });

  return steps;
}
