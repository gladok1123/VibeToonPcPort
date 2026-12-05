package com.vibetoon.desktop

import com.vibetoon.nativebridge.LayerInfo
import java.util.Collections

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
internal data class LayerPanelState(val layers: List<LayerInfo> = emptyList(), val selectedIndex: Int? = null, val error: String? = null, val selecting: Boolean = false) {
    companion object {
        fun from(state: DesktopLayerState, error: String? = null) = LayerPanelState(Collections.unmodifiableList(ArrayList(state.layers)), state.selectedIndex, error)
    }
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
