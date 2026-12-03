package com.vibetoon.desktop

import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    val result = remember {
        runCatching {
            NativeSmoke.load()
            "JNI ping: ${NativeSmoke.ping()}"
        }.getOrElse { "Native startup failed: ${it.message}" }
    }
    Window(onCloseRequest = ::exitApplication, title = "VibeToon Windows smoke") {
        MaterialTheme { Text(result) }
    }
}
