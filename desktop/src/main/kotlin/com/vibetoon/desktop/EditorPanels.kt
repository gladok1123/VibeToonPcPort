package com.vibetoon.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
internal fun TablerIcon(path: String, description: String? = null) {
    Image(painterResource(path), contentDescription = description, modifier = Modifier.size(16.dp),
        colorFilter = ColorFilter.tint(MaterialTheme.colors.onSurface))
}

@Composable
private fun Placeholder(path: String, label: String) {
    Row(Modifier.padding(4.dp)) { TablerIcon(path); Spacer(Modifier.width(5.dp)); Text("$label · soon") }
}

@Composable
internal fun EditorToolbar(tool: StrokeTool, enabled: Boolean, onTool: (StrokeTool) -> Unit) {
    Surface(color = MaterialTheme.colors.surface) {
        Column(Modifier.width(125.dp).padding(4.dp)) {
            Text("Tools · preview")
            listOf(StrokeTool.BRUSH to EditorIcons.BRUSH, StrokeTool.ERASER to EditorIcons.ERASER).forEach { (choice, icon) ->
                val selected = tool == choice
                val background = if (selected) MaterialTheme.colors.primary else MaterialTheme.colors.surface
                val foreground = if (selected) MaterialTheme.colors.onPrimary else MaterialTheme.colors.onSurface
                Row(Modifier.fillMaxWidth().background(background).clickable(enabled = enabled) { onTool(choice) }.padding(4.dp)) {
                    Image(painterResource(icon), contentDescription = null, modifier = Modifier.size(16.dp), colorFilter = ColorFilter.tint(foreground))
                    Spacer(Modifier.width(5.dp)); Text(if (choice == StrokeTool.BRUSH) "Brush" else "Eraser", color = foreground)
                }
            }
            Placeholder(EditorIcons.SAVE, "Save")
            Placeholder(EditorIcons.UNDO, "Undo")
            Placeholder(EditorIcons.REDO, "Redo")
        }
    }
}

@Composable
internal fun LayerPanel(panel: LayerPanelState, hasPsd: Boolean, onSelect: (Int) -> Unit) {
    Surface(color = MaterialTheme.colors.surface) {
        Column(Modifier.width(195.dp).fillMaxHeight().padding(6.dp)) {
            Row { TablerIcon(EditorIcons.LAYERS); Spacer(Modifier.width(5.dp)); Text("Layers · isolated") }
            Text("Visibility shown, not editable")
            if (!hasPsd) Text("Open with --psd=<path>")
            else if (panel.layers.isEmpty()) Text("Loading layers…")
            if (panel.selecting) Text("Loading selection…")
            panel.error?.let { Text("Selection error: $it", color = MaterialTheme.colors.error) }
            val previous = adjacentPreviewableIndex(panel.layers, panel.selectedIndex, -1)
            val next = adjacentPreviewableIndex(panel.layers, panel.selectedIndex, 1)
            Row {
                Button(onClick = { previous?.let(onSelect) }, enabled = previous != null && !panel.selecting) { Text("Previous") }
                Button(onClick = { next?.let(onSelect) }, enabled = next != null && !panel.selecting) { Text("Next") }
            }
            panel.selectedIndex?.let { index -> panel.layers.getOrNull(index)?.let { layer ->
                Text("PSD record $index · ${if (layer.isVisible) "visible" else "hidden"}")
                Text("Bounds: ${layer.x}, ${layer.y} · ${layer.width} × ${layer.height}")
                Text("Opacity: ${(layer.opacity * 100).toInt()}% · blend: ${layer.blendMode}")
                Text("Transparency channel: ${if (layer.hasAlphaChannel) "present" else "absent"}")
                Text("Clipped: ${if (layer.isClipped) "yes" else "no"} · parent ID: ${layer.parentId}")
                Text("Metadata only · not composited")
            } }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                panel.layers.forEachIndexed { index, layer ->
                    val selected = panel.selectedIndex == index
                    val enabled = isPreviewable(layer) && !panel.selecting
                    val background = if (selected) MaterialTheme.colors.primary else MaterialTheme.colors.surface
                    val foreground = if (selected) MaterialTheme.colors.onPrimary else MaterialTheme.colors.onSurface
                    Row(Modifier.fillMaxWidth().background(background).clickable(enabled = enabled) { onSelect(index) }.padding(4.dp)) {
                        Image(painterResource(if (layer.isVisible) EditorIcons.VISIBLE else EditorIcons.HIDDEN),
                            contentDescription = if (layer.isVisible) "Visible in PSD" else "Hidden in PSD",
                            modifier = Modifier.size(16.dp), colorFilter = ColorFilter.tint(foreground))
                        Spacer(Modifier.width(5.dp))
                        Text("${index}: ${layer.name}${if (isPreviewable(layer)) "" else " · not previewable"}", color = foreground)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TimelinePanel(triangle: Boolean, playing: Boolean, onToggle: () -> Unit) {
    Surface(color = MaterialTheme.colors.surface) {
        Row(Modifier.fillMaxWidth().padding(6.dp)) {
            Text("Timeline · placeholder ")
            if (triangle) Button(onClick = onToggle) {
                Image(painterResource(if (playing) EditorIcons.PAUSE else EditorIcons.PLAY), contentDescription = null,
                    modifier = Modifier.size(16.dp), colorFilter = ColorFilter.tint(MaterialTheme.colors.onPrimary))
                Text(if (playing) "Pause preview" else "Resume preview")
            } else {
                TablerIcon(EditorIcons.PLAY, "Playback unavailable")
                Spacer(Modifier.width(5.dp)); TablerIcon(EditorIcons.PAUSE, "Pause unavailable")
                Text(" Playback unavailable")
            }
        }
    }
}
