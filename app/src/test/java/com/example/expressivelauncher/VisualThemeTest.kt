package com.example.expressivelauncher

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.expressivelauncher.ui.home.LockClockSize
import com.example.expressivelauncher.ui.home.lockClockRoom
import com.example.expressivelauncher.ui.theme.accentColorsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualThemeTest {
    @Test
    fun largeClockLeavesRoomForNotificationsAndUnlockButton() {
        val screen = LockClockSize(376f, 924f)
        val normal = lockClockRoom(810f, 72f, 1f, 1, true, false)
        val largeText = lockClockRoom(810f, 72f, 1.4f, 1, true, false)
        assertTrue(normal >= screen.heightFor(1.35f))
        assertTrue(normal < screen.heightFor(3.2f))
        assertTrue(screen.heightFor(4.3f) > screen.heightFor(3.2f))
        assertTrue(largeText < normal)
        assertTrue(lockClockRoom(810f, 72f, 1f, 1, false, false) >= screen.heightFor(3.2f))
        assertTrue(lockClockRoom(286f, 52f, 2f, 5, true, true) > 0f)
    }

    @Test
    fun resizingWorksInBothDirectionsAtDifferentScreenSizes() {
        for ((width, height) in listOf(284f to 540f, 364f to 860f, 900f to 440f)) {
            val size = LockClockSize(width, height)
            var last = 0f
            for (step in 0..72) {
                val scale = 0.7f + step * 0.05f
                val dp = size.heightFor(scale)
                assertTrue(dp > last && dp <= height * 0.69f + 0.01f)
                assertEquals(scale, size.scaleFor(dp), 0.0001f)
                last = dp
            }
        }
    }

    @Test
    fun expressiveForegroundsContrastInBothModes() {
        for (seed in listOf(Color.Black, Color.Red, Color.Green, Color.Blue, Color(0xFF99534A))) {
            for (dark in listOf(false, true)) {
                val a = accentColorsFor(seed, dark)
                assertEquals(dark, a.sheet.luminance() < 0.5f)
                for ((bg, ink) in listOf(
                    a.panel to a.onPanel, a.sheet to a.onSheet, a.field to a.onField,
                    a.pill to a.onPill, a.segment to a.onSegment, a.thumb to a.onThumb,
                )) {
                    val b = bg.luminance()
                    val f = ink.luminance()
                    assertTrue((maxOf(b, f) + 0.05f) / (minOf(b, f) + 0.05f) >= 4.5f)
                }
            }
        }
    }
}
