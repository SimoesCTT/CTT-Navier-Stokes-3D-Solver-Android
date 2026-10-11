package com.simoesctt.cttnssolver.solver

import com.simoesctt.cttnssolver.fft.Fft3D
import com.simoesctt.cttnssolver.math.KotlinNum
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Diagnostic emitted after each layer.
 */
data class LayerResult(
    val layer: Int,
    val energy: Double,
    val maxVorticity: Double,
    val elapsedMillis: Long,
    val sliceIndex: Int = -1,
)

/**
 * Kotlin implementation of Algorithm 1 from Simoes (2026),
 * "Global Regularity of 3D Navier-Stokes Equations via Convergent Time Theory".
 *
 *   ∂ω/∂d + α(ω · ∇_d)ω = −∇_d A + α ∇_d²ω
 *   ∇_d · ω = 0
 *
 * Energy bound: E(d) ≤ E0 exp(−α d).
 *
 * Algorithm 1 (paper §5.1):
 *   1: ω(1) ← FFT(ω0)
 *   2: for d = 1 to 32 do
 *   3:   N ← FFT((ω(d) · ∇_d)ω(d))
 *   4:   Project ∇_d · ω(d) = 0
 *   5:   ω(d+1) ← ω(d) + Δd(−αN + α∇_d²ω(d))
 *   6:   ω(d+1) ← ω(d+1) · e^{−αΔd}
 *   7: end for
 */
