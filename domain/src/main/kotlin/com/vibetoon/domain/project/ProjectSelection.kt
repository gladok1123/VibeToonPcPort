package com.vibetoon.domain.project

import java.util.Collections

/** In-memory selection model only; owns no document, native handle or filesystem resource. */
data class LayerSummary(val id: Int, val name: String)

sealed class ProjectSelection {
    data object Closed : ProjectSelection()

    class Open private constructor(
        val projectId: String,
        val layers: List<LayerSummary>,
        val selectedLayerId: Int?,
    ) : ProjectSelection() {
        fun select(id: Int?): Open {
            require(id == null || layers.any { it.id == id }) { "Unknown layer id" }
            return Open(projectId, layers, id)
        }
        fun close(): ProjectSelection = Closed

        companion object {
            fun create(projectId: String, layers: List<LayerSummary>): Open {
                require(projectId.isNotBlank()) { "Project id is blank" }
                require(layers.map { it.id }.toSet().size == layers.size) { "Duplicate layer id" }
                // Copy and prevent mutation even if callers retain their original list.
                return Open(projectId, Collections.unmodifiableList(ArrayList(layers)), null)
            }
        }
    }
}
