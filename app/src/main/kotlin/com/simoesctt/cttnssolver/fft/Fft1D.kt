package com.simoesctt.cttnssolver.fft

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * In-place radix-2 iterative Cooley-Tukey FFT.
 * Interleaved complex buffer: re[k] = buf[2k], im[k] = buf[2k+1].
 *
 * Twiddle tables are cached per (n, sign) so repeated transforms of the
 * same size do zero trig work after the first call.
 */
object Fft1D {

    private class Twiddles(val re: DoubleArray, val im: DoubleArray, val n: Int)

    private val fwdCache = HashMap<Int, Twiddles>()
    private val invCache = HashMap<Int, Twiddles>()

    fun forward(buf: DoubleArray, n: Int) = transform(buf, n, inverse = false)
    fun inverse(buf: DoubleArray, n: Int) = transform(buf, n, inverse = true)

    private fun twiddles(n: Int, inverse: Boolean): Twiddles {
        val cache = if (inverse) invCache else fwdCache
        cache[n]?.let { return it }
        // Precompute e^{sign * i 2π k / n} for k in 0..n/2-1.
        val half = n / 2
        val re = DoubleArray(half)
        val im = DoubleArray(half)
        val sign = if (inverse) 1.0 else -1.0
        for (k in 0 until half) {
            val ang = sign * 2.0 * PI * k / n
            re[k] = cos(ang)
            im[k] = sin(ang)
        }
        val t = Twiddles(re, im, n)
        cache[n] = t
        return t
    }

    private fun transform(buf: DoubleArray, n: Int, inverse: Boolean) {
        require(n > 0 && (n and (n - 1)) == 0) { "N must be a power of two, got $n" }
        require(buf.size == 2 * n) { "buffer must be 2N doubles" }

        // Bit-reversal permutation
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j or bit
            if (i < j) {
                val ti = 2 * i; val tj = 2 * j
                val tr = buf[ti]; buf[ti] = buf[tj]; buf[tj] = tr
                val tim = buf[ti + 1]; buf[ti + 1] = buf[tj + 1]; buf[tj + 1] = tim
            }
        }

        val tw = twiddles(n, inverse)

        var len = 2
        while (len <= n) {
            val half = len shr 1
            val step = n / len
            var i = 0
            while (i < n) {
                var twIdx = 0
                for (k in 0 until half) {
                    val wRe = tw.re[twIdx]
                    val wIm = tw.im[twIdx]
                    val a = 2 * (i + k)
                    val b = 2 * (i + k + half)
                    val tRe = wRe * buf[b] - wIm * buf[b + 1]
                    val tIm = wRe * buf[b + 1] + wIm * buf[b]
                    buf[b]     = buf[a]     - tRe
                    buf[b + 1] = buf[a + 1] - tIm
                    buf[a]     += tRe
                    buf[a + 1] += tIm
                    twIdx += step
                }
                i += len
            }
            len = len shl 1
        }

        if (inverse) {
            val inv = 1.0 / n
            for (i in 0 until 2 * n) buf[i] *= inv
        }
    }
}
