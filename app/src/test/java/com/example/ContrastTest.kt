package com.example

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.contrastRatio
import com.example.ui.theme.ensureContrast
import com.example.ui.theme.onColorFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
  @Test
  fun `white on black is 21`() {
    assertEquals(21.0, contrastRatio(Color.White, Color.Black), 0.01)
  }

  @Test
  fun `same colour is 1`() {
    assertEquals(1.0, contrastRatio(Color(0xFF123456), Color(0xFF123456)), 0.0001)
  }

  @Test
  fun `emerald on white is about 5_48`() {
    assertEquals(5.48, contrastRatio(Color(0xFF047857), Color.White), 0.02)
  }

  @Test
  fun `onColorFor picks the higher contrast text`() {
    assertEquals(Color.White, onColorFor(Color(0xFF000000)))
    assertTrue(onColorFor(Color(0xFFFFFFFF)) != Color.White)
    // Mid-tone: whichever is chosen must be at least as good as the other
    val mid = Color(0xFF8A8A8A)
    val chosen = onColorFor(mid)
    val other = if (chosen == Color.White) Color(0xFF0F172A) else Color.White
    assertTrue(contrastRatio(chosen, mid) >= contrastRatio(other, mid))
  }

  @Test
  fun `ensureContrast replaces weak text and keeps good text`() {
    val white = Color.White
    assertEquals(Color.Black, ensureContrast(Color.Black, white, 4.5))
    assertTrue(contrastRatio(ensureContrast(Color(0xFFEEEEEE), white, 4.5), white) >= 4.5)
  }
}
