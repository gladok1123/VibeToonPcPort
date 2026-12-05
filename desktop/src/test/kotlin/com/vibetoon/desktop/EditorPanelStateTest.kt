package com.vibetoon.desktop

import com.vibetoon.nativebridge.LayerInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertFailsWith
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

    @Test fun navigationUsesPhysicalOrderSkipsUnsupportedAndDoesNotWrap() {
        val layers = listOf(layer(42), layer(8, kind = 1), layer(7, visible = false), layer(9, width = 0))
        assertEquals(0, adjacentPreviewableIndex(layers, null, 1))
        assertEquals(2, adjacentPreviewableIndex(layers, null, -1))
        assertEquals(2, adjacentPreviewableIndex(layers, 0, 1))
        assertEquals(0, adjacentPreviewableIndex(layers, 2, -1))
        assertNull(adjacentPreviewableIndex(layers, 2, 1))
        assertNull(adjacentPreviewableIndex(layers, 0, -1))
        assertNull(adjacentPreviewableIndex(layers, 999, -1))
        assertNull(adjacentPreviewableIndex(emptyList(), null, 1))
        assertFailsWith<IllegalArgumentException> { adjacentPreviewableIndex(layers, 0, 0) }
    }

    @Test fun snapshotGuardChecksAllPhysicalRecordsAndProperties() {
        val original = listOf(layer(4), layer(9, visible = false).copy(hasAlphaChannel = true))
        fun matches(actual: List<LayerInfo>) = matchesPhysicalLayerSnapshot(original, actual.size) { actual[it] }
        assertTrue(matches(original.toList()))
        assertFalse(matches(original.reversed()))
        assertFalse(matches(original.dropLast(1)))
        assertFalse(matches(listOf(original[0], original[1].copy(isVisible = true))))
        assertFalse(matches(listOf(original[0], original[1].copy(hasAlphaChannel = false))))
        assertFalse(matches(listOf(original[0].copy(x = 2), original[1])))
    }

    @Test fun panelSnapshotCannotBeMutatedThroughItsList() {
        val state = DesktopLayerState()
        assertTrue(state.open("p", listOf(layer(1), layer(2))))
        val panel = LayerPanelState.from(state)
        assertFailsWith<UnsupportedOperationException> { (panel.layers as MutableList).clear() }
        state.close()
        assertEquals(listOf(1, 2), panel.layers.map { it.id })
    }

    @Test fun everyPanelIconIsPinnedAndAvailable() {
        val paths = listOf(EditorIcons.BRUSH, EditorIcons.ERASER, EditorIcons.SAVE, EditorIcons.UNDO,
            EditorIcons.REDO, EditorIcons.LAYERS, EditorIcons.VISIBLE, EditorIcons.HIDDEN, EditorIcons.PLAY, EditorIcons.PAUSE)
        assertEquals(10, paths.toSet().size)
        for (path in paths) assertTrue(javaClass.classLoader.getResource(path) != null, path)
    }
}
