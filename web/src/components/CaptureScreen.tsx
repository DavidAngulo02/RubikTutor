// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import React, { useCallback, useEffect, useRef, useState } from 'react';
import {
  AlertCircle,
  Camera,
  Check,
  CheckCircle2,
  Grid,
  MousePointerClick,
  RefreshCw,
  RotateCcw,
  RotateCw,
  Shuffle,
  Sparkles,
  Undo2,
  Upload,
  Zap,
} from 'lucide-react';
import {
  COLOR_META,
  CUBE_COLORS,
  CubeColor,
  CubePalette,
  CubeState,
  FACE_META,
  Face,
  StickerRef,
  parseMoveSequence,
  rotateFaceArrayCW,
  stickerKey,
} from '../core/cubeModels';
import {
  SampledFace,
  detectIsPastelFromCenters,
  reclassifyAllWithCenters,
  sampleVideoFrame,
} from '../core/colorClassifier';
import { validateCube } from '../core/cubeValidator';
import { RubikCube3D } from './RubikCube3D';
import { CubeNet2D } from './CubeNet2D';

export type CaptureTab = 'paint3d' | 'camera' | 'net2d';

interface ScanGuide {
  face: Face;
  expectedCenter: CubeColor;
  stepTitle: string;
  handHint: string;
  guideHint: 'left' | 'right' | 'down' | 'flip' | null;
  cameraYaw: number;
  cameraPitch: number;
  top: CubeColor;
  bottom: CubeColor;
  left: CubeColor;
  right: CubeColor;
}

const SCAN_GUIDES: ScanGuide[] = [
  {
    face: 'F',
    expectedCenter: 'G',
    stepTitle: 'Cara VERDE al frente',
    handHint: 'Empieza aquí: centro Blanco arriba y Verde mirándote.',
    guideHint: null,
    cameraYaw: 0,
    cameraPitch: 10,
    top: 'W',
    bottom: 'Y',
    left: 'O',
    right: 'R',
  },
  {
    face: 'R',
    expectedCenter: 'R',
    stepTitle: 'Gira a tu izquierda → ROJA',
    handHint: 'Mantén el centro Blanco siempre arriba.',
    guideHint: 'left',
    cameraYaw: -90,
    cameraPitch: 10,
    top: 'W',
    bottom: 'Y',
    left: 'G',
    right: 'B',
  },
  {
    face: 'B',
    expectedCenter: 'B',
    stepTitle: 'Gira otra vez a la izquierda → AZUL',
    handHint: 'Mantén el centro Blanco siempre arriba.',
    guideHint: 'left',
    cameraYaw: -180,
    cameraPitch: 10,
    top: 'W',
    bottom: 'Y',
    left: 'R',
    right: 'O',
  },
  {
    face: 'L',
    expectedCenter: 'O',
    stepTitle: 'Gira otra vez a la izquierda → NARANJA',
    handHint: 'Mantén el centro Blanco siempre arriba.',
    guideHint: 'left',
    cameraYaw: 90,
    cameraPitch: 10,
    top: 'W',
    bottom: 'Y',
    left: 'B',
    right: 'G',
  },
  {
    face: 'U',
    expectedCenter: 'W',
    stepTitle: 'Regresa a VERDE e inclina → BLANCA',
    handHint: 'Pon Azul arriba y Verde abajo (como en el cuadro).',
    guideHint: 'down',
    cameraYaw: 0,
    cameraPitch: 75,
    top: 'B',
    bottom: 'G',
    left: 'O',
    right: 'R',
  },
  {
    face: 'D',
    expectedCenter: 'Y',
    stepTitle: 'Voltea media vuelta vertical → AMARILLA',
    handHint: 'Pon Verde arriba y Azul abajo.',
    guideHint: 'flip',
    cameraYaw: 0,
    cameraPitch: -75,
    top: 'G',
    bottom: 'B',
    left: 'O',
    right: 'R',
  },
];

interface CaptureScreenProps {
  initialTab: CaptureTab;
  cube: CubeState;
  palette: CubePalette;
  showSymbols: boolean;
  onPaletteChange: (p: CubePalette) => void;
  onCubeChange: (c: CubeState) => void;
  onSolve: (cube: CubeState) => void;
}

