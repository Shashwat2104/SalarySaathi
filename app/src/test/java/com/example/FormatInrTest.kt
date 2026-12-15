package com.example

import com.example.data.model.formatInr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatInrTest {
  @Test
  fun wholeAmountsShowNoPaise() {
    assertEquals("₹0", formatInr(0.0))
    assertEquals("₹600", formatInr(600.0))
    assertEquals("₹15,000", formatInr(15000.0))
  }

  @Test
  fun paiseAlwaysShowTwoDigits() {
    assertEquals("₹378.60", formatInr(378.6))
    assertEquals("₹378.60", formatInr(378.60))
    assertEquals("₹14,711.54", formatInr(14711.54))
    // The JVM groups en-IN as 1,234,567 but Android ICU as 12,34,567, so check only the paise here.
    val large = formatInr(1234567.5)
    assertTrue(large, large.startsWith("₹1") && large.endsWith(",567.50"))
  }

  @Test
  fun negativeAmounts() {
    assertEquals("-₹500", formatInr(-500.0))
    assertEquals("-₹12.30", formatInr(-12.3))
  }
}
