package com.vibetoon.desktop

import kotlin.math.min

/** Mirrors the identity-camera 95% fit used by Renderer::viewTransform. */
internal fun previewLayerPoint(x: Float, y: Float, componentW: Int, componentH: Int,
                               frameW: Int, frameH: Int, layerW: Int, layerH: Int): Pair<Float, Float>? {
    if (componentW <= 0 || componentH <= 0 || frameW <= 0 || frameH <= 0 || layerW <= 0 || layerH <= 0 ||
        !x.isFinite() || !y.isFinite()) return null
    val fit = 0.95f * min(frameW.toFloat() / layerW, frameH.toFloat() / layerH)
    val ox = (frameW - layerW * fit) * .5f
    val oy = (frameH - layerH * fit) * .5f
    return ((x * frameW / componentW - ox) / fit) to ((y * frameH / componentH - oy) / fit)
}
