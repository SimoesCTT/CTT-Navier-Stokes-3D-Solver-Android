package com.simoesctt.cttnssolver.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.simoesctt.cttnssolver.export.RunExporter

@Composable
fun RunScreen(vm: RunViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    val ctx = LocalContext.current
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Setup", "Run", "Export")

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text((i + 1).toString()) },
                        label = { Text(t) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> SetupTab(vm = vm, running = state.running)
                1 -> RunTab(vm = vm)
                2 -> ExportTab(vm = vm) {
                    val report = vm.buildReport()
                    if (report != null) {
                        val files = RunExporter.writeToFiles(ctx, report)
                        RunExporter.shareFiles(ctx, files)
                    }
                }
            }
        }
    }
}
