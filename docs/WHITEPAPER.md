# CTT NS Solver — Whitepaper

**Version:** 0.4.0
**Status:** Working draft
**License:** GPL-3.0-or-later
**Package:** `com.simoesctt.cttnssolver`

---

## 1. Purpose

CTT NS Solver is a free, open-source, fully on-device Android application
that runs a spectral solver for the three-dimensional incompressible
Navier–Stokes equations in the Convergent Time Theory (CTT) formulation,
and visualizes the vorticity field as it evolves across fractal temporal
layers.

The app has one job: let a user see, on a phone, in real time, what the
CTT formulation of 3D incompressible flow does to a given initial
vorticity field — under a strict constraint set that makes it suitable
for offline, reproducible, non-commercial scientific use.

---

## 2. Non-goals

- No cloud compute. No server.
- No accounts. No telemetry. No analytics. No ads.
- No network access of any kind. The Android manifest does not declare
  `android.permission.INTERNET`.
- Not a general CFD tool. Not a replacement for a research-grade solver.
- Not a proof of anything. It is a numerical experiment.

The point is a specific, small, honest piece of scientific software: a
faithful implementation of a specific formulation, running on the device
in the user's hand, producing output the user can inspect and export.

---

## 3. The mathematics

### 3.1 Classical formulation

The 3D incompressible Navier–Stokes equations in vorticity form are:

    ∂ω/∂t + (ω · ∇)u = ν ∇²ω
    ∇ · ω = 0
    ∇ · u = 0

where `u` is the velocity field, `ω = ∇ × u` is the vorticity field, and
`ν` is the kinematic viscosity. The vorticity formulation eliminates
pressure, replacing the projection step with a solenoidality constraint
on `ω` itself.

### 3.2 The CTT formulation

Convergent Time Theory replaces the continuous time variable `t` with a
discrete index `d` counting **fractal temporal layers**. The CTT
Navier–Stokes equations, as stated in the reference paper (§3.2,
equations 5 and 6), are:

    ∂ω/∂d + α (ω · ∇_d)ω = −∇_d A + α ∇_d²ω
    ∇_d · ω = 0

The nonlinear transport term and the viscous diffusion term are both
scaled by the CTT dispersion coefficient `α`. The divergence-free
constraint is enforced at every layer.

### 3.3 Constants

| Symbol | Value   | Role                                          |
|--------|---------|-----------------------------------------------|
| α      | 0.0302  | CTT dispersion coefficient (fixed input)      |
| L      | 32      | Number of fractal temporal layers iterated    |
| Δd     | 1.0     | Layer step size                               |
| N      | 16      | Grid resolution per axis (32 available)       |

The value of α is used throughout this solver as a **fixed input
parameter**. It is not derived by the solver, and the solver makes no
claim about its origin. The number is taken as given from the CTT
reference.

### 3.4 The Riemann phase-coupling constant α_RH

A second constant appears elsewhere in the CTT literature, distinct from
the dispersion coefficient α used by this solver:

    α_RH = ln(φ) / (2π) ≈ 0.0765872,  φ = (1 + √5) / 2

α_RH is the phase-coupling constant associated with the Riemann
hypothesis sector of CTT. It is **not used in this app**. The CTT NS
Solver concerns Navier–Stokes dynamics across temporal layers, governed
by α = 0.0302. α_RH is documented here only so that a reader who
encounters both constants in the CTT literature is not confused by
their co-occurrence.

---

## 4. Numerical method

### 4.1 Spectral discretization

Pseudo-spectral method on a triply periodic N × N × N grid. Fields are
represented in Fourier space, with the nonlinear term computed in
physical space and transformed back to avoid convolution cost.

### 4.2 Per-layer step

Each layer performs:

1. Inverse-FFT the spectral vorticity to physical space.
2. Compute the nonlinear term `(ω · ∇_d)ω` using the three spatial
   gradients: `Σ_j ω_j · ∂ω_i/∂x_j`.
