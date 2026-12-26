// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  CheckCircle2,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Compass,
  Eye,
  HelpCircle,
  Loader2,
  Pause,
  Play,
  Repeat,
  RotateCcw,
  Shuffle,
  Sparkles,
  Volume2,
  VolumeX,
  Zap,
} from 'lucide-react';
import {
  COLOR_META,
  CubePalette,
  CubeState,
  FACE_META,
  Face,
  FaceLabelMode,
  STAGE_META,
  SolveStage,
  SolveStep,
  SolverMode,
} from '../core/cubeModels';
import {
  HAND_SLOT_META,
  HandSlot,
  checkpointAfter,
  describeHandAction,
  faceForSlot,
  speakSpanish,
  stopSpeaking,
} from '../core/beginnerGuide';
import { RubikCube3D } from './RubikCube3D';

interface SolverScreenProps {
  baseCube: CubeState;
  mode: SolverMode;
  steps: SolveStep[];
  proCount: number;
  beginnerCount: number;
  optimalLoading: boolean;
  optimalError: string | null;
  currentStepIdx: number;
  palette: CubePalette;
  showSymbols: boolean;
  labelMode: FaceLabelMode;
  voiceEnabled: boolean;
  onModeChange: (m: SolverMode) => void;
  onStepChange: (idx: number) => void;
  onLabelModeChange: (m: FaceLabelMode) => void;
  onVoiceToggle: () => void;
  onNewScramble: () => void;
  onEditCube: () => void;
}

function cameraForFront(front: Face): { yaw: number; pitch: number } {
  switch (front) {
    case 'F': return { yaw: -34, pitch: 27 };
    case 'R': return { yaw: -124, pitch: 27 };
    case 'B': return { yaw: 146, pitch: 27 };
    case 'L': return { yaw: 56, pitch: 27 };
    case 'U': return { yaw: -34, pitch: 70 };
    case 'D': return { yaw: -34, pitch: -68 };
  }
}

