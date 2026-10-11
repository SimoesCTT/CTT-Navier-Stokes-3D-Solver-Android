package com.simoesctt.cttnssolver.fft

/**
 * 3D FFT on N×N×N complex fields.
 * Flat index ((i*N + j)*N + k), interleaved (re, im).
 *
 * Scratch buffers are preallocated in the constructor and reused across
 * calls, so a steady-state forward/inverse pair allocates nothing.
 * Not thread-safe: one Fft3D instance per solver thread.
 */
class Fft3D(val n: Int) {

    init { require(n > 0 && (n and (n - 1)) == 0) { "N must be a power of two" } }

    private val n3 = n * n * n
    private val work = DoubleArray(2 * n3)
    private val line = DoubleArray(2 * n)

    fun forward(re: DoubleArray, im: DoubleArray, outRe: DoubleArray, outIm: DoubleArray) =
        transform(re, im, outRe, outIm, inverse = false)

    fun inverse(re: DoubleArray, im: DoubleArray, outRe: DoubleArray, outIm: DoubleArray) =
        transform(re, im, outRe, outIm, inverse = true)

    private fun transform(
        inRe: DoubleArray, inIm: DoubleArray,
        outRe: DoubleArray, outIm: DoubleArray,
        inverse: Boolean
    ) {
        require(inRe.size == n3 && inIm.size == n3)
        require(outRe.size == n3 && outIm.size == n3)

        for (i in 0 until n3) {
            work[2 * i]     = inRe[i]
            work[2 * i + 1] = inIm[i]
        }

        val pass: (DoubleArray, Int) -> Unit =
            if (inverse) Fft1D::inverse else Fft1D::forward

        // axis k (stride 1)
        for (i in 0 until n) for (j in 0 until n) {
            val base = ((i * n + j) * n) * 2
            System.arraycopy(work, base, line, 0, 2 * n)
            pass(line, n)
            System.arraycopy(line, 0, work, base, 2 * n)
        }

        // axis j (stride N)
        for (i in 0 until n) for (k in 0 until n) {
            for (j in 0 until n) {
                val idx = ((i * n + j) * n + k) * 2
                line[2 * j]     = work[idx]
                line[2 * j + 1] = work[idx + 1]
            }
            pass(line, n)
            for (j in 0 until n) {
                val idx = ((i * n + j) * n + k) * 2
                work[idx]     = line[2 * j]
                work[idx + 1] = line[2 * j + 1]
            }
        }

        // axis i (stride N²)
        for (j in 0 until n) for (k in 0 until n) {
            for (i in 0 until n) {
                val idx = ((i * n + j) * n + k) * 2
                line[2 * i]     = work[idx]
                line[2 * i + 1] = work[idx + 1]
            }
            pass(line, n)
            for (i in 0 until n) {
                val idx = ((i * n + j) * n + k) * 2
                work[idx]     = line[2 * i]
                work[idx + 1] = line[2 * i + 1]
            }
        }

        for (i in 0 until n3) {
            outRe[i] = work[2 * i]
            outIm[i] = work[2 * i + 1]
        }
    }
}
