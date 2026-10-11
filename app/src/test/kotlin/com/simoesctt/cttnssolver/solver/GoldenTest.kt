package com.simoesctt.cttnssolver.solver

import org.junit.Test
import org.json.JSONObject
import kotlin.math.abs

/**
 * Loads the golden JSON produced by tools/dump_golden.py (paper-faithful
 * Algorithm 1) and verifies the Kotlin solver reproduces it from the same
 * initial spectral field.
 */
class GoldenTest {

    @Test
    fun matchPythonReference() {
        val stream = javaClass.classLoader!!
            .getResourceAsStream("golden_res16_l32_s1_seed1.json")
            ?: error("golden JSON not found on test classpath")
        val text = stream.bufferedReader().use { it.readText() }
        val root = JSONObject(text)

        val res = root.getInt("res")
        val layers = root.getInt("layers")
        val steps = root.getInt("stepsPerLayer")
        val alpha = root.getDouble("alpha")
        val dd = root.getDouble("dd")

        val initial = root.getJSONObject("initial")
        val finalPy = root.getJSONObject("final")

        val solver = CttNavierStokesSolver(
            res = res, alpha = alpha, layers = layers, dd = dd, seed = 0L,
        )
        val n3 = solver.wHatRe[0].size
        val initRe = initial.getJSONArray("re")
        val initIm = initial.getJSONArray("im")
        for (c in 0 until 3) {
            for (i in 0 until n3) {
                solver.wHatRe[c][i] = initRe.getDouble(c * n3 + i)
                solver.wHatIm[c][i] = initIm.getDouble(c * n3 + i)
            }
        }

        solver.solve(stepsPerLayer = steps)

        val pyRe = finalPy.getJSONArray("re")
        val pyIm = finalPy.getJSONArray("im")
        var maxErr = 0.0
        var worstC = -1
        var worstI = -1
        for (c in 0 until 3) {
            for (i in 0 until n3) {
                val dRe = abs(solver.wHatRe[c][i] - pyRe.getDouble(c * n3 + i))
                val dIm = abs(solver.wHatIm[c][i] - pyIm.getDouble(c * n3 + i))
                val m = maxOf(dRe, dIm)
                if (m > maxErr) { maxErr = m; worstC = c; worstI = i }
            }
        }
        if (maxErr > 1e-10) {
            val c = worstC; val i = worstI
            throw AssertionError(
                "maxErr=$maxErr at component=$c index=$i " +
                "(kotlin=(${solver.wHatRe[c][i]},${solver.wHatIm[c][i]}) " +
                "python=(${pyRe.getDouble(c * n3 + i)},${pyIm.getDouble(c * n3 + i)}))"
            )
        }
        println("golden test passed: maxErr=$maxErr")
    }
}
