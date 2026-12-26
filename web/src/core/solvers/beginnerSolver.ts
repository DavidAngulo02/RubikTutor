// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import {
  COLOR_META,
  CubeState,
  FACE_META,
  MOVE_OPS,
  MoveOp,
  SIDE_FACES,
  SolveStep,
  StickerRef,
  leftOf,
  moveOf,
  rightOf,
} from '../cubeModels';
import { validateCube } from '../cubeValidator';
import {
  StepBuilder,
  dEdgeStickers,
  dTurnsBetween,
  dfrCornerStickers,
  faceTag,
  midEdgeStickers,
  relSeq,
  uEdgeStickers,
  uTurnsBetween,
  ufrCornerStickers,
} from './cubeHelpers';
import { formatSeqDisplay, simplifySolveSteps } from './moveOptimizer';

export function solveWhiteCrossBeginner(b: StepBuilder): void {
  const white = 'W' as const;
  for (const targetSide of SIDE_FACES) {
    const sideColor = b.cube.center(targetSide);
    const sideName = COLOR_META[sideColor].displayName.toLowerCase();
    const highlight = (c: CubeState) => c.findEdgeStickers(white, sideColor);

    const [uRef, sRef] = uEdgeStickers(targetSide);
    if (b.cube.get(uRef.face, uRef.index) === white && b.cube.get(sRef.face, sRef.index) === sideColor) {
      continue;
    }

    let safety = 0;
    while (safety++ < 6) {
      const [tu, ts] = uEdgeStickers(targetSide);
      if (b.cube.get(tu.face, tu.index) === white && b.cube.get(ts.face, ts.index) === sideColor) break;

      // 1) In D layer
      const dPos = SIDE_FACES.find((sf) => {
        const [dR, sideR] = dEdgeStickers(sf);
        const a = b.cube.get(dR.face, dR.index);
        const bCol = b.cube.get(sideR.face, sideR.index);
        return (a === white && bCol === sideColor) || (a === sideColor && bCol === white);
      });
      if (dPos) {
        const turns = dTurnsBetween(dPos, targetSide);
        if (turns !== 0) {
          b.addMove(
            moveOf('D', turns),
            'WHITE_CROSS',
            `Alinea la arista blanca-${sideName} debajo de su centro ${sideName}.`,
            `Llevamos la arista por abajo (donde no molesta lo armado) hasta alinearla con la cara ${sideName}.`,
            { highlight: highlight(b.cube), relativeFace: targetSide }
          );
        }
        const [dR] = dEdgeStickers(targetSide);
        if (b.cube.get(dR.face, dR.index) === white) {
          b.addMove(
            moveOf(targetSide, 2),
            'WHITE_CROSS',
            `Sube la arista blanca-${sideName} con media vuelta (180°) directo a la cruz.`,
            `Como el blanco mira hacia abajo y el ${sideName} está alineado, girar 180° la coloca en la cruz.`,
            { highlight: highlight(b.cube), relativeFace: targetSide }
          );
        } else {
          const rf = rightOf(targetSide);
          const seq = [moveOf(targetSide, 3), MOVE_OPS["U'"], moveOf(rf, 1), MOVE_OPS.U];
          b.addSequence(
            seq,
            'WHITE_CROSS',
            'Voltear arista de la cruz',
            `${targetSide}' U' ${rf} U`,
            (i) =>
              i === 0
                ? 'Sube la arista a la capa media para voltear el lado blanco.'
                : i === 1
                ? 'Desplaza un momento la cruz arriba para preparar la ranura.'
                : i === 2
                ? `Coloca la arista blanca-${sideName} con el blanco mirando arriba.`
                : 'Regresa la cruz superior a su alineación original.',
            () =>
              `Esta arista estaba invertida en la capa inferior. La secuencia ${targetSide}' U' ${rf} U la voltea sin dañar las otras aristas.`,
            highlight,
            targetSide
          );
        }
        continue;
      }

      // 2) In middle layer
      const midPos = SIDE_FACES.find((sf) => {
        const [fR, rR] = midEdgeStickers(sf);
        const a = b.cube.get(fR.face, fR.index);
        const bCol = b.cube.get(rR.face, rR.index);
        return (a === white && bCol === sideColor) || (a === sideColor && bCol === white);
      });
      if (midPos) {
        const [fR] = midEdgeStickers(midPos);
        const rf = rightOf(midPos);
        const whiteOnFront = b.cube.get(fR.face, fR.index) === white;
        const recvFace = whiteOnFront ? rf : midPos;
        const uTurns = uTurnsBetween(targetSide, recvFace);
        if (uTurns !== 0) {
          b.addMove(
            moveOf('U', uTurns),
            'WHITE_CROSS',
            `Acerca el hueco de la cruz sobre ${FACE_META[recvFace].labelEs.toLowerCase()}.`,
            'Movemos la ranura libre para subir la arista blanca sin desplazar piezas ya listas.',
            { highlight: highlight(b.cube), relativeFace: midPos }
          );
        }
        b.addMove(
          moveOf(recvFace, whiteOnFront ? 1 : 3),
          'WHITE_CROSS',
          `Sube la arista blanca-${sideName} directamente a la cara blanca.`,
          'Un cuarto de vuelta la sube directo con el blanco mirando hacia arriba.',
          { highlight: highlight(b.cube), relativeFace: midPos }
        );
        if (uTurns !== 0) {
          b.addMove(
            moveOf('U', 4 - uTurns),
            'WHITE_CROSS',
            'Regresa la capa superior para realinear la cruz blanca.',
            'Deshacemos el giro previo de U para que todas las aristas queden sobre sus centros.',
            { highlight: highlight(b.cube), relativeFace: midPos }
          );
        }
        continue;
      }

      // 3) Trapped in U layer -> kick to D
      const uPos = SIDE_FACES.find((sf) => {
        const [ur, sr] = uEdgeStickers(sf);
        const a = b.cube.get(ur.face, ur.index);
        const bCol = b.cube.get(sr.face, sr.index);
        return (a === white && bCol === sideColor) || (a === sideColor && bCol === white);
      })!;
      b.addMove(
        moveOf(uPos, 2),
        'WHITE_CROSS',
        `Baja la arista blanca-${sideName} abajo para acomodarla.`,
        'Estaba arriba pero en otra posición o invertida; media vuelta la baja sin romper lo hecho.',
        { highlight: highlight(b.cube), relativeFace: uPos }
      );
    }
  }
}

