package com.vibetoon.desktop

import java.awt.Color
import java.awt.Graphics
import java.awt.image.BufferedImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.swing.JPanel
import javax.swing.SwingUtilities
import javax.swing.Timer
import kotlin.math.ceil

/** S1 experiment: one EGL owner thread, readback, and a Swing component in Compose. */
class RendererPreview : JPanel() {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "vibetoon-gl").apply { isDaemon = true } }
    private val closed = AtomicBoolean(false)
    private val busy = AtomicBoolean(false)
    private var host = 0L // Only touched on the worker thread.
    private var hostWidth = 0
    private var hostHeight = 0
    private var frame: BufferedImage? = null // Only touched on the EDT.
    private var message = "Starting ANGLE..."
    private val timer = Timer(50) { requestFrame() }

    init {
        background = Color(36, 36, 40)
        timer.start()
    }

    private fun requestFrame() {
        if (closed.get() || width <= 0 || height <= 0 || !busy.compareAndSet(false, true)) return
        // Swing sizes are logical; the pbuffer and GL viewport use physical pixels.
        val transform = graphicsConfiguration?.defaultTransform
        val pixelWidth = ceil(width * (transform?.scaleX ?: 1.0)).toInt().coerceIn(1, 4096)
        val pixelHeight = ceil(height * (transform?.scaleY ?: 1.0)).toInt().coerceIn(1, 4096)
        worker.execute {
            try {
                if (host == 0L) {
                    host = NativeSmoke.createHost(pixelWidth, pixelHeight)
                    hostWidth = pixelWidth
                    hostHeight = pixelHeight
                } else if (hostWidth != pixelWidth || hostHeight != pixelHeight) {
                    NativeSmoke.resizeHost(host, pixelWidth, pixelHeight)
                    hostWidth = pixelWidth
                    hostHeight = pixelHeight
                }
                val pixels = NativeSmoke.renderHost(host)
                val image = BufferedImage(pixelWidth, pixelHeight, BufferedImage.TYPE_INT_ARGB)
                image.setRGB(0, 0, pixelWidth, pixelHeight, pixels, 0, pixelWidth)
                SwingUtilities.invokeLater {
                    if (!closed.get()) { frame = image; message = ""; repaint() }
                }
            } catch (e: Exception) {
                SwingUtilities.invokeLater {
                    if (!closed.get()) {
                        timer.stop()
                        message = "Renderer error: ${e.message}"
                        repaint()
                    }
                }
            } finally {
                busy.set(false)
            }
        }
    }

    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        frame?.let { g.drawImage(it, 0, 0, width, height, null) }
        if (message.isNotEmpty()) { g.color = Color.WHITE; g.drawString(message, 12, 24) }
    }

    fun close() {
        if (!closed.compareAndSet(false, true)) return
        timer.stop()
        worker.execute {
            if (host != 0L) { NativeSmoke.closeHost(host); host = 0L }
        }
        worker.shutdown()
    }
}