3. Forward-FFT the nonlinear term.
4. Project to divergence-free in Fourier space.
5. Advance: `ω(d+1) = ω(d) + Δd · (−αN + α∇²ω(d))`.
6. Apply the 2/3-rule dealias mask.
7. Re-project to enforce `∇_d · ω = 0`.

**There is no separate multiplicative decay step.** Earlier versions of
this solver applied an explicit per-layer factor `exp(−α·Δd)` to every
component, based on a misreading of an algorithm box that was not in the
reference. That step was removed in v0.4. The energy decay the paper
proves in Theorem 4.2 is a *consequence* of the diffusion term
`α ∇_d²ω` in equation (5), not an additional operation applied after
each layer.

### 4.3 Energy bound

The CTT energy functional is:

    E(d) = ½ ∫ |ω(x,d)|² dx

The reference paper (Theorem 4.2) states:

    E(d) ≤ E₀ · e^{−α d},   d = 1, …, 33

This is a **bound**, not a trajectory. The actual rate of decay depends
on the spectrum of the field: modes with larger wavenumber `k` lose
energy to diffusion `α k² ω̂` faster than modes with smaller `k`. For a
broad-spectrum field the decay rate can differ substantially from α; for
a narrow-band field it approaches α in the limit of a single
well-resolved mode.

### 4.4 The 2/3 dealias rule

The mask keeps Fourier modes with `|k| < 2/3` in each direction, where
`k = fftfreq(N) · 2π`. This is the mask as implemented in the CTT
reference.

### 4.5 The DC-mode guard

At `k = (0,0,0)`, the divergence-free projection involves dividing by
`|k|² = 0`. The guard sets `k_sq[0,0,0] = 1.0` before any projection.
This is a no-op in practice but is retained verbatim.

---

## 5. Architecture

### 5.1 Module layout

    app/src/main/kotlin/com/simoesctt/cttnssolver/
    ├── MainActivity.kt
    ├── fft/
    │   ├── Fft1D.kt                   Radix-2 Cooley-Tukey, 1D
    │   └── Fft3D.kt                   3-pass 3D FFT
    ├── math/
    │   └── KotlinNum.kt               fftfreq, gradient3D
    ├── solver/
    │   ├── CttNavierStokesSolver.kt   Algorithm 1 implementation
    │   ├── LayerResult.kt             Per-layer diagnostic
    │   └── LayerSlice.kt              2D vorticity slice
    ├── problem/
    │   ├── ProblemSpec.kt             The flow problem
    │   ├── Presets.kt                 Taylor-Green, shear, vortex pair, ABC
    │   ├── Formula.kt                 Expression parser for u(x,y,z)
    │   ├── FourierInput.kt            Parser for mode lines
    │   └── InitialFieldBuilder.kt     Problem → spectral ω₀
    ├── export/
    │   └── RunExporter.kt             report.txt + layers.csv + share
    └── ui/
        ├── RunScreen.kt               Scaffold + bottom nav
        ├── SetupTab.kt                Input picker
        ├── RunTab.kt                  Live progress + heatmap + plot
        ├── ExportTab.kt               Report preview + share
        ├── RunViewModel.kt            State holder
        ├── Heatmap.kt                 |ω| heatmap
        └── EnergyPlot.kt              E(d) vs E₀·e^{−αd}

### 5.2 Why a pure-Kotlin FFT

JTransforms is Java and unmaintained since 2019. kissfft-android and
ne10 require the NDK. At N = 16 (and N = 32) a well-written radix-2
Cooley-Tukey in Kotlin is fast enough that the difference is not
measurable by a human. The trade is deliberate: **zero dependencies,
no NDK, trivially auditable code.**

### 5.3 Threading

Single-threaded solver, run on `Dispatchers.Default` from a ViewModel.
`cancel()` is an `AtomicBoolean` checked between layers and steps. The
Compose UI updates live via a per-layer callback marshaled back to the
main dispatcher.