export function solveWhiteCornersBeginner(b: StepBuilder): void {
  const white = 'W' as const;
  for (const front of SIDE_FACES) {
    const right = rightOf(front);
    const cFront = b.cube.center(front);
    const cRight = b.cube.center(right);
    const highlight = (c: CubeState) => c.findCornerStickers(white, cFront, cRight);
    const want = [white, cFront, cRight].sort().join('');

    let safety = 0;
    while (safety++ < 6) {
      const [uR, fR, rR] = ufrCornerStickers(front);
      if (
        b.cube.get(uR.face, uR.index) === white &&
        b.cube.get(fR.face, fR.index) === cFront &&
        b.cube.get(rR.face, rR.index) === cRight
      ) {
        break;
      }

      // Trapped in U
      const uSlot = SIDE_FACES.find((sf) => {
        const [u1, f1, r1] = ufrCornerStickers(sf);
        const got = [b.cube.get(u1.face, u1.index), b.cube.get(f1.face, f1.index), b.cube.get(r1.face, r1.index)]
          .sort()
          .join('');
        return got === want;
      });
      if (uSlot) {
        const slotR = rightOf(uSlot);
        const seq = [moveOf(slotR, 3), MOVE_OPS["D'"], moveOf(slotR, 1)];
        b.addSequence(
          seq,
          'WHITE_CORNERS',
          'Liberar esquina superior',
          `${slotR}' D' ${slotR}`,
          (i) =>
            i === 0
              ? 'Baja la esquina para liberarla de la capa superior.'
              : i === 1
              ? 'Apártala abajo para que no vuelva a subir.'
              : 'Regresa la arista de la cruz blanca a su lugar.',
          () => 'La esquina estaba arriba mal colocada o torcida; la bajamos protegiendo la cruz blanca.',
          highlight,
          uSlot
        );
        continue;
      }

      // In D layer
      const dSlot = SIDE_FACES.find((sf) => {
        const [d1, f1, r1] = dfrCornerStickers(sf);
        const got = [b.cube.get(d1.face, d1.index), b.cube.get(f1.face, f1.index), b.cube.get(r1.face, r1.index)]
          .sort()
          .join('');
        return got === want;
      })!;
      const dTurns = dTurnsBetween(dSlot, front);
      if (dTurns !== 0) {
        b.addMove(
          moveOf('D', dTurns),
          'WHITE_CORNERS',
          'Coloca la esquina blanca justo debajo de su ranura.',
          'Giramos solo abajo (D) sin afectar la cruz ni las esquinas ya armadas.',
          { highlight: highlight(b.cube), relativeFace: front }
        );
      }

      const [, fr, rr] = dfrCornerStickers(front);
      if (b.cube.get(fr.face, fr.index) === white) {
        const seq = relSeq(front, [MOVE_OPS["D'"], MOVE_OPS["R'"], MOVE_OPS.D, MOVE_OPS.R]);
        b.addSequence(
          seq,
          'WHITE_CORNERS',
          'Insertar esquina (blanco al frente)',
          formatSeqDisplay(seq),
          (i) =>
            i === 0
              ? 'Aparta la esquina hacia la izquierda.'
              : i === 1
              ? 'Baja la ranura derecha.'
              : i === 2
              ? 'Regresa la esquina para unirla con la cruz.'
              : 'Sube el bloque completo a la capa blanca.',
          () => 'El sticker blanco mira al frente: la escondemos con D\', bajamos la derecha, encajamos y subimos.',
          highlight,
          front
        );
      } else if (b.cube.get(rr.face, rr.index) === white) {
        const seq = relSeq(front, [MOVE_OPS.D, MOVE_OPS.F, MOVE_OPS["D'"], MOVE_OPS["F'"]]);
        b.addSequence(
          seq,
          'WHITE_CORNERS',
          'Insertar esquina (blanco a la derecha)',
          formatSeqDisplay(seq),
          (i) =>
            i === 0
              ? 'Aparta la esquina hacia atrás.'
              : i === 1
              ? 'Baja la cara frontal para abrir la ranura.'
              : i === 2
              ? 'Encaja la esquina en la ranura frontal.'
              : 'Sube la cara frontal con la esquina colocada.',
          () => 'El blanco mira a la derecha: apartamos con D, abrimos el frente, encajamos y cerramos.',
          highlight,
          front
        );
      } else {
        const seq = relSeq(front, [MOVE_OPS["R'"], MOVE_OPS.D2, MOVE_OPS.R, MOVE_OPS.D]);
        b.addSequence(
          seq,
          'WHITE_CORNERS',
          'Voltear esquina (blanco abajo)',
          formatSeqDisplay(seq),
          (i) =>
            i === 0
              ? 'Baja la ranura para acostar el blanco de lado.'
              : i === 1
              ? 'Media vuelta abajo para girar su orientación.'
              : i === 2
              ? 'Protege la cruz blanca subiendo la derecha.'
              : 'Devuelve la esquina bajo su destino lista para insertar.',
          () => 'Cuando el blanco apunta directo abajo, primero lo giramos hacia un costado sin romper la cruz.',
          highlight,
          front
        );
      }
    }
  }
}

