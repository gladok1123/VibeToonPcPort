package com.vibetoon.desktop

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PenEventTest {
    private fun event(x: Float = 1f, pressure: Float = .5f, tilt: Float = 0f, radius: Float = 2f, id: Int = 4) =
        PenEvent(PenPhase.DOWN, id, PointerKind.PEN, StrokeTool.BRUSH, x, 2f, pressure, tilt, 0f, radius)
    @Test fun acceptsBoundariesAndWireCodes() {
        event(-1_000_000f, 0f, -90f, 2048f, 0); event(1_000_000f, 1f, 90f)
        assertEquals(listOf(0,1,2,3), PenPhase.entries.map { it.wire })
        assertEquals(listOf(0,1,2), PointerKind.entries.map { it.wire })
        assertEquals(listOf(0,1), StrokeTool.entries.map { it.wire })
    }
    @Test fun rejectsOutOfRangeAndNonFinite() {
        for (x in listOf(Float.NaN, Float.POSITIVE_INFINITY, 1_000_001f)) assertFailsWith<IllegalArgumentException> { event(x = x) }
        for (pressure in listOf(-.1f, 1.1f, Float.NaN)) assertFailsWith<IllegalArgumentException> { event(pressure = pressure) }
        for (tilt in listOf(-91f, 91f, Float.NaN)) assertFailsWith<IllegalArgumentException> { event(tilt = tilt) }
        for (radius in listOf(0f, 2049f, Float.POSITIVE_INFINITY)) assertFailsWith<IllegalArgumentException> { event(radius = radius) }
        assertFailsWith<IllegalArgumentException> { event(id = -1) }
    }
}
