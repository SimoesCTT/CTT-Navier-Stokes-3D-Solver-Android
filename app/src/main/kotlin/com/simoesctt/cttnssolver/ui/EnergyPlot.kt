package com.simoesctt.cttnssolver.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.simoesctt.cttnssolver.solver.LayerResult

@Composable
fun EnergyPlot(results: List<LayerResult>, alpha: Double) {
    val e0 = results.first().energy
    val energies = results.map { it.energy }
    val theory = results.indices.map { e0 * Math.exp(-alpha * it) }
    val allVals = energies + theory
    val lo = allVals.min().coerceAtLeast(1e-30)
    val hi = allVals.max()

    Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
        val w = size.width
        val h = size.height
        val nPts = results.size
        if (nPts < 2) return@Canvas

        fun x(i: Int) = w * i / (nPts - 1).toFloat()
        fun y(v: Double): Float {
            val t = (v - lo) / (hi - lo)
            return (h - h * t.toFloat())
        }

        val measured = Path().apply {
            moveTo(x(0), y(energies[0]))
            for (i in 1 until nPts) lineTo(x(i), y(energies[i]))
        }
        val theoryPath = Path().apply {
            moveTo(x(0), y(theory[0]))
            for (i in 1 until nPts) lineTo(x(i), y(theory[i]))
        }

        drawPath(measured, Color(0xFF1565C0), style = Stroke(width = 3f))
        drawPath(theoryPath, Color(0xFFC62828), style = Stroke(width = 2f))
        drawLine(Color.Gray, Offset(0f, h), Offset(w, h), strokeWidth = 1f)
    }

    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("— measured", color = Color(0xFF1565C0))
        Text("— E₀·e^(−αd)", color = Color(0xFFC62828))
    }
}
