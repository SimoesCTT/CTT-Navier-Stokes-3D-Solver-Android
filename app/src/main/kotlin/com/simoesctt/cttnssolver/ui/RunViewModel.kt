package com.simoesctt.cttnssolver.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.simoesctt.cttnssolver.export.RunExporter
import com.simoesctt.cttnssolver.problem.InitialCondition
import com.simoesctt.cttnssolver.problem.InitialFieldBuilder
import com.simoesctt.cttnssolver.problem.PresetFlow
import com.simoesctt.cttnssolver.problem.Presets
import com.simoesctt.cttnssolver.problem.ProblemSpec
import com.simoesctt.cttnssolver.solver.CttNavierStokesSolver
import com.simoesctt.cttnssolver.solver.LayerResult
import com.simoesctt.cttnssolver.solver.LayerSlice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RunState(
    val running: Boolean = false,
    val results: List<LayerResult> = emptyList(),
    val slices: List<LayerSlice> = emptyList(),
    val scrubIndex: Int = -1,
    val lastProblem: String = "",
    val res: Int = 16,
    val layers: Int = 32,
    val stepsPerLayer: Int = 1,
    val alpha: Double = 0.0302,
    val dd: Double = 1.0,
)

class RunViewModel : ViewModel() {

    private val _state = MutableStateFlow(RunState())
    val state: StateFlow<RunState> = _state.asStateFlow()

    private var solver: CttNavierStokesSolver? = null
    private var lastSpec: ProblemSpec? = null

    fun runProblem(spec: ProblemSpec) {
        if (_state.value.running) return
        lastSpec = spec
        val cfg = _state.value
        val label = spec.label.ifEmpty { describe(spec) }
        _state.value = cfg.copy(
            running = true, results = emptyList(),
            slices = emptyList(), scrubIndex = -1, lastProblem = label,
        )

        viewModelScope.launch {
            try {
                val s = withContext(Dispatchers.Default) {
                    val solver = CttNavierStokesSolver(
                        res = cfg.res, alpha = cfg.alpha,
                        layers = cfg.layers, dd = cfg.dd, seed = 1L,
                    )
                    val (re, im) = buildInitialField(spec, cfg.res)
                    solver.setInitialField(re, im)
                    solver
                }
                solver = s
                val collected = ArrayList<LayerResult>(cfg.layers)
                withContext(Dispatchers.Default) {
                    s.solve(cfg.stepsPerLayer) { lr ->
                        collected.add(lr)
                        val slice = s.layerSlices.lastOrNull()
                        viewModelScope.launch {
                            _state.value = _state.value.copy(
                                results = collected.toList(),
                                slices = if (slice != null)
                                    _state.value.slices + slice
                                else _state.value.slices,
                                scrubIndex = collected.lastIndex,
                            )
                        }
                    }
                }
                _state.value = _state.value.copy(running = false)
                solver = null
            } catch (e: Exception) {
                _state.value = _state.value.copy(running = false)
                solver = null
                throw e
            }
        }
    }

    fun cancel() { solver?.cancel() }

    fun scrubTo(i: Int) {
        _state.value = _state.value.copy(
            scrubIndex = i.coerceIn(-1, _state.value.slices.lastIndex)
        )
    }

    fun buildReport(): RunExporter.RunReport? {
        val st = _state.value
        if (st.results.isEmpty()) return null
        return RunExporter.RunReport(
            problemLabel = st.lastProblem,
            res = st.res,
            layers = st.layers,
            alpha = st.alpha,
            dd = st.dd,
            stepsPerLayer = st.stepsPerLayer,
            results = st.results,
            slices = st.slices,
        )
    }

    override fun onCleared() {
        solver?.cancel()
        super.onCleared()
    }

    private fun buildInitialField(
        spec: ProblemSpec,
        n: Int,
    ): Pair<Array<DoubleArray>, Array<DoubleArray>> = when (val ic = spec.initial) {
        is InitialCondition.RandomSeed -> InitialFieldBuilder.randomSeed(n, ic.seed)
        is InitialCondition.Preset -> {
            if (ic.preset == PresetFlow.RANDOM) InitialFieldBuilder.randomSeed(n, 1L)
            else {
                val u = Presets.velocityFor(ic.preset, n)
                if (u == null) InitialFieldBuilder.randomSeed(n, 1L)
                else InitialFieldBuilder.fromVelocity(n, u)
            }
        }
        is InitialCondition.FourierModes ->
            InitialFieldBuilder.fromFourierModes(n, ic.modes)
        is InitialCondition.VelocityFormula ->
            InitialFieldBuilder.fromFormula(n, ic.ux, ic.uy, ic.uz)
        is InitialCondition.FromFile ->
            InitialFieldBuilder.randomSeed(n, 1L)
    }

    private fun describe(spec: ProblemSpec): String = when (val ic = spec.initial) {
        is InitialCondition.RandomSeed -> "random seed ${ic.seed}"
        is InitialCondition.Preset -> ic.preset.displayName
        is InitialCondition.FourierModes -> "${ic.modes.size} Fourier modes"
        is InitialCondition.VelocityFormula -> "formula"
        is InitialCondition.FromFile -> "file ${ic.path}"
    }
}
