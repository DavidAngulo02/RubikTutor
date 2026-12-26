// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import { CUBE_COLORS, CubeColor, CubePalette, FACE_META, FACES, Face } from './cubeModels';

export interface RgbColor {
  r: number;
  g: number;
  b: number;
}

export interface LabColor {
  l: number;
  a: number;
  b: number;
}

export interface SampledFace {
  face: Face;
  labSamples: LabColor[];
  detectedColors: CubeColor[];
  rgbPreviews: string[];
}

function chroma(lab: LabColor): number {
  return Math.sqrt(lab.a * lab.a + lab.b * lab.b);
}

function hueRad(lab: LabColor): number {
  return Math.atan2(lab.b, lab.a);
}

export function rgbToLab(r: number, g: number, b: number): LabColor {
  const lin = (c: number) => {
    const v = Math.max(0, Math.min(255, c)) / 255;
    return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
  };
  const rl = lin(r);
  const gl = lin(g);
  const bl = lin(b);
  const x = (rl * 0.4124 + gl * 0.3576 + bl * 0.1805) / 0.95047;
  const y = (rl * 0.2126 + gl * 0.7152 + bl * 0.0722) / 1.0;
  const z = (rl * 0.0193 + gl * 0.1192 + bl * 0.9505) / 1.08883;
  const f = (t: number) => (t > 0.008856 ? Math.cbrt(t) : 7.787 * t + 16 / 116);
  const fx = f(x);
  const fy = f(y);
  const fz = f(z);
  return {
    l: 116 * fy - 16,
    a: 500 * (fx - fy),
    b: 200 * (fy - fz),
  };
}

export function rgbToHsv(r: number, g: number, b: number): [number, number, number] {
  const rf = Math.max(0, Math.min(255, r)) / 255;
  const gf = Math.max(0, Math.min(255, g)) / 255;
  const bf = Math.max(0, Math.min(255, b)) / 255;
  const max = Math.max(rf, gf, bf);
  const min = Math.min(rf, gf, bf);
  const delta = max - min;
  let hue = 0;
  if (delta >= 1e-6) {
    if (max === rf) hue = 60 * (((gf - bf) / delta) % 6);
    else if (max === gf) hue = 60 * ((bf - rf) / delta + 2);
    else hue = 60 * ((rf - gf) / delta + 4);
    if (hue < 0) hue += 360;
  }
  const sat = max < 1e-6 ? 0 : delta / max;
  return [hue, sat, max];
}

export function weightedLabDistance(c1: LabColor, c2: LabColor, isPastel: boolean): number {
  const dl = (c1.l - c2.l) * (isPastel ? 0.4 : 0.42);
  const cw = isPastel ? 1.65 : 1.25;
  const da = (c1.a - c2.a) * cw;
  const db = (c1.b - c2.b) * cw;
  let base = Math.sqrt(dl * dl + da * da + db * db);
  const minC = Math.min(chroma(c1), chroma(c2));
  const threshold = isPastel ? 8 : 14;
  if (minC > threshold) {
    let dh = Math.abs(hueRad(c1) - hueRad(c2));
    if (dh > Math.PI) dh = 2 * Math.PI - dh;
    base += (isPastel ? 28 : 18) * (1 - Math.cos(dh));
  }
  return base;
}

const SOLID_REFS: Record<CubeColor, LabColor> = {
  W: rgbToLab(240, 240, 236),
  Y: rgbToLab(235, 200, 28),
  R: rgbToLab(196, 36, 40),
  O: rgbToLab(234, 114, 30),
  G: rgbToLab(28, 162, 74),
  B: rgbToLab(32, 88, 198),
};

const PASTEL_REFS: Record<CubeColor, LabColor> = {
  W: rgbToLab(244, 242, 238),
  Y: rgbToLab(244, 232, 138),
  R: rgbToLab(232, 128, 138),
  O: rgbToLab(245, 168, 124),
  G: rgbToLab(138, 214, 168),
  B: rgbToLab(128, 178, 232),
};

function minDist(lab: LabColor, refs: Record<CubeColor, LabColor>, isPastel: boolean): [CubeColor, number] {
  let best: CubeColor = 'W';
  let bestD = Infinity;
  for (const c of CUBE_COLORS) {
    const d = weightedLabDistance(lab, refs[c], isPastel);
    if (d < bestD) {
      bestD = d;
      best = c;
    }
  }
  return [best, bestD];
}

function classifyByHue(
  hue: number,
  sat: number,
  lab: LabColor,
  refs: Record<CubeColor, LabColor>,
  isPastel: boolean
): CubeColor {
  if (sat >= 0.28) {
    if (hue >= 75 && hue <= 170) return 'G';
    if (hue >= 180 && hue <= 275) return 'B';
    if (hue >= 42 && hue <= 74) return 'Y';
    if (hue >= 15 && hue <= 41) return 'O';
    if (hue >= 330 || hue < 15) {
      const dr = weightedLabDistance(lab, refs.R, isPastel);
      const dO = weightedLabDistance(lab, refs.O, isPastel);
      return dr <= dO ? 'R' : 'O';
    }
  }
  return minDist(lab, refs, isPastel)[0];
}

