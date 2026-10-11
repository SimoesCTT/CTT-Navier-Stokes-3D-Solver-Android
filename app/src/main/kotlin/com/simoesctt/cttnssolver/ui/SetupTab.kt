package com.simoesctt.cttnssolver.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.simoesctt.cttnssolver.problem.FourierInput
import com.simoesctt.cttnssolver.problem.InitialCondition
import com.simoesctt.cttnssolver.problem.PresetFlow
import com.simoesctt.cttnssolver.problem.ProblemSpec

private enum class Mode { PRESET, SEED, MODES, FORMULA }

@Composable
fun SetupTab(vm: RunViewModel, running: Boolean) {
    var mode by remember { mutableStateOf(Mode.PRESET) }
    var preset by remember { mutableStateOf(PresetFlow.TAYLOR_GREEN) }
    var seedText by remember { mutableStateOf("1") }
    var modesText by remember { mutableStateOf("# kx ky kz amplitude phase\n1 1 0 1.0 0.0\n1 -1 0 1.0 0.0") }
    var uxText by remember { mutableStateOf("sin(x)*cos(y)*cos(z)") }
    var uyText by remember { mutableStateOf("-cos(x)*sin(y)*cos(z)") }
    var uzText by remember { mutableStateOf("0") }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Flow problem", style = MaterialTheme.typography.headlineSmall)
        Text("α, L, Δd are fixed by the engine. Pick the initial condition.")

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Mode.values().forEachIndexed { i, m ->
                SegmentedButton(
                    selected = mode == m,
                    onClick = { mode = m; error = null },
                    shape = SegmentedButtonDefaults.itemShape(i, Mode.values().size),
                ) { Text(m.name.lowercase()) }
            }
        }

        when (mode) {
            Mode.PRESET -> PresetPicker(preset) { preset = it }
            Mode.SEED -> OutlinedTextField(
                value = seedText,
                onValueChange = { seedText = it.filter { ch -> ch.isDigit() } },
                label = { Text("seed") },
                singleLine = true,
            )
            Mode.MODES -> Column {
                Text("Fourier modes (one per line): kx ky kz amplitude phase")
                OutlinedTextField(
                    value = modesText,
                    onValueChange = { modesText = it },
                    modifier = Modifier.fillMaxWidth().height(180.dp),
                )
            }
            Mode.FORMULA -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Velocity components u = (ux, uy, uz). Variables: x y z pi e.")
                OutlinedTextField(uxText, { uxText = it }, label = { Text("ux") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(uyText, { uyText = it }, label = { Text("uy") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(uzText, { uzText = it }, label = { Text("uz") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
            }
        }

        error?.let {
            Text("Error: $it", color = MaterialTheme.colorScheme.error)
        }

        Button(
            enabled = !running,
            onClick = {
                error = null
                val spec = try {
                    when (mode) {
                        Mode.PRESET -> ProblemSpec(InitialCondition.Preset(preset),
                            preset.displayName)
                        Mode.SEED -> {
                            val s = seedText.toLongOrNull() ?: 1L
                            ProblemSpec(InitialCondition.RandomSeed(s), "random seed $s")
                        }
                        Mode.MODES -> {
                            val pr = FourierInput.parse(modesText)
                            if (pr.errors.isNotEmpty()) error(pr.errors.joinToString("; "))
                            ProblemSpec(InitialCondition.FourierModes(pr.modes),
                                "${pr.modes.size} Fourier modes")
                        }
                        Mode.FORMULA -> ProblemSpec(
                            InitialCondition.VelocityFormula(uxText, uyText, uzText),
                            "formula",
                        )
                    }
                } catch (e: Exception) {
                    error = e.message ?: e.toString()
                    return@Button
                }
                vm.runProblem(spec)
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Run") }
    }
}

@Composable
private fun PresetPicker(selected: PresetFlow, onPick: (PresetFlow) -> Unit) {
    Column {
        PresetFlow.values().forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selected == p, onClick = { onPick(p) })
                Text(p.displayName)
            }
        }
    }
}
