#!/usr/bin/env python3
"""
CTT Navier-Stokes Spectral Solver — paper-faithful implementation.
Follows Algorithm 1 from Simoes (2026), "Global Regularity of 3D
Navier-Stokes Equations via Convergent Time Theory".

Usage:
    python3 dump_golden.py --res 16 --layers 32 --steps 1 --seed 1 \
        --out app/src/test/resources/golden_res16_l32_s1_seed1.json
"""
import argparse, json
import numpy as np
from scipy.fft import fftn, ifftn


class CTT_NavierStokes_Solver:
    def __init__(self, res=16, alpha=0.0302, layers=32, nu=0.001, seed=1, dd=1.0):
        self.res = res
        self.alpha = alpha
        self.L = layers
        self.dd = dd              # Δd from Algorithm 1
        self.nu = nu

        # Paper §4.2: E(d) ≤ E0 exp(-α d). The per-layer multiplier is
        # exp(-α Δd); cumulative over d layers is exp(-α Δd d).
        self.decay_factor = np.exp(-alpha * dd)   # single scalar

        k_vals = np.fft.fftfreq(res) * 2 * np.pi
        self.kx, self.ky, self.kz = np.meshgrid(k_vals, k_vals, k_vals, indexing='ij')
        self.k_sq = self.kx**2 + self.ky**2 + self.kz**2
        self.k_sq[0, 0, 0] = 1.0

        self.dealias = (np.abs(self.kx) < 2/3) & (np.abs(self.ky) < 2/3) & (np.abs(self.kz) < 2/3)

        rng = np.random.default_rng(seed)
        w_hat = rng.standard_normal((3, res, res, res)) + \
                1j * rng.standard_normal((3, res, res, res))
        k_dot_w = (self.kx * w_hat[0] + self.ky * w_hat[1] + self.kz * w_hat[2])
        w_hat[0] -= (self.kx / self.k_sq) * k_dot_w
        w_hat[1] -= (self.ky / self.k_sq) * k_dot_w
        w_hat[2] -= (self.kz / self.k_sq) * k_dot_w
        self.w_hat = w_hat

    def compute_nonlinear_term(self, w_phys):
        # (ω · ∇)ω, using the three spatial gradients explicitly.
        # grad_w[i][j] = ∂ w_phys[i] / ∂ x_j,  i=component, j=spatial axis
        gw_x = np.gradient(w_phys, axis=1)
        gw_y = np.gradient(w_phys, axis=2)
        gw_z = np.gradient(w_phys, axis=3)
        nonlinear = np.zeros_like(w_phys)
        for i in range(3):
            nonlinear[i] += w_phys[0] * gw_x[i]
            nonlinear[i] += w_phys[1] * gw_y[i]
            nonlinear[i] += w_phys[2] * gw_z[i]

        nonlinear_hat = fftn(nonlinear, axes=(1, 2, 3))

        # Project to divergence-free (Algorithm 1 line 4)
        k_dot_nl = (self.kx * nonlinear_hat[0] + self.ky * nonlinear_hat[1] + self.kz * nonlinear_hat[2])
        nonlinear_hat[0] -= (self.kx / self.k_sq) * k_dot_nl
        nonlinear_hat[1] -= (self.ky / self.k_sq) * k_dot_nl
        nonlinear_hat[2] -= (self.kz / self.k_sq) * k_dot_nl
        return nonlinear_hat

    def step_layer(self, d):
        # Algorithm 1, line 3
        w_phys = ifftn(self.w_hat, axes=(1, 2, 3)).real
        nl_hat = self.compute_nonlinear_term(w_phys)

        # Algorithm 1, line 5: ω(d+1) ← ω(d) + Δd (−αN + α∇²ω(d))
        rhs_hat = -self.alpha * nl_hat - self.alpha * self.k_sq * self.w_hat
        self.w_hat = self.w_hat + self.dd * rhs_hat

        # Per the paper, the energy decay is a consequence of the
        # diffusion term above. No explicit multiplicative decay.

        # Dealias + solenoidality (implied by line 4 constraint)
        self.w_hat = self.w_hat * self.dealias
        k_dot_w = (self.kx * self.w_hat[0] + self.ky * self.w_hat[1] + self.kz * self.w_hat[2])
        self.w_hat[0] -= (self.kx / self.k_sq) * k_dot_w
        self.w_hat[1] -= (self.ky / self.k_sq) * k_dot_w
        self.w_hat[2] -= (self.kz / self.k_sq) * k_dot_w

    def solve(self, steps_per_layer=1):
        out = []
        for d in range(1, self.L + 1):
            for _ in range(steps_per_layer):
                self.step_layer(d)
            w_phys = ifftn(self.w_hat, axes=(1, 2, 3)).real
            vort_mag = np.sqrt(np.sum(w_phys**2, axis=0))
            E = 0.5 * np.sum(w_phys**2) / self.res**3
            out.append({"layer": d, "energy": float(E),
                        "maxVorticity": float(vort_mag.max())})
        return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--res", type=int, default=16)
    ap.add_argument("--layers", type=int, default=32)
    ap.add_argument("--steps", type=int, default=1)
    ap.add_argument("--seed", type=int, default=1)
    ap.add_argument("--out", required=True)
    args = ap.parse_args()

    solver = CTT_NavierStokes_Solver(
        res=args.res, layers=args.layers, seed=args.seed,
    )
    initial = solver.w_hat.copy()
    results = solver.solve(steps_per_layer=args.steps)
    final = solver.w_hat.copy()

    def dump(c):
        return {"re": c.real.flatten().tolist(), "im": c.imag.flatten().tolist()}

    payload = {
        "res": args.res,
        "layers": args.layers,
        "stepsPerLayer": args.steps,
        "seed": args.seed,
        "alpha": solver.alpha,
        "dd": solver.dd,
        "initial": dump(initial),
        "final": dump(final),
        "results": results,
    }
    with open(args.out, "w") as f:
        json.dump(payload, f)
    print(f"wrote {args.out}: {len(initial.flatten())} complex values per field")


if __name__ == "__main__":
    main()