export function trimmedMeanRgb(samples: RgbColor[]): RgbColor {
  if (samples.length === 0) return { r: 128, g: 128, b: 128 };
  const sorted = samples.slice().sort((a, b) => {
    const la = 299 * a.r + 587 * a.g + 114 * a.b;
    const lb = 299 * b.r + 587 * b.g + 114 * b.b;
    return la - lb;
  });
  const from = Math.floor(sorted.length * 0.2);
  const to = Math.max(from + 1, Math.floor(sorted.length * 0.8));
  let sr = 0, sg = 0, sb = 0, count = 0;
  for (let i = from; i < to; i++) {
    sr += sorted[i].r;
    sg += sorted[i].g;
    sb += sorted[i].b;
    count++;
  }
  return { r: Math.round(sr / count), g: Math.round(sg / count), b: Math.round(sb / count) };
}

export function classifyInitial(
  r: number,
  g: number,
  b: number,
  palette: CubePalette = 'auto'
): CubeColor {
  const lab = rgbToLab(r, g, b);
  const [hue, sat, val] = rgbToHsv(r, g, b);
  const ch = chroma(lab);

  if (palette === 'pastel') {
    if (sat < 0.14 && ch < 10.5 && val > 0.3) return 'W';
    return minDist(lab, PASTEL_REFS, true)[0];
  }
  if (palette === 'solid') {
    if ((sat < 0.28 && val > 0.25) || (ch < 15 && val > 0.22)) return 'W';
    return classifyByHue(hue, sat, lab, SOLID_REFS, false);
  }
  // auto
  if (sat < 0.14 && ch < 11 && val > 0.28) return 'W';
  if (sat >= 0.14 && sat <= 0.42 && val > 0.45) {
    const [pc, pd] = minDist(lab, PASTEL_REFS, true);
    const [, sd] = minDist(lab, SOLID_REFS, false);
    if (pd < sd) return pc;
  }
  if (sat < 0.26 && ch < 14.5 && val > 0.25) return 'W';
  return classifyByHue(hue, sat, lab, SOLID_REFS, false);
}

export function detectIsPastelFromCenters(sampled: Partial<Record<Face, SampledFace>>): boolean {
  const chromas: number[] = [];
  for (const f of FACES) {
    if (f === 'U') continue;
    const sample = sampled[f]?.labSamples[4];
    if (sample) chromas.push(chroma(sample));
  }
  if (chromas.length < 5) return false;
  return chromas.reduce((a, b) => a + b, 0) / chromas.length < 46;
}

function hungarianMinCost(cost: number[][]): number[] {
  const n = cost.length;
  const u = new Float64Array(n + 1);
  const v = new Float64Array(n + 1);
  const p = new Int32Array(n + 1);
  const way = new Int32Array(n + 1);

  for (let i = 1; i <= n; i++) {
    p[0] = i;
    let j0 = 0;
    const minv = new Float64Array(n + 1).fill(Infinity);
    const used = new Uint8Array(n + 1);
    do {
      used[j0] = 1;
      const i0 = p[j0];
      let delta = Infinity;
      let j1 = 0;
      for (let j = 1; j <= n; j++) {
        if (!used[j]) {
          const cur = cost[i0 - 1][j - 1] - u[i0] - v[j];
          if (cur < minv[j]) {
            minv[j] = cur;
            way[j] = j0;
          }
          if (minv[j] < delta) {
            delta = minv[j];
            j1 = j;
          }
        }
      }
      for (let j = 0; j <= n; j++) {
        if (used[j]) {
          u[p[j]] += delta;
          v[j] -= delta;
        } else {
          minv[j] -= delta;
        }
      }
      j0 = j1;
    } while (p[j0] !== 0);

    do {
      const j1 = way[j0];
      p[j0] = p[j1];
      j0 = j1;
    } while (j0 !== 0);
  }

  const ans = new Array<number>(n);
  for (let j = 1; j <= n; j++) {
    if (p[j] > 0) ans[p[j] - 1] = j - 1;
  }
  return ans;
}