export function solveMiddleLayerBeginner(b: StepBuilder): void {
  const yellow = 'Y' as const;
  let outer = 0;
  while (outer++ < 12) {
    const unsolvedSlot = SIDE_FACES.find((sf) => {
      const rf = rightOf(sf);
      const [fR, rR] = midEdgeStickers(sf);
      return b.cube.get(fR.face, fR.index) !== b.cube.center(sf) || b.cube.get(rR.face, rR.index) !== b.cube.center(rf);
    });
    if (!unsolvedSlot) break;

    const uEdgeSide = SIDE_FACES.find((sf) => {
      const [uR, sR] = uEdgeStickers(sf);
      return b.cube.get(uR.face, uR.index) !== yellow && b.cube.get(sR.face, sR.index) !== yellow;
    });

    if (uEdgeSide) {
      const [uR, sR] = uEdgeStickers(uEdgeSide);
      const sideCol = b.cube.get(sR.face, sR.index);
      const topCol = b.cube.get(uR.face, uR.index);
      const highlight = (c: CubeState) => c.findEdgeStickers(sideCol, topCol);
      const front = SIDE_FACES.find((sf) => b.cube.center(sf) === sideCol)!;
      const uTurns = uTurnsBetween(uEdgeSide, front);
      if (uTurns !== 0) {
        b.addMove(
          moveOf('U', uTurns),
          'MIDDLE_LAYER',
          `Alinea la arista ${COLOR_META[sideCol].displayName.toLowerCase()}-${COLOR_META[topCol].displayName.toLowerCase()} formando una 'T'.`,
          'Unimos primero el color lateral con su centro para ver si baja a la derecha o a la izquierda.',
          { highlight: highlight(b.cube), relativeFace: front }
        );
      }
      const right = rightOf(front);
      const left = leftOf(front);
      const fLbl = faceTag(b.cube, front);
      if (topCol === b.cube.center(right)) {
        const seq = relSeq(front, [
          MOVE_OPS.U, MOVE_OPS.R, MOVE_OPS["U'"], MOVE_OPS["R'"],
          MOVE_OPS["U'"], MOVE_OPS["F'"], MOVE_OPS.U, MOVE_OPS.F,
        ]);
        b.addSequence(
          seq,
          'MIDDLE_LAYER',
          `Insertar a la derecha (frente ${fLbl})`,
          formatSeqDisplay(seq),
          (i, op) =>
            i === 0
              ? `Aparta la arista a la izquierda (${op.notation}).`
              : i <= 3
              ? `Forma el par esquina + arista en ${faceTag(b.cube, right)} (${op.notation}).`
              : `Inserta el par en la ranura frontal (${op.notation}).`,
          () => `El color superior coincide con la cara derecha (${faceTag(b.cube, right)}).`,
          highlight,
          front
        );
      } else {
        const seq = relSeq(front, [
          MOVE_OPS["U'"], MOVE_OPS["L'"], MOVE_OPS.U, MOVE_OPS.L,
          MOVE_OPS.U, MOVE_OPS.F, MOVE_OPS["U'"], MOVE_OPS["F'"],
        ]);
        b.addSequence(
          seq,
          'MIDDLE_LAYER',
          `Insertar a la izquierda (frente ${fLbl})`,
          formatSeqDisplay(seq),
          (i, op) =>
            i === 0
              ? `Aparta la arista a la derecha (${op.notation}).`
              : i <= 3
              ? `Forma el par esquina + arista en ${faceTag(b.cube, left)} (${op.notation}).`
              : `Inserta el par en la ranura frontal (${op.notation}).`,
          () => `El color superior coincide con la cara izquierda (${faceTag(b.cube, left)}).`,
          highlight,
          front
        );
      }
    } else {
      const [fR, rR] = midEdgeStickers(unsolvedSlot);
      const c1 = b.cube.get(fR.face, fR.index);
      const c2 = b.cube.get(rR.face, rR.index);
      const seq = relSeq(unsolvedSlot, [
        MOVE_OPS.U, MOVE_OPS.R, MOVE_OPS["U'"], MOVE_OPS["R'"],
        MOVE_OPS["U'"], MOVE_OPS["F'"], MOVE_OPS.U, MOVE_OPS.F,
      ]);
      b.addSequence(
        seq,
        'MIDDLE_LAYER',
        `Sacar arista atascada (frente ${faceTag(b.cube, unsolvedSlot)})`,
        formatSeqDisplay(seq),
        (_, op) => `Empuja fuera la arista atascada hacia arriba (${op.notation}).`,
        () => 'Todas las aristas superiores tienen amarillo; sacamos la arista mal ubicada con una inserción estándar.',
        (c) => c.findEdgeStickers(c1, c2),
        unsolvedSlot
      );
    }
  }
}