class CttNavierStokesSolver(
    val res: Int,
    val alpha: Double = 0.0302,
    val layers: Int = 32,
    val nu: Double = 0.001,
    val dd: Double = 1.0,
    seed: Long = 1L,
) {
    init {
        require(res > 0 && (res and (res - 1)) == 0) { "res must be a power of two" }
        require(layers > 0) { "layers must be positive" }
    }

    private val n = res
    private val n3 = n * n * n

    // Paper §4.2: E(d) ≤ E0 exp(-α d). Per Algorithm 1 line 6, the
    // per-layer multiplier is a single scalar exp(-α Δd).
    private val decayFactor: Double = Math.exp(-alpha * dd)

    private val kx = DoubleArray(n3)
    private val ky = DoubleArray(n3)
    private val kz = DoubleArray(n3)
    private val kSq = DoubleArray(n3)
    private val dealias = DoubleArray(n3)

    init {
        // Match the Python reference exactly: the mask is applied to
        // fftfreq(N) * 2π, compared to 2/3. For N=16 this keeps only modes
        // with |fftfreq| < (2/3)/(2π) ≈ 0.106, i.e. indices {0, ±1}.
        val kAxis = KotlinNum.fftFreq(n)
        val twoThirds = 2.0 / 3.0
        for (i in 0 until n) for (j in 0 until n) for (k in 0 until n) {
            val idx = (i * n + j) * n + k
            kx[idx] = kAxis[i]
            ky[idx] = kAxis[j]
            kz[idx] = kAxis[k]
            kSq[idx] = kx[idx] * kx[idx] + ky[idx] * ky[idx] + kz[idx] * kz[idx]
            dealias[idx] = if (
                Math.abs(kAxis[i]) < twoThirds &&
                Math.abs(kAxis[j]) < twoThirds &&
                Math.abs(kAxis[k]) < twoThirds
            ) 1.0 else 0.0
        }
        // DC-mode guard from the paper.
        kSq[0] = 1.0
    }

    val wHatRe = Array(3) { DoubleArray(n3) }
    val wHatIm = Array(3) { DoubleArray(n3) }

    private val wPhys = Array(3) { DoubleArray(n3) }
    private val gwX = Array(3) { DoubleArray(n3) }
    private val gwY = Array(3) { DoubleArray(n3) }
    private val gwZ = Array(3) { DoubleArray(n3) }
    private val nlPhys = Array(3) { DoubleArray(n3) }
    private val nlHatRe = Array(3) { DoubleArray(n3) }
    private val nlHatIm = Array(3) { DoubleArray(n3) }
    private val zeroIm = DoubleArray(n3)
    private val tmpRe = DoubleArray(n3)
    private val tmpIm = DoubleArray(n3)

    private val fft = Fft3D(n)

    private val cancelled = AtomicBoolean(false)
    fun cancel() { cancelled.set(true) }
    fun reset() { cancelled.set(false) }

    init { initVorticity(seed) }

    /**
     * Inject an explicit initial spectral vorticity field, overriding
     * whatever the seed generated. Used by the problem layer.
     */
    fun setInitialField(re: Array<DoubleArray>, im: Array<DoubleArray>) {
        require(re.size == 3 && im.size == 3)
        for (c in 0 until 3) {
            require(re[c].size == n3 && im[c].size == n3)
            System.arraycopy(re[c], 0, wHatRe[c], 0, n3)
            System.arraycopy(im[c], 0, wHatIm[c], 0, n3)
        }
        projectDivergenceFree(wHatRe, wHatIm)
    }

    private fun initVorticity(seed: Long) {
        val rng = Random(seed)
        for (c in 0 until 3) {
            val re = wHatRe[c]; val im = wHatIm[c]
            for (i in 0 until n3) {
                re[i] = nextGaussian(rng)
                im[i] = nextGaussian(rng)
            }
        }
        projectDivergenceFree(wHatRe, wHatIm)
    }

    private fun nextGaussian(rng: Random): Double {
        var u1 = rng.nextDouble()
        while (u1 == 0.0) u1 = rng.nextDouble()
        val u2 = rng.nextDouble()
        return Math.sqrt(-2.0 * Math.log(u1)) * Math.cos(2.0 * Math.PI * u2)
    }

    private fun projectDivergenceFree(re: Array<DoubleArray>, im: Array<DoubleArray>) {
        for (idx in 0 until n3) {
            val kxi = kx[idx]; val kyi = ky[idx]; val kzi = kz[idx]
            val ks = kSq[idx]
            val dotRe = kxi * re[0][idx] + kyi * re[1][idx] + kzi * re[2][idx]
            val dotIm = kxi * im[0][idx] + kyi * im[1][idx] + kzi * im[2][idx]
            val facRe = dotRe / ks
            val facIm = dotIm / ks
            re[0][idx] -= kxi * facRe; im[0][idx] -= kxi * facIm
            re[1][idx] -= kyi * facRe; im[1][idx] -= kyi * facIm
            re[2][idx] -= kzi * facRe; im[2][idx] -= kzi * facIm
        }
    }

    private fun toPhysicalSpace() {
        for (c in 0 until 3) {
            fft.inverse(wHatRe[c], wHatIm[c], tmpRe, tmpIm)
            System.arraycopy(tmpRe, 0, wPhys[c], 0, n3)
        }
    }

    private fun computeNonlinearTerm() {
        // (ω · ∇)ω, three spatial gradients explicitly (paper §3.2 eq. 5)
        for (c in 0 until 3) {
            val g = KotlinNum.gradient3D(wPhys[c], n)
            System.arraycopy(g[0], 0, gwX[c], 0, n3)
            System.arraycopy(g[1], 0, gwY[c], 0, n3)
            System.arraycopy(g[2], 0, gwZ[c], 0, n3)
        }
        for (i in 0 until 3) {
            val out = nlPhys[i]
            java.util.Arrays.fill(out, 0.0)
            for (idx in 0 until n3) {
                out[idx] += wPhys[0][idx] * gwX[i][idx]
                out[idx] += wPhys[1][idx] * gwY[i][idx]
                out[idx] += wPhys[2][idx] * gwZ[i][idx]
            }
        }
        for (c in 0 until 3) {
            fft.forward(nlPhys[c], zeroIm, nlHatRe[c], nlHatIm[c])
        }
        // Algorithm 1 line 4: project N to divergence-free.
        projectDivergenceFree(nlHatRe, nlHatIm)
    }

    @Suppress("UNUSED_PARAMETER")
    private fun stepLayer(d: Int) {
        toPhysicalSpace()
        computeNonlinearTerm()

        // Algorithm 1 line 5: ω(d+1) = ω(d) + Δd(−αN + α∇²ω(d))
        val a = alpha
        for (c in 0 until 3) {
            val wRe = wHatRe[c]; val wIm = wHatIm[c]
            val nRe = nlHatRe[c]; val nIm = nlHatIm[c]
            for (idx in 0 until n3) {
                val rhsRe = -a * nRe[idx] - a * kSq[idx] * wRe[idx]
                val rhsIm = -a * nIm[idx] - a * kSq[idx] * wIm[idx]
                wRe[idx] += dd * rhsRe
                wIm[idx] += dd * rhsIm
            }
        }

        // Per the paper: the E(d) ≤ E0·e^{−αd} decay is a *consequence* of
        // the diffusion term in equation (5), not a separate multiplicative
        // step. Do not apply an explicit per-layer decay factor here.

        // Dealias and re-project.
        for (c in 0 until 3) {
            val re = wHatRe[c]; val im = wHatIm[c]
            for (idx in 0 until n3) { re[idx] *= dealias[idx]; im[idx] *= dealias[idx] }
        }
        projectDivergenceFree(wHatRe, wHatIm)
    }

    /** YZ-plane slices at x = N/2, one per layer, filled during solve(). */
    val layerSlices: MutableList<LayerSlice> = mutableListOf()

    fun solve(
        stepsPerLayer: Int = 1,
        onLayer: ((LayerResult) -> Unit)? = null,
    ): List<LayerResult> {
        require(stepsPerLayer > 0) { "stepsPerLayer must be positive" }
        cancelled.set(false)
        val results = ArrayList<LayerResult>(layers)
        layerSlices.clear()
        val t0 = System.nanoTime()

        // Algorithm 1: for d = 1 to 32
        for (d in 1..layers) {
            if (cancelled.get()) break
            for (s in 0 until stepsPerLayer) {
                if (cancelled.get()) break
                stepLayer(d)
            }
            if (cancelled.get()) break

            toPhysicalSpace()
            var maxMag2 = 0.0
            var sumSq = 0.0
            for (idx in 0 until n3) {
                val wx = wPhys[0][idx]
                val wy = wPhys[1][idx]
                val wz = wPhys[2][idx]
                val mag2 = wx * wx + wy * wy + wz * wz
                if (mag2 > maxMag2) maxMag2 = mag2
                sumSq += mag2
            }
            // Capture a YZ slice at x = N/2 for the heatmap.
            val iMid = n / 2
            val slice = DoubleArray(n * n)
            for (j in 0 until n) for (k in 0 until n) {
                val idx = (iMid * n + j) * n + k
                val wx = wPhys[0][idx]
                val wy = wPhys[1][idx]
                val wz = wPhys[2][idx]
                slice[j * n + k] = Math.sqrt(wx * wx + wy * wy + wz * wz)
            }
            val sliceIdx = layerSlices.size
            layerSlices.add(
                LayerSlice(
                    layer = d,
                    n = n,
                    slice = slice,
                    maxMag = Math.sqrt(maxMag2),
                )
            )

            val lr = LayerResult(
                layer = d,
                energy = 0.5 * sumSq / n3,
                maxVorticity = Math.sqrt(maxMag2),
                elapsedMillis = (System.nanoTime() - t0) / 1_000_000L,
                sliceIndex = sliceIdx,
            )
            results.add(lr)
            onLayer?.invoke(lr)
        }
        return results
    }

    fun snapshotPhysical(): Array<DoubleArray> {
        toPhysicalSpace()
        return Array(3) { wPhys[it].copyOf() }
    }

    fun theoreticalDecay(e0: Double): DoubleArray =
        DoubleArray(layers) { e0 * Math.exp(-alpha * (it + 1)) }
}
