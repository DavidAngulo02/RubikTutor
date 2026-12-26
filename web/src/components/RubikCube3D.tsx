// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import React, { useEffect, useRef } from 'react';
import {
  COLOR_META,
  CubePalette,
  CubeState,
  Face,
  FaceLabelMode,
  MoveOp,
  StickerRef,
  stickerKey,
} from '../core/cubeModels';
import { HAND_SLOT_META, handSlotOf } from '../core/beginnerGuide';

interface Vec3 {
  x: number;
  y: number;
  z: number;
}

const add = (a: Vec3, b: Vec3): Vec3 => ({ x: a.x + b.x, y: a.y + b.y, z: a.z + b.z });
const sub = (a: Vec3, b: Vec3): Vec3 => ({ x: a.x - b.x, y: a.y - b.y, z: a.z - b.z });
const mul = (a: Vec3, s: number): Vec3 => ({ x: a.x * s, y: a.y * s, z: a.z * s });
const dot = (a: Vec3, b: Vec3): number => a.x * b.x + a.y * b.y + a.z * b.z;
const norm = (a: Vec3): Vec3 => {
  const l = Math.max(1e-6, Math.hypot(a.x, a.y, a.z));
  return { x: a.x / l, y: a.y / l, z: a.z / l };
};

const rotX = (v: Vec3, rad: number): Vec3 => {
  const c = Math.cos(rad);
  const s = Math.sin(rad);
  return { x: v.x, y: v.y * c - v.z * s, z: v.y * s + v.z * c };
};

const rotY = (v: Vec3, rad: number): Vec3 => {
  const c = Math.cos(rad);
  const s = Math.sin(rad);
  return { x: v.x * c + v.z * s, y: v.y, z: -v.x * s + v.z * c };
};

const rotAround = (v: Vec3, axis: Vec3, rad: number): Vec3 => {
  const k = norm(axis);
  const c = Math.cos(rad);
  const s = Math.sin(rad);
  const cr: Vec3 = {
    x: k.y * v.z - k.z * v.y,
    y: k.z * v.x - k.x * v.z,
    z: k.x * v.y - k.y * v.x,
  };
  const d = dot(k, v);
  return add(add(mul(v, c), mul(cr, s)), mul(k, d * (1 - c)));
};

function shortestAngleTarget(currentDeg: number, targetDeg: number): number {
  let diff = (targetDeg - currentDeg) % 360;
  if (diff > 180) diff -= 360;
  if (diff < -180) diff += 360;
  return currentDeg + diff;
}

interface StickerGeom {
  ref: StickerRef;
  center: Vec3;
  right: Vec3;
  down: Vec3;
  normal: Vec3;
}

const STICKER_GEOMS: StickerGeom[] = (() => {
  const out: StickerGeom[] = [];
  const faces: Face[] = ['U', 'R', 'F', 'D', 'L', 'B'];
  for (const face of faces) {
    for (let idx = 0; idx < 9; idx++) {
      const cu = (idx % 3) - 1;
      const cv = Math.floor(idx / 3) - 1;
      switch (face) {
        case 'F':
          out.push({
            ref: { face, index: idx },
            center: { x: cu, y: -cv, z: 1.5 },
            right: { x: 1, y: 0, z: 0 },
            down: { x: 0, y: -1, z: 0 },
            normal: { x: 0, y: 0, z: 1 },
          });
          break;
        case 'B':
          out.push({
            ref: { face, index: idx },
            center: { x: -cu, y: -cv, z: -1.5 },
            right: { x: -1, y: 0, z: 0 },
            down: { x: 0, y: -1, z: 0 },
            normal: { x: 0, y: 0, z: -1 },
          });
          break;
        case 'R':
          out.push({
            ref: { face, index: idx },
            center: { x: 1.5, y: -cv, z: -cu },
            right: { x: 0, y: 0, z: -1 },
            down: { x: 0, y: -1, z: 0 },
            normal: { x: 1, y: 0, z: 0 },
          });
          break;
        case 'L':
          out.push({
            ref: { face, index: idx },
            center: { x: -1.5, y: -cv, z: cu },
            right: { x: 0, y: 0, z: 1 },
            down: { x: 0, y: -1, z: 0 },
            normal: { x: -1, y: 0, z: 0 },
          });
          break;
        case 'U':
          out.push({
            ref: { face, index: idx },
            center: { x: cu, y: 1.5, z: cv },
            right: { x: 1, y: 0, z: 0 },
            down: { x: 0, y: 0, z: 1 },
            normal: { x: 0, y: 1, z: 0 },
          });
          break;
        case 'D':
          out.push({
            ref: { face, index: idx },
            center: { x: cu, y: -1.5, z: -cv },
            right: { x: 1, y: 0, z: 0 },
            down: { x: 0, y: 0, z: -1 },
            normal: { x: 0, y: -1, z: 0 },
          });
          break;
      }
    }
  }
  return out;
})();

