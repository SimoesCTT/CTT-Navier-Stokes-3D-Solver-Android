package com.simoesctt.cttnssolver.fft

import org.junit.Assert.assertEquals
import org.junit.Test

class Fft1DTest {
    @Test fun roundTrip() {
        val n = 16
        val orig = DoubleArray(n) { Math.sin(it * 0.3) + 0.5 * Math.cos(it * 0.7) }
        val buf = DoubleArray(2 * n)
        for (i in 0 until n) { buf[2 * i] = orig[i]; buf[2 * i + 1] = 0.0 }
        Fft1D.forward(buf, n)
        Fft1D.inverse(buf, n)
        for (i in 0 until n) {
            assertEquals(orig[i], buf[2 * i], 1e-10)
            assertEquals(0.0, buf[2 * i + 1], 1e-10)
        }
    }
}