export const SolverScreen: React.FC<SolverScreenProps> = ({
  baseCube,
  mode,
  steps,
  proCount,
  beginnerCount,
  optimalLoading,
  optimalError,
  currentStepIdx,
  palette,
  showSymbols,
  labelMode,
  voiceEnabled,
  onModeChange,
  onStepChange,
  onLabelModeChange,
  onVoiceToggle,
  onNewScramble,
  onEditCube,
}) => {
  const [animProgress, setAnimProgress] = useState(0);
  const [isPlaying, setIsPlaying] = useState(false);
  const [loopSlow, setLoopSlow] = useState(false);
  const [speed, setSpeed] = useState<0.5 | 0.75 | 1 | 1.5>(1);
  const [showAfter, setShowAfter] = useState(false);
  const [focusMode, setFocusMode] = useState(false);
  const [flashFace, setFlashFace] = useState<Face | null>(null);
  const [customCam, setCustomCam] = useState<{ yaw: number; pitch: number } | null>(null);
  const [resetCamKey, setResetCamKey] = useState(0);

  const facesDialogRef = useRef<HTMLDialogElement | null>(null);
  const animRef = useRef<number>(0);

  const clampedIdx = steps.length > 0 ? Math.min(Math.max(0, currentStepIdx), steps.length - 1) : 0;
  const currentStep = steps[clampedIdx] ?? null;
  const isAlreadySolved = steps.length === 0 && baseCube.isSolved();
  const isLastStepCompleted = steps.length > 0 && currentStepIdx >= steps.length;

  const viewingFront: Face = currentStep?.relativeFace ?? 'F';
  const handAction = useMemo(
    () => (currentStep ? describeHandAction(currentStep.cubeBefore, currentStep.op, viewingFront) : null),
    [currentStep, viewingFront]
  );

  // Compute unique stage ribbon for this solution
  const stagesInOrder = useMemo(() => {
    const out: { stage: SolveStage; startIdx: number; endIdx: number }[] = [];
    steps.forEach((st, idx) => {
      const last = out[out.length - 1];
      if (!last || last.stage !== st.stage) {
        out.push({ stage: st.stage, startIdx: idx, endIdx: idx });
      } else {
        last.endIdx = idx;
      }
    });
    return out;
  }, [steps]);

  // Sequence chips for the current named algorithm/pattern
  const patternChips = useMemo(() => {
    if (!currentStep || currentStep.sequenceTotal <= 1) return [];
    const start = clampedIdx - (currentStep.sequenceIndex - 1);
    const end = start + currentStep.sequenceTotal;
    return steps.slice(Math.max(0, start), Math.min(steps.length, end));
  }, [steps, clampedIdx, currentStep]);

  // Checkpoint info right after completing a stage
  const completedStageCheckpoint = useMemo(() => {
    if (!currentStep || clampedIdx === 0) return null;
    const prev = steps[clampedIdx - 1];
    if (prev && prev.stage !== currentStep.stage) {
      return checkpointAfter(prev.stage);
    }
    return null;
  }, [steps, clampedIdx, currentStep]);

  // Reset per-step camera override & animate a smooth preview
  const runStepAnimation = useCallback(
    (durationMs: number, onDone?: () => void) => {
      cancelAnimationFrame(animRef.current);
      setAnimProgress(0);
      const start = performance.now();
      const tick = (now: number) => {
        const p = Math.min(1, (now - start) / durationMs);
        setAnimProgress(p);
        if (p < 1) {
          animRef.current = requestAnimationFrame(tick);
        } else if (onDone) {
          onDone();
        }
      };
      animRef.current = requestAnimationFrame(tick);
    },
    []
  );

  useEffect(() => {
    setShowAfter(false);
    setCustomCam(null);
    if (!currentStep || isLastStepCompleted || isPlaying || loopSlow) return;
    runStepAnimation(620);
    if (voiceEnabled && handAction) {
      speakSpanish(handAction.voiceLineEs);
    }
    return () => cancelAnimationFrame(animRef.current);
  }, [clampedIdx, mode, isLastStepCompleted]); // eslint-disable-line react-hooks/exhaustive-deps

  // Auto-play choreography
  useEffect(() => {
    if (!isPlaying || !currentStep || isLastStepCompleted) return;
    let cancelled = false;
    let holdTimer = 0;
    const baseMs = Math.round(780 / speed);
    const pauseMs = Math.round(620 / speed);

    if (voiceEnabled && handAction) {
      speakSpanish(handAction.voiceLineEs);
    }

    runStepAnimation(baseMs, () => {
      if (cancelled) return;
      holdTimer = window.setTimeout(() => {
        if (cancelled) return;
        if (clampedIdx < steps.length - 1) {
          onStepChange(clampedIdx + 1);
        } else {
          setIsPlaying(false);
          onStepChange(steps.length);
        }
      }, pauseMs);
    });

    return () => {
      cancelled = true;
      cancelAnimationFrame(animRef.current);
      window.clearTimeout(holdTimer);
    };
  }, [isPlaying, clampedIdx, speed, steps.length]); // eslint-disable-line react-hooks/exhaustive-deps

  // Slow continuous loop for memorizing the current move
  useEffect(() => {
    if (!loopSlow || !currentStep || isLastStepCompleted) return;
    let cancelled = false;
    let timer = 0;
    const go = () => {
      if (cancelled) return;
      runStepAnimation(1350, () => {
        if (cancelled) return;
        timer = window.setTimeout(go, 420);
      });
    };
    go();
    return () => {
      cancelled = true;
      cancelAnimationFrame(animRef.current);
      window.clearTimeout(timer);
    };
  }, [loopSlow, clampedIdx, currentStep, isLastStepCompleted, runStepAnimation]);

  // Keyboard shortcuts
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement) return;
      if (facesDialogRef.current?.open) return;
      if (e.key === 'ArrowRight') {
        setIsPlaying(false);
        setLoopSlow(false);
        onStepChange(Math.min(steps.length, currentStepIdx + 1));
      } else if (e.key === 'ArrowLeft') {
        setIsPlaying(false);
        setLoopSlow(false);
        onStepChange(Math.max(0, currentStepIdx - 1));
      } else if (e.key === ' ') {
        e.preventDefault();
        setLoopSlow(false);
        setIsPlaying((p) => !p);
      } else if (e.key.toLowerCase() === 'r') {
        setShowAfter(false);
        runStepAnimation(680);
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [steps.length, currentStepIdx, onStepChange, runStepAnimation]);

  useEffect(() => () => stopSpeaking(), []);

  const targetCam = customCam ?? cameraForFront(viewingFront);
  const progressPct =
    steps.length === 0 ? 100 : Math.round((Math.min(currentStepIdx + 1, steps.length) / steps.length) * 100);
  const topColor = currentStep ? currentStep.cubeBefore.center('U') : baseCube.center('U');
  const frontColor = currentStep ? currentStep.cubeBefore.center(viewingFront) : baseCube.center('F');

  const handleLocateFace = (slot: HandSlot) => {
    const face = faceForSlot(viewingFront, slot);
    setFlashFace(face);
    setCustomCam(cameraForFront(face));
    setResetCamKey((k) => k + 1);
    facesDialogRef.current?.close();
    window.setTimeout(() => setFlashFace(null), 1700);
  };

  return (
    <section aria-label="Tutor de resolución 3D">
      {/* Top Bar: Mode switcher + savings badge */}
      <div className="solver-topbar">
        <div style={{ display: 'flex', flexDirection: 'column', gap: '0.25rem' }}>
          <div className="segmented" role="tablist" aria-label="Modo del resolvedor">
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'pro'}
              className={`seg-btn ${mode === 'pro' ? 'active-cyan' : ''}`}
              onClick={() => {
                setIsPlaying(false);
                onModeChange('pro');
              }}
            >
              <Zap size={14} aria-hidden="true" />
              Eficiente · Pro ({proCount})
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'optimal'}
              className={`seg-btn ${mode === 'optimal' ? 'active-cyan' : ''}`}
              onClick={() => {
                setIsPlaying(false);
                onModeChange('optimal');
              }}
            >
              <Sparkles size={14} aria-hidden="true" />
              Óptimo · ~20
            </button>
            <button
              type="button"
              role="tab"
              aria-selected={mode === 'beginner'}
              className={`seg-btn ${mode === 'beginner' ? 'active-cyan' : ''}`}
              onClick={() => {
                setIsPlaying(false);
                onModeChange('beginner');
              }}
            >
              Principiante ({beginnerCount})
            </button>
          </div>
          {proCount < beginnerCount && mode === 'pro' && !isAlreadySolved && (
            <div className="mode-compare">
              <span className="chip chip-green">
                Ahorras {beginnerCount - proCount} giros vs principiante
              </span>
              <span>
                ({proCount} pasos con atajos / F2L / OLL / PLL)
              </span>
            </div>
          )}
        </div>

        <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
          <button type="button" className="btn btn-ghost btn-sm" onClick={onEditCube}>
            Editar cubo
          </button>
          <button type="button" className="btn btn-secondary btn-sm" onClick={onNewScramble}>
            <Shuffle size={14} aria-hidden="true" />
            Nueva mezcla
          </button>
        </div>
      </div>

      {/* Stage Ribbon */}
      {!isAlreadySolved && stagesInOrder.length > 0 && (
        <div className="stage-ribbon" role="list" aria-label="Etapas de la solución">
          {stagesInOrder.map((seg, i) => {
            const meta = STAGE_META[seg.stage];
            const isDone = isLastStepCompleted || currentStepIdx > seg.endIdx;
            const isActive = !isLastStepCompleted && currentStepIdx >= seg.startIdx && currentStepIdx <= seg.endIdx;
            return (
              <button
                key={`${seg.stage}-${i}`}
                type="button"
                role="listitem"
                className={`stage-pill ${isActive ? 'active' : isDone ? 'done' : ''}`}
                onClick={() => {
                  setIsPlaying(false);
                  setLoopSlow(false);
                  onStepChange(seg.startIdx);
                }}
              >
                <span>{isDone ? '✓' : meta.badge}</span>
                <span>{meta.shortTitle}</span>
              </button>
            );
          })}
        </div>
      )}

      {optimalLoading ? (
        <div className="panel panel-body" style={{ display: 'grid', placeItems: 'center', minBlockSize: 320, textAlign: 'center' }}>
          <div>
            <Loader2 size={36} color="#38bdf8" className="spin" style={{ marginInline: 'auto', marginBottom: '0.75rem' }} />
            <h2 style={{ margin: '0 0 0.25rem', fontSize: '1.15rem' }}>Calculando ruta óptima…</h2>
            <p style={{ margin: 0, color: 'var(--text-secondary)', fontSize: '0.9rem' }}>
              Inicializando tablas de dos fases de Kociemba (solo ocurre la primera vez).
            </p>
          </div>
        </div>
      ) : optimalError ? (
        <div className="status-box err" role="alert">
          <strong>No se pudo calcular el modo óptimo:</strong> {optimalError}
        </div>
      ) : isAlreadySolved ? (
        <div className="panel panel-body" style={{ textAlign: 'center', padding: '2rem 1.5rem' }}>
          <CheckCircle2 size={48} color="#22c55e" style={{ marginInline: 'auto', marginBottom: '0.75rem' }} />
          <h1 style={{ margin: '0 0 0.4rem', fontSize: '1.8rem' }}>¡El cubo ya está resuelto!</h1>
          <p style={{ margin: '0 auto 1.25rem', maxWidth: 460, color: 'var(--text-secondary)' }}>
            Prueba una mezcla aleatoria o edita el cubo para ver cómo RubikTutor encuentra los pasos más eficientes.
          </p>
          <div style={{ display: 'flex', justifyContent: 'center', gap: '0.65rem', flexWrap: 'wrap' }}>
            <button type="button" className="btn btn-primary" onClick={onNewScramble}>
              <Shuffle size={16} aria-hidden="true" />
              Mezclar 20 giros
            </button>
            <button type="button" className="btn btn-secondary" onClick={onEditCube}>
              Editar cubo
            </button>
          </div>
        </div>
      ) : (
        <div className="solver-grid">
          {/* LEFT: 3D VIEWER */}
          <div className="panel solver-stage-card">
            <div className="anchor-bar">
              <div className="anchor-items">
                <span className="anchor-item">
                  ↑ Arriba:{' '}
                  <span
                    className="neighbor-swatch"
                    style={{ background: COLOR_META[topColor].hex }}
                  />
                  {COLOR_META[topColor].displayName}
                </span>
                <span className="anchor-item">
                  ◉ Frente:{' '}
                  <span
                    className="neighbor-swatch"
                    style={{ background: COLOR_META[frontColor].hex }}
                  />
                  {COLOR_META[frontColor].displayName}
                </span>
              </div>

              <div className="segmented" aria-label="Etiquetas en el cubo">
                {(['hands', 'colors', 'notation'] as FaceLabelMode[]).map((lm) => (
                  <button
                    key={lm}
                    type="button"
                    className={`seg-btn ${labelMode === lm ? 'active' : ''}`}
                    style={{ padding: '0.24rem 0.55rem', fontSize: '0.72rem' }}
                    onClick={() => onLabelModeChange(lm)}
                  >
                    {lm === 'hands' ? 'Esp.' : lm === 'colors' ? 'Color' : 'U/F/R'}
                  </button>
                ))}
              </div>
            </div>

            <div className="cube-canvas-wrap" style={{ maxInlineSize: 420 }}>
              <RubikCube3D
                cube={
                  isLastStepCompleted
                    ? steps[steps.length - 1].cubeAfter
                    : showAfter
                    ? currentStep!.cubeAfter
                    : currentStep!.cubeBefore
                }
                activeMove={isLastStepCompleted || showAfter ? null : currentStep?.op ?? null}
                animationProgress={showAfter ? 0 : animProgress}
                highlightStickers={isLastStepCompleted || showAfter ? [] : currentStep?.highlightStickers ?? []}
                focusMode={focusMode}
                showSymbols={showSymbols}
                labelMode={labelMode}
                viewingFront={viewingFront}
                flashFace={flashFace}
                palette={palette}
                yawDeg={targetCam.yaw}
                pitchDeg={targetCam.pitch}
                resetKey={resetCamKey}
                ariaLabel={
                  isLastStepCompleted
                    ? 'Cubo de Rubik completamente armado'
                    : `Paso ${clampedIdx + 1}: ${handAction?.primaryInstruction ?? ''}`
                }
              />
            </div>

            <div className="quick-actions" style={{ justifyContent: 'center' }}>
              <button
                type="button"
                className={`btn btn-sm ${showAfter ? 'btn-primary' : 'btn-ghost'}`}
                onClick={() => setShowAfter((s) => !s)}
                disabled={isLastStepCompleted}
              >
                <Eye size={14} aria-hidden="true" />
                {showAfter ? 'Viendo DESPUÉS' : 'Ver DESPUÉS'}
              </button>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                onClick={() => {
                  setShowAfter(false);
                  runStepAnimation(680);
                }}
                disabled={isLastStepCompleted}
              >
                <RotateCcw size={14} aria-hidden="true" />
                Repetir
              </button>
              <button
                type="button"
                className={`btn btn-sm ${loopSlow ? 'btn-primary' : 'btn-ghost'}`}
                onClick={() => {
                  setIsPlaying(false);
                  setLoopSlow((l) => !l);
                }}
                disabled={isLastStepCompleted}
              >
                <Repeat size={14} aria-hidden="true" />
                Bucle lento
              </button>
              <button
                type="button"
                className={`btn btn-sm ${focusMode ? 'btn-primary' : 'btn-ghost'}`}
                onClick={() => setFocusMode((f) => !f)}
              >
                <Compass size={14} aria-hidden="true" />
                Foco pieza
              </button>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                onClick={() => facesDialogRef.current?.showModal()}
              >
                <HelpCircle size={14} aria-hidden="true" />
                ¿Caras?
              </button>
            </div>
          </div>

          {/* RIGHT: INSTRUCTION & PLAYBACK PANEL */}
          <div className="panel panel-body instruction-card">
            {isLastStepCompleted ? (
              <div style={{ textAlign: 'center', paddingBlock: '1.5rem' }}>
                <CheckCircle2 size={54} color="#22c55e" style={{ marginInline: 'auto', marginBottom: '0.6rem' }} />
                <h2 style={{ margin: '0 0 0.4rem', fontSize: '1.75rem', fontWeight: 800 }}>
                  ¡Cubo completado!
                </h2>
                <p style={{ margin: '0 auto 1.2rem', color: 'var(--text-secondary)', maxWidth: 360 }}>
                  Resolviste el cubo en <strong>{steps.length} pasos</strong> usando el modo{' '}
                  <strong>
                    {mode === 'pro' ? 'Eficiente · Pro' : mode === 'optimal' ? 'Óptimo Kociemba' : 'Principiante LBL'}
                  </strong>
                  .
                </p>
                <div style={{ display: 'flex', gap: '0.6rem', justifyContent: 'center', flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => onStepChange(0)}
                  >
                    <RotateCcw size={15} aria-hidden="true" />
                    Ver desde el paso 1
                  </button>
                  <button type="button" className="btn btn-primary" onClick={onNewScramble}>
                    <Shuffle size={15} aria-hidden="true" />
                    Armar otro cubo
                  </button>
                </div>
              </div>
            ) : (
              <>
                {completedStageCheckpoint && (
                  <div className="checkpoint-banner" role="status">
                    <strong>{completedStageCheckpoint.title}</strong> {completedStageCheckpoint.verifyPrompt}
                  </div>
                )}

                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <span className="chip chip-cyan">
                    {STAGE_META[currentStep!.stage].title} · Paso {clampedIdx + 1} / {steps.length}
                  </span>
                  <button
                    type="button"
                    className={`btn-icon ${voiceEnabled ? 'active' : ''}`}
                    onClick={onVoiceToggle}
                    aria-label={voiceEnabled ? 'Desactivar voz en español' : 'Activar voz en español'}
                    title={voiceEnabled ? 'Voz activada' : 'Voz desactivada'}
                  >
                    {voiceEnabled ? <Volume2 size={17} /> : <VolumeX size={17} />}
                  </button>
                </div>

                <div className="progress-track" aria-label={`Progreso ${progressPct}%`}>
                  <div className="progress-fill" style={{ width: `${progressPct}%` }} />
                </div>

                <div>
                  <h2 className="hand-instruction">{handAction?.primaryInstruction}</h2>
                  <div className="turn-badge-row" style={{ marginTop: '0.55rem' }}>
                    <span className="notation-pill">{currentStep!.op.notation}</span>
                    {handAction?.targetColor && (
                      <span className="chip">
                        <span
                          className="neighbor-swatch"
                          style={{ background: COLOR_META[handAction.targetColor].hex }}
                        />
                        {handAction.faceTitleEs}
                      </span>
                    )}
                    <span className="chip chip-amber">{handAction?.turnCountLabel}</span>
                  </div>
                </div>

                <p style={{ margin: 0, fontSize: '0.94rem', color: 'var(--text-primary)', lineHeight: 1.55 }}>
                  {currentStep!.quickReason}
                </p>

                {/* Named pattern strip */}
                {currentStep!.algorithmName && (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: '0.45rem' }}>
                    <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', fontSize: '0.8rem' }}>
                      <strong style={{ color: '#7dd3fc' }}>{currentStep!.algorithmName}</strong>
                      {currentStep!.sequenceTotal > 1 && (
                        <span className="mono" style={{ color: 'var(--text-muted)' }}>
                          {currentStep!.sequenceIndex}/{currentStep!.sequenceTotal}
                        </span>
                      )}
                    </div>

                    {patternChips.length > 1 && (
                      <div className="seq-strip" role="group" aria-label="Secuencia del patrón actual">
                        {patternChips.map((chipStep) => {
                          const isCur = chipStep.index === clampedIdx;
                          const isDone = chipStep.index < clampedIdx;
                          return (
                            <button
                              key={chipStep.index}
                              type="button"
                              className={`seq-chip ${isCur ? 'current' : isDone ? 'done' : ''}`}
                              onClick={() => {
                                setIsPlaying(false);
                                setLoopSlow(false);
                                onStepChange(chipStep.index);
                              }}
                              aria-label={`Ir al giro ${chipStep.op.notation}`}
                            >
                              {chipStep.op.notation}
                            </button>
                          );
                        })}
                      </div>
                    )}
                  </div>
                )}

                {/* Playback controls */}
                <div className="player-controls">
                  <button
                    type="button"
                    className="btn btn-secondary"
                    disabled={clampedIdx === 0}
                    onClick={() => {
                      setIsPlaying(false);
                      setLoopSlow(false);
                      onStepChange(Math.max(0, clampedIdx - 1));
                    }}
                    aria-label="Paso anterior"
                  >
                    <ChevronLeft size={18} />
                    Atrás
                  </button>

                  <button
                    type="button"
                    className="btn btn-primary btn-lg"
                    onClick={() => {
                      setLoopSlow(false);
                      if (isPlaying) {
                        setIsPlaying(false);
                      } else {
                        setIsPlaying(true);
                      }
                    }}
                  >
                    {isPlaying ? <Pause size={18} /> : <Play size={18} />}
                    {isPlaying ? 'Pausar' : 'Auto-play'}
                  </button>

                  <button
                    type="button"
                    className="btn btn-success"
                    onClick={() => {
                      setIsPlaying(false);
                      setLoopSlow(false);
                      onStepChange(clampedIdx + 1);
                    }}
                    aria-label="Siguiente paso"
                  >
                    {clampedIdx === steps.length - 1 ? 'Terminar' : 'Siguiente'}
                    <ChevronRight size={18} />
                  </button>
                </div>

                {/* Speed control */}
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: '0.5rem' }}>
                  <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)' }}>Velocidad auto-play:</span>
                  <div className="segmented" aria-label="Velocidad de reproducción">
                    {([0.5, 0.75, 1, 1.5] as const).map((sp) => (
                      <button
                        key={sp}
                        type="button"
                        className={`seg-btn ${speed === sp ? 'active' : ''}`}
                        style={{ padding: '0.24rem 0.58rem', fontSize: '0.74rem' }}
                        onClick={() => setSpeed(sp)}
                      >
                        {sp}×
                      </button>
                    ))}
                  </div>
                </div>

                {/* Teacher expandable */}
                <details className="teacher-box">
                  <summary>
                    <span>¿Por qué este paso? (Modo Profe)</span>
                    <ChevronDown size={16} aria-hidden="true" />
                  </summary>
                  <div className="teacher-body">{currentStep!.detailedReason}</div>
                </details>

                <div style={{ fontSize: '0.74rem', color: 'var(--text-muted)' }}>
                  Atajos: <kbd>←</kbd> / <kbd>→</kbd> mover paso · <kbd>Espacio</kbd> auto-play · <kbd>R</kbd> repetir giro
                </div>
              </>
            )}
          </div>
        </div>
      )}

      {/* Native accessible <dialog> for ? Caras helper */}
      <dialog ref={facesDialogRef} className="app-dialog" aria-labelledby="faces-dialog-title">
        <div className="dialog-inner">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem' }}>
            <h2 id="faces-dialog-title" style={{ margin: 0, fontSize: '1.15rem', fontWeight: 800 }}>
              Guía de caras (según tu vista actual)
            </h2>
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              onClick={() => facesDialogRef.current?.close()}
            >
              Cerrar
            </button>
          </div>
          <p style={{ margin: '0.4rem 0 0', fontSize: '0.84rem', color: 'var(--text-secondary)' }}>
            Toca cualquier cara para girar el cubo 3D hacia ella e iluminarla al instante.
          </p>
          <div className="faces-help-grid">
            {(['TOP', 'BOTTOM', 'FRONT', 'RIGHT', 'LEFT', 'BACK'] as HandSlot[]).map((slot) => {
              const f = faceForSlot(viewingFront, slot);
              const col = currentStep ? currentStep.cubeBefore.center(f) : baseCube.center(f);
              const sm = HAND_SLOT_META[slot];
              return (
                <button
                  key={slot}
                  type="button"
                  className="face-help-btn"
                  onClick={() => handleLocateFace(slot)}
                >
                  <span style={{ display: 'inline-flex', alignItems: 'center', gap: '0.4rem', fontWeight: 800 }}>
                    <span className="neighbor-swatch" style={{ background: COLOR_META[col].hex }} />
                    {sm.fullNameEs} ({f})
                  </span>
                  <span style={{ fontSize: '0.75rem', color: 'var(--text-secondary)' }}>
                    Centro {COLOR_META[col].displayName} · {FACE_META[f].shortLabelEs}
                  </span>
                </button>
              );
            })}
          </div>
        </div>
      </dialog>
    </section>
  );
};
