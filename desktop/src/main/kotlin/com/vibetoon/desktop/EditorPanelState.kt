package com.vibetoon.desktop

import com.vibetoon.nativebridge.LayerInfo

internal fun isPreviewable(layer: LayerInfo): Boolean = layer.kindCode == 0 && layer.width > 0 && layer.height > 0

/** Immutable copy passed from the GL worker to the EDT / Compose. No PSD handle or persistence. */
internal data class LayerPanelState(val layers: List<LayerInfo> = emptyList(), val selectedIndex: Int? = null, val error: String? = null, val selecting: Boolean = false) {
    companion object {
        fun from(state: DesktopLayerState, error: String? = null) = LayerPanelState(state.layers.toList(), state.selectedIndex, error)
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
