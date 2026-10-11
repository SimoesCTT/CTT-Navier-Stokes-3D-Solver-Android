package com.simoesctt.cttnssolver.solver

import org.junit.Assert.assertTrue
import org.junit.Test

class CttSolverTest {
    @Test fun energyDecaysMonotonically() {
        val solver = CttNavierStokesSolver(
            res = 16, alpha = 0.0302, layers = 5, dd = 1.0, seed = 1L,
        )
        val results = solver.solve(stepsPerLayer = 1)
        val energy = results.map { it.energy }
        for (i in 1 until energy.size) {
            assertTrue(
                "E[$i]=${energy[i]} > E[${i - 1}]=${energy[i - 1]}",
                energy[i] <= energy[i - 1] + 1e-14,
            )
        }
    }
}
