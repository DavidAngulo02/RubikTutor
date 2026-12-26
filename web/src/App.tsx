// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import { useCallback, useEffect, useMemo, useState } from 'react';
import { Accessibility, Camera, Grid, Home, Play } from 'lucide-react';
import {
  COLOR_META,
  CubePalette,
  CubeState,
  FaceLabelMode,
  SolveStep,
  SolverMode,
  parseMoveSequence,
} from './core/cubeModels';
import { validateCube } from './core/cubeValidator';
import { solvePro } from './core/solvers/proSolver';
import { solveBeginner } from './core/solvers/beginnerSolver';
import { solveOptimal } from './core/solvers/optimalSolver';
import { HomeScreen } from './components/HomeScreen';
import { CaptureScreen, CaptureTab } from './components/CaptureScreen';
import { SolverScreen } from './components/SolverScreen';

type Screen = 'home' | 'capture' | 'solver';

const STORAGE_KEY = 'rubiktutor_web_v1';

interface SavedPrefs {
  cubeCode?: string;
  stepIdx?: number;
  mode?: SolverMode;
  palette?: CubePalette;
  showSymbols?: boolean;
  labelMode?: FaceLabelMode;
  voiceEnabled?: boolean;
}

function loadPrefs(): SavedPrefs {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as SavedPrefs) : {};
  } catch {
    return {};
  }
}

