package com.simoesctt.cttnssolver.problem

data class ProblemSpec(
    val initial: InitialCondition,
    val label: String = "",
)

sealed class InitialCondition {
    data class RandomSeed(val seed: Long) : InitialCondition()
    data class Preset(val preset: PresetFlow) : InitialCondition()
    data class FourierModes(val modes: List<FourierMode>) : InitialCondition()
    data class VelocityFormula(
        val ux: String,
        val uy: String,
        val uz: String,
    ) : InitialCondition()
    data class FromFile(val path: String) : InitialCondition()
}

enum class PresetFlow(val displayName: String) {
    TAYLOR_GREEN("Taylor-Green vortex"),
    SHEAR_LAYER("Shear layer"),
    VORTEX_PAIR("Vortex pair"),
    ABC_FLOW("ABC flow"),
    RANDOM("Random (seeded)"),
}

data class FourierMode(
    val kx: Int,
    val ky: Int,
    val kz: Int,
    val amplitude: Double,
    val phase: Double,
)
