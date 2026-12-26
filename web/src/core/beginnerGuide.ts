// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import {
  COLOR_META,
  CubeColor,
  CubeState,
  Face,
  MoveOp,
  SolveStage,
  backOf,
  leftOf,
  rightOf,
} from './cubeModels';

export type HandSlot = 'TOP' | 'BOTTOM' | 'FRONT' | 'RIGHT' | 'LEFT' | 'BACK';

export const HAND_SLOT_META: Record<
  HandSlot,
  { fullNameEs: string; shortBadgeEs: string; tipEs: string; notationLetter: Face }
> = {
  TOP: { fullNameEs: 'Arriba', shortBadgeEs: 'ARR', tipEs: 'La tapa de arriba (U)', notationLetter: 'U' },
  BOTTOM: { fullNameEs: 'Abajo', shortBadgeEs: 'ABA', tipEs: 'La base de abajo (D)', notationLetter: 'D' },
  FRONT: { fullNameEs: 'Frente', shortBadgeEs: 'FRE', tipEs: 'La cara que te mira (F)', notationLetter: 'F' },
  RIGHT: { fullNameEs: 'Derecha', shortBadgeEs: 'DER', tipEs: 'Tu lado derecho (R)', notationLetter: 'R' },
  LEFT: { fullNameEs: 'Izquierda', shortBadgeEs: 'IZQ', tipEs: 'Tu lado izquierdo (L)', notationLetter: 'L' },
  BACK: { fullNameEs: 'Atrás', shortBadgeEs: 'ATR', tipEs: 'La cara opuesta a ti (B)', notationLetter: 'B' },
};

export interface HandAction {
  primaryInstruction: string;
  turnCountLabel: string;
  faceTitleEs: string;
  targetColor: CubeColor | null;
  handSlot: HandSlot | null;
  notation: string;
  voiceLineEs: string;
}

export interface StageCheckpointInfo {
  completedStage: SolveStage;
  title: string;
  verifyPrompt: string;
}

export function handSlotOf(viewingFront: Face, targetFace: Face): HandSlot {
  if (targetFace === 'U') return 'TOP';
  if (targetFace === 'D') return 'BOTTOM';
  if (targetFace === viewingFront) return 'FRONT';
  if (targetFace === rightOf(viewingFront)) return 'RIGHT';
  if (targetFace === leftOf(viewingFront)) return 'LEFT';
  return 'BACK';
}

export function faceForSlot(viewingFront: Face, slot: HandSlot): Face {
  switch (slot) {
    case 'TOP': return 'U';
    case 'BOTTOM': return 'D';
    case 'FRONT': return viewingFront;
    case 'RIGHT': return rightOf(viewingFront);
    case 'LEFT': return leftOf(viewingFront);
    case 'BACK': return backOf(viewingFront);
  }
}

