package com.simoesctt.cttnssolver.problem

import com.simoesctt.cttnssolver.fft.Fft3D
import com.simoesctt.cttnssolver.math.KotlinNum
import java.util.Random
import kotlin.math.PI

object InitialFieldBuilder {

    fun randomSeed(n: Int, seed: Long): Pair<Array<DoubleArray>, Array<DoubleArray>> {
        val n3 = n * n * n
        val rng = Random(seed)
        val re = Array(3) { DoubleArray(n3) }
        val im = Array(3) { DoubleArray(n3) }
        for (c in 0 until 3) for (i in 0 until n3) {
            re[c][i] = boxMuller(rng)
            im[c][i] = boxMuller(rng)
        }
        return Pair(re, im)
    }

    /** From a user-typed velocity formula. */
    fun fromFormula(
        n: Int,
        uxExpr: String,
        uyExpr: String,
        uzExpr: String,
    ): Pair<Array<DoubleArray>, Array<DoubleArray>> {
        val ux = Formula.parse(uxExpr)
        val uy = Formula.parse(uyExpr)
        val uz = Formula.parse(uzExpr)
        val n3 = n * n * n
        val u = Array(3) { DoubleArray(n3) }
        val h = 2.0 * PI / n
        for (i in 0 until n) for (j in 0 until n) for (k in 0 until n) {
            val x = i * h; val y = j * h; val z = k * h
            val idx = (i * n + j) * n + k
            u[0][idx] = ux.eval(x, y, z)
            u[1][idx] = uy.eval(x, y, z)
            u[2][idx] = uz.eval(x, y, z)
        }
        return fromVelocity(n, u)
    }

    fun fromVelocity(n: Int, u: Array<DoubleArray>): Pair<Array<DoubleArray>, Array<DoubleArray>> {
        val n3 = n * n * n
        val fft = Fft3D(n)
        val uRe = Array(3) { DoubleArray(n3) }
        val uIm = Array(3) { DoubleArray(n3) }
        val zeroIm = DoubleArray(n3)
        val kAxis = KotlinNum.fftFreq(n)
        for (c in 0 until 3) fft.forward(u[c], zeroIm, uRe[c], uIm[c])

        val wRe = Array(3) { DoubleArray(n3) }
        val wIm = Array(3) { DoubleArray(n3) }
        for (i in 0 until n) for (j in 0 until n) for (k in 0 until n) {
            val idx = (i * n + j) * n + k
            val kx = kAxis[i]; val ky = kAxis[j]; val kz = kAxis[k]
            val cxRe = ky * uRe[2][idx] - kz * uRe[1][idx]
            val cxIm = ky * uIm[2][idx] - kz * uIm[1][idx]
            val cyRe = kz * uRe[0][idx] - kx * uRe[2][idx]
            val cyIm = kz * uIm[0][idx] - kx * uIm[2][idx]
            val czRe = kx * uRe[1][idx] - ky * uRe[0][idx]
            val czIm = kx * uIm[1][idx] - ky * uIm[0][idx]
            wRe[0][idx] = -cxIm; wIm[0][idx] = cxRe
            wRe[1][idx] = -cyIm; wIm[1][idx] = cyRe
            wRe[2][idx] = -czIm; wIm[2][idx] = czRe
        }
        return Pair(wRe, wIm)
    }

    fun fromFourierModes(
        n: Int,
        modes: List<FourierMode>,
    ): Pair<Array<DoubleArray>, Array<DoubleArray>> {
        val n3 = n * n * n
        val re = Array(3) { DoubleArray(n3) }
        val im = Array(3) { DoubleArray(n3) }
        val half = (n + 1) / 2
        fun indexOf(freq: Int): Int {
            val f = ((freq % n) + n) % n
            return if (f >= half) f - n + n else f
        }
        for (m in modes) {
            val i = indexOf(m.kx); val j = indexOf(m.ky); val k = indexOf(m.kz)
            val idx = (i * n + j) * n + k
            val cr = m.amplitude * Math.cos(m.phase)
            val ci = m.amplitude * Math.sin(m.phase)
            for (c in 0 until 3) { re[c][idx] += cr; im[c][idx] += ci }
        }
        return Pair(re, im)
    }

    private fun boxMuller(rng: Random): Double {
        var u1 = rng.nextDouble()
        while (u1 == 0.0) u1 = rng.nextDouble()
        val u2 = rng.nextDouble()
        return Math.sqrt(-2.0 * Math.log(u1)) * Math.cos(2.0 * Math.PI * u2)
    }
}