const LIGHT_DIR = norm({ x: -0.35, y: 0.62, z: 0.85 });

function hexToRgb(hex: string): [number, number, number] {
  const n = parseInt(hex.replace('#', ''), 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

function shadeColor(hex: string, factor: number): string {
  const [r, g, b] = hexToRgb(hex);
  const cr = Math.max(0, Math.min(255, Math.round(r * factor)));
  const cg = Math.max(0, Math.min(255, Math.round(g * factor)));
  const cb = Math.max(0, Math.min(255, Math.round(b * factor)));
  return `rgb(${cr},${cg},${cb})`;
}

function lerpHex(hexA: string, hexB: string, t: number): string {
  const [r1, g1, b1] = hexToRgb(hexA);
  const [r2, g2, b2] = hexToRgb(hexB);
  const r = Math.round(r1 + (r2 - r1) * t);
  const g = Math.round(g1 + (g2 - g1) * t);
  const b = Math.round(b1 + (b2 - b1) * t);
  return `rgb(${r},${g},${b})`;
}

function pointInQuad(
  px: number,
  py: number,
  pts: { x: number; y: number }[]
): boolean {
  let inside = false;
  for (let i = 0, j = pts.length - 1; i < pts.length; j = i++) {
    const xi = pts[i].x, yi = pts[i].y;
    const xj = pts[j].x, yj = pts[j].y;
    const intersect =
      yi > py !== yj > py && px < ((xj - xi) * (py - yi)) / (yj - yi + 1e-9) + xi;
    if (intersect) inside = !inside;
  }
  return inside;
}

function isStickerInSlice(ref: StickerRef, move: MoveOp): boolean {
  if (move.isFlipZ2) return true;
  const g = STICKER_GEOMS.find((s) => s.ref.face === ref.face && s.ref.index === ref.index);
  if (!g) return false;
  switch (move.face) {
    case 'U': return g.center.y > 0.45;
    case 'D': return g.center.y < -0.45;
    case 'R': return g.center.x > 0.45;
    case 'L': return g.center.x < -0.45;
    case 'F': return g.center.z > 0.45;
    case 'B': return g.center.z < -0.45;
    default: return false;
  }
}

function moveAxisAndAngle(move: MoveOp): { axis: Vec3; angleRad: number } {
  if (move.isFlipZ2) return { axis: { x: 0, y: 0, z: 1 }, angleRad: Math.PI };
  const dir = move.turns === 1 ? -1 : move.turns === 3 ? 1 : -2;
  const rad = dir * (Math.PI / 2);
  switch (move.face) {
    case 'U': return { axis: { x: 0, y: 1, z: 0 }, angleRad: rad };
    case 'D': return { axis: { x: 0, y: -1, z: 0 }, angleRad: rad };
    case 'R': return { axis: { x: 1, y: 0, z: 0 }, angleRad: rad };
    case 'L': return { axis: { x: -1, y: 0, z: 0 }, angleRad: rad };
    case 'F': return { axis: { x: 0, y: 0, z: 1 }, angleRad: rad };
    case 'B': return { axis: { x: 0, y: 0, z: -1 }, angleRad: rad };
    default: return { axis: { x: 0, y: 1, z: 0 }, angleRad: 0 };
  }
}

interface RenderQuad {
  pts: { x: number; y: number }[];
  avgZ: number;
  fill: string;
  stroke?: string;
  strokeWidth: number;
  isSticker: boolean;
  ref?: StickerRef;
  cx: number;
  cy: number;
  badgeText?: string;
  badgeColor?: string;
  symbol?: string;
  symbolColor?: string;
}

export interface RubikCube3DProps {
  cube: CubeState;
  activeMove?: MoveOp | null;
  animationProgress?: number; // 0..1
  highlightStickers?: StickerRef[];
  problemStickers?: StickerRef[];
  focusMode?: boolean;
  showSymbols?: boolean;
  showArrow?: boolean;
  showFaceLabels?: boolean;
  highlightSlice?: boolean;
  labelMode?: FaceLabelMode;
  viewingFront?: Face;
  flashFace?: Face | null;
  palette?: CubePalette;
  yawDeg?: number;
  pitchDeg?: number;
  autoSpin?: boolean;
  interactive?: boolean;
  resetKey?: number;
  guideHint?: 'left' | 'right' | 'down' | 'flip' | null;
  onStickerClick?: (ref: StickerRef) => void;
  ariaLabel?: string;
  className?: string;
}

export const RubikCube3D: React.FC<RubikCube3DProps> = ({
  cube,
  activeMove = null,
  animationProgress = 0,
  highlightStickers = [],
  problemStickers = [],
  focusMode = false,
  showSymbols = false,
  showArrow = true,
  showFaceLabels = true,
  highlightSlice = true,
  labelMode = 'hands',
  viewingFront = 'F',
  flashFace = null,
  palette = 'solid',
  yawDeg = -34,
  pitchDeg = 27,
  autoSpin = false,
  interactive = true,
  resetKey = 0,
  guideHint = null,
  onStickerClick,
  ariaLabel = 'Cubo de Rubik 3D interactivo',
  className = '',
}) => {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const cameraRef = useRef({ yaw: yawDeg, pitch: pitchDeg, targetYaw: yawDeg, targetPitch: pitchDeg });
  const dragRef = useRef({ active: false, moved: false, startX: 0, startY: 0, lastX: 0, lastY: 0 });
  const hitQuadsRef = useRef<RenderQuad[]>([]);
  const hoverKeyRef = useRef<string | null>(null);

  const propsRef = useRef({
    cube,
    activeMove,
    animationProgress,
    highlightStickers,
    problemStickers,
    focusMode,
    showSymbols,
    showArrow,
    showFaceLabels,
    highlightSlice,
    labelMode,
    viewingFront,
    flashFace,
    palette,
    autoSpin,
    guideHint,
    onStickerClick,
  });
  propsRef.current = {
    cube,
    activeMove,
    animationProgress,
    highlightStickers,
    problemStickers,
    focusMode,
    showSymbols,
    showArrow,
    showFaceLabels,
    highlightSlice,
    labelMode,
    viewingFront,
    flashFace,
    palette,
    autoSpin,
    guideHint,
    onStickerClick,
  };

  // Smooth shortest-arc camera target updates
  useEffect(() => {
    const cam = cameraRef.current;
    cam.targetYaw = shortestAngleTarget(cam.yaw, yawDeg);
    cam.targetPitch = Math.max(-68, Math.min(68, pitchDeg));
  }, [yawDeg, pitchDeg, resetKey]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;

    let rafId = 0;
    let lastTime = performance.now();
    let elapsed = 0;

    const draw = (now: number) => {
      const dt = Math.min(0.05, (now - lastTime) / 1000);
      lastTime = now;
      elapsed += dt;

      const p = propsRef.current;
      const cam = cameraRef.current;

      if (p.autoSpin && !dragRef.current.active) {
        cam.yaw += dt * 16;
        cam.targetYaw = cam.yaw;
      } else if (!dragRef.current.active) {
        const dy = cam.targetYaw - cam.yaw;
        const dp = cam.targetPitch - cam.pitch;
        const k = 1 - Math.exp(-8.5 * dt);
        if (Math.abs(dy) > 0.05) cam.yaw += dy * k;
        else cam.yaw = cam.targetYaw;
        if (Math.abs(dp) > 0.05) cam.pitch += dp * k;
        else cam.pitch = cam.targetPitch;
      }

      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      const rect = canvas.getBoundingClientRect();
      const w = Math.max(120, Math.round(rect.width));
      const h = Math.max(120, Math.round(rect.height));
      if (canvas.width !== w * dpr || canvas.height !== h * dpr) {
        canvas.width = w * dpr;
        canvas.height = h * dpr;
      }
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ctx.clearRect(0, 0, w, h);

      const minDim = Math.min(w, h);
      const centerX = w / 2;
      const centerY = h / 2;
      const scale = minDim * 0.62;
      const camDist = 6.2;

      const yawRad = (cam.yaw * Math.PI) / 180;
      const pitchRad = (cam.pitch * Math.PI) / 180;

      // Subtle guide sway for Capture instructions!
      let extraYaw = 0;
      let extraPitch = 0;
      if (p.guideHint === 'left') extraYaw = -Math.sin(elapsed * 2.1) * 0.28;
      if (p.guideHint === 'right') extraYaw = Math.sin(elapsed * 2.1) * 0.28;
      if (p.guideHint === 'down') extraPitch = Math.sin(elapsed * 2.1) * 0.28;
      if (p.guideHint === 'flip') extraPitch = Math.sin(elapsed * 1.9) * 0.36;

      const toCam = (v: Vec3): Vec3 => {
        const yv = rotY(v, yawRad + extraYaw);
        return rotX(yv, pitchRad + extraPitch);
      };

      const project = (v: Vec3): { x: number; y: number; z: number } => {
        const p3 = toCam(v);
        const z = camDist - p3.z;
        const factor = scale / Math.max(1.2, z);
        return {
          x: centerX + p3.x * factor,
          y: centerY - p3.y * factor,
          z: p3.z,
        };
      };

      // Soft ground shadow
      ctx.save();
      const shGrad = ctx.createRadialGradient(
        centerX,
        centerY + minDim * 0.36,
        minDim * 0.04,
        centerX,
        centerY + minDim * 0.36,
        minDim * 0.34
      );
      shGrad.addColorStop(0, 'rgba(0, 0, 0, 0.45)');
      shGrad.addColorStop(1, 'rgba(0, 0, 0, 0)');
      ctx.fillStyle = shGrad;
      ctx.beginPath();
      ctx.ellipse(centerX, centerY + minDim * 0.36, minDim * 0.33, minDim * 0.075, 0, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();

      const highlightSet = new Set(p.highlightStickers.map(stickerKey));
      const problemSet = new Set(p.problemStickers.map(stickerKey));
      const move = p.activeMove;
      const moveAnim = move ? moveAxisAndAngle(move) : null;
      const easeProgress =
        p.animationProgress < 0.5
          ? 2 * p.animationProgress * p.animationProgress
          : 1 - Math.pow(-2 * p.animationProgress + 2, 2) / 2;

      const quads: RenderQuad[] = [];
      const backingHalf = 0.485;
      const stickerHalf = 0.415;

      for (const g of STICKER_GEOMS) {
        const inSlice = move ? isStickerInSlice(g.ref, move) : false;
        const angle = inSlice && moveAnim ? moveAnim.angleRad * easeProgress : 0;

        const tx = (v: Vec3) => (angle !== 0 ? rotAround(v, moveAnim!.axis, angle) : v);

        const c3 = tx(g.center);
        const r3 = tx(g.right);
        const d3 = tx(g.down);
        const n3 = tx(g.normal);

        const camNormal = toCam(n3);
        if (camNormal.z <= -0.05) continue; // back-face culling

        // Dark cubie backing quad
        const bPts = [
          project(add(sub(c3, mul(r3, backingHalf)), mul(d3, -backingHalf))),
          project(add(add(c3, mul(r3, backingHalf)), mul(d3, -backingHalf))),
          project(add(add(c3, mul(r3, backingHalf)), mul(d3, backingHalf))),
          project(add(sub(c3, mul(r3, backingHalf)), mul(d3, backingHalf))),
        ];
        const bAvgZ = (bPts[0].z + bPts[1].z + bPts[2].z + bPts[3].z) / 4 - 0.01;
        quads.push({
          pts: bPts,
          avgZ: bAvgZ,
          fill: '#0E131B',
          stroke: '#06090F',
          strokeWidth: 0.9,
          isSticker: false,
          cx: 0,
          cy: 0,
        });

        // Colored sticker quad
        const offsetC = add(c3, mul(n3, 0.016));
        const sPts = [
          project(add(sub(offsetC, mul(r3, stickerHalf)), mul(d3, -stickerHalf))),
          project(add(add(offsetC, mul(r3, stickerHalf)), mul(d3, -stickerHalf))),
          project(add(add(offsetC, mul(r3, stickerHalf)), mul(d3, stickerHalf))),
          project(add(sub(offsetC, mul(r3, stickerHalf)), mul(d3, stickerHalf))),
        ];
        const avgZ = (sPts[0].z + sPts[1].z + sPts[2].z + sPts[3].z) / 4;
        const cx = (sPts[0].x + sPts[1].x + sPts[2].x + sPts[3].x) / 4;
        const cy = (sPts[0].y + sPts[1].y + sPts[2].y + sPts[3].y) / 4;

        const colId = p.cube.get(g.ref.face, g.ref.index);
        const meta = COLOR_META[colId];
        const baseHex = p.palette === 'pastel' ? meta.pastelHex : meta.hex;
        const lightDot = Math.max(0, dot(norm(camNormal), LIGHT_DIR));
        const shade = 0.8 + lightDot * 0.24;

        const skey = stickerKey(g.ref);
        const isTarget = highlightSet.has(skey);
        const isProblem = problemSet.has(skey);
        const isHovered = Boolean(p.onStickerClick && hoverKeyRef.current === skey);
        const isFlash = p.flashFace === g.ref.face;

        let fill = shadeColor(baseHex, shade);
        if (p.focusMode && !isTarget && !inSlice && !isProblem) {
          fill = lerpHex(baseHex, '#182130', 0.62);
        } else if (isHovered) {
          fill = lerpHex(baseHex, '#FFFFFF', 0.22);
        }

        let stroke = 'rgba(0,0,0,0.28)';
        let strokeWidth = 1;
        if (isProblem) {
          stroke = '#EF4444';
          strokeWidth = 3.2;
        } else if (isFlash) {
          stroke = '#FDE047';
          strokeWidth = 3;
        } else if (isTarget) {
          stroke = '#38BDF8';
          strokeWidth = 2.8;
        } else if (p.highlightSlice && inSlice && move && !move.isFlipZ2) {
          stroke = 'rgba(251, 191, 36, 0.88)';
          strokeWidth = 2.2;
        } else if (isHovered) {
          stroke = '#38BDF8';
          strokeWidth = 2.5;
        }

        let badgeText: string | undefined;
        let badgeColor: string | undefined;
        if (p.showFaceLabels && g.ref.index === 4) {
          if (p.labelMode === 'hands') {
            badgeText = HAND_SLOT_META[handSlotOf(p.viewingFront, g.ref.face)].shortBadgeEs;
          } else if (p.labelMode === 'notation') {
            badgeText = g.ref.face;
          }
          if (badgeText) badgeColor = meta.textOnColor;
        }

        quads.push({
          pts: sPts,
          avgZ,
          fill,
          stroke,
          strokeWidth,
          isSticker: true,
          ref: g.ref,
          cx,
          cy,
          badgeText,
          badgeColor,
          symbol: p.showSymbols && g.ref.index !== 4 ? meta.symbol : undefined,
          symbolColor: meta.textOnColor,
        });
      }

      quads.sort((a, b) => a.avgZ - b.avgZ);
      hitQuadsRef.current = quads.filter((q) => q.isSticker);

      // Draw rounded quads
      for (const q of quads) {
        ctx.beginPath();
        const pts = q.pts;
        const r = q.isSticker ? 0.14 : 0.08;
        for (let i = 0; i < 4; i++) {
          const prev = pts[(i + 3) % 4];
          const curr = pts[i];
          const next = pts[(i + 1) % 4];
          const x1 = curr.x + (prev.x - curr.x) * r;
          const y1 = curr.y + (prev.y - curr.y) * r;
          const x2 = curr.x + (next.x - curr.x) * r;
          const y2 = curr.y + (next.y - curr.y) * r;
          if (i === 0) ctx.moveTo(x1, y1);
          else ctx.lineTo(x1, y1);
          ctx.quadraticCurveTo(curr.x, curr.y, x2, y2);
        }
        ctx.closePath();
        ctx.fillStyle = q.fill;
        ctx.fill();
        if (q.stroke) {
          ctx.strokeStyle = q.stroke;
          ctx.lineWidth = q.strokeWidth;
          ctx.lineJoin = 'round';
          ctx.stroke();
        }

        if (q.badgeText && minDim >= 170) {
          const fontSize = Math.max(9, Math.round(minDim * 0.031));
          ctx.font = `800 ${fontSize}px 'Plus Jakarta Sans', sans-serif`;
          ctx.textAlign = 'center';
          ctx.textBaseline = 'middle';
          ctx.fillStyle = q.badgeColor ?? '#0F172A';
          ctx.fillText(q.badgeText, q.cx, q.cy + 0.5);
        } else if (q.symbol && minDim >= 160) {
          const fontSize = Math.max(9, Math.round(minDim * 0.034));
          ctx.font = `700 ${fontSize}px sans-serif`;
          ctx.textAlign = 'center';
          ctx.textBaseline = 'middle';
          ctx.fillStyle = q.symbolColor ?? '#0F172A';
          ctx.fillText(q.symbol, q.cx, q.cy + 0.5);
        }
      }

      // Draw curved 3D directional turn arrow on active move
      if (p.showArrow && move && !move.isFlipZ2) {
        drawMoveArrow(ctx, project, move);
      } else if (p.showArrow && (move?.isFlipZ2 || p.guideHint === 'flip')) {
        drawGuideOverlayArrow(ctx, centerX, centerY, minDim, 'flip');
      } else if (p.guideHint === 'left' || p.guideHint === 'right' || p.guideHint === 'down') {
        drawGuideOverlayArrow(ctx, centerX, centerY, minDim, p.guideHint);
      }

      rafId = requestAnimationFrame(draw);
    };

    rafId = requestAnimationFrame(draw);
    return () => cancelAnimationFrame(rafId);
  }, []);

  const findStickerAt = (clientX: number, clientY: number): StickerRef | null => {
    const canvas = canvasRef.current;
    if (!canvas) return null;
    const rect = canvas.getBoundingClientRect();
    const x = clientX - rect.left;
    const y = clientY - rect.top;
    // Reverse order (front-most first)
    const list = hitQuadsRef.current;
    for (let i = list.length - 1; i >= 0; i--) {
      if (list[i].ref && pointInQuad(x, y, list[i].pts)) {
        return list[i].ref!;
      }
    }
    return null;
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (!interactive && !onStickerClick) return;
    dragRef.current = {
      active: true,
      moved: false,
      startX: e.clientX,
      startY: e.clientY,
      lastX: e.clientX,
      lastY: e.clientY,
    };
    e.currentTarget.setPointerCapture(e.pointerId);
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLCanvasElement>) => {
    if (dragRef.current.active && interactive) {
      const dx = e.clientX - dragRef.current.lastX;
      const dy = e.clientY - dragRef.current.lastY;
      dragRef.current.lastX = e.clientX;
      dragRef.current.lastY = e.clientY;
      if (
        Math.hypot(e.clientX - dragRef.current.startX, e.clientY - dragRef.current.startY) > 5
      ) {
        dragRef.current.moved = true;
      }
      cameraRef.current.yaw += dx * 0.52;
      cameraRef.current.pitch = Math.max(-68, Math.min(68, cameraRef.current.pitch + dy * 0.42));
      cameraRef.current.targetYaw = cameraRef.current.yaw;
      cameraRef.current.targetPitch = cameraRef.current.pitch;
    } else if (onStickerClick) {
      const hit = findStickerAt(e.clientX, e.clientY);
      hoverKeyRef.current = hit ? stickerKey(hit) : null;
      e.currentTarget.style.cursor = hit ? 'pointer' : interactive ? 'grab' : 'default';
    }
  };

  const handlePointerUp = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const wasClick = dragRef.current.active && !dragRef.current.moved;
    dragRef.current.active = false;
    try {
      e.currentTarget.releasePointerCapture(e.pointerId);
    } catch {
      // ignore
    }
    if (wasClick && onStickerClick) {
      const hit = findStickerAt(e.clientX, e.clientY);
      if (hit) onStickerClick(hit);
    }
  };

  const handlePointerLeave = () => {
    hoverKeyRef.current = null;
  };

  return (
    <canvas
      ref={canvasRef}
      role="img"
      aria-label={ariaLabel}
      className={className}
      style={{
        width: '100%',
        height: '100%',
        cursor: interactive ? 'grab' : 'default',
        touchAction: 'none',
      }}
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={handlePointerUp}
      onPointerCancel={handlePointerUp}
      onPointerLeave={handlePointerLeave}
    />
  );
};

function drawMoveArrow(
  ctx: CanvasRenderingContext2D,
  project: (v: Vec3) => { x: number; y: number; z: number },
  move: MoveOp
): void {
  const { axis, angleRad } = moveAxisAndAngle(move);
  const f = move.face!;
  const baseRadius = 1.98;
  const center: Vec3 =
    f === 'U' ? { x: 0, y: 1.05, z: 0 }
    : f === 'D' ? { x: 0, y: -1.05, z: 0 }
    : f === 'R' ? { x: 1.05, y: 0, z: 0 }
    : f === 'L' ? { x: -1.05, y: 0, z: 0 }
    : f === 'F' ? { x: 0, y: 0, z: 1.05 }
    : { x: 0, y: 0, z: -1.05 };

  // Orthogonal starting point on ring
  const startVec: Vec3 =
    f === 'U' || f === 'D' ? { x: 0, y: 0, z: baseRadius }
    : f === 'R' || f === 'L' ? { x: 0, y: baseRadius, z: 0 }
    : { x: 0, y: baseRadius, z: 0 };

  const sweep = move.turns === 2 ? Math.sign(angleRad) * 2.1 : Math.sign(angleRad) * 1.35;
  const offsetStart = -sweep * 0.45;
  const steps = 18;
  const pts: { x: number; y: number }[] = [];

  for (let i = 0; i <= steps; i++) {
    const a = offsetStart + (sweep * i) / steps;
    const p3 = add(center, rotAround(startVec, axis, a));
    const pr = project(p3);
    pts.push({ x: pr.x, y: pr.y });
  }

  ctx.save();
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';

  // Dark outline for high contrast on any sticker color
  ctx.beginPath();
  pts.forEach((pt, i) => (i === 0 ? ctx.moveTo(pt.x, pt.y) : ctx.lineTo(pt.x, pt.y)));
  ctx.strokeStyle = 'rgba(4, 14, 24, 0.78)';
  ctx.lineWidth = 9;
  ctx.stroke();

  // Bright cyan/amber shaft
  ctx.strokeStyle = '#38BDF8';
  ctx.lineWidth = 4.6;
  ctx.stroke();

  // Arrowhead at end
  const tip = pts[pts.length - 1];
  const prev = pts[pts.length - 3];
  const dirAngle = Math.atan2(tip.y - prev.y, tip.x - prev.x);
  const headLen = 13;
  ctx.fillStyle = '#38BDF8';
  ctx.strokeStyle = 'rgba(4, 14, 24, 0.85)';
  ctx.lineWidth = 2;
  ctx.beginPath();
  ctx.moveTo(tip.x + Math.cos(dirAngle) * 3, tip.y + Math.sin(dirAngle) * 3);
  ctx.lineTo(
    tip.x - Math.cos(dirAngle - 0.55) * headLen,
    tip.y - Math.sin(dirAngle - 0.55) * headLen
  );
  ctx.lineTo(
    tip.x - Math.cos(dirAngle + 0.55) * headLen,
    tip.y - Math.sin(dirAngle + 0.55) * headLen
  );
  ctx.closePath();
  ctx.fill();
  ctx.stroke();
  ctx.restore();
}

function drawGuideOverlayArrow(
  ctx: CanvasRenderingContext2D,
  cx: number,
  cy: number,
  size: number,
  dir: 'left' | 'right' | 'down' | 'flip'
): void {
  const r = size * 0.38;
  ctx.save();
  ctx.strokeStyle = '#38BDF8';
  ctx.fillStyle = '#38BDF8';
  ctx.lineWidth = 4.5;
  ctx.lineCap = 'round';
  ctx.shadowColor = 'rgba(56, 189, 248, 0.6)';
  ctx.shadowBlur = 10;

  if (dir === 'left' || dir === 'right') {
    const startX = dir === 'left' ? cx + r * 0.72 : cx - r * 0.72;
    const endX = dir === 'left' ? cx - r * 0.72 : cx + r * 0.72;
    const y = cy + r * 0.08;
    ctx.beginPath();
    ctx.moveTo(startX, y);
    ctx.quadraticCurveTo(cx, y + r * 0.32, endX, y);
    ctx.stroke();
    const head = dir === 'left' ? 1 : -1;
    ctx.beginPath();
    ctx.moveTo(endX, y);
    ctx.lineTo(endX + head * 11, y - 6);
    ctx.lineTo(endX + head * 9, y + 8);
    ctx.closePath();
    ctx.fill();
  } else {
    const x = cx + r * 0.08;
    const startY = cy - r * 0.72;
    const endY = cy + r * 0.72;
    ctx.beginPath();
    ctx.moveTo(x, startY);
    ctx.quadraticCurveTo(x + (dir === 'flip' ? r * 0.55 : r * 0.35), cy, x, endY);
    ctx.stroke();
    ctx.beginPath();
    ctx.moveTo(x, endY);
    ctx.lineTo(x - 7, endY - 11);
    ctx.lineTo(x + 8, endY - 9);
    ctx.closePath();
    ctx.fill();
  }
  ctx.restore();
}
