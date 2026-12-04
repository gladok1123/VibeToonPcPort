package com.vibetoon.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import com.vibetoon.desktop.theme.CatppuccinTheme
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.swing.SwingUtilities
import kotlin.system.exitProcess

fun main(args: Array<String>) = application {
    val triangleSmoke = args.contains("--triangle-smoke")
    val psdSmoke = args.contains("--psd-smoke")
    val smoke = triangleSmoke || psdSmoke || args.contains("--renderer-smoke")
    val triangle = triangleSmoke || args.contains("--triangle")
    val psdPath = args.firstOrNull { it.startsWith("--psd=") }?.substringAfter("=")
    val layerIndex = args.firstOrNull { it.startsWith("--layer=") }?.substringAfter("=")?.toInt()
    require(!triangle || psdPath == null) { "PSD preview and triangle mode are mutually exclusive" }
    require(!psdSmoke || psdPath != null) { "--psd-smoke requires --psd=<path>" }
    val startup = remember { runCatching { NativeSmoke.load(); check(NativeSmoke.ping() == 2026) { "JNI ping failed" } } }
    val preview = remember { if (startup.isSuccess) RendererPreview(triangle, psdPath, layerIndex) else null }
    val state = rememberWindowState(width = 640.dp, height = 480.dp)
    var playing by remember { mutableStateOf(true) }
    if (smoke) {
        LaunchedEffect(preview) {
            try {
                check(preview != null) { "Native startup: ${startup.exceptionOrNull()}" }
                delay(4000)
                check(preview.lastError == null && preview.framesCompleted >= if (triangle) 2 else 1) { "Preview did not start: ${preview.lastError}" }
                if (!triangle) {
                    val idle = preview.framesCompleted
                    delay(1000)
                    check(preview.framesCompleted == idle) { "Idle renderer kept rendering" }
                }
                if (psdSmoke) {
                    val initial = preview.latestLayerPanel
                    val target = initial.layers.indices.firstOrNull { it != initial.selectedIndex && isPreviewable(initial.layers[it]) }
                        ?: error("PSD smoke needs a second previewable layer")
                    val beforeSelection = preview.framesCompleted
                    SwingUtilities.invokeLater { preview.selectLayer(target) }
                    var attempts = 0
                    while ((preview.latestLayerPanel.selectedIndex != target || preview.framesCompleted <= beforeSelection) && attempts++ < 100) delay(100)
                    check(preview.latestLayerPanel.selectedIndex == target && preview.framesCompleted > beforeSelection && preview.latestLayerPanel.error == null) {
                        "Layer selection failed: ${preview.latestLayerPanel}"
                    }
                    SwingUtilities.invokeLater { preview.selectLayer(-1) }
                    attempts = 0
                    while (preview.latestLayerPanel.error == null && attempts++ < 100) delay(100)
                    check(preview.latestLayerPanel.selectedIndex == target && preview.latestLayerPanel.error != null) { "Invalid selection changed state" }
                    println("PSD interactive worker selection/repaint and invalid index smoke OK; not document composition")
                }
                val before = preview.framesCompleted
                state.size = androidx.compose.ui.unit.DpSize(800.dp, 600.dp)
                delay(3000)
                check(preview.lastError == null && preview.framesCompleted > before) { "Preview resize failed: ${preview.lastError}" }
                preview.setPlaying(false); preview.close()
                val closed = withContext(Dispatchers.IO) { preview.awaitClosed(10000) }
                check(closed && preview.lastError == null) { "Triangle close failed: ${preview.lastError}" }
                println("Compose ${if (triangle) "triangle animation" else "renderer idle"}/resize/close smoke OK; visual output and actual DPI not verified")
                exitProcess(0)
            } catch (e: Throwable) { e.printStackTrace(); exitProcess(1) }
        }
    }
    Window(onCloseRequest = ::exitApplication, title = if (triangle) "ANGLE triangle S1 preview" else "VibeToon Windows renderer preview", state = state) {
        var layerPanel by remember(preview) { mutableStateOf(LayerPanelState()) }
        DisposableEffect(preview) {
            // Compose Desktop window callbacks and Swing listeners use the AWT event thread.
            preview?.onLayersChanged = { layerPanel = it }
            preview?.let { layerPanel = it.latestLayerPanel }
            onDispose { preview?.onLayersChanged = null; preview?.let { SwingUtilities.invokeLater { it.close() } } }
        }
        MaterialTheme(colors = CatppuccinTheme.colors) {
            Column(Modifier.fillMaxSize().background(MaterialTheme.colors.background)) {
                Text(if (psdPath != null) "Isolated layer preview — not PSD composition" else "VibeToon · preview shell")
                Row(Modifier.weight(1f).fillMaxSize()) {
                    EditorToolbar()
                    if (preview != null) {
                        SwingPanel(factory = { preview }, modifier = Modifier.weight(1f).fillMaxSize())
                    } else Text("Native startup failed: ${startup.exceptionOrNull()?.message}", modifier = Modifier.weight(1f))
                    LayerPanel(layerPanel, psdPath != null) { preview?.selectLayer(it) }
                }
                TimelinePanel(triangle, playing) {
                    playing = !playing
                    preview?.let { SwingUtilities.invokeLater { it.setPlaying(playing) } }
                }
            }
        }
    }
}
