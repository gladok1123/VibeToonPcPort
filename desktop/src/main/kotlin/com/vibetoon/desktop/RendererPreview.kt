package com.vibetoon.desktop

import com.vibetoon.desktop.theme.KdeColors
import java.awt.Color
import java.awt.Graphics
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.image.BufferedImage
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import javax.swing.JPanel
import javax.swing.SwingUtilities
import javax.swing.Timer
import kotlin.math.ceil

/** EGL is owned by a single worker. All scheduling and image presentation use the EDT. */
class RendererPreview(private val triangle: Boolean = false, private val psdPath: String? = null, private val layerIndex: Int? = null) : JPanel() {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "vibetoon-gl").apply { isDaemon = true } }
    private val closedLatch = CountDownLatch(1)
    private var closed = false // EDT only
    private var busy = false
    private var dirty = false
    private var failed = false
    private var playing = true
    private val layerState = DesktopLayerState() // worker only; no native resources
    internal var onLayersChanged: ((LayerPanelState) -> Unit)? = null // EDT only
    @Volatile internal var latestLayerPanel = LayerPanelState()
        private set
    private var host = 0L // worker only
    private var hostWidth = 0
    private var hostHeight = 0
    private var frame: BufferedImage? = null
    private var message = "Starting ANGLE..."
    private val samples = ArrayDeque<Double>()
    @Volatile var framesCompleted = 0
        private set
    @Volatile var lastError: String? = null
        private set
    private val windowColors = KdeColors.loadResource()
    private fun awtColor(key: String): Color = windowColors.rgb("Colors:Window", key).let { Color(it.red, it.green, it.blue) }
    private val timer = Timer(16) { invalidateFrame() }.apply { isRepeats = false }

    init {
        background = awtColor("BackgroundNormal")
        addComponentListener(object : ComponentAdapter() {
            override fun componentResized(e: ComponentEvent) = invalidateFrame()
            override fun componentShown(e: ComponentEvent) = invalidateFrame()
        })
        addPropertyChangeListener("graphicsConfiguration") { invalidateFrame() }
    }

    private fun publishLayers(snapshot: LayerPanelState) {
        SwingUtilities.invokeLater {
            if (!closed) { latestLayerPanel = snapshot; onLayersChanged?.invoke(snapshot) }
        }
    }

    /** Serialize PSD reopen/decode/upload with drawFrame; recoverable errors keep the prior selection. */
    internal fun selectLayer(index: Int) {
        check(SwingUtilities.isEventDispatchThread())
        if (closed || failed || psdPath == null || latestLayerPanel.selecting || latestLayerPanel.layers.isEmpty()) return
        latestLayerPanel = latestLayerPanel.copy(selecting = true, error = null)
        onLayersChanged?.invoke(latestLayerPanel)
        worker.execute {
            try {
                check(host != 0L) { "Preview is still starting" }
                selectPsdLayer(host, psdPath, index, layerState)
                publishLayers(LayerPanelState.from(layerState))
                SwingUtilities.invokeLater { if (!closed) invalidateFrame() }
            } catch (e: Exception) {
                publishLayers(LayerPanelState.from(layerState, "${e.javaClass.simpleName}: ${e.message}"))
            }
        }
    }

    fun setPlaying(value: Boolean) {
        check(SwingUtilities.isEventDispatchThread())
        playing = value
        if (!value) timer.stop() else invalidateFrame()
    }

    // Call on EDT whenever editor state, viewport or display scale changes.
    fun invalidateFrame() {
        check(SwingUtilities.isEventDispatchThread())
        if (closed || failed) return
        dirty = true
        requestFrame()
    }

    private fun requestFrame() {
        if (closed || failed || busy || !dirty || width <= 0 || height <= 0) return
        dirty = false
        busy = true
        val transform = graphicsConfiguration?.defaultTransform
        val pixelWidth = ceil(width * (transform?.scaleX ?: 1.0)).toInt().coerceIn(1, 4096)
        val pixelHeight = ceil(height * (transform?.scaleY ?: 1.0)).toInt().coerceIn(1, 4096)
        val angle = (System.nanoTime() / 1_000_000_000.0).toFloat()
        worker.execute {
            val started = System.nanoTime()
            try {
                if (host == 0L) {
                    host = if (triangle) NativeSmoke.createTriangleHost(pixelWidth, pixelHeight) else NativeSmoke.createHost(pixelWidth, pixelHeight)
                    hostWidth = pixelWidth; hostHeight = pixelHeight
                    if (psdPath != null) {
                        loadPsdLayer(host, psdPath, layerIndex, layerState)
                        publishLayers(LayerPanelState.from(layerState))
                    }
                } else if (hostWidth != pixelWidth || hostHeight != pixelHeight) {
                    NativeSmoke.resizeHost(host, pixelWidth, pixelHeight)
                    hostWidth = pixelWidth; hostHeight = pixelHeight
                }
                val data = if (triangle) NativeSmoke.renderTriangleHost(host, angle) else NativeSmoke.renderHost(host)
                check(data.size == pixelWidth * pixelHeight + 1) { "Invalid JNI frame length" }
                val needsMore = data.last() != 0
                val image = BufferedImage(pixelWidth, pixelHeight, BufferedImage.TYPE_INT_ARGB)
                image.setRGB(0, 0, pixelWidth, pixelHeight, data, 0, pixelWidth)
                val elapsed = (System.nanoTime() - started) / 1_000_000.0
                SwingUtilities.invokeLater {
                    if (!closed) {
                        busy = false
                        frame = image
                        framesCompleted++
                        samples.addLast(elapsed)
                        if (samples.size > 120) samples.removeFirst()
                        val sorted = samples.sorted()
                        val p95 = sorted[((sorted.size * 95 + 99) / 100 - 1).coerceAtLeast(0)]
                        message = if (triangle) "CPU frame/readback p95: ${"%.1f".format(p95)} ms (${samples.size} samples)" else ""
                        repaint()
                        if (dirty) requestFrame()
                        else if (needsMore || (triangle && playing)) timer.restart()
                    }
                }
            } catch (e: Throwable) {
                SwingUtilities.invokeLater {
                    if (!closed) {
                        busy = false; failed = true; timer.stop()
                        lastError = "${e.javaClass.simpleName}: ${e.message}"
                        message = "Renderer error: $lastError"
                        repaint()
                    }
                }
            }
        }
    }

    override fun paintComponent(g: Graphics) {
        super.paintComponent(g)
        frame?.let { g.drawImage(it, 0, 0, width, height, null) }
        if (message.isNotEmpty()) { g.color = awtColor("ForegroundNormal"); g.drawString(message, 12, 24) }
    }

    fun close() {
        check(SwingUtilities.isEventDispatchThread())
        if (closed) return
        closed = true
        onLayersChanged = null
        timer.stop()
        worker.execute {
            try { if (host != 0L) { NativeSmoke.closeHost(host); host = 0L } }
            catch (e: Throwable) { lastError = "close: ${e.message}" }
            finally { layerState.close(); closedLatch.countDown() }
        }
        worker.shutdown()
    }
    fun awaitClosed(timeoutMillis: Long): Boolean = closedLatch.await(timeoutMillis, java.util.concurrent.TimeUnit.MILLISECONDS)
}