export function describeHandAction(
  cubeBefore: CubeState,
  op: MoveOp,
  viewingFront: Face
): HandAction {
  if (op.isFlipZ2) {
    return {
      primaryInstruction: 'Voltea el cubo boca abajo',
      turnCountLabel: 'Deja la blanca abajo y la amarilla arriba',
      faceTitleEs: 'Todo el cubo (Verde al frente)',
      targetColor: 'Y',
      handSlot: null,
      notation: op.notation,
      voiceLineEs: 'Voltea el cubo boca abajo, dejando la cara blanca abajo y la amarilla arriba.',
    };
  }

  const targetFace = op.face!;
  const slot = handSlotOf(viewingFront, targetFace);
  const centerColor = cubeBefore.center(targetFace);
  const turns = op.turns;
  const turnCountLabel = turns === 2 ? 'Media vuelta (2 clics)' : '1 cuarto de vuelta (1 clic)';

  let primaryInstruction = '';
  switch (slot) {
    case 'TOP':
      primaryInstruction =
        turns === 1
          ? 'Empuja la fila de arriba hacia la izquierda'
          : turns === 3
          ? 'Empuja la fila de arriba hacia la derecha'
          : 'Gira la fila de arriba media vuelta';
      break;
    case 'BOTTOM':
      primaryInstruction =
        turns === 1
          ? 'Empuja la fila de abajo hacia la derecha'
          : turns === 3
          ? 'Empuja la fila de abajo hacia la izquierda'
          : 'Gira la fila de abajo media vuelta';
      break;
    case 'RIGHT':
      primaryInstruction =
        turns === 1
          ? 'Sube la columna derecha'
          : turns === 3
          ? 'Baja la columna derecha'
          : 'Gira la columna derecha media vuelta';
      break;
    case 'LEFT':
      primaryInstruction =
        turns === 1
          ? 'Baja la columna izquierda'
          : turns === 3
          ? 'Sube la columna izquierda'
          : 'Gira la columna izquierda media vuelta';
      break;
    case 'FRONT':
      primaryInstruction =
        turns === 1
          ? 'Gira el frente como volante → derecha'
          : turns === 3
          ? 'Gira el frente como volante ← izquierda'
          : 'Gira el frente media vuelta';
      break;
    case 'BACK':
      primaryInstruction =
        turns === 1
          ? 'Gira la cara de atrás → izquierda'
          : turns === 3
          ? 'Gira la cara de atrás → derecha'
          : 'Gira la cara de atrás media vuelta';
      break;
  }

  const colorName = COLOR_META[centerColor].displayName;
  const slotName = HAND_SLOT_META[slot].fullNameEs;
  return {
    primaryInstruction,
    turnCountLabel,
    faceTitleEs: `Cara ${colorName} · ${slotName}`,
    targetColor: centerColor,
    handSlot: slot,
    notation: op.notation,
    voiceLineEs: `Cara ${colorName}. ${primaryInstruction}.`,
  };
}

export function checkpointAfter(stage: SolveStage): StageCheckpointInfo | null {
  switch (stage) {
    case 'WHITE_CROSS':
      return {
        completedStage: stage,
        title: '¡Cruz blanca lista!',
        verifyPrompt: "Debe formar un '+' blanco arriba coincidiendo con los centros laterales.",
      };
    case 'WHITE_CORNERS':
      return {
        completedStage: stage,
        title: '¡Primera capa completa!',
        verifyPrompt: 'Toda la cara blanca armada y la fila superior de cada lado del mismo color.',
      };
    case 'F2L_PRO':
      return {
        completedStage: stage,
        title: '¡Dos primeras capas (F2L) listas!',
        verifyPrompt: 'La cara blanca abajo y los dos pisos inferiores completamente armados.',
      };
    case 'MIDDLE_LAYER':
      return {
        completedStage: stage,
        title: '¡Dos pisos armados!',
        verifyPrompt: 'La capa blanca abajo y toda la segunda fila alrededor del cubo completas.',
      };
    case 'YELLOW_CROSS':
      return {
        completedStage: stage,
        title: '¡Cruz amarilla formada!',
        verifyPrompt: "Arriba debes ver una '+' amarilla (aún pueden faltar esquinas o alineación).",
      };
    case 'OLL_PRO':
      return {
        completedStage: stage,
        title: '¡Cara amarilla completa (OLL)!',
        verifyPrompt: 'Toda la tapa amarilla armada arriba. Solo falta permutar los lados (PLL).',
      };
    case 'ALIGN_YELLOW_CROSS':
      return {
        completedStage: stage,
        title: '¡Cruz amarilla alineada!',
        verifyPrompt: 'Las 4 aristas amarillas coinciden con los centros laterales.',
      };
    case 'POSITION_YELLOW_CORNERS':
      return {
        completedStage: stage,
        title: '¡Esquinas en su lugar!',
        verifyPrompt: 'Cada esquina superior está entre sus 3 centros correspondientes.',
      };
    default:
      return null;
  }
}

export function speakSpanish(text: string): void {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  try {
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(text);
    utter.lang = 'es-MX';
    utter.rate = 0.98;
    const voices = window.speechSynthesis.getVoices();
    const esVoice = voices.find((v) => v.lang.startsWith('es'));
    if (esVoice) utter.voice = esVoice;
    window.speechSynthesis.speak(utter);
  } catch {
    // ignore speech errors
  }
}

export function stopSpeaking(): void {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  try {
    window.speechSynthesis.cancel();
  } catch {
    // ignore
  }
}
