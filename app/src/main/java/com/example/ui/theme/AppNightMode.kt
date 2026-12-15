package com.example.ui.theme

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration

/**
 * isSystemInDarkTheme() reads LocalConfiguration. This sets its night bits from the app colour scheme,
 * so sheet and dialog windows (M3 ModalBottomSheet sets its bar icons from it) follow the app theme,
 * not the phone. Use it inside SalarySaathiTheme.
 */
@Composable
fun FollowAppThemeNightMode(content: @Composable () -> Unit) {
  val configuration = LocalConfiguration.current
  val appNight = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
    Configuration.UI_MODE_NIGHT_NO
  } else {
    Configuration.UI_MODE_NIGHT_YES
  }
  val appConfiguration = remember(configuration, appNight) {
    Configuration(configuration).apply {
      uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or appNight
    }
  }
  CompositionLocalProvider(LocalConfiguration provides appConfiguration, content = content)
}