export function solveYellowCrossBeginner(b: StepBuilder): void {
  const yellow = 'Y' as const;
  const crossHighlight = (): StickerRef[] => [
    { face: 'U', index: 1 },
    { face: 'U', index: 3 },
    { face: 'U', index: 5 },
    { face: 'U', index: 7 },
  ];
  let safety = 0;
  while (safety++ < 4) {
    const uT = b.cube.get('U', 1) === yellow;
    const uR = b.cube.get('U', 5) === yellow;
    const uB = b.cube.get('U', 7) === yellow;
    const uL = b.cube.get('U', 3) === yellow;
    const count = [uT, uR, uB, uL].filter(Boolean).length;
    if (count === 4) break;

    const isLine = (uT && uB) || (uL && uR);
    const label = count === 0 ? 'Punto' : isLine ? 'Línea' : 'Ángulo L';

    if (count === 2) {
      if (isLine && uT && uB) {
        b.addMove(
          MOVE_OPS.U,
          'YELLOW_CROSS',
          'Gira la línea amarilla para dejarla horizontal.',
          "F R U R' U' F' transforma una línea horizontal directo en cruz.",
          { highlight: crossHighlight() }
        );
      } else if (!isLine) {
        let fix = 0;
        while (!(b.cube.get('U', 1) === yellow && b.cube.get('U', 3) === yellow) && fix++ < 3) {
          b.addMove(
            MOVE_OPS.U,
            'YELLOW_CROSS',
            "Coloca la 'L' amarilla en las 9 y las 12 del reloj.",
            "Con el ángulo atrás-izquierda, F R U R' U' F' lo convierte en línea.",
            { highlight: crossHighlight() }
          );
        }
      }
    }

    const seq = [MOVE_OPS.F, MOVE_OPS.R, MOVE_OPS.U, MOVE_OPS["R'"], MOVE_OPS["U'"], MOVE_OPS["F'"]];
    b.addSequence(
      seq,
      'YELLOW_CROSS',
      `Cruz amarilla (${label})`,
      "F R U R' U' F'",
      (i) =>
        i === 0
          ? 'Abre la capa frontal.'
          : i <= 4
          ? "Ejecuta el 'Sexy Move' (R U R' U')."
          : 'Cierra la cara frontal.',
      () => `Orientamos las aristas amarillas desde el patrón '${label}' sin desarmar lo resuelto abajo.`,
      crossHighlight,
      'F'
    );
  }
}

