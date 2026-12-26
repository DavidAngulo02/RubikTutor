<div align="center">

<img src="app/src/main/res/drawable/ic_launcher_foreground.xml" width="108" alt="RubikTutor Logo" />

# RubikTutor

### Escanea tu cubo de Rubik con la cámara y aprende a armarlo paso a paso — **entendiendo el porqué de cada giro**

**Creado por [David Angulo (@DavidAngulo02)](https://github.com/DavidAngulo02)**

[![Android CI](https://github.com/DavidAngulo02/RubikTutor/actions/workflows/ci.yml/badge.svg)](https://github.com/DavidAngulo02/RubikTutor/actions/workflows/ci.yml)
![Version](https://img.shields.io/badge/versi%C3%B3n-1.2.0-38BDF8?style=flat-square)
![Android](https://img.shields.io/badge/Android-10%20--%2017%20(API%2029--37)-22C55E?style=flat-square&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.4.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Offline](https://img.shields.io/badge/100%25-Offline-0F172A?style=flat-square)
[![License: All Rights Reserved](https://img.shields.io/badge/Licencia-Todos%20los%20derechos%20reservados-EF4444?style=flat-square)](LICENSE)

</div>

---

## ¿Qué es RubikTutor?

**RubikTutor** es una aplicación nativa de Android **100% offline** (sin servidores, sin anuncios y sin permiso de `INTERNET`) diseñada específicamente para que **cualquier principiante** pueda escanear un cubo de Rubik 3×3 real y resolverlo **comprendiendo cada movimiento**, no memorizando fórmulas sin sentido.

A diferencia de los resolvedores matemáticos tipo Kociemba (que arrojan ~20 movimientos imposibles de explicar a un humano), RubikTutor utiliza un **resolvedor pedagógico por capas (Método de Principiantes / LBL)** en **7 etapas**, un **motor 3D interactivo** en Jetpack Compose y un sistema de **detección y calibración de color CIELAB** compatible tanto con cubos **sólidos** como **pastel / macaron**.

---

## Vista previa

<div align="center">

| Inicio | Escáner CameraX | Confirmación táctil | Tutor 3D (v1.2) |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home.png" width="190" alt="Inicio RubikTutor" /> | <img src="docs/screenshots/scan.png" width="190" alt="Escáner CameraX" /> | <img src="docs/screenshots/scan-edit.png" width="190" alt="Corrección táctil" /> | <img src="docs/screenshots/solver.png" width="190" alt="Tutor 3D paso a paso" /> |

| Editor y Validador 2D | Modo Horizontal (Tablet / Landscape) |
| :---: | :---: |
| <img src="docs/screenshots/review.png" width="220" alt="Editor 2D y Validador" /> | <img src="docs/screenshots/landscape.png" width="460" alt="Modo horizontal" /> |

</div>

---

## Características principales

### Escaneo inteligente por cámara (`CameraX` + `CIELAB`)
- **Pipeline `ImageAnalysis` en segundo plano (YUV_420_888):** cero asignaciones de bitmaps de pantalla completa en el hilo UI, con mapeo exacto de recorte `FILL_CENTER` y rotación.
- **Guía de orientación visual:** barras de color vecino alrededor del recuadro 3×3 para evitar escanear caras giradas o de cabeza.
- **Soporte para cubos sólidos y pastel (`Auto · Sólido · Pastel`):** detecta automáticamente paletas macaron/pastel de baja saturación según el croma de los 6 centros y separa mejor pares difíciles (rojo/naranja, menta/cielo, blanco/amarillo crema).
- **Asignación global exacta 9×6 (Algoritmo Húngaro 48×48):** recalibra los 48 stickers móviles usando los **6 centros reales** de tu cubo bajo tu iluminación actual, garantizando exactamente **9 stickers por color** y respetando siempre tus ediciones manuales.
- **Linterna / flash integrada**, recorte de brillos y sombras (media recortada 20%–80%) y letras `B / R / V / A / N / Z` dentro de cada punto en vivo.
- **Edición táctil instantánea** al confirmar cada cara y en la red 2D completa (más opción manual y **cubo mezclado de prueba** si no hay cámara).

### Tutor 3D "Modo Súper Principiante"
- **Instrucciones físicas de mano en español:** en lugar de obligarte a memorizar siglas en inglés (`U`, `F`, `R'`, `B2`), la instrucción principal te habla directo a tus manos:
  - *"Sube la columna derecha"*
  - *"Empuja la fila de arriba hacia la izquierda"*
  - *"Gira el frente como volante → derecha"*
  - *(La notación estándar `U / F / R / L / B / D` se muestra en un badge secundario para aprenderla poco a poco.)*
- **Ancla visual fija (`↑ Arriba · ◉ Frente`)** con los colores exactos que debes mantener arriba y frente a ti.
- **Etiquetas dinámicas en el cubo 3D:** alterna al instante entre **`Esp.` (`ARR/FRE/DER/IZQ/ATR/ABA` según tu vista actual)**, **`Color` (sin letras)** o **`U/F/R`**.
- **Guía interactiva `? Caras`:** toca cualquiera de las 6 caras para que el cubo gire hacia ella y la ilumine.
- **Resaltado doble:** borde **amarillo** en toda la rebanada que va a girar + foco **azul** en la pieza objetivo.
- **Transiciones suaves de cámara:** rotación animada por el **arco más corto** (sin cortes bruscos al cambiar de cara).
- **Modo automático coreografiado y pausado (`0.5× · 0.75× · 1× · 1.5×`):**
  `Cambiando vista…` → `Observa la capa…` → `Girando…` → `Listo · siguiente en un momento` (mantiene visible el giro completado antes de avanzar).
- **Herramientas para aprender sin perder el hilo:**
  - **`Ver DESPUÉS / Ver ANTES`** para comparar tu cubo real con el resultado del paso.
  - **`Repetir`** (re-anima el giro actual), **`Bucle lento`** (0.55× continuo) y **`Ver patrón`** con **tira interactiva de fichas clicables**.
  - **Explicación en 2 niveles:** frase rápida siempre visible + desplegable **`¿Por qué este paso? (Modo Profe)`**.
  - **Checkpoints visuales** al completar cada etapa.
  - **Voz en español offline (Android TTS)** opcional, **símbolos para daltonismo**, **persistencia automática de progreso** y **soporte horizontal / tablet**.

### Validación matemática completa
Antes de armar, `CubeValidator` comprueba:
1. Conteo exacto (9 stickers de cada uno de los 6 colores).
2. Centros únicos y **reorientación rígida automática** entre las 24 rotaciones 3D válidas.
3. Existencia, unicidad y quiralidad de las **12 aristas** y **8 esquinas**.
4. Las **3 leyes de paridad** (flip de aristas, twist de esquinas y paridad de permutación).

---

## Flujo de arquitectura

```mermaid
flowchart LR
    A["Escáner CameraX<br/>(6 caras · YUV)"] --> B["ColorClassifier<br/>CIELAB + Húngaro 9×6"]
    B --> C["Editor 2D<br/>+ Validador Matemático"]
    C --> D["BeginnerSolver<br/>(LBL · 7 Etapas)"]
    D --> E["BeginnerGuide<br/>(Instrucciones de mano + TTS)"]
    E --> F["RubikCube3D<br/>(Canvas 3D + Flechas + Foco)"]
```

### Las 7 etapas del Método de Principiantes (LBL)

| # | Etapa | Objetivo |
| :-: | :--- | :--- |
| **1** | Cruz blanca | Formar un `+` blanco arriba coincidiendo con los centros laterales |
| **2** | Esquinas blancas | Completar la primera capa blanca y el cinturón superior |
| **↻** | Voltear cubo | Pasar la capa blanca abajo y la amarilla arriba (`Z2`) |
| **3** | Capa media | Insertar las 4 aristas sin amarillo en el segundo piso |
| **4** | Cruz amarilla | Orientar las 4 aristas superiores (punto → L → línea → cruz) |
| **5** | Alinear cruz amarilla | Permutar la cruz con *Sune* para que coincida con cada cara |
| **6** | Ubicar esquinas amarillas | Posicionar cada esquina entre sus 3 centros con *Niklas* |
| **7** | Orientar esquinas amarillas | Completar el cubo con `R' D' R D` + alineación final |

---

## Estructura del proyecto

```text
RubikTutor/
├── .github/
│   ├── CODEOWNERS               # Propiedad y revisión obligatoria (@DavidAngulo02)
│   ├── CONTRIBUTING.md          # Guía de issues y política propietaria
│   ├── SECURITY.md              # Política de reporte privado de seguridad
│   └── workflows/ci.yml         # CI en GitHub Actions (tests + build debug)
├── docs/screenshots/            # Capturas mostradas en este README
├── app/src/main/java/com/rubiktutor/app/
│   ├── MainActivity.kt          # Host Compose edge-to-edge + BackHandler
│   ├── core/
│   │   ├── audio/
│   │   │   └── SpanishTtsHelper.kt   # Voz offline en español (TTS)
│   │   ├── model/
│   │   │   ├── CubeModels.kt         # Estado 54 stickers, giros y 24 rotaciones
│   │   │   └── BeginnerGuide.kt      # Traducción a manos, checkpoints y etiquetas
│   │   ├── solver/
│   │   │   ├── CubeValidator.kt      # Conteo, piezas y 3 leyes de paridad
│   │   │   └── BeginnerSolver.kt     # Resolvedor LBL pedagógico + cancelación en fronteras
│   │   └── vision/
│   │       ├── ColorClassifier.kt    # CIELAB, paletas Sólido/Pastel y Húngaro 48×48
│   │       └── ColorDetector.kt      # Adaptador CameraX ImageProxy (YUV) / Bitmap
│   ├── data/
│   │   └── CubePreferences.kt        # Persistencia local (SharedPreferences)
│   └── ui/
│       ├── MainViewModel.kt          # Estado unificado, calibración y persistencia
│       ├── components/
│       │   ├── RubikCube3D.kt        # Renderizado 3D nativo en Canvas con pool de quads
│       │   └── CubeNet2D.kt          # Red 2D desplegada y cuadrícula editable
│       ├── screens/
│       │   ├── HomeScreen.kt         # Inicio con cubo 3D y reanudación de sesión
│       │   ├── ScanScreen.kt         # Cámara guiada, linterna y selector de paleta
│       │   ├── ReviewScreen.kt       # Revisión, calibración 9×6 y diagnóstico
│       │   └── SolverScreen.kt       # Tutor 3D, auto-play, bucle, patrones y ? Caras
│       └── theme/Theme.kt
├── app/src/test/java/com/rubiktutor/app/
│   ├── BeginnerGuideTest.kt     # 3 tests: mapeo relativo, español y checkpoints
│   ├── ColorDetectorTest.kt     # 6 tests: sólidos, pastel, sombra, overrides y 9×6
│   └── CubeEngineTest.kt        # 9 tests: teoría de grupos, paridad y 250 mezclas
├── LICENSE                      # Todos los derechos reservados
└── NOTICE                       # Aviso formal de autoría
```

---

## Stack técnico

- **Lenguaje:** Kotlin `2.4.10` (built-in Kotlin en AGP `9.5.1`)
- **UI:** Jetpack Compose + Material 3 (sin dependencias pesadas de motores 3D)
- **Cámara:** AndroidX CameraX `1.4.1` (`Preview` + `ImageAnalysis` YUV)
- **Build:** Gradle `9.6.1`, AGP `9.5.1`, JDK `17`
- **Compatibilidad:** **Android 10 (`minSdk 29`) → Android 17 (`targetSdk 37`)**
- **Privacidad:** solo solicita `android.permission.CAMERA` (sin `INTERNET`, 100% local)

---

## Pruebas unitarias (18/18)

| Suite | Tests | Qué verifica |
| :--- | :-: | :--- |
| `CubeEngineTest` | **9** | Identidades de grupo (`(R U R' U')⁶`, `(R U)¹⁰⁵`, `Sune⁶`, `Niklas³`), validador de paridades, reorientación de las 24 rotaciones rígidas, coincidencia real de `sequenceDisplay`, serialización y **250 mezclas aleatorias resueltas al 100%** (promedio `143.3` pasos, máx `196`). |
| `ColorDetectorTest` | **6** | Clasificación sólida y **pastel/macaron** (`Auto` y `Pastel`), blanco en sombra, recorte de brillos/biseles, preservación de ediciones manuales y **asignación balanceada exacta 9×6** con stickers ambiguos. |
| `BeginnerGuideTest` | **3** | Mapeo espacial relativo (`viewingFront`), redacción física en español por color y presencia de *checkpoints* en cada etapa. |

---

## Cómo compilarlo localmente

> **Requisitos:** JDK 17 y Android SDK con `platforms;android-37.0`, `build-tools;37.0.0` y `build-tools;36.0.0`.

```powershell
# Windows (PowerShell)
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

```bash
# Linux / macOS
chmod +x gradlew
./gradlew testDebugUnitTest assembleDebug --no-daemon
```

El APK generado queda en `app/build/outputs/apk/debug/app-debug.apk`.

---

## Versión Web (`web/` · Despliegue en Vercel)

Además de la app nativa de Android (APK intacto), el repositorio incluye **RubikTutor Web** dentro de [`web/`](web/), una SPA en React + TypeScript + Vite 100% en el navegador (sin backend, con soporte offline de cálculo y webcam local):

- **Resolvedor inteligente (3 modos):**
  - **Eficiente · Pro (por defecto):** atajo exacto bidireccional cuando faltan `≤ 6` giros (resuelve en 1–6 pasos en vez de 100+), cruz corta, pares F2L directos, atajos OLL (incluyendo los 7 casos OCLL) y los **21 casos PLL**.
  - **Óptimo (~20 giros):** algoritmo de dos fases de **Kociemba** (carga diferida con `cubejs`).
  - **Principiante (LBL):** las 7 etapas pedagógicas clásicas con explicaciones en español para tus manos.
- **Captura más clara (3 modos):**
  - **Pintar 3D:** arrastra para rotar el cubo y haz clic directo sobre cada sticker con conteo `9/9` en vivo.
  - **Cámara guiada:** incluye un cubo 3D guía animado, cruz etiquetada de colores vecinos, botones para girar la cara capturada `90°` sin retomar la foto, calibración `CIELAB + Húngaro 9×6` y subida de foto.
  - **Red 2D / Mezcla:** editor desplegado, presets (`4 giros`, `Mezcla 20`, `OLL`, `PLL`) y pegar/copiar estado de 54 letras compatible con el APK.

```bash
cd web
npm install
npm run dev      # servidor local
npm run build    # compilación de producción (dist/)
```

---

## Autoría y derechos de autor

<div align="center">

**Copyright © 2026 David Angulo ([@DavidAngulo02](https://github.com/DavidAngulo02))**  
**Todos los derechos reservados · All Rights Reserved**

</div>

Este proyecto es una **creación original propietaria** de **David Angulo**.  
Consulta los archivos [LICENSE](LICENSE), [NOTICE](NOTICE), [CODEOWNERS](.github/CODEOWNERS) y [CONTRIBUTING.md](.github/CONTRIBUTING.md) antes de cualquier uso.

- **No** se autoriza copiar, clonar para redistribuir, modificar, crear obras derivadas, comercializar ni publicar este proyecto en tiendas de aplicaciones sin autorización previa y por escrito del autor.
- La publicación en GitHub tiene fines de portafolio, evaluación y demostración técnica.
- Para licencias, colaboraciones o consultas: [github.com/DavidAngulo02](https://github.com/DavidAngulo02).
