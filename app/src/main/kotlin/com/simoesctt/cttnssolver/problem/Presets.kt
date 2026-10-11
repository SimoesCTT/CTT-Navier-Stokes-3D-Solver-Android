package com.simoesctt.cttnssolver.problem

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object Presets {

    fun taylorGreenVelocity(n: Int): Array<DoubleArray> {
        val u = Array(3) { DoubleArray(n * n * n) }
        val h = 2.0 * PI / n
        for (i in 0 until n) for (j in 0 until n) for (k in 0 until n) {
            val x = i * h; val y = j * h; val z = k * h
            val idx = (i * n + j) * n + k
            u[0][idx] =  sin(x) * cos(y) * cos(z)
            u[1][idx] = -cos(x) * sin(y) * cos(z)
            u[2][idx] =  0.0
        }
        return u
    }

    fun shearLayerVelocity(n: Int): Array<DoubleArray> {
        val u = Array(3) { DoubleArray(n * n * n) }
        val h = 2.0 * PI / n
        for (i in 0 until n) for (j in 0 until n) for (k in 0 until n) {
            val x = i * h; val y = j * h; val z = k * h
            val idx = (i * n + j) * n + k
            u[0][idx] = Math.tanh(y - PI)
            u[1][idx] = 0.1 * sin(x) * cos(z)
            u[2][idx] = 0.0
        }
        return u
    }

    fun vortexPairVelocity(n: Int): Array<DoubleArray> {
        val u = Array(3) { DoubleArray(n * n * n) }
        val h = 2.0 * PI / n
        val cx1 = PI * 0.7; val cy1 = PI
        val cx2 = PI * 1.3; val cy2 = PI
        val sigma = 0.5
        val strength = 1.0
        for (i in 0 until n) for (j in 0 until n) for (k in 0 until n) {
            val x = i * h; val y = j * h
            val idx = (i * n + j) * n + k
            fun induced(cx: Double, cy: Double, s: Double): Pair<Double, Double> {
                val dx = x - cx; val dy = y - cy
                val r2 = dx * dx + dy * dy
                val decay = Math.exp(-r2 / (2 * sigma * sigma))
                val g = s * decay
                return Pair(-g * dy / (r2 + 1e-3), g * dx / (r2 + 1e-3))
            }
            val (u1x, u1y) = induced(cx1, cy1, +strength)
            val (u2x, u2y) = induced(cx2, cy2, -strength)
            u[0][idx] = u1x + u2x
            u[1][idx] = u1y + u2y
        }
        return u
    }

    fun abcFlowVelocity(n: Int): Array<DoubleArray> {
        val u = Array(3) { DoubleArray(n * n * n) }
        val h = 2.0 * PI / n
        val A = 1.0; val B = 0.8; val C = 0.6
        for (i in 0 until n) for (j in 0 until n) for (k in 0 until n) {
            val x = i * h; val y = j * h; val z = k * h
            val idx = (i * n + j) * n + k
            u[0][idx] = A * sin(z) + C * cos(y)
            u[1][idx] = B * sin(x) + A * cos(z)
            u[2][idx] = C * sin(y) + B * cos(x)
        }
        return u
    }

    fun velocityFor(preset: PresetFlow, n: Int): Array<DoubleArray>? = when (preset) {
        PresetFlow.TAYLOR_GREEN -> taylorGreenVelocity(n)
        PresetFlow.SHEAR_LAYER  -> shearLayerVelocity(n)
        PresetFlow.VORTEX_PAIR  -> vortexPairVelocity(n)
        PresetFlow.ABC_FLOW     -> abcFlowVelocity(n)
        PresetFlow.RANDOM       -> null
    }
}
