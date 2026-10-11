package com.simoesctt.cttnssolver.fft

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Random

class Fft3DTest {
    @Test fun roundTrip3D() {
        val n = 8
        val n3 = n * n * n
        val re = DoubleArray(n3); val im = DoubleArray(n3)
        val rnd = Random(42)
        for (i in 0 until n3) { re[i] = rnd.nextDouble() - 0.5; im[i] = rnd.nextDouble() - 0.5 }
        val fRe = DoubleArray(n3); val fIm = DoubleArray(n3)
        val gRe = DoubleArray(n3); val gIm = DoubleArray(n3)
        val fft = Fft3D(n)
        fft.forward(re, im, fRe, fIm)
        fft.inverse(fRe, fIm, gRe, gIm)
        for (i in 0 until n3) {
            assertEquals(re[i], gRe[i], 1e-10)
            assertEquals(im[i], gIm[i], 1e-10)
        }
    }
}
