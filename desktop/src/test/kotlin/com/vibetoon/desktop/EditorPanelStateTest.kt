package com.vibetoon.desktop

import com.vibetoon.nativebridge.LayerInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EditorPanelStateTest {
    private fun layer(id: Int, kind: Int = 0, width: Int = 10, visible: Boolean = true) =
        LayerInfo(id, "layer $id", 0, 0, width, 10, 1f, visible, kind, -1, "norm", false)

    @Test fun physicalSelectionAndImmutablePanelSnapshots() {
        val state = DesktopLayerState()
        assertTrue(state.open("p", listOf(layer(42), layer(7, visible = false), layer(8, kind = 1), layer(9, width = 0))))
        assertTrue(state.selectPhysicalIndex(0))
        val before = LayerPanelState.from(state)
        assertTrue(state.selectPhysicalIndex(1))
        val after = LayerPanelState.from(state)
        assertEquals(0, before.selectedIndex); assertEquals(1, after.selectedIndex)
        assertEquals(7, after.layers[after.selectedIndex!!].id)
        assertFalse(after.layers[1].isVisible)
        assertTrue(isPreviewable(after.layers[1])); assertFalse(isPreviewable(after.layers[2])); assertFalse(isPreviewable(after.layers[3]))
        assertFalse(state.selectPhysicalIndex(999))
        assertEquals(1, LayerPanelState.from(state, "error").selectedIndex)
        state.close(); assertEquals(4, before.layers.size)
    }

    @Test fun everyPanelIconIsPinnedAndAvailable() {
        val paths = listOf(EditorIcons.BRUSH, EditorIcons.ERASER, EditorIcons.SAVE, EditorIcons.UNDO,
            EditorIcons.REDO, EditorIcons.LAYERS, EditorIcons.VISIBLE, EditorIcons.HIDDEN, EditorIcons.PLAY, EditorIcons.PAUSE)
        assertEquals(10, paths.toSet().size)
        for (path in paths) assertTrue(javaClass.classLoader.getResource(path) != null, path)
    }
}
