package com.dailyflow.service

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassListSpecTest {
    private val row = GlassListSpec.RowHeight
    private val gap = GlassListSpec.Gap

    @Test fun `no tasks takes no space`() = assertEquals(0.dp, GlassListSpec.height(0))

    @Test fun `up to three tasks fit exactly`() {
        assertEquals(row, GlassListSpec.height(1))
        assertEquals(row * 3 + gap * 2, GlassListSpec.height(3))
    }

    @Test fun `with more than three, the window is three rows plus half of the fourth, and never grows`() {
        val expected = row * 3 + gap * 3 + row * 0.5f
        assertEquals(expected, GlassListSpec.height(4))
        assertEquals(expected, GlassListSpec.height(40))
    }

    @Test fun `the fourth row peeks out but is cut off`() {
        val window = GlassListSpec.height(4)
        val threeRows = row * 3 + gap * 3
        assertTrue(window > threeRows)            // some of task 4 is visible
        assertTrue(window < threeRows + row)      // but not all of it
    }
}
