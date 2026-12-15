package com.example

import com.example.ui.viewmodel.MANAGER_REVIEW_WINDOW_MS
import com.example.ui.viewmodel.isWithinManagerReviewWindow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManagerReviewWindowTest {
  private val now = 1_800_000_000_000L

  @Test
  fun `a check-in from late last night is still in the window after midnight`() {
    val elevenHoursAgo = now - 11L * 60 * 60 * 1000
    assertTrue(isWithinManagerReviewWindow(elevenHoursAgo, now))
  }

  @Test
  fun `the window ends after exactly 24 hours`() {
    assertTrue(isWithinManagerReviewWindow(now - MANAGER_REVIEW_WINDOW_MS, now))
    assertFalse(isWithinManagerReviewWindow(now - MANAGER_REVIEW_WINDOW_MS - 1, now))
  }

  @Test
  fun `a record not yet on the server is in the window`() {
    assertTrue(isWithinManagerReviewWindow(null, now))
  }
}
