package com.simoesctt.cttnssolver.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.simoesctt.cttnssolver.solver.LayerResult
import com.simoesctt.cttnssolver.solver.LayerSlice
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.exp

object RunExporter {

    data class RunReport(
        val problemLabel: String,
        val res: Int,
        val layers: Int,
        val alpha: Double,
        val dd: Double,
        val stepsPerLayer: Int,
        val results: List<LayerResult>,
        val slices: List<LayerSlice>,
    )

    /** Writes a plain-text report + CSV and returns both files. */
    fun writeToFiles(ctx: Context, report: RunReport): Pair<File, File> {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val dir = File(ctx.filesDir, "runs/$stamp").apply { mkdirs() }
        val txt = File(dir, "report.txt")
        val csv = File(dir, "layers.csv")
        txt.writeText(buildText(report))
        csv.writeText(buildCsv(report))
        return Pair(txt, csv)
    }

    /** Share the report via the Android share sheet. */
    fun shareFiles(ctx: Context, files: Pair<File, File>) {
        val (txt, csv) = files
        val uris = listOf(
            FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", txt),
            FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", csv),
        )
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "text/plain"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(intent, "Share CTT run"))
    }

    private fun buildText(r: RunReport): String {
        val sb = StringBuilder()
        sb.appendLine("CTT NS Solver — run report")
        sb.appendLine("==========================")
        sb.appendLine()
        sb.appendLine("Problem:        ${r.problemLabel}")
        sb.appendLine("Grid:           ${r.res}^3")
        sb.appendLine("Layers:         ${r.layers}")
        sb.appendLine("alpha:          ${r.alpha}")
        sb.appendLine("dd:             ${r.dd}")
        sb.appendLine("Steps/layer:    ${r.stepsPerLayer}")
        sb.appendLine()
        sb.appendLine("Layer table")
        sb.appendLine("-----------")
        sb.appendLine(String.format("%5s  %18s  %18s  %18s  %10s",
            "d", "E(d)", "E0*exp(-alpha*d)", "max|omega|", "ms"))
        val e0 = r.results.firstOrNull()?.energy ?: 0.0
        for (lr in r.results) {
            val theory = e0 * exp(-r.alpha * lr.layer)
            sb.appendLine(String.format("%5d  %18.10e  %18.10e  %18.10e  %10d",
                lr.layer, lr.energy, theory, lr.maxVorticity, lr.elapsedMillis))
        }
        sb.appendLine()
        sb.appendLine("Summary")
        sb.appendLine("-------")
        val firstE = r.results.firstOrNull()?.energy ?: 0.0
        val lastE = r.results.lastOrNull()?.energy ?: 0.0
        val ratio = if (firstE > 0.0) lastE / firstE else 0.0
        val theoretical = exp(-r.alpha * r.layers)
        sb.appendLine("E(0)          = %.10e".format(firstE))
        sb.appendLine("E(L)          = %.10e".format(lastE))
        sb.appendLine("E(L)/E(0)     = %.10e".format(ratio))
        sb.appendLine("exp(-alpha L) = %.10e".format(theoretical))
        sb.appendLine("max|omega|    = %.10e".format(r.results.maxOfOrNull { it.maxVorticity } ?: 0.0))
        return sb.toString()
    }

    private fun buildCsv(r: RunReport): String {
        val sb = StringBuilder()
        sb.appendLine("layer,energy,theory,max_vorticity,elapsed_ms")
        val e0 = r.results.firstOrNull()?.energy ?: 0.0
        for (lr in r.results) {
            val theory = e0 * exp(-r.alpha * lr.layer)
            sb.appendLine("${lr.layer},${lr.energy},${theory},${lr.maxVorticity},${lr.elapsedMillis}")
        }
        return sb.toString()
    }
}
