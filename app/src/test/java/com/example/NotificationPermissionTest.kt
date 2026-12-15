package com.example

import android.Manifest
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.notifications.markNotificationPermissionAsked
import com.example.notifications.shouldAskNotificationPermission
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationPermissionTest {
  private val app = ApplicationProvider.getApplicationContext<Application>()

  @Test
  fun `asks once per install`() {
    assertTrue(app.shouldAskNotificationPermission())
    app.markNotificationPermissionAsked()
    assertFalse(app.shouldAskNotificationPermission())
  }

  @Test
  fun `does not ask when already granted`() {
    shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    assertFalse(app.shouldAskNotificationPermission())
  }

  @Test
  @Config(sdk = [32])
  fun `does not ask before Android 13`() {
    assertFalse(app.shouldAskNotificationPermission())
  }
}