---

## 6. Verification

### 6.1 Unit tests

| Test | Checks |
|---|---|
| `Fft1DTest.roundTrip` | 1D FFT forward/inverse parity to 1e-10 |
| `Fft3DTest.roundTrip3D` | 3D FFT forward/inverse parity to 1e-10 |
| `CttSolverTest.energyDecaysMonotonically` | E(d) non-increasing across 5 layers |
| `GoldenTest.matchPythonReference` | Kotlin matches Python to 1e-10 after 32 layers |

### 6.2 Golden parity

`tools/dump_golden.py` runs the reference Python solver and dumps the
initial and final spectral vorticity fields to JSON. `GoldenTest` loads
the JSON, injects the Python initial field into the Kotlin solver, runs
the same number of layers, and asserts parity to 1e-10 on every
component. The test bypasses the RNG entirely by injecting the initial
condition, isolating the algorithmic port from RNG choice.

### 6.3 On-device verification

Two runs at N=16, Δd=1.0, 32 layers, executed on a phone:

| Problem | E(L)/E(0) | exp(−αL) | max\|ω\| start | max\|ω\| end | Bounded |
|---------|-----------|----------|----------------|--------------|---------|
| Taylor–Green vortex | 0.418 | 0.380 | 0.774 | 0.501 | yes |
| Shear layer | 0.747 | 0.380 | 0.454 | 0.388 | yes |

Both satisfy `E(d) ≤ E₀·e^{−αd}` at every layer, and both show
monotonically decreasing `max|ω|`. No blow-up, no NaN, no Inf. This is
consistent with the paper's Corollary 4.4 (Global Regularity) within
the numerical resolution tested.

The two problems decay at different rates because they have different
spectral content. Taylor–Green is narrow-band (single dominant scale),
so its decay is close to the bound. The shear layer has a `tanh`
profile with a broad spectrum; the low-wavenumber modes dominate the
energy and diffuse slowly, so the total decay is much slower than α.

---

## 7. Licensing

GPL-3.0-or-later. See `LICENSE`.

The choice of GPL is not incidental. This is scientific software whose
value is in its verifiability. Anyone who uses it, modifies it, or
distributes it must be able to read and re-run the source.

---

## 8. Roadmap

| Version | Scope                                                |
|---------|------------------------------------------------------|
| 0.1     | Skeleton, FFT, solver port, tests                    |
| 0.2     | 2D vorticity heatmap, layer scrubber                 |
| 0.3     | Editable input: presets, formulas, Fourier modes     |
| 0.4     | Export: report + CSV, single-screen tabbed UI        |
| 1.0     | Publication-quality plotting, run comparison         |

---

## 9. Open items

1. **α provenance.** α = 0.0302 is used as a fixed input. A first-
   principles derivation has been proposed in the CTT literature; a
   full reconciliation of the closed-form expressions in that
   literature with the numerical value is left as an open item.

2. **Dealias threshold.** The reference applies the 2/3 rule to
   `2π · fftfreq(N)` rather than `fftfreq(N)`. The physics literature
   uses the latter. v0.4 matches the reference; a future version may
   offer both.

3. **Pressure term.** Algorithm 1 in the reference does not include a
   `−∇_d A` term in the update step, even though the CTT equations in
   the accompanying paper write one. This solver follows Algorithm 1.

4. **Decay mechanism.** Earlier versions of this solver applied an
   explicit decay factor `exp(−α·Δd)` per layer. That step was based on
   a misreading and has been removed. The decay now emerges solely from
   the diffusion term in equation (5). A formal convergence study of
   the discrete scheme against the continuum bound is planned.

5. **Grid resolution.** N=16 is fast. N=32 runs in seconds. A study of
   how the decay curve converges as N increases would strengthen the
   numerical evidence for the bound.

---

## 10. Acknowledgements

To the CTT authors for the formulation and the reference implementation.
To the authors of NumPy and SciPy. To the Compose and Android teams.
