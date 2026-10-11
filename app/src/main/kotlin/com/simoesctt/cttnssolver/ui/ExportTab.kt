package com.simoesctt.cttnssolver.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.simoesctt.cttnssolver.export.RunExporter
import kotlin.math.exp

@Composable
fun ExportTab(vm: RunViewModel, onShare: () -> Unit) {
    val state by vm.state.collectAsState()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Export", style = MaterialTheme.typography.headlineSmall)

        if (state.results.isEmpty()) {
            Text("No run yet. Go to Setup and tap Run.")
        } else {
            Button(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
                Text("Share report + CSV")
            }

            Text("Preview (report.txt)", style = MaterialTheme.typography.titleMedium)
            val e0 = state.results.first().energy
            val header = "  d  |         E(d)          |    E0*e^(-αd)         |     max|ω|        |  ms"
            val lines = buildList {
                add(header)
                add("-".repeat(header.length))
                for (lr in state.results) {
                    val th = e0 * exp(-state.alpha * lr.layer)
                    add(String.format("%3d  | %.10e | %.10e | %.10e | %5d",
                        lr.layer, lr.energy, th, lr.maxVorticity, lr.elapsedMillis))
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = lines.joinToString("\n"),
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .padding(8.dp)
                        .horizontalScroll(rememberScrollState()),
                )
            }

            val lastE = state.results.last().energy
            val ratio = if (e0 > 0) lastE / e0 else 0.0
            val theoretical = exp(-state.alpha * state.layers)
            Text("E(L)/E(0)     = %.10e".format(ratio))
            Text("exp(-αL)      = %.10e".format(theoretical))
        }
    }
}