export function reclassifyAllWithCenters(
  sampledFaces: Partial<Record<Face, SampledFace>>,
  currentColors: Partial<Record<Face, CubeColor[]>>,
  manualOverrides: Set<string>,
  palette: CubePalette = 'auto'
): Partial<Record<Face, CubeColor[]>> {
  const isPastel =
    palette === 'pastel' ? true : palette === 'solid' ? false : detectIsPastelFromCenters(sampledFaces);

  const count = FACES.filter((f) => Boolean(sampledFaces[f])).length;
  if (count < 6) {
    const out: Partial<Record<Face, CubeColor[]>> = {};
    for (const f of FACES) {
      const sf = sampledFaces[f];
      if (!sf) continue;
      const cur = currentColors[f];
      out[f] = sf.detectedColors.map((det, idx) =>
        idx === 4
          ? FACE_META[f].defaultColor
          : manualOverrides.has(`${f}:${idx}`) && cur
          ? cur[idx]
          : det
      );
    }
    return out;
  }

  const refs: Record<CubeColor, LabColor> = {
    W: sampledFaces.U!.labSamples[4],
    R: sampledFaces.R!.labSamples[4],
    G: sampledFaces.F!.labSamples[4],
    Y: sampledFaces.D!.labSamples[4],
    O: sampledFaces.L!.labSamples[4],
    B: sampledFaces.B!.labSamples[4],
  };

  const quota: Record<CubeColor, number> = { W: 8, R: 8, G: 8, Y: 8, O: 8, B: 8 };
  const result: Record<Face, CubeColor[]> = {
    U: [], R: [], F: [], D: [], L: [], B: [],
  };
  const assignable: { face: Face; idx: number; lab: LabColor }[] = [];

  for (const f of FACES) {
    const sf = sampledFaces[f]!;
    const cur = currentColors[f];
    const row = new Array<CubeColor>(9).fill(FACE_META[f].defaultColor);
    for (let idx = 0; idx < 9; idx++) {
      if (idx === 4) {
        row[idx] = FACE_META[f].defaultColor;
      } else if (manualOverrides.has(`${f}:${idx}`) && cur) {
        row[idx] = cur[idx];
        quota[cur[idx]]--;
      } else {
        assignable.push({ face: f, idx, lab: sf.labSamples[idx] });
      }
    }
    result[f] = row;
  }

  const validQuota =
    CUBE_COLORS.every((c) => quota[c] >= 0) &&
    CUBE_COLORS.reduce((acc, c) => acc + quota[c], 0) === assignable.length;

  if (!validQuota || assignable.length === 0) {
    for (const item of assignable) {
      result[item.face][item.idx] = minDist(item.lab, refs, isPastel)[0];
    }
    return result;
  }

  const slots: CubeColor[] = [];
  for (const c of CUBE_COLORS) {
    for (let k = 0; k < quota[c]; k++) slots.push(c);
  }
  const n = assignable.length;
  const cost: number[][] = assignable.map((item) =>
    slots.map((sc) => weightedLabDistance(item.lab, refs[sc], isPastel))
  );
  const assign = hungarianMinCost(cost);
  for (let r = 0; r < n; r++) {
    result[assignable[r].face][assignable[r].idx] = slots[assign[r]];
  }
  return result;
}

/** Sample a 3x3 face directly from a canvas/video frame inside a normalized square reticle. */
export function sampleVideoFrame(
  source: CanvasImageSource,
  sourceWidth: number,
  sourceHeight: number,
  face: Face,
  palette: CubePalette,
  gridFraction = 0.62,
  mirrored = false
): SampledFace | null {
  if (sourceWidth <= 0 || sourceHeight <= 0) return null;
  const size = 240;
  const off = document.createElement('canvas');
  off.width = size;
  off.height = size;
  const ctx = off.getContext('2d', { willReadFrequently: true });
  if (!ctx) return null;

  // Crop centered square from source
  const minDim = Math.min(sourceWidth, sourceHeight);
  const cropSide = minDim * gridFraction;
  const sx = (sourceWidth - cropSide) / 2;
  const sy = (sourceHeight - cropSide) / 2;

  ctx.save();
  if (mirrored) {
    ctx.translate(size, 0);
    ctx.scale(-1, 1);
  }
  ctx.drawImage(source, sx, sy, cropSide, cropSide, 0, 0, size, size);
  ctx.restore();

  const img = ctx.getImageData(0, 0, size, size).data;
  const cell = size / 3;
  const labSamples: LabColor[] = [];
  const detectedColors: CubeColor[] = [];
  const rgbPreviews: string[] = [];

  for (let row = 0; row < 3; row++) {
    for (let col = 0; col < 3; col++) {
      const cx = (col + 0.5) * cell;
      const cy = (row + 0.5) * cell;
      const radius = cell * 0.22;
      const samples: RgbColor[] = [];
      const x0 = Math.max(0, Math.floor(cx - radius));
      const x1 = Math.min(size - 1, Math.ceil(cx + radius));
      const y0 = Math.max(0, Math.floor(cy - radius));
      const y1 = Math.min(size - 1, Math.ceil(cy + radius));
      for (let y = y0; y <= y1; y += 2) {
        for (let x = x0; x <= x1; x += 2) {
          const i = (y * size + x) * 4;
          samples.push({ r: img[i], g: img[i + 1], b: img[i + 2] });
        }
      }
      const avg = trimmedMeanRgb(samples);
      const lab = rgbToLab(avg.r, avg.g, avg.b);
      labSamples.push(lab);
      detectedColors.push(classifyInitial(avg.r, avg.g, avg.b, palette));
      rgbPreviews.push(`rgb(${avg.r}, ${avg.g}, ${avg.b})`);
    }
  }

  return { face, labSamples, detectedColors, rgbPreviews };
}
