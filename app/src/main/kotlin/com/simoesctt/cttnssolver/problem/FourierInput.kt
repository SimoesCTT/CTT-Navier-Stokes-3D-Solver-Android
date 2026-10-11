package com.simoesctt.cttnssolver.problem

/**
 * Parses user-typed Fourier mode lines:
 *     kx ky kz amplitude phase
 * One mode per line. Blank lines and lines starting with '#' are ignored.
 */
object FourierInput {

    data class ParseResult(
        val modes: List<FourierMode>,
        val errors: List<String>,
    )

    fun parse(text: String): ParseResult {
        val modes = mutableListOf<FourierMode>()
        val errors = mutableListOf<String>()
        text.lines().forEachIndexed { lineno, raw ->
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) return@forEachIndexed
            val parts = line.split(Regex("\\s+"))
            if (parts.size < 5) {
                errors.add("line ${lineno + 1}: expected 5 fields, got ${parts.size}")
                return@forEachIndexed
            }
            val kx = parts[0].toIntOrNull()
            val ky = parts[1].toIntOrNull()
            val kz = parts[2].toIntOrNull()
            val amp = parts[3].toDoubleOrNull()
            val phase = parts[4].toDoubleOrNull()
            if (kx == null || ky == null || kz == null || amp == null || phase == null) {
                errors.add("line ${lineno + 1}: parse failure")
                return@forEachIndexed
            }
            modes.add(FourierMode(kx, ky, kz, amp, phase))
        }
        return ParseResult(modes, errors)
    }
}
