package com.vibetoon.desktop

import com.vibetoon.nativebridge.LayerInfo
import com.vibetoon.domain.project.StaticPreviewTimelineMarker
import java.util.Collections
import kotlin.math.roundToInt

internal fun isPreviewable(layer: LayerInfo): Boolean = layer.kindCode == 0 && layer.width > 0 && layer.height > 0

/** Navigate physical record order, skipping records that cannot be previewed. Never wraps. */
internal fun adjacentPreviewableIndex(layers: List<LayerInfo>, selectedIndex: Int?, direction: Int): Int? {
    require(direction == -1 || direction == 1)
    if (selectedIndex != null && selectedIndex !in layers.indices) return null
    var index = selectedIndex?.plus(direction) ?: if (direction > 0) 0 else layers.lastIndex
    while (index in layers.indices) {
        if (isPreviewable(layers[index])) return index
        index += direction
    }
    return null
}

/** Metadata guard only; equal metadata does not prove identical pixels or file contents. */
internal fun matchesPhysicalLayerSnapshot(expected: List<LayerInfo>, count: Int, read: (Int) -> LayerInfo): Boolean =
    count == expected.size && (0 until count).all { read(it) == expected[it] }

/** Immutable copy passed from the GL worker to the EDT / Compose. No PSD handle or persistence. */
internal data class LayerPanelState(
    val layers: List<LayerInfo> = emptyList(),
    val selectedIndex: Int? = null,
    val error: String? = null,
    val selecting: Boolean = false,
    val loaded: Boolean = false,
    val unavailable: Boolean = false,
    val timelineMarker: StaticPreviewTimelineMarker? = null,
) {
    companion object {
        fun from(state: DesktopLayerState, error: String? = null, unavailable: Boolean = false) =
            LayerPanelState(Collections.unmodifiableList(ArrayList(state.layers)), state.selectedIndex, error,
                loaded = state.isOpen, unavailable = unavailable, timelineMarker = state.timelineMarker)
    }
}

internal enum class LayerPanelMessage { NO_PSD, LOADING, EMPTY, NO_PREVIEWABLE, INVALID_SELECTION, UNAVAILABLE, READY }

/** Distinguish empty/error states from loading; an invalid selection never indexes the list. */
internal fun layerPanelMessage(hasPsd: Boolean, panel: LayerPanelState): LayerPanelMessage = when {
    !hasPsd -> LayerPanelMessage.NO_PSD
    !panel.loaded && panel.unavailable -> LayerPanelMessage.UNAVAILABLE
    !panel.loaded -> LayerPanelMessage.LOADING
    panel.layers.isEmpty() -> LayerPanelMessage.EMPTY
    panel.layers.none(::isPreviewable) -> LayerPanelMessage.NO_PREVIEWABLE
    panel.selectedIndex != null && panel.selectedIndex !in panel.layers.indices -> LayerPanelMessage.INVALID_SELECTION
    panel.unavailable -> LayerPanelMessage.UNAVAILABLE
    else -> LayerPanelMessage.READY
}

/** Project only the successfully selected previewable physical record, rejecting stale/inconsistent snapshots. */
internal fun isolatedTimelineCaption(hasPsd: Boolean, panel: LayerPanelState): String {
    if (!hasPsd) return "No PSD selected · no timeline frames"
    if (panel.unavailable) return "Preview unavailable · no timeline frames"
    if (!panel.loaded) return "Loading preview · no timeline frames"
    val index = panel.selectedIndex
    val layer = index?.let { panel.layers.getOrNull(it) }
    val marker = panel.timelineMarker
    if (layer == null || marker == null || !isPreviewable(layer) || marker.layerId != layer.id || marker.layerName != layer.name)
        return "No selected preview layer · no timeline frames"
    val label = if (panel.selecting) "Previous preview" else "Isolated preview"
    return "$label: PSD record $index · ${layer.name} · static marker ${marker.markerIndex} (not a frame)"
}

/** Labels describe source metadata, not actual composite alpha or preview geometry. */
internal fun selectedLayerMetadata(panel: LayerPanelState): List<String> {
    val index = panel.selectedIndex ?: return emptyList()
    val layer = panel.layers.getOrNull(index) ?: return emptyList()
    return listOf(
        "PSD record $index · ${if (layer.isVisible) "visible" else "hidden"}",
        "PSD bounds: ${layer.x}, ${layer.y} · ${layer.width} × ${layer.height}",
        "Layer opacity: ${(layer.opacity * 100).roundToInt()}% · blend: ${layer.blendMode}",
        "Transparency channel: ${if (layer.hasAlphaChannel) "present" else "absent"}",
        "Clipped: ${if (layer.isClipped) "yes" else "no"} · parent ID: ${layer.parentId}",
        "Metadata only · not composited",
    )
}

/** Bindings are resource paths, not drawn icons. All actions except layer selection are placeholders. */
internal object EditorIcons {
    const val BRUSH = "assets/tabler/brush.svg"
    const val ERASER = "assets/tabler/eraser.svg"
    const val SAVE = "assets/tabler/device-floppy.svg"
    const val UNDO = "assets/tabler/arrow-back-up.svg"
    const val REDO = "assets/tabler/arrow-forward-up.svg"
    const val LAYERS = "assets/tabler/stack-2.svg"
    const val VISIBLE = "assets/tabler/eye.svg"
    const val HIDDEN = "assets/tabler/eye-off.svg"
    const val PLAY = "assets/tabler/player-play.svg"
    const val PAUSE = "assets/tabler/player-pause.svg"
}