export function alignYellowCrossBeginner(b: StepBuilder): void {
  const matching = (c: CubeState) =>
    SIDE_FACES.filter((sf) => {
      const [, sR] = uEdgeStickers(sf);
      return c.get(sR.face, sR.index) === c.center(sf);
    });
  const hl = (): StickerRef[] => SIDE_FACES.flatMap((sf) => uEdgeStickers(sf));

  let safety = 0;
  while (safety++ < 6) {
    let bestT = 0;
    let bestM = matching(b.cube);
    let test = b.cube;
    for (let t = 1; t <= 3; t++) {
      test = test.apply(MOVE_OPS.U);
      const m = matching(test);
      if (m.length > bestM.length) {
        bestM = m;
        bestT = t;
      }
    }
    if (bestT !== 0) {
      b.addMove(
        moveOf('U', bestT),
        'ALIGN_YELLOW_CROSS',
        'Alinea la mayor cantidad de colores de la cruz amarilla.',
        'Siempre existe una rotación de U donde al menos 2 aristas coinciden con su centro.',
        { highlight: hl() }
      );
    }
    const matches = matching(b.cube);
    if (matches.length === 4) break;

    const isOpp = (matches.includes('F') && matches.includes('B')) || (matches.includes('R') && matches.includes('L'));
    const front: Face = isOpp
      ? 'F'
      : SIDE_FACES.find((f) => {
          const sune = relSeq(f, [
            MOVE_OPS.R, MOVE_OPS.U, MOVE_OPS["R'"], MOVE_OPS.U,
            MOVE_OPS.R, MOVE_OPS.U2, MOVE_OPS["R'"],
          ]);
          const after = b.cube.applyAll(sune);
          let best = matching(after).length;
          let tmp = after;
          for (let k = 0; k < 3; k++) {
            tmp = tmp.apply(MOVE_OPS.U);
            best = Math.max(best, matching(tmp).length);
          }
          return best === 4;
        }) ?? 'F';

    const seq = relSeq(front, [
      MOVE_OPS.R, MOVE_OPS.U, MOVE_OPS["R'"], MOVE_OPS.U,
      MOVE_OPS.R, MOVE_OPS.U2, MOVE_OPS["R'"],
    ]);
    b.addSequence(
      seq,
      'ALIGN_YELLOW_CROSS',
      `Sune (frente ${faceTag(b.cube, front)})`,
      formatSeqDisplay(seq),
      (_, op) => `Aplica Sune para ciclar 3 aristas superiores (${op.notation}).`,
      () => 'Sune intercambia las aristas amarillas sin afectar las dos capas inferiores.',
      hl,
      front
    );
  }
}

