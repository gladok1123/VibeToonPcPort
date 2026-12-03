package com.vibetoon.desktop

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    val startup = remember {
        runCatching { NativeSmoke.load(); check(NativeSmoke.ping() == 2026) { "JNI ping failed" } }
    }
    Window(onCloseRequest = ::exitApplication, title = "VibeToon Windows renderer preview") {
        MaterialTheme {
            Column(Modifier.fillMaxSize()) {
                Text("VibeToon · Renderer S1 preview")
                if (startup.isSuccess) {
                    val preview = remember { RendererPreview() }
                    DisposableEffect(preview) { onDispose { preview.close() } }
                    SwingPanel(factory = { preview }, modifier = Modifier.weight(1f).fillMaxSize())
                } else {
                    Text("Native startup failed: ${startup.exceptionOrNull()?.message}")
                }
            }
        }
    }
}
