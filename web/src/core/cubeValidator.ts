// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import {
  ALL_CORNERS,
  ALL_EDGES,
  COLOR_META,
  CUBE_COLORS,
  CubeColor,
  CubeState,
  FACES,
  StickerRef,
} from './cubeModels';

export interface ValidationResult {
  isValid: boolean;
  colorCounts: Record<CubeColor, number>;
  errors: string[];
  problemStickers: StickerRef[];
  reorientedCube?: CubeState;
}

function permutationParity(perm: number[]): number {
  let inversions = 0;
  for (let i = 0; i < perm.length; i++) {
    for (let j = i + 1; j < perm.length; j++) {
      if (perm[i] > perm[j]) inversions++;
    }
  }
  return inversions % 2;
}

export function validateCube(cube: CubeState): ValidationResult {
  const errors: string[] = [];
  const problemStickers: StickerRef[] = [];
  const colorCounts: Record<CubeColor, number> = {
    W: 0,
    R: 0,
    G: 0,
    Y: 0,
    O: 0,
    B: 0,
  };

  for (const c of cube.stickers) {
    colorCounts[c]++;
  }

  // 1. Check 9 stickers per color
  const wrong = CUBE_COLORS.filter((c) => colorCounts[c] !== 9);
  if (wrong.length > 0) {
    const detail = wrong
      .map((c) => `${COLOR_META[c].displayName}: ${colorCounts[c]}/9`)
      .join(', ');
    errors.push(`Cada color debe aparecer exactamente 9 veces. Revisa: ${detail}.`);
    return { isValid: false, colorCounts, errors, problemStickers };
  }

  // 2. Check 6 distinct centers
  const centers = FACES.map((f) => cube.center(f));
  if (new Set(centers).size !== 6) {
    errors.push('Los 6 centros deben tener colores distintos entre sí.');
    return { isValid: false, colorCounts, errors, problemStickers };
  }

  // 3. Reorient automatically if centers match standard chirality in another 3D pose
  if (
    cube.center('U') !== 'W' ||
    cube.center('D') !== 'Y' ||
    cube.center('F') !== 'G' ||
    cube.center('B') !== 'B' ||
    cube.center('R') !== 'R' ||
    cube.center('L') !== 'O'
  ) {
    const reoriented = cube.reorientToStandardCenters();
    if (reoriented) {
      const inner = validateCube(reoriented);
      return { ...inner, reorientedCube: reoriented };
    }
    errors.push(
      'Los centros no coinciden con la orientación estándar (Blanco↔Amarillo, Verde↔Azul, Rojo↔Naranja).'
    );
    return { isValid: false, colorCounts, errors, problemStickers };
  }

  // 4. Validate 12 edges
  const solvedEdges = ALL_EDGES.map(([a, b]) => [cube.center(a.face), cube.center(b.face)] as const);
  const solvedEdgeSets = solvedEdges.map(([a, b]) => [a, b].sort().join(''));
  const edgePerm: number[] = new Array(12).fill(-1);
  let edgeFlipSum = 0;

  for (let i = 0; i < ALL_EDGES.length; i++) {
    const [a, b] = ALL_EDGES[i];
    const colA = cube.get(a.face, a.index);
    const colB = cube.get(b.face, b.index);
    if (colA === colB || COLOR_META[colA].opposite === colB) {
      errors.push(
        `Arista imposible (${COLOR_META[colA].displayName}-${COLOR_META[colB].displayName}). Revisa esos dos stickers.`
      );
      problemStickers.push(a, b);
      return { isValid: false, colorCounts, errors, problemStickers };
    }
    const key = [colA, colB].sort().join('');
    const matchIdx = solvedEdgeSets.indexOf(key);
    if (matchIdx === -1 || edgePerm.includes(matchIdx)) {
      errors.push(
        `La arista ${COLOR_META[colA].displayName}-${COLOR_META[colB].displayName} está repetida o falta otra.`
      );
      problemStickers.push(a, b);
      return { isValid: false, colorCounts, errors, problemStickers };
    }
    edgePerm[i] = matchIdx;
    if (colA !== solvedEdges[matchIdx][0]) edgeFlipSum++;
  }

  // 5. Validate 8 corners
  const solvedCorners = ALL_CORNERS.map(
    ([a, b, c]) => [cube.center(a.face), cube.center(b.face), cube.center(c.face)] as const
  );
  const solvedCornerSets = solvedCorners.map(([a, b, c]) => [a, b, c].sort().join(''));
  const cornerPerm: number[] = new Array(8).fill(-1);
  let cornerTwistSum = 0;

  for (let i = 0; i < ALL_CORNERS.length; i++) {
    const [a, b, c] = ALL_CORNERS[i];
    const colA = cube.get(a.face, a.index);
    const colB = cube.get(b.face, b.index);
    const colC = cube.get(c.face, c.index);
    const key = [colA, colB, colC].sort().join('');
    const matchIdx = solvedCornerSets.indexOf(key);
    if (matchIdx === -1 || cornerPerm.includes(matchIdx)) {
      errors.push(
        `La esquina ${COLOR_META[colA].displayName}-${COLOR_META[colB].displayName}-${COLOR_META[colC].displayName} no es válida o está repetida.`
      );
      problemStickers.push(a, b, c);
      return { isValid: false, colorCounts, errors, problemStickers };
    }
    cornerPerm[i] = matchIdx;
    const ref = solvedCorners[matchIdx];
    const cur = [colA, colB, colC];
    const twist = cur.indexOf(ref[0]);
    if (cur[(twist + 1) % 3] !== ref[1] || cur[(twist + 2) % 3] !== ref[2]) {
      errors.push(
        `La esquina ${COLOR_META[colA].displayName}-${COLOR_META[colB].displayName}-${COLOR_META[colC].displayName} tiene dos stickers invertidos.`
      );
      problemStickers.push(a, b, c);
      return { isValid: false, colorCounts, errors, problemStickers };
    }
    cornerTwistSum += twist;
  }

  // 6. Three parity laws
  if (edgeFlipSum % 2 !== 0) {
    errors.push(
      'Paridad de aristas: una sola arista quedó volteada. Revisa los colores de las aristas o si el cubo se reensambló.'
    );
  }
  if (cornerTwistSum % 3 !== 0) {
    errors.push(
      'Paridad de esquinas: una esquina quedó torcida. Revisa las esquinas o si giraste una pieza físicamente.'
    );
  }
  if (permutationParity(edgePerm) !== permutationParity(cornerPerm)) {
    errors.push(
      'Paridad de permutación: dos piezas están intercambiadas de forma imposible. Verifica los colores.'
    );
  }

  return {
    isValid: errors.length === 0,
    colorCounts,
    errors,
    problemStickers,
  };
}