export function positionYellowCornersBeginner(b: StepBuilder): void {
  const cornerOk = (c: CubeState, front: Face) => {
    const right = rightOf(front);
    const [uR, fR, rR] = ufrCornerStickers(front);
    const got = [c.get(uR.face, uR.index), c.get(fR.face, fR.index), c.get(rR.face, rR.index)].sort().join('');
    const want = ['Y', c.center(front), c.center(right)].sort().join('');
    return got === want;
  };
  let safety = 0;
  while (safety++ < 5) {
    const ok = SIDE_FACES.filter((f) => cornerOk(b.cube, f));
    if (ok.length === 4) break;
    const front = ok[0] ?? 'F';
    const seq = relSeq(front, [
      MOVE_OPS.U, MOVE_OPS.R, MOVE_OPS["U'"], MOVE_OPS["L'"],
      MOVE_OPS.U, MOVE_OPS["R'"], MOVE_OPS["U'"], MOVE_OPS.L,
    ]);
    b.addSequence(
      seq,
      'POSITION_YELLOW_CORNERS',
      `Niklas (frente ${faceTag(b.cube, front)})`,
      formatSeqDisplay(seq),
      (_, op) => `Aplica Niklas para ciclar 3 esquinas (${op.notation}).`,
      () =>
        ok.length === 0
          ? 'Ninguna esquina está en su sitio todavía: Niklas crea al menos una correcta.'
          : 'Protegemos la esquina correcta delante-derecha y rotamos las otras tres.',
      () =>
        ok.length > 0
          ? ufrCornerStickers(front)
          : SIDE_FACES.flatMap((sf) => ufrCornerStickers(sf)),
      front
    );
  }
}

export function orientYellowCornersBeginner(b: StepBuilder): void {
  const hl = (): StickerRef[] => ufrCornerStickers('F');
  for (let i = 0; i < 4; i++) {
    let twists = 0;
    while (b.cube.get('U', 8) !== 'Y' && twists++ < 6) {
      const seq = [MOVE_OPS["R'"], MOVE_OPS["D'"], MOVE_OPS.R, MOVE_OPS.D];
      b.addSequence(
        seq,
        'ORIENT_YELLOW_CORNERS',
        "Orientar esquina (R' D' R D)",
        "R' D' R D",
        (idx) =>
          idx === 3
            ? "¡No olvides este último D aunque lo blanco se vea desordenado!"
            : "Repite R' D' R D hasta que el amarillo quede arriba.",
        () => "Al orientar todas las esquinas amarillas, la base blanca encajará sola de nuevo.",
        hl,
        'F'
      );
    }
    if (i < 3) {
      const anyLeft = SIDE_FACES.some((sf) => {
        const [u] = ufrCornerStickers(sf);
        return b.cube.get(u.face, u.index) !== 'Y';
      });
      if (anyLeft) {
        b.addMove(
          MOVE_OPS.U,
          'ORIENT_YELLOW_CORNERS',
          'Gira SOLO la capa de arriba (U) para traer la siguiente esquina.',
          'No gires todo el cubo en tus manos; trae la próxima esquina sin orientar a UFR.',
          { highlight: hl(), relativeFace: 'F' }
        );
      } else break;
    }
  }
  let align = 0;
  let chk = b.cube;
  while (!chk.isSolved() && align < 4) {
    chk = chk.apply(MOVE_OPS.U);
    align++;
  }
  if (align >= 1 && align <= 3) {
    b.addMove(
      moveOf('U', align),
      'ORIENT_YELLOW_CORNERS',
      '¡Último giro! Alinea la capa amarilla con las demás caras.',
      'Solo falta girar la tapa superior para completar el cubo.',
      { relativeFace: 'F' }
    );
  }
}

export function solveBeginner(initialCube: CubeState): SolveStep[] {
  const validation = validateCube(initialCube);
  if (!validation.isValid) {
    throw new Error(validation.errors[0] ?? 'El estado del cubo no es válido.');
  }
  const start = validation.reorientedCube ?? initialCube;
  if (start.isSolved()) return [];

  const b = new StepBuilder(start);
  b.orientationTip = 'Blanco arriba · Verde al frente';
  solveWhiteCrossBeginner(b);
  solveWhiteCornersBeginner(b);

  if (!b.cube.isSolved()) {
    b.addMove(
      MOVE_OPS.Z2,
      'FLIP_CUBE',
      'Pasa la capa blanca abajo y la amarilla arriba.',
      'Volteamos el cubo 180° (manteniendo la cara verde al frente) para armar las últimas dos capas.',
      {
        algorithmName: 'Cambio de orientación',
        sequenceDisplay: 'Blanco → Abajo · Amarillo → Arriba',
      }
    );
    b.orientationTip = 'Amarillo arriba · Blanco abajo';
    solveMiddleLayerBeginner(b);
    solveYellowCrossBeginner(b);
    alignYellowCrossBeginner(b);
    positionYellowCornersBeginner(b);
    orientYellowCornersBeginner(b);
  }

  return simplifySolveSteps(start, b.steps);
}

// Re-export type guard helper
type Face = 'U' | 'R' | 'F' | 'D' | 'L' | 'B';
export type { MoveOp };
