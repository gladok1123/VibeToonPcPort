package com.vibetoon.nativebridge

/** Desktop DTO matching the PSD JNI constructor; no Android annotations or JNI bridge yet. */
data class LayerInfo(
    val id: Int,
    val name: String,
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val opacity: Float,
    val isVisible: Boolean,
    val kindCode: Int,
    val parentId: Int,
    val blendMode: String,
    val isClipped: Boolean,
)
