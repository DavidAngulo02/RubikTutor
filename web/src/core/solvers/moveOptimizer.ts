// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import { CubeState, Face, MoveOp, SolveStep, moveLabelEs, moveOf } from '../cubeModels';

function oppositeFace(f: Face): Face {
  switch (f) {
    case 'U': return 'D';
    case 'D': return 'U';
    case 'R': return 'L';
    case 'L': return 'R';
    case 'F': return 'B';
    case 'B': return 'F';
  }
}

/** Pure algebraic simplification of a raw move list (merges same-face & commuting opposite-face pairs). */
export function simplifyMoves(raw: readonly MoveOp[]): MoveOp[] {
  const out: MoveOp[] = [];
  for (const op of raw) {
    if (op.isFlipZ2) {
      out.push(op);
      continue;
    }
    const f = op.face!;
    const opp = oppositeFace(f);

    // Try merging with the last move of the same face skipping only commuting opposite-face moves
    let targetIdx = -1;
    for (let i = out.length - 1; i >= 0; i--) {
      const prev = out[i];
      if (prev.isFlipZ2) break;
      if (prev.face === f) {
        targetIdx = i;
        break;
      }
      if (prev.face !== opp) break;
    }

    if (targetIdx !== -1) {
      const combined = (out[targetIdx].turns + op.turns) % 4;
      if (combined === 0) {
        out.splice(targetIdx, 1);
      } else {
        out[targetIdx] = moveOf(f, combined);
      }
    } else {
      out.push(op);
    }
  }
  return out;
}

/**
 * Simplifies consecutive same-face moves at step boundaries (and removes full cancellations).
 * Recomputes exact cubeBefore/cubeAfter and re-indexes steps so playback is always consistent.
 */
export function simplifySolveSteps(startCube: CubeState, raw: readonly SolveStep[]): SolveStep[] {
  const merged: SolveStep[] = [];
  let changed = true;
  let working = raw.slice();

  // Iteratively collapse boundary same-face moves & commuting opposite-face cancellations
  let guard = 0;
  while (changed && guard++ < 6) {
    changed = false;
    merged.length = 0;
    for (let i = 0; i < working.length; i++) {
      const step = working[i];
      const prev = merged[merged.length - 1];

      if (
        prev &&
        !prev.op.isFlipZ2 &&
        !step.op.isFlipZ2 &&
        prev.op.face === step.op.face &&
        (prev.sequenceTotal === 1 ||
          step.sequenceTotal === 1 ||
          prev.sequenceIndex === prev.sequenceTotal)
      ) {
        const combined = (prev.op.turns + step.op.turns) % 4;
        merged.pop();
        changed = true;
        if (combined !== 0) {
          const newOp = moveOf(prev.op.face!, combined);
          merged.push({
            ...step,
            op: newOp,
            title: `${moveLabelEs(newOp)} (${newOp.notation})`,
            quickReason:
              prev.algorithmName && prev.algorithmName === step.algorithmName
                ? step.quickReason
                : `${step.quickReason} (fusionado ${prev.op.notation} + ${step.op.notation} → ${newOp.notation})`,
            sequenceIndex: 1,
            sequenceTotal: 1,
            algorithmName: step.sequenceTotal === 1 ? step.algorithmName : prev.algorithmName,
          });
        }
        continue;
      }

      // Check commuting opposite-face cancellation across 1 step (e.g., U D U' -> D)
      const prev2 = merged[merged.length - 2];
      if (
        prev &&
        prev2 &&
        !step.op.isFlipZ2 &&
        !prev.op.isFlipZ2 &&
        !prev2.op.isFlipZ2 &&
        prev2.op.face === step.op.face &&
        prev.op.face === oppositeFace(step.op.face!) &&
        prev2.sequenceTotal === 1 &&
        prev.sequenceTotal === 1 &&
        step.sequenceTotal === 1
      ) {
        const combined = (prev2.op.turns + step.op.turns) % 4;
        const keptMid = prev;
        merged.splice(merged.length - 2, 2);
        changed = true;
        if (combined !== 0) {
          const newOp = moveOf(step.op.face!, combined);
          merged.push({
            ...step,
            op: newOp,
            title: `${moveLabelEs(newOp)} (${newOp.notation})`,
          });
        }
        merged.push(keptMid);
        continue;
      }

      merged.push(step);
    }
    working = merged.slice();
  }

  // Recompute exact cube states & sequential indices
  const out: SolveStep[] = [];
  let cursor = startCube;
  for (let i = 0; i < working.length; i++) {
    const s = working[i];
    const next = cursor.apply(s.op);
    out.push({
      ...s,
      index: i,
      cubeBefore: cursor,
      cubeAfter: next,
    });
    cursor = next;
  }
  return out;
}

export function formatSeqDisplay(ops: readonly MoveOp[]): string {
  if (ops.length === 8) {
    return `${ops.slice(0, 4).map((o) => o.notation).join(' ')} · ${ops
      .slice(4)
      .map((o) => o.notation)
      .join(' ')}`;
  }
  return ops.map((o) => o.notation).join(' ');
}
