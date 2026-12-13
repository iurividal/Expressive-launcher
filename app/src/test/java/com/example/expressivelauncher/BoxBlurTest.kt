package com.example.expressivelauncher

import com.example.expressivelauncher.ui.components.BoxBlur
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class BoxBlurTest {
    @Test
    fun matchesClampedArgbAveragesEvenWhenRadiusExceedsImageSize() {
        val random = Random(42)
        for ((width, height) in listOf(1 to 5, 6 to 1, 7 to 9, 12 to 5)) {
            for (radius in listOf(1, 3, 28)) {
                val pixels = IntArray(width * height) { random.nextInt() }
                var expected = pixels.copyOf()
                repeat(3) {
                    for (horizontal in listOf(true, false)) {
                        expected = IntArray(pixels.size) { index ->
                            val x = index % width
                            val y = index / width
                            var result = 0
                            for (shift in 0..24 step 8) {
                                val sum = (-radius..radius).sumOf { offset ->
                                    val col = if (horizontal) (x + offset).coerceIn(0, width - 1) else x
                                    val row = if (horizontal) y else (y + offset).coerceIn(0, height - 1)
                                    (expected[row * width + col] ushr shift) and 255
                                }
                                result = result or ((sum / (radius * 2 + 1)) shl shift)
                            }
                            result
                        }
                    }
                }
                BoxBlur.blurPixels(pixels, width, height, radius)
                assertArrayEquals(expected, pixels)
            }
        }
    }
}