export function App() {
  const initialPrefs = useMemo(() => loadPrefs(), []);
  const initialCube = useMemo(() => {
    if (initialPrefs.cubeCode) {
      const parsed = CubeState.deserialize(initialPrefs.cubeCode);
      if (parsed) return parsed;
    }
    return CubeState.scramble(20, 42).cube;
  }, [initialPrefs.cubeCode]);

  const [screen, setScreen] = useState<Screen>('home');
  const [captureTab, setCaptureTab] = useState<CaptureTab>('paint3d');
  const [draftCube, setDraftCube] = useState<CubeState>(initialCube);
  const [solveBaseCube, setSolveBaseCube] = useState<CubeState>(initialCube);
  const [solverMode, setSolverMode] = useState<SolverMode>(initialPrefs.mode ?? 'pro');
  const [currentStepIdx, setCurrentStepIdx] = useState<number>(initialPrefs.stepIdx ?? 0);
  const [palette, setPalette] = useState<CubePalette>(initialPrefs.palette ?? 'auto');
  const [showSymbols, setShowSymbols] = useState<boolean>(initialPrefs.showSymbols ?? false);
  const [labelMode, setLabelMode] = useState<FaceLabelMode>(initialPrefs.labelMode ?? 'hands');
  const [voiceEnabled, setVoiceEnabled] = useState<boolean>(initialPrefs.voiceEnabled ?? false);

  const [optimalSteps, setOptimalSteps] = useState<SolveStep[] | null>(null);
  const [optimalLoading, setOptimalLoading] = useState(false);
  const [optimalError, setOptimalError] = useState<string | null>(null);
  const [optimalCubeKey, setOptimalCubeKey] = useState<string | null>(null);

  // Compute Pro & Beginner solutions cleanly whenever solveBaseCube changes
  const { proSteps, beginnerSteps } = useMemo(() => {
    const v = validateCube(solveBaseCube);
    if (!v.isValid) return { proSteps: [] as SolveStep[], beginnerSteps: [] as SolveStep[] };
    const norm = v.reorientedCube ?? solveBaseCube;
    try {
      return {
        proSteps: solvePro(norm),
        beginnerSteps: solveBeginner(norm),
      };
    } catch {
      return { proSteps: [] as SolveStep[], beginnerSteps: [] as SolveStep[] };
    }
  }, [solveBaseCube]);

  // Lazy-compute Kociemba optimal solution only when user picks 'optimal'
  useEffect(() => {
    if (screen !== 'solver' || solverMode !== 'optimal') return;
    if (optimalCubeKey === solveBaseCube.key && optimalSteps !== null) return;
    let cancelled = false;
    setOptimalLoading(true);
    setOptimalError(null);
    solveOptimal(solveBaseCube)
      .then((res) => {
        if (cancelled) return;
        setOptimalSteps(res);
        setOptimalCubeKey(solveBaseCube.key);
        setOptimalLoading(false);
      })
      .catch((err) => {
        if (cancelled) return;
        setOptimalError(err instanceof Error ? err.message : 'Error al calcular solución óptima.');
        setOptimalLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [screen, solverMode, solveBaseCube, optimalCubeKey, optimalSteps]);

  // Scroll to top when navigating between screens
  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'auto' });
  }, [screen]);

  // Save state to localStorage
  useEffect(() => {
    try {
      const payload: SavedPrefs = {
        cubeCode: solveBaseCube.serialize(),
        stepIdx: currentStepIdx,
        mode: solverMode,
        palette,
        showSymbols,
        labelMode,
        voiceEnabled,
      };
      localStorage.setItem(STORAGE_KEY, JSON.stringify(payload));
    } catch {
      // ignore quota errors
    }
  }, [solveBaseCube, currentStepIdx, solverMode, palette, showSymbols, labelMode, voiceEnabled]);

  const activeSteps =
    solverMode === 'optimal'
      ? optimalSteps ?? []
      : solverMode === 'beginner'
      ? beginnerSteps
      : proSteps;

  const startSolving = useCallback((cube: CubeState, preferredMode?: SolverMode) => {
    const v = validateCube(cube);
    const norm = v.reorientedCube ?? cube;
    setDraftCube(norm);
    setSolveBaseCube(norm);
    setOptimalSteps(null);
    setOptimalCubeKey(null);
    setOptimalError(null);
    setCurrentStepIdx(0);
    if (preferredMode) setSolverMode(preferredMode);
    setScreen('solver');
  }, []);

  const handleNewScramble = useCallback(() => {
    const { cube } = CubeState.scramble(20);
    startSolving(cube);
  }, [startSolving]);

  const handleNearSolved = useCallback(() => {
    const cube = CubeState.solved().applyAll(parseMoveSequence("R U F' R'"));
    startSolving(cube, 'pro');
  }, [startSolving]);

  const logoColors = [
    COLOR_META.W.hex, COLOR_META.R.hex, COLOR_META.G.hex,
    COLOR_META.Y.hex, COLOR_META.B.hex, COLOR_META.O.hex,
    COLOR_META.G.hex, COLOR_META.W.hex, COLOR_META.R.hex,
  ];

  return (
    <div className="app-shell">
      <header className="top-nav">
        <div className="top-nav-inner">
          <button
            type="button"
            className="brand-btn"
            onClick={() => setScreen('home')}
            aria-label="Ir al inicio de RubikTutor"
          >
            <div className="brand-mark" aria-hidden="true">
              {logoColors.map((hex, i) => (
                <span key={i} style={{ background: hex }} />
              ))}
            </div>
            <div style={{ textAlign: 'left' }}>
              <div className="brand-title">RubikTutor</div>
              <div className="brand-sub">WEB · PRO &amp; PRINCIPIANTE</div>
            </div>
          </button>

          <nav className="nav-pills" aria-label="Navegación principal">
            <button
              type="button"
              className={`nav-pill ${screen === 'home' ? 'active' : ''}`}
              onClick={() => setScreen('home')}
            >
              <Home size={15} aria-hidden="true" />
              Inicio
            </button>
            <button
              type="button"
              className={`nav-pill ${screen === 'capture' ? 'active' : ''}`}
              onClick={() => setScreen('capture')}
            >
              {captureTab === 'camera' ? <Camera size={15} aria-hidden="true" /> : <Grid size={15} aria-hidden="true" />}
              Capturar
            </button>
            <button
              type="button"
              className={`nav-pill ${screen === 'solver' ? 'active' : ''}`}
              onClick={() => setScreen('solver')}
            >
              <Play size={15} aria-hidden="true" />
              Tutor 3D
            </button>
          </nav>

          <div className="nav-tools">
            <button
              type="button"
              className={`btn-icon ${showSymbols ? 'active' : ''}`}
              onClick={() => setShowSymbols((s) => !s)}
              aria-pressed={showSymbols}
              aria-label="Mostrar símbolos para daltonismo"
              title="Símbolos para daltonismo"
            >
              <Accessibility size={17} />
            </button>
          </div>
        </div>
      </header>

      <main className="page-main">
        {screen === 'home' && (
          <HomeScreen
            demoCube={draftCube}
            palette={palette}
            showSymbols={showSymbols}
            savedSessionMoves={proSteps.length > 0 ? proSteps.length : null}
            onStartPaint={() => {
              setCaptureTab('paint3d');
              setScreen('capture');
            }}
            onStartCamera={() => {
              setCaptureTab('camera');
              setScreen('capture');
            }}
            onStartScramble={handleNewScramble}
            onStartNearSolved={handleNearSolved}
            onResumeSession={() => setScreen('solver')}
          />
        )}

        {screen === 'capture' && (
          <CaptureScreen
            initialTab={captureTab}
            cube={draftCube}
            palette={palette}
            showSymbols={showSymbols}
            onPaletteChange={setPalette}
            onCubeChange={setDraftCube}
            onSolve={(c) => startSolving(c)}
          />
        )}

        {screen === 'solver' && (
          <SolverScreen
            baseCube={solveBaseCube}
            mode={solverMode}
            steps={activeSteps}
            proCount={proSteps.length}
            beginnerCount={beginnerSteps.length}
            optimalLoading={solverMode === 'optimal' && optimalLoading}
            optimalError={solverMode === 'optimal' ? optimalError : null}
            currentStepIdx={currentStepIdx}
            palette={palette}
            showSymbols={showSymbols}
            labelMode={labelMode}
            voiceEnabled={voiceEnabled}
            onModeChange={(m) => {
              setSolverMode(m);
              setCurrentStepIdx(0);
            }}
            onStepChange={setCurrentStepIdx}
            onLabelModeChange={setLabelMode}
            onVoiceToggle={() => setVoiceEnabled((v) => !v)}
            onNewScramble={handleNewScramble}
            onEditCube={() => {
              setDraftCube(solveBaseCube);
              setCaptureTab('paint3d');
              setScreen('capture');
            }}
          />
        )}
      </main>

      <footer className="site-footer">
        RubikTutor Web · Creado por David Angulo (@DavidAngulo02) · La app Android (APK) sigue intacta en el repositorio.
      </footer>
    </div>
  );
}

export default App;
