package com.example

import com.example.ui.components.signedInr
import org.junit.Assert.assertEquals
import org.junit.Test

class SignedInrTest {
  @Test
  fun zeroShowsNoSign() {
    assertEquals("₹0", signedInr(0.0))
    assertEquals("₹0", signedInr(0.004))
    assertEquals("₹0", signedInr(-0.004))
    assertEquals("₹0", signedInr(0.0, "-"))
  }

  @Test
  fun positiveAmountUsesTheGivenSign() {
    assertEquals("+\u2060₹100", signedInr(100.0))
    assertEquals("+\u2060₹378.60", signedInr(378.6))
  }

  @Test
  fun minusAlwaysUsesTheTrueMinusSign() {
    assertEquals("−\u2060₹12.30", signedInr(12.3, "-"))
    assertEquals("−\u2060₹50", signedInr(-50.0))
    assertEquals("−\u2060₹1,000", signedInr(-1000.0, "+"))
  }
}
