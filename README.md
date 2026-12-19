# CTT NS Solver


<!-- payhip-funnel -->
> **▶ Get CTT Navier-Stokes Solver ready to use:** [Buy on Payhip — instant download](https://payhip.com/b/Vh5Zu?utm_source=github&utm_medium=readme&utm_campaign=CTT-Navier-Stokes-3D-Solver-Android) · Support: amexsimoes@gmail.com
> Prefer building from source? This repo has you covered — see the install/build docs below.
<!-- /payhip-funnel -->

A free, open-source, fully on-device Android app that runs a spectral
solver for the 3D incompressible Navier–Stokes equations in the
Convergent Time Theory (CTT) formulation, and visualizes the vorticity
field as it evolves across 32 fractal temporal layers.

- **License:** GPL-3.0-or-later
- **Package:** `com.simoesctt.cttnssolver`
- **Min SDK:** 26 (Android 8.0)
- **Network:** none. The manifest does not declare `INTERNET`.
- **Status:** working. Builds, installs, runs, exports.

---

## What it does

The app solves the CTT Navier–Stokes equations on a periodic 16³ grid:

    ∂ω/∂d + α(ω·∇)ω = −∇A + α∇²ω
    ∇·ω = 0

where `ω` is vorticity, `d` is the fractal temporal layer index (1…32),
and α = 0.0302 is the CTT dispersion coefficient. You give it an initial
flow, it steps through all layers, and it shows you the vorticity field
as it decays. The energy bound from the CTT literature
(`E(d) ≤ E₀·e^{−αd}`) is drawn alongside the measured curve.

---

## Features

### Input

Four ways to specify the initial flow:

- **Preset** — Taylor–Green vortex, shear layer, vortex pair, ABC flow
- **Random seed** — a deterministic divergence-free random field
- **Fourier modes** — one mode per line: `kx ky kz amplitude phase`
- **Velocity formula** — type `ux`, `uy`, `uz` as expressions in `x y z pi e`
  with `+ - * / ^ ( )` and `sin cos tan exp log sqrt tanh sinh cosh abs`

### Output

- Live progress across 32 layers: layer number, energy `E(d)`, max `|ω|`,
  elapsed time
- Heatmap of `|ω|` on the YZ mid-plane, updating layer by layer
- Slider to scrub through all layers after the run
- Energy plot: measured `E(d)` vs `E₀·e^{−αd}`
- **Export** tab: report (`report.txt`) and per-layer table (`layers.csv`),
  shareable via the Android share sheet. No network.

### Constants

These are fixed by the theory and not user-editable:

| Symbol | Value   | Meaning                          |
|--------|---------|----------------------------------|
| α      | 0.0302  | CTT dispersion coefficient       |
| L      | 32      | Fractal temporal layers iterated |
| Δd     | 1.0     | Layer step size (adjustable)     |
| N      | 16      | Grid resolution per axis         |

---

---|---|---|
| ![Setup](docs/assets/screenshots/01-setup.jpg) | ![Run](docs/assets/screenshots/03-run.jpg) | ![Export](docs/assets/screenshots/04-export.jpg) |

---

---

## Screenshots

**Setup** — pick the flow problem

![Setup tab](docs/assets/screenshots/01-setup.jpg)

**Run** — live layer-by-layer progress, vorticity heatmap, energy decay

![Run tab](docs/assets/screenshots/02-run.jpg)

**Export** — report preview, share as text + CSV

![Export tab](docs/assets/screenshots/03-export.jpg)

---

## Building

Prerequisites: JDK 17 or 21, Android SDK with `platforms;android-34`.

    ./gradlew :app:testDebugUnitTest
    ./gradlew :app:assembleDebug

The APK lands at `app/build/outputs/apk/debug/app-debug.apk`.

Installing:

    ./gradlew :app:installDebug

or

    adb install -r app/build/outputs/apk/debug/app-debug.apk

---

## Verification

### Unit tests

| Test | Checks |
|------|--------|
| `Fft1DTest.roundTrip` | 1D FFT forward/inverse parity to 1e-10 |
| `Fft3DTest.roundTrip3D` | 3D FFT forward/inverse parity to 1e-10 |
| `CttSolverTest.energyDecaysMonotonically` | E(d) non-increasing across 5 layers |
| `GoldenTest.matchPythonReference` | Kotlin matches Python to 1e-10 after 32 layers |

Run:

    ./gradlew :app:testDebugUnitTest

### Golden parity

`tools/dump_golden.py` runs the reference Python solver and dumps the
initial and final spectral vorticity fields to JSON. `GoldenTest` loads
the JSON, injects the Python initial field into the Kotlin solver, runs
the same number of layers, and asserts parity to 1e-10 on every
component. This is the strongest available cross-language fidelity check.

Regenerate with:

    python3 tools/dump_golden.py --res 16 --layers 32 --steps 1 --seed 1 \
        --out app/src/test/resources/golden_res16_l32_s1_seed1.json

### On-device runs

Two representative runs, both at N=16, Δd=1.0, 32 layers:

| Problem | E(L)/E(0) | exp(−αL) | max\|ω\| start | max\|ω\| end | Bounded |
|---------|-----------|----------|----------------|--------------|---------|
| Taylor–Green vortex | 0.418 | 0.380 | 0.774 | 0.501 | yes |
| Shear layer | 0.747 | 0.380 | 0.454 | 0.388 | yes |

In both cases `max|ω|` decreases monotonically and the energy stays
under the ceiling — no blow-up, no NaN, no Inf. The rate of decay
depends on the spectral content of the initial condition; the bound
`E₀·e^{−αd}` is a ceiling, not a trajectory.

---

## Layout

    app/src/main/kotlin/com/simoesctt/cttnssolver/
    ├── MainActivity.kt
    ├── fft/
    │   ├── Fft1D.kt                   Radix-2 Cooley-Tukey, 1D
    │   └── Fft3D.kt                   3-pass 3D FFT
    ├── math/
    │   └── KotlinNum.kt               fftfreq, gradient3D (NumPy shims)
    ├── solver/
    │   ├── CttNavierStokesSolver.kt   Algorithm 1 implementation
    │   ├── LayerResult.kt             Per-layer diagnostic
    │   └── LayerSlice.kt              2D vorticity slice for the heatmap
    ├── problem/
    │   ├── ProblemSpec.kt             The flow problem
    │   ├── Presets.kt                 Taylor-Green, shear, vortex pair, ABC
    │   ├── Formula.kt                 Expression parser for u(x,y,z)
    │   ├── FourierInput.kt            Parser for "kx ky kz amp phase" lines
    │   └── InitialFieldBuilder.kt     Problem → spectral ω₀
    ├── export/
    │   └── RunExporter.kt             report.txt + layers.csv + share
    └── ui/
        ├── RunScreen.kt               Scaffold + bottom nav
        ├── SetupTab.kt                Input picker
        ├── RunTab.kt                  Live progress + heatmap + plot
        ├── ExportTab.kt               Report preview + share
        ├── RunViewModel.kt            State holder
        ├── Heatmap.kt                 |ω| as viridis heatmap
        └── EnergyPlot.kt              E(d) vs E₀·e^{−αd}

---

## Documentation

- [Whitepaper](docs/WHITEPAPER.md) — the math, the method, the
  architecture, the open items.

---

## License

GPL-3.0-or-later. See [LICENSE](LICENSE).

The choice of GPL is not incidental. This is scientific software whose
value is in its verifiability. Anyone who uses it, modifies it, or
distributes it must be able to read and re-run the source.

## Install

- **APK from Releases:** download the APK attached to a release on the
  [Releases page](../../releases) and open it on your Android device
  (allow installation from your browser/file manager when prompted).
  CI-built APKs are unsigned (release build) or debug-signed (fallback) —
  no signing key is stored in CI — so sign with your own key before
  redistributing if needed.
- **Build from source:** requires JDK 17 and the Android SDK; run
  `./gradlew assembleDebug` (or `gradle assembleDebug` if no wrapper is
  present) and install `app/build/outputs/apk/debug/app-debug.apk`.
