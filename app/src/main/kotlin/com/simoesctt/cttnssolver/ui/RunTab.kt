package com.simoesctt.cttnssolver.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun RunTab(vm: RunViewModel) {
    val state by vm.state.collectAsState()
    val last = state.results.lastOrNull()
    val progress = if (state.layers == 0) 0f
                   else state.results.size.toFloat() / state.layers
    val shownSlice = when {
        state.slices.isEmpty() -> null
        state.scrubIndex in state.slices.indices -> state.slices[state.scrubIndex]
        else -> state.slices.last()
    }
    val maxAcrossAll = remember(state.slices) {
        state.slices.maxOfOrNull { it.maxMag } ?: 0.0
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.lastProblem.isNotEmpty()) {
            Text("Problem: ${state.lastProblem}",
                 style = MaterialTheme.typography.titleMedium)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = state.running, onClick = { vm.cancel() }) {
                Text("Cancel")
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
        )

        if (last != null) {
            Text("Layer ${last.layer} / ${state.layers}")
            Text("Energy E(d) = %.6e".format(last.energy))
            Text("Max |ω|    = %.6e".format(last.maxVorticity))
            Text("Elapsed    = ${last.elapsedMillis} ms")
        } else {
            Text(if (state.running) "Starting…" else "Idle")
        }

        VorticityHeatmap(shownSlice, maxAcrossAll,
            Modifier.fillMaxWidth().height(220.dp))

        if (state.slices.isNotEmpty()) {
            Text("Slice: layer ${shownSlice?.layer ?: -1} " +
                 "(${state.scrubIndex + 1} / ${state.slices.size})")
            Slider(
                value = (state.scrubIndex.coerceAtLeast(0)).toFloat(),
                onValueChange = { vm.scrubTo(it.toInt()) },
                valueRange = 0f..(state.slices.lastIndex.coerceAtLeast(1)).toFloat(),
                steps = (state.slices.size - 2).coerceAtLeast(0),
            )
        }

        if (state.results.size >= 2) {
            EnergyPlot(state.results, state.alpha)
        }
    }
}
