package com.vibetoon.desktop.export

import com.vibetoon.desktop.NativeSmoke
import java.nio.file.Path

/** S6 experimental headless interface: explicitly exports one original isolated PSD pixel layer. */
internal fun exportCli(args: Array<String>): Int {
    return try {
        fun value(key: String): String = args.singleOrNull { it.startsWith("--$key=") }?.substringAfter('=')?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("Expected exactly one --$key=<value>")
        val format = ExportFormat.valueOf(value("export-isolated").uppercase())
        val source = Path.of(value("psd"))
        val output = Path.of(value("out"))
        val layer = value("layer")
        val index = if (layer == "first") -1 else layer.toInt().also { require(it >= 0) { "Layer index must be non-negative" } }
        require(source.toAbsolutePath().normalize() != output.toAbsolutePath().normalize()) { "Output must differ from input" }
        NativeSmoke.load()
        when (val result = FrameExporter.export(listOf(isolatedPsdFrame(source, index)), 10, format, output)) {
            is ExportResult.Success -> { println("Isolated original PSD layer $layer: ${result.path} (${result.frameCount} frame); no PSD composition or preview edits"); 0 }
            is ExportResult.Failure -> { System.err.println(result.message); 2 }
        }
    } catch (e: Exception) { System.err.println("Export failed: ${e.message ?: e.javaClass.simpleName}"); 2 }
    catch (e: LinkageError) {
        System.err.println("Export native library unavailable: ${e.message}. On Windows, run the packaged Check-Runtime.ps1; missing ANGLE, zlib, JAWT or other dependencies can also cause this error.")
        2
    }
}
