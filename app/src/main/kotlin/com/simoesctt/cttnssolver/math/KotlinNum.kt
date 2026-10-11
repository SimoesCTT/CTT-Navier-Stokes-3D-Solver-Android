package com.simoesctt.cttnssolver.math

object KotlinNum {

    /** np.fft.fftfreq(n) * 2π */
    fun fftFreq(n: Int): DoubleArray {
        val out = DoubleArray(n)
        val half = (n + 1) / 2
        for (i in 0 until half) out[i] = i.toDouble() / n
        for (i in half until n) out[i] = (i - n).toDouble() / n
        for (i in 0 until n) out[i] *= 2.0 * Math.PI
        return out
    }

    /** Raw fftfreq in cycles-per-sample (no 2π), for the dealias mask. */
    fun fftFreqRaw(n: Int): DoubleArray {
        val out = DoubleArray(n)
        val half = (n + 1) / 2
        for (i in 0 until half) out[i] = i.toDouble() / n
        for (i in half until n) out[i] = (i - n).toDouble() / n
        return out
    }

    /**
     * np.gradient of f[N,N,N] with unit spacing, returning [d/dx, d/dy, d/dz].
     * Central differences inside, one-sided at boundaries.
     */
    fun gradient3D(f: DoubleArray, n: Int): Array<DoubleArray> {
        val gx = DoubleArray(n * n * n)
        val gy = DoubleArray(n * n * n)
        val gz = DoubleArray(n * n * n)
        fun idx(i: Int, j: Int, k: Int) = (i * n + j) * n + k

        for (i in 0 until n) for (j in 0 until n) for (k in 0 until n) {
            gx[idx(i, j, k)] = when (i) {
                0 -> f[idx(1, j, k)] - f[idx(0, j, k)]
                n - 1 -> f[idx(n - 1, j, k)] - f[idx(n - 2, j, k)]
                else -> 0.5 * (f[idx(i + 1, j, k)] - f[idx(i - 1, j, k)])
            }
            gy[idx(i, j, k)] = when (j) {
                0 -> f[idx(i, 1, k)] - f[idx(i, 0, k)]
                n - 1 -> f[idx(i, n - 1, k)] - f[idx(i, n - 2, k)]
                else -> 0.5 * (f[idx(i, j + 1, k)] - f[idx(i, j - 1, k)])
            }
            gz[idx(i, j, k)] = when (k) {
                0 -> f[idx(i, j, 1)] - f[idx(i, j, 0)]
                n - 1 -> f[idx(i, j, n - 1)] - f[idx(i, j, n - 2)]
                else -> 0.5 * (f[idx(i, j, k + 1)] - f[idx(i, j, k - 1)])
            }
        }
        return arrayOf(gx, gy, gz)
    }
}
