package com.simoesctt.cttnssolver.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.simoesctt.cttnssolver.solver.LayerSlice
import kotlin.math.max
import kotlin.math.min

/**
 * Renders |ω| on the YZ slice as a viridis-like heatmap.
 * Simple 5-stop ramp; no gradients library dependency.
 */
@Composable
fun VorticityHeatmap(slice: LayerSlice?, maxAcrossAll: Double, modifier: Modifier = Modifier) {
    if (slice == null) {
        Box(modifier) { Text("no slice yet") }
        return
    }

    val n = slice.n
    val norm = max(maxAcrossAll, 1e-30)

    Canvas(modifier = modifier) {
        val cell = min(size.width / n, size.height / n)
        val offX = (size.width  - cell * n) / 2f
        val offY = (size.height - cell * n) / 2f

        for (j in 0 until n) {
            for (k in 0 until n) {
                val v = slice.slice[j * n + k] / norm
                drawRect(
                    color = viridis(v.toFloat().coerceIn(0f, 1f)),
                    topLeft = Offset(offX + k * cell, offY + j * cell),
                    size = Size(cell + 0.5f, cell + 0.5f),
                )
            }
        }
    }
}

/** Cheap 5-stop viridis approximation. Input t ∈ [0,1]. */
private fun viridis(t: Float): Color {
    // stops at t = 0.00, 0.25, 0.50, 0.75, 1.00
    val stops = floatArrayOf(0.00f, 0.25f, 0.50f, 0.75f, 1.00f)
    val r = floatArrayOf(0.267f, 0.229f, 0.188f, 0.128f, 0.993f)
    val g = floatArrayOf(0.005f, 0.322f, 0.568f, 0.760f, 0.906f)
    val b = floatArrayOf(0.329f, 0.545f, 0.559f, 0.548f, 0.144f)

    if (t <= stops[0]) return Color(r[0], g[0], b[0])
    if (t >= stops[4]) return Color(r[4], g[4], b[4])
    for (i in 0 until 4) {
        if (t in stops[i]..stops[i + 1]) {
            val f = (t - stops[i]) / (stops[i + 1] - stops[i])
            return Color(
                r[i] + f * (r[i + 1] - r[i]),
                g[i] + f * (g[i + 1] - g[i]),
                b[i] + f * (b[i + 1] - b[i]),
            )
        }
    }
    return Color.Black
}
