// Copyright (c) 2026 David Angulo (@DavidAngulo02). Todos los derechos reservados.
import React from 'react';
import {
  COLOR_META,
  CubePalette,
  CubeState,
  FACE_META,
  Face,
  StickerRef,
  stickerKey,
} from '../core/cubeModels';

interface CubeNet2DProps {
  cube: CubeState;
  scannedFaces?: Set<Face>;
  activeFace?: Face | null;
  problemStickers?: StickerRef[];
  cellSize?: number;
  showSymbols?: boolean;
  palette?: CubePalette;
  onFaceClick?: (face: Face) => void;
  onStickerClick?: (ref: StickerRef) => void;
}

const NET_LAYOUT: { face: Face; row: number; col: number }[] = [
  { face: 'U', row: 1, col: 2 },
  { face: 'L', row: 2, col: 1 },
  { face: 'F', row: 2, col: 2 },
  { face: 'R', row: 2, col: 3 },
  { face: 'B', row: 2, col: 4 },
  { face: 'D', row: 3, col: 2 },
];

export const CubeNet2D: React.FC<CubeNet2DProps> = ({
  cube,
  scannedFaces,
  activeFace,
  problemStickers = [],
  cellSize = 22,
  showSymbols = false,
  palette = 'solid',
  onFaceClick,
  onStickerClick,
}) => {
  const problems = new Set(problemStickers.map(stickerKey));

  return (
    <div
      className="net-grid"
      style={{ ['--cell' as string]: `${cellSize}px` }}
      role="group"
      aria-label="Red 2D desplegada del cubo"
    >
      {NET_LAYOUT.map(({ face, row, col }) => {
        const isScanned = scannedFaces?.has(face);
        const isActive = activeFace === face;
        return (
          <div
            key={face}
            style={{ gridRow: row, gridColumn: col }}
            className={`net-face ${isScanned ? 'scanned' : ''} ${isActive ? 'active' : ''} ${
              onFaceClick && !onStickerClick ? 'clickable' : ''
            }`}
            title={`${FACE_META[face].labelEs} (${COLOR_META[cube.center(face)].displayName})`}
            onClick={() => {
              if (onFaceClick && !onStickerClick) onFaceClick(face);
            }}
          >
            {Array.from({ length: 9 }).map((_, idx) => {
              const color = cube.get(face, idx);
              const meta = COLOR_META[color];
              const isProblem = problems.has(stickerKey({ face, index: idx }));
              const bg = palette === 'pastel' ? meta.pastelHex : meta.hex;
              const isEditable = Boolean(onStickerClick) && idx !== 4;
              return (
                <button
                  key={idx}
                  type="button"
                  disabled={!isEditable && !onFaceClick}
                  className={`net-cell ${isProblem ? 'problem' : ''}`}
                  style={{
                    backgroundColor: bg,
                    color: meta.textOnColor,
                    cursor: isEditable ? 'pointer' : onFaceClick ? 'pointer' : 'default',
                  }}
                  aria-label={`Cara ${FACE_META[face].labelEs}, casilla ${idx + 1}: ${meta.displayName}${
                    idx === 4 ? ' (centro fijo)' : ''
                  }`}
                  onClick={(e) => {
                    e.stopPropagation();
                    if (isEditable && onStickerClick) {
                      onStickerClick({ face, index: idx });
                    } else if (onFaceClick) {
                      onFaceClick(face);
                    }
                  }}
                >
                  {cellSize >= 20
                    ? showSymbols
                      ? meta.symbol
                      : idx === 4
                      ? face
                      : ''
                    : ''}
                </button>
              );
            })}
          </div>
        );
      })}
    </div>
  );
};