export const CaptureScreen: React.FC<CaptureScreenProps> = ({
  initialTab,
  cube,
  palette,
  showSymbols,
  onPaletteChange,
  onCubeChange,
  onSolve,
}) => {
  const [tab, setTab] = useState<CaptureTab>(initialTab);
  const [brush, setBrush] = useState<CubeColor>('R');
  const [history, setHistory] = useState<CubeState[]>([]);
  const [textInput, setTextInput] = useState('');
  const [textError, setTextError] = useState<string | null>(null);
  const [paintTargetYaw, setPaintTargetYaw] = useState(-34);
  const [paintTargetPitch, setPaintTargetPitch] = useState(27);
  const [resetCamKey, setResetCamKey] = useState(0);

  // Guided Camera state
  const [scanIdx, setScanIdx] = useState(0);
  const [scannedFaces, setScannedFaces] = useState<Set<Face>>(new Set());
  const [sampledMap, setSampledMap] = useState<Partial<Record<Face, SampledFace>>>({});
  const [manualOverrides, setManualOverrides] = useState<Set<string>>(new Set());
  const [pendingCapture, setPendingCapture] = useState<SampledFace | null>(null);
  const [editedFaceColors, setEditedFaceColors] = useState<CubeColor[]>([]);
  const [selectedCell, setSelectedCell] = useState(0);
  const [liveSample, setLiveSample] = useState<SampledFace | null>(null);
  const [camStatus, setCamStatus] = useState<'idle' | 'starting' | 'ready' | 'error'>('idle');
  const [camError, setCamError] = useState<string | null>(null);
  const [mirrored, setMirrored] = useState(false);

  const videoRef = useRef<HTMLVideoElement | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const guide = SCAN_GUIDES[scanIdx];
  const validation = validateCube(cube);
  const displayPalette: CubePalette =
    palette === 'auto' && detectIsPastelFromCenters(sampledMap) ? 'pastel' : palette;

  const pushCube = useCallback(
    (next: CubeState) => {
      setHistory((h) => [...h.slice(-19), cube]);
      onCubeChange(next);
    },
    [cube, onCubeChange]
  );

  const handleUndo = () => {
    setHistory((h) => {
      if (h.length === 0) return h;
      const prev = h[h.length - 1];
      onCubeChange(prev);
      return h.slice(0, -1);
    });
  };

  const handlePaintSticker = useCallback(
    (ref: StickerRef) => {
      if (ref.index === 4) return; // Centers stay locked to standard orientation
      const next = cube.withSticker(ref.face, ref.index, brush);
      if (!next.equals(cube)) {
        pushCube(next);
        setManualOverrides((prev) => {
          const s = new Set(prev);
          s.add(stickerKey(ref));
          return s;
        });
      }
    },
    [cube, brush, pushCube]
  );

  // Stop webcam cleanly when leaving camera tab or unmounting
  const stopCamera = useCallback(() => {
    if (streamRef.current) {
      streamRef.current.getTracks().forEach((t) => t.stop());
      streamRef.current = null;
    }
    if (videoRef.current) {
      videoRef.current.srcObject = null;
    }
    setLiveSample(null);
  }, []);

  const startCamera = useCallback(async () => {
    stopCamera();
    if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
      setCamStatus('error');
      setCamError('Tu navegador no permite acceso a la cámara. Usa "Subir foto" o "Pintar 3D".');
      return;
    }
    setCamStatus('starting');
    setCamError(null);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: {
          facingMode: { ideal: 'environment' },
          width: { ideal: 1280 },
          height: { ideal: 720 },
        },
        audio: false,
      });
      streamRef.current = stream;
      const track = stream.getVideoTracks()[0];
      const settings = track.getSettings?.();
      setMirrored(settings?.facingMode === 'user');
      if (videoRef.current) {
        videoRef.current.srcObject = stream;
        await videoRef.current.play();
      }
      setCamStatus('ready');
    } catch {
      setCamStatus('error');
      setCamError(
        'No se pudo abrir la cámara (permiso denegado o sin webcam). Puedes subir una foto o pintar directo en el cubo 3D.'
      );
    }
  }, [stopCamera]);

  useEffect(() => {
    if (tab === 'camera' && !pendingCapture) {
      startCamera();
    } else {
      stopCamera();
    }
    return () => stopCamera();
  }, [tab, pendingCapture, startCamera, stopCamera]);

  // Live video frame color sampler (~5 Hz)
  useEffect(() => {
    if (tab !== 'camera' || camStatus !== 'ready' || pendingCapture) return;
    const id = window.setInterval(() => {
      const video = videoRef.current;
      if (!video || video.readyState < 2 || video.videoWidth === 0) return;
      const sample = sampleVideoFrame(
        video,
        video.videoWidth,
        video.videoHeight,
        guide.face,
        palette,
        0.64,
        mirrored
      );
      if (sample) setLiveSample(sample);
    }, 200);
    return () => window.clearInterval(id);
  }, [tab, camStatus, pendingCapture, guide.face, palette, mirrored]);

  const handleCaptureNow = () => {
    if (!liveSample) return;
    setPendingCapture(liveSample);
    setEditedFaceColors(
      liveSample.detectedColors.map((c, idx) => (idx === 4 ? guide.expectedCenter : c))
    );
    setSelectedCell(0);
  };

  const handleUploadPhoto = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    const img = new Image();
    img.onload = () => {
      const sample = sampleVideoFrame(img, img.naturalWidth, img.naturalHeight, guide.face, palette, 0.78, false);
      if (sample) {
        setPendingCapture(sample);
        setEditedFaceColors(
          sample.detectedColors.map((c, idx) => (idx === 4 ? guide.expectedCenter : c))
        );
        setSelectedCell(0);
      }
      URL.revokeObjectURL(img.src);
    };
    img.src = URL.createObjectURL(file);
  };

  const handleRotatePending = (cwTurns: number) => {
    setEditedFaceColors((prev) => rotateFaceArrayCW(prev, cwTurns));
    setPendingCapture((prev) => {
      if (!prev) return null;
      const rotLab = (arr: typeof prev.labSamples) => {
        const tmp = arr.slice();
        for (let t = 0; t < ((cwTurns % 4) + 4) % 4; t++) {
          const [c0, c1, c2, c3, , c5, c6, c7, c8] = tmp;
          tmp[0] = c6; tmp[1] = c3; tmp[2] = c0;
          tmp[3] = c7; tmp[5] = c1;
          tmp[6] = c8; tmp[7] = c5; tmp[8] = c2;
        }
        return tmp;
      };
      const rotRgb = (arr: string[]) => {
        const tmp = arr.slice();
        for (let t = 0; t < ((cwTurns % 4) + 4) % 4; t++) {
          const [c0, c1, c2, c3, , c5, c6, c7, c8] = tmp;
          tmp[0] = c6; tmp[1] = c3; tmp[2] = c0;
          tmp[3] = c7; tmp[5] = c1;
          tmp[6] = c8; tmp[7] = c5; tmp[8] = c2;
        }
        return tmp;
      };
      return {
        ...prev,
        labSamples: rotLab(prev.labSamples),
        rgbPreviews: rotRgb(prev.rgbPreviews),
      };
    });
  };

  const handleConfirmFace = () => {
    if (!pendingCapture) return;
    const confirmedFace = guide.face;
    const nextSampled: Partial<Record<Face, SampledFace>> = {
      ...sampledMap,
      [confirmedFace]: {
        ...pendingCapture,
        detectedColors: editedFaceColors,
      },
    };
    const nextScanned = new Set(scannedFaces);
    nextScanned.add(confirmedFace);
    const nextOverrides = new Set(manualOverrides);
    editedFaceColors.forEach((c, idx) => {
      if (idx !== 4 && c !== pendingCapture.detectedColors[idx]) {
        nextOverrides.add(stickerKey({ face: confirmedFace, index: idx }));
      }
    });

    let nextCube = cube.withFace(confirmedFace, editedFaceColors);

    // Run exact Hungarian 9x6 balanced calibration once all 6 faces are captured!
    if (nextScanned.size === 6) {
      const currentColors: Partial<Record<Face, CubeColor[]>> = {
        U: nextCube.faceStickers('U'),
        R: nextCube.faceStickers('R'),
        F: nextCube.faceStickers('F'),
        D: nextCube.faceStickers('D'),
        L: nextCube.faceStickers('L'),
        B: nextCube.faceStickers('B'),
      };
      const calibrated = reclassifyAllWithCenters(nextSampled, currentColors, nextOverrides, palette);
      for (const f of ['U', 'R', 'F', 'D', 'L', 'B'] as Face[]) {
        if (calibrated[f]) nextCube = nextCube.withFace(f, calibrated[f]!);
      }
    }

    setSampledMap(nextSampled);
    setScannedFaces(nextScanned);
    setManualOverrides(nextOverrides);
    pushCube(nextCube);
    setPendingCapture(null);

    // Advance to next unscanned face
    const nextIdx = SCAN_GUIDES.findIndex((g) => !nextScanned.has(g.face));
    if (nextIdx !== -1) setScanIdx(nextIdx);
    else setTab('net2d');
  };

  // Preset generators for quick testing
  const applyPreset = (kind: 'solved' | 'near4' | 'oll' | 'pll' | 'scramble20') => {
    let next: CubeState;
    if (kind === 'solved') {
      next = CubeState.solved();
    } else if (kind === 'near4') {
      next = CubeState.solved().applyAll(parseMoveSequence("R U F' R'"));
    } else if (kind === 'oll') {
      // Sune case on White-on-top cube flipped so user sees instant pro pattern
      next = CubeState.solved()
        .applyZ2()
        .applyAll(parseMoveSequence("R U2 R' U' R U' R'"))
        .applyZ2();
    } else if (kind === 'pll') {
      // T-Perm case
      next = CubeState.solved()
        .applyZ2()
        .applyAll(parseMoveSequence("R U R' U' R' F R2 U' R' U' R U R' F'"))
        .applyZ2();
    } else {
      next = CubeState.scramble(20).cube;
    }
    setScannedFaces(new Set(['U', 'R', 'F', 'D', 'L', 'B']));
    pushCube(next);
  };

  const handleLoadText = () => {
    const parsed = CubeState.deserialize(textInput);
    if (!parsed) {
      setTextError('Escribe exactamente 54 letras usando B (Blanco), R (Rojo), V (Verde), A (Amarillo), N (Naranja) y Z (Azul).');
      return;
    }
    setTextError(null);
    pushCube(parsed);
  };

  const viewFacePreset = (face: Face) => {
    switch (face) {
      case 'F': setPaintTargetYaw(0); setPaintTargetPitch(8); break;
      case 'R': setPaintTargetYaw(-90); setPaintTargetPitch(8); break;
      case 'B': setPaintTargetYaw(-180); setPaintTargetPitch(8); break;
      case 'L': setPaintTargetYaw(90); setPaintTargetPitch(8); break;
      case 'U': setPaintTargetYaw(0); setPaintTargetPitch(78); break;
      case 'D': setPaintTargetYaw(0); setPaintTargetPitch(-78); break;
    }
    setResetCamKey((k) => k + 1);
  };

  return (
    <section aria-label="Captura del cubo">
      <div className="capture-header">
        <div>
          <h1>Captura tu cubo</h1>
          <p>Elige el modo más cómodo: toca directo en 3D, escanea con guía animada o usa la red 2D.</p>
        </div>

        <div className="segmented" role="tablist" aria-label="Método de captura">
          <button
            type="button"
            role="tab"
            aria-selected={tab === 'paint3d'}
            className={`seg-btn ${tab === 'paint3d' ? 'active-cyan' : ''}`}
            onClick={() => setTab('paint3d')}
          >
            <MousePointerClick size={15} aria-hidden="true" />
            Pintar 3D
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={tab === 'camera'}
            className={`seg-btn ${tab === 'camera' ? 'active-cyan' : ''}`}
            onClick={() => setTab('camera')}
          >
            <Camera size={15} aria-hidden="true" />
            Cámara guiada
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={tab === 'net2d'}
            className={`seg-btn ${tab === 'net2d' ? 'active-cyan' : ''}`}
            onClick={() => setTab('net2d')}
          >
            <Grid size={15} aria-hidden="true" />
            Red 2D / Mezcla
          </button>
        </div>
      </div>

      <div className="capture-layout">
        {/* LEFT MAIN CAPTURE SURFACE */}
        <div className="panel panel-body">
          {tab === 'paint3d' && (
            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.65rem' }}>
                <span className="chip chip-cyan">Arrastra para rotar · Clic en cada cuadro para pintar</span>
                <div style={{ display: 'flex', gap: '0.35rem', flexWrap: 'wrap' }}>
                  {(['F', 'R', 'B', 'L', 'U', 'D'] as Face[]).map((f) => (
                    <button
                      key={f}
                      type="button"
                      className="btn btn-ghost btn-sm"
                      onClick={() => viewFacePreset(f)}
                      title={`Ver cara ${FACE_META[f].labelEs}`}
                    >
                      <span
                        className="neighbor-swatch"
                        style={{ background: COLOR_META[FACE_META[f].defaultColor].hex }}
                      />
                      {FACE_META[f].shortLabelEs.slice(0, 3)}
                    </button>
                  ))}
                </div>
              </div>

              <div className="cube-canvas-wrap" style={{ marginInline: 'auto', maxInlineSize: 400 }}>
                <RubikCube3D
                  cube={cube}
                  palette={displayPalette}
                  showSymbols={showSymbols}
                  showArrow={false}
                  problemStickers={validation.problemStickers}
                  yawDeg={paintTargetYaw}
                  pitchDeg={paintTargetPitch}
                  resetKey={resetCamKey}
                  onStickerClick={handlePaintSticker}
                  ariaLabel="Cubo 3D interactivo para pintar stickers"
                />
              </div>

              <div className="palette-dock" role="group" aria-label="Selector de color">
                {CUBE_COLORS.map((c) => {
                  const meta = COLOR_META[c];
                  const count = validation.colorCounts[c];
                  const countCls = count === 9 ? 'ok' : count > 9 ? 'over' : 'warn';
                  return (
                    <button
                      key={c}
                      type="button"
                      className={`swatch-btn ${brush === c ? 'selected' : ''}`}
                      onClick={() => setBrush(c)}
                      aria-pressed={brush === c}
                      aria-label={`Pincel ${meta.displayName}, ${count} de 9`}
                    >
                      <span
                        className="swatch-dot"
                        style={{
                          background: displayPalette === 'pastel' ? meta.pastelHex : meta.hex,
                          color: meta.textOnColor,
                        }}
                      >
                        {showSymbols ? meta.symbol : meta.shortCode}
                      </span>
                      <span style={{ fontSize: '0.73rem', fontWeight: 700 }}>{meta.displayName}</span>
                      <span className={`swatch-count ${countCls}`}>
                        {count}/9{count === 9 ? ' ✓' : ''}
                      </span>
                    </button>
                  );
                })}
              </div>
            </div>
          )}

          {tab === 'camera' && (
            <div>
              {/* 6-step visual progress */}
              <div className="face-stepper" role="tablist" aria-label="Progreso de caras escaneadas">
                {SCAN_GUIDES.map((g, idx) => {
                  const done = scannedFaces.has(g.face);
                  const current = idx === scanIdx;
                  return (
                    <button
                      key={g.face}
                      type="button"
                      className={`face-step-btn ${current ? 'current' : ''} ${done ? 'done' : ''}`}
                      onClick={() => {
                        setPendingCapture(null);
                        setScanIdx(idx);
                      }}
                    >
                      <span
                        className="face-step-dot"
                        style={{ background: COLOR_META[g.expectedCenter].hex }}
                      />
                      <span style={{ whiteSpace: 'nowrap' }}>
                        {done ? '✓ ' : `${idx + 1}. `}{COLOR_META[g.expectedCenter].displayName}
                      </span>
                    </button>
                  );
                })}
              </div>

              {/* Palette selector */}
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem', flexWrap: 'wrap', marginBottom: '0.75rem' }}>
                <div className="segmented" aria-label="Tipo de colores del cubo">
                  {(['auto', 'solid', 'pastel'] as CubePalette[]).map((p) => (
                    <button
                      key={p}
                      type="button"
                      className={`seg-btn ${palette === p ? 'active' : ''}`}
                      onClick={() => onPaletteChange(p)}
                    >
                      {p === 'auto' ? 'Auto' : p === 'solid' ? 'Sólido' : 'Pastel'}
                    </button>
                  ))}
                </div>
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/*"
                  capture="environment"
                  hidden
                  onChange={handleUploadPhoto}
                />
                <button
                  type="button"
                  className="btn btn-ghost btn-sm"
                  onClick={() => fileInputRef.current?.click()}
                >
                  <Upload size={14} aria-hidden="true" />
                  Subir foto de cara
                </button>
              </div>

              {pendingCapture ? (
                <div>
                  <p style={{ margin: '0 0 0.75rem', fontSize: '0.9rem', color: 'var(--text-secondary)' }}>
                    <strong>Confirma la cara {COLOR_META[guide.expectedCenter].displayName}.</strong>{' '}
                    ¿Quedó girada? Usa los botones de rotación. ¿Falló un color? Toca la casilla y elige el correcto.
                  </p>

                  <div className="confirm-face-wrap">
                    <div className="face-grid-3x3" role="group" aria-label="Editar cara capturada">
                      {editedFaceColors.map((col, idx) => {
                        const meta = COLOR_META[col];
                        const isCenter = idx === 4;
                        return (
                          <button
                            key={idx}
                            type="button"
                            disabled={isCenter}
                            className={`face-cell-btn ${selectedCell === idx ? 'selected' : ''} ${
                              isCenter ? 'center-lock' : ''
                            }`}
                            style={{
                              background: displayPalette === 'pastel' ? meta.pastelHex : meta.hex,
                              color: meta.textOnColor,
                            }}
                            onClick={() => setSelectedCell(idx)}
                            aria-label={`Casilla ${idx + 1}: ${meta.displayName}${isCenter ? ' (centro)' : ''}`}
                          >
                            <span>{showSymbols ? meta.symbol : meta.shortCode}</span>
                            {pendingCapture.rgbPreviews[idx] && (
                              <span
                                className="raw-sample-dot"
                                style={{ background: pendingCapture.rgbPreviews[idx] }}
                                title="Color real leído por la cámara"
                              />
                            )}
                          </button>
                        );
                      })}
                    </div>

                    <div style={{ display: 'flex', flexDirection: 'column', gap: '0.75rem', width: '100%' }}>
                      <div style={{ display: 'flex', gap: '0.45rem', flexWrap: 'wrap' }}>
                        <button type="button" className="btn btn-secondary btn-sm" onClick={() => handleRotatePending(3)}>
                          <RotateCcw size={14} aria-hidden="true" />
                          Girar cara 90° izq
                        </button>
                        <button type="button" className="btn btn-secondary btn-sm" onClick={() => handleRotatePending(1)}>
                          <RotateCw size={14} aria-hidden="true" />
                          Girar cara 90° der
                        </button>
                        <button type="button" className="btn btn-ghost btn-sm" onClick={() => handleRotatePending(2)}>
                          180°
                        </button>
                      </div>

                      <div className="palette-dock" style={{ marginTop: 0 }}>
                        {CUBE_COLORS.map((c) => {
                          const m = COLOR_META[c];
                          return (
                            <button
                              key={c}
                              type="button"
                              className={`swatch-btn ${editedFaceColors[selectedCell] === c ? 'selected' : ''}`}
                              onClick={() => {
                                if (selectedCell === 4) return;
                                setEditedFaceColors((prev) => {
                                  const next = prev.slice();
                                  next[selectedCell] = c;
                                  return next;
                                });
                              }}
                            >
                              <span
                                className="swatch-dot"
                                style={{
                                  background: displayPalette === 'pastel' ? m.pastelHex : m.hex,
                                  color: m.textOnColor,
                                }}
                              >
                                {showSymbols ? m.symbol : m.shortCode}
                              </span>
                            </button>
                          );
                        })}
                      </div>

                      <div style={{ display: 'flex', gap: '0.6rem', flexWrap: 'wrap' }}>
                        <button type="button" className="btn btn-ghost" onClick={() => setPendingCapture(null)}>
                          <RefreshCw size={15} aria-hidden="true" />
                          Re-tomar
                        </button>
                        <button type="button" className="btn btn-success" style={{ flex: 1 }} onClick={handleConfirmFace}>
                          <Check size={16} aria-hidden="true" />
                          Confirmar cara {COLOR_META[guide.expectedCenter].displayName}
                        </button>
                      </div>
                    </div>
                  </div>
                </div>
              ) : (
                <div className="camera-grid">
                  <div className="viewfinder-shell">
                    <video
                      ref={videoRef}
                      className="viewfinder-video"
                      playsInline
                      muted
                      style={{ transform: mirrored ? 'scaleX(-1)' : 'none' }}
                    />

                    {/* Crisp 3x3 reticle with live dots */}
                    {camStatus === 'ready' && (
                      <svg className="viewfinder-overlay" viewBox="0 0 400 300" aria-hidden="true">
                        <defs>
                          <mask id="reticle-hole">
                            <rect width="400" height="300" fill="white" />
                            <rect x="104" y="54" width="192" height="192" rx="16" fill="black" />
                          </mask>
                        </defs>
                        <rect width="400" height="300" fill="rgba(6, 10, 18, 0.56)" mask="url(#reticle-hole)" />
                        <rect
                          x="104"
                          y="54"
                          width="192"
                          height="192"
                          rx="16"
                          fill="none"
                          stroke="#38BDF8"
                          strokeWidth="3"
                        />
                        {[0, 1, 2].map((r) =>
                          [0, 1, 2].map((c) => {
                            const idx = r * 3 + c;
                            const x = 104 + c * 64;
                            const y = 54 + r * 64;
                            const detected = liveSample?.detectedColors[idx];
                            const dm = detected ? COLOR_META[detected] : null;
                            return (
                              <g key={idx}>
                                <rect
                                  x={x + 6}
                                  y={y + 6}
                                  width={52}
                                  height={52}
                                  rx="8"
                                  fill="none"
                                  stroke={idx === 4 ? '#FDE047' : 'rgba(255,255,255,0.5)'}
                                  strokeWidth={idx === 4 ? 2.4 : 1.3}
                                />
                                {dm && (
                                  <>
                                    <circle cx={x + 32} cy={y + 32} r="13" fill="rgba(11,16,24,0.85)" />
                                    <circle cx={x + 32} cy={y + 32} r="10.5" fill={dm.hex} />
                                    <text
                                      x={x + 32}
                                      y={y + 36}
                                      textAnchor="middle"
                                      fontSize="11"
                                      fontWeight="800"
                                      fill={dm.textOnColor}
                                      fontFamily="Plus Jakarta Sans, sans-serif"
                                    >
                                      {dm.shortCode}
                                    </text>
                                  </>
                                )}
                              </g>
                            );
                          })
                        )}
                      </svg>
                    )}

                    {camStatus !== 'ready' && (
                      <div
                        style={{
                          position: 'absolute',
                          inset: 0,
                          display: 'grid',
                          placeItems: 'center',
                          padding: '1.25rem',
                          textAlign: 'center',
                          background: 'rgba(11, 16, 24, 0.92)',
                        }}
                      >
                        <div style={{ maxWidth: 280 }}>
                          <Camera size={36} color="#38bdf8" style={{ marginInline: 'auto', marginBottom: '0.5rem' }} />
                          <p style={{ margin: '0 0 0.85rem', fontSize: '0.88rem', color: 'var(--text-secondary)' }}>
                            {camStatus === 'starting'
                              ? 'Abriendo cámara...'
                              : camError ?? 'Permite la cámara para escanear las 6 caras.'}
                          </p>
                          <div style={{ display: 'flex', gap: '0.5rem', justifyContent: 'center', flexWrap: 'wrap' }}>
                            <button type="button" className="btn btn-primary btn-sm" onClick={startCamera}>
                              Reintentar cámara
                            </button>
                            <button type="button" className="btn btn-secondary btn-sm" onClick={() => setTab('paint3d')}>
                              Pintar en 3D
                            </button>
                          </div>
                        </div>
                      </div>
                    )}

                    {camStatus === 'ready' && (
                      <button
                        type="button"
                        className="btn btn-primary"
                        disabled={!liveSample}
                        onClick={handleCaptureNow}
                        style={{
                          position: 'absolute',
                          insetBlockEnd: 12,
                          insetInlineStart: '50%',
                          transform: 'translateX(-50%)',
                          borderRadius: '999px',
                          paddingInline: '1.25rem',
                        }}
                      >
                        <Camera size={16} aria-hidden="true" />
                        Capturar {COLOR_META[guide.expectedCenter].displayName}
                      </button>
                    )}
                  </div>

                  {/* CRYSTAL CLEAR 3D GUIDE CARD */}
                  <div className="cam-guide-card">
                    <div>
                      <span className="cam-guide-step">Paso {scanIdx + 1} de 6</span>
                      <h2 className="cam-guide-title">{guide.stepTitle}</h2>
                      <p style={{ margin: '0.2rem 0 0', fontSize: '0.8rem', color: 'var(--text-secondary)' }}>
                        {guide.handHint}
                      </p>
                    </div>

                    <div style={{ inlineSize: '100%', blockSize: 132 }}>
                      <RubikCube3D
                        cube={CubeState.solved()}
                        showFaceLabels={false}
                        showArrow={false}
                        interactive={false}
                        yawDeg={guide.cameraYaw}
                        pitchDeg={guide.cameraPitch}
                        guideHint={guide.guideHint}
                        ariaLabel="Guía 3D animada de cómo sostener el cubo"
                      />
                    </div>

                    {/* Labeled 4-neighbor cross instead of mystery thin bars */}
                    <div className="neighbor-cross" aria-label="Colores vecinos esperados">
                      <div style={{ gridColumn: 2, gridRow: 1 }} className="neighbor-pill">
                        ↑ <span className="neighbor-swatch" style={{ background: COLOR_META[guide.top].hex }} />
                        {COLOR_META[guide.top].displayName}
                      </div>
                      <div style={{ gridColumn: 1, gridRow: 2 }} className="neighbor-pill">
                        ← <span className="neighbor-swatch" style={{ background: COLOR_META[guide.left].hex }} />
                        {COLOR_META[guide.left].displayName}
                      </div>
                      <div style={{ gridColumn: 2, gridRow: 2 }}>
                        <span
                          className="swatch-dot"
                          style={{
                            inlineSize: 28,
                            blockSize: 28,
                            background: COLOR_META[guide.expectedCenter].hex,
                            color: COLOR_META[guide.expectedCenter].textOnColor,
                            fontSize: '0.7rem',
                          }}
                        >
                          {COLOR_META[guide.expectedCenter].shortCode}
                        </span>
                      </div>
                      <div style={{ gridColumn: 3, gridRow: 2 }} className="neighbor-pill">
                        <span className="neighbor-swatch" style={{ background: COLOR_META[guide.right].hex }} />
                        {COLOR_META[guide.right].displayName} →
                      </div>
                      <div style={{ gridColumn: 2, gridRow: 3 }} className="neighbor-pill">
                        ↓ <span className="neighbor-swatch" style={{ background: COLOR_META[guide.bottom].hex }} />
                        {COLOR_META[guide.bottom].displayName}
                      </div>
                    </div>
                  </div>
                </div>
              )}
            </div>
          )}

          {tab === 'net2d' && (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '1rem' }}>
              <div style={{ display: 'flex', justifyContent: 'center', paddingBlock: '0.5rem' }}>
                <CubeNet2D
                  cube={cube}
                  cellSize={36}
                  showSymbols={showSymbols}
                  palette={displayPalette}
                  problemStickers={validation.problemStickers}
                  onStickerClick={handlePaintSticker}
                />
              </div>

              <div className="palette-dock">
                {CUBE_COLORS.map((c) => {
                  const meta = COLOR_META[c];
                  const count = validation.colorCounts[c];
                  const countCls = count === 9 ? 'ok' : count > 9 ? 'over' : 'warn';
                  return (
                    <button
                      key={c}
                      type="button"
                      className={`swatch-btn ${brush === c ? 'selected' : ''}`}
                      onClick={() => setBrush(c)}
                    >
                      <span
                        className="swatch-dot"
                        style={{
                          background: displayPalette === 'pastel' ? meta.pastelHex : meta.hex,
                          color: meta.textOnColor,
                        }}
                      >
                        {showSymbols ? meta.symbol : meta.shortCode}
                      </span>
                      <span className={`swatch-count ${countCls}`}>{count}/9</span>
                    </button>
                  );
                })}
              </div>

              <div>
                <label htmlFor="cube-code-input" style={{ display: 'block', fontSize: '0.82rem', fontWeight: 700, marginBottom: '0.35rem' }}>
                  Pegar o copiar estado (54 letras B/R/V/A/N/Z, compatible con el APK)
                </label>
                <textarea
                  id="cube-code-input"
                  className="state-textarea"
                  placeholder={cube.serialize()}
                  value={textInput}
                  onChange={(e) => setTextInput(e.target.value)}
                />
                {textError && (
                  <p style={{ color: '#fca5a5', fontSize: '0.8rem', margin: '0.3rem 0 0' }}>{textError}</p>
                )}
                <div style={{ display: 'flex', gap: '0.5rem', marginTop: '0.5rem', flexWrap: 'wrap' }}>
                  <button type="button" className="btn btn-secondary btn-sm" onClick={handleLoadText}>
                    Cargar código
                  </button>
                  <button
                    type="button"
                    className="btn btn-ghost btn-sm"
                    onClick={() => {
                      navigator.clipboard?.writeText(cube.serialize());
                      setTextInput(cube.serialize());
                    }}
                  >
                    Copiar actual
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>

        {/* RIGHT SIDEBAR: LIVE SUMMARY, PRESETS & SOLVE */}
        <aside className="panel panel-body" style={{ display: 'flex', flexDirection: 'column', gap: '0.95rem' }}>
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: '0.5rem' }}>
            <h2 style={{ margin: 0, fontSize: '1.05rem', fontWeight: 800 }}>Resumen y validación</h2>
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              onClick={handleUndo}
              disabled={history.length === 0}
            >
              <Undo2 size={14} aria-hidden="true" />
              Deshacer
            </button>
          </div>

          <CubeNet2D
            cube={cube}
            scannedFaces={scannedFaces}
            cellSize={18}
            showSymbols={showSymbols}
            palette={displayPalette}
            problemStickers={validation.problemStickers}
            onFaceClick={(f) => {
              if (tab === 'paint3d') viewFacePreset(f);
              else if (tab === 'camera') {
                const i = SCAN_GUIDES.findIndex((g) => g.face === f);
                if (i !== -1) {
                  setPendingCapture(null);
                  setScanIdx(i);
                }
              }
            }}
          />

          <div className={`status-box ${validation.isValid ? 'ok' : 'err'}`} role="status" aria-live="polite">
            <div style={{ display: 'flex', alignItems: 'center', gap: '0.45rem', fontWeight: 800 }}>
              {validation.isValid ? (
                <>
                  <CheckCircle2 size={17} aria-hidden="true" />
                  Cubo válido y listo para resolver
                </>
              ) : (
                <>
                  <AlertCircle size={17} aria-hidden="true" />
                  Hay algo por revisar
                </>
              )}
            </div>
            {!validation.isValid && (
              <ul>
                {validation.errors.map((err, i) => (
                  <li key={i}>{err}</li>
                ))}
              </ul>
            )}
          </div>

          <button
            type="button"
            className="btn btn-success btn-lg"
            style={{ width: '100%' }}
            disabled={!validation.isValid}
            onClick={() => onSolve(validation.reorientedCube ?? cube)}
          >
            <Sparkles size={18} aria-hidden="true" />
            {cube.isSolved() ? 'Cubo ya resuelto (ver)' : 'Resolver paso a paso'}
          </button>

          <hr style={{ border: 'none', borderTop: '1px solid var(--border-subtle)', margin: '0.15rem 0' }} />

          <div>
            <div style={{ fontSize: '0.78rem', fontWeight: 700, color: 'var(--text-muted)', marginBottom: '0.5rem' }}>
              Pruebas rápidas
            </div>
            <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '0.45rem' }}>
              <button type="button" className="btn btn-secondary btn-sm" onClick={() => applyPreset('near4')}>
                <Zap size={13} aria-hidden="true" />
                4 giros
              </button>
              <button type="button" className="btn btn-secondary btn-sm" onClick={() => applyPreset('scramble20')}>
                <Shuffle size={13} aria-hidden="true" />
                Mezcla 20
              </button>
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => applyPreset('oll')}>
                Patrón OLL
              </button>
              <button type="button" className="btn btn-ghost btn-sm" onClick={() => applyPreset('pll')}>
                Patrón PLL
              </button>
              <button
                type="button"
                className="btn btn-ghost btn-sm"
                style={{ gridColumn: 'span 2' }}
                onClick={() => applyPreset('solved')}
              >
                <RotateCcw size={13} aria-hidden="true" />
                Reiniciar a resuelto
              </button>
            </div>
          </div>
        </aside>
      </div>
    </section>
  );
};
