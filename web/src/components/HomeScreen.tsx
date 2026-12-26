// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import React from 'react';
import {
  Camera,
  ChevronRight,
  Compass,
  Hand,
  MousePointerClick,
  Play,
  RotateCcw,
  Shuffle,
  Sparkles,
  Zap,
} from 'lucide-react';
import { CubePalette, CubeState } from '../core/cubeModels';
import { RubikCube3D } from './RubikCube3D';

interface HomeScreenProps {
  demoCube: CubeState;
  palette: CubePalette;
  showSymbols: boolean;
  savedSessionMoves: number | null;
  onStartPaint: () => void;
  onStartCamera: () => void;
  onStartScramble: () => void;
  onStartNearSolved: () => void;
  onResumeSession: () => void;
}

export const HomeScreen: React.FC<HomeScreenProps> = ({
  demoCube,
  palette,
  showSymbols,
  savedSessionMoves,
  onStartPaint,
  onStartCamera,
  onStartScramble,
  onStartNearSolved,
  onResumeSession,
}) => {
  return (
    <section className="hero-grid" aria-label="Inicio RubikTutor">
      <div className="hero-copy">
        <span className="chip chip-cyan">
          <Sparkles size={13} aria-hidden="true" />
          100% en tu navegador · Sin servidores
        </span>

        <h1>Entiende cada giro y arma tu cubo 3×3 en menos pasos</h1>

        <p>
          Captura tu cubo con una guía visual clara (pintándolo directo en 3D o con tu cámara),
          y resuélvelo con <strong>patrones profesionales</strong> (atajos directos, F2L, OLL y PLL)
          o con el <strong>método de principiantes</strong> explicado en español para tus manos.
        </p>

        <div className="hero-actions">
          <button type="button" className="btn btn-primary btn-lg" onClick={onStartPaint}>
            <MousePointerClick size={18} aria-hidden="true" />
            Pintar cubo 3D
          </button>
          <button type="button" className="btn btn-secondary btn-lg" onClick={onStartCamera}>
            <Camera size={18} aria-hidden="true" />
            Usar cámara guiada
          </button>
          {savedSessionMoves !== null && (
            <button type="button" className="btn btn-success btn-lg" onClick={onResumeSession}>
              <Play size={17} aria-hidden="true" />
              Retomar ({savedSessionMoves} pasos)
            </button>
          )}
        </div>

        <div className="demo-strip" aria-label="Pruebas rápidas">
          <button type="button" className="btn btn-ghost btn-sm" onClick={onStartNearSolved}>
            <Zap size={14} aria-hidden="true" />
            Probar casi resuelto (4 giros)
          </button>
          <button type="button" className="btn btn-ghost btn-sm" onClick={onStartScramble}>
            <Shuffle size={14} aria-hidden="true" />
            Probar mezcla aleatoria (20 giros)
          </button>
        </div>

        <div className="feature-row">
          <article className="feature-item">
            <Zap size={18} color="#38bdf8" aria-hidden="true" />
            <h3>Atajos + CFOP real</h3>
            <p>
              Si faltan pocos movimientos termina directo (1–6 giros). Si no, aplica OLL y los 21 PLL.
            </p>
          </article>
          <article className="feature-item">
            <Compass size={18} color="#22c55e" aria-hidden="true" />
            <h3>Captura sin enredos</h3>
            <p>
              Pinta directo sobre el cubo 3D o usa la cámara con cubo guía animado y rotación de cara.
            </p>
          </article>
          <article className="feature-item">
            <Hand size={18} color="#f59e0b" aria-hidden="true" />
            <h3>Guía para tus manos</h3>
            <p>
              Te dice “sube la derecha” o “gira el frente”, con voz en español y flechas 3D suaves.
            </p>
          </article>
        </div>
      </div>

      <div className="hero-stage panel">
        <div className="cube-canvas-wrap">
          <RubikCube3D
            cube={demoCube}
            palette={palette}
            showSymbols={showSymbols}
            autoSpin
            showFaceLabels={false}
            showArrow={false}
            ariaLabel="Vista previa 3D giratoria de un cubo de Rubik"
          />
        </div>
        <span className="cube-hint">
          <RotateCcw size={13} aria-hidden="true" />
          Arrastra para rotar · El mismo motor 3D te guía paso a paso
          <ChevronRight size={13} aria-hidden="true" />
        </span>
      </div>
    </section>
  );
};
