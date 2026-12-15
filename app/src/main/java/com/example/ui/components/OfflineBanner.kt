package com.example.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R

/**
 * Tells the user before they save that the phone has no working internet. Firestore keeps writes on
 * the phone and sends them later, so work can go on; the banner explains why saves are slow.
 */
@Composable
fun OfflineBanner(modifier: Modifier = Modifier) {
  val context = LocalContext.current
  var online by remember { mutableStateOf(true) }
  DisposableEffect(context) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    online = cm.getNetworkCapabilities(cm.activeNetwork).isValidatedInternet()
    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
        online = caps.isValidatedInternet()
      }

      override fun onLost(network: Network) {
        online = false
      }
    }
    cm.registerDefaultNetworkCallback(callback)
    onDispose { cm.unregisterNetworkCallback(callback) }
  }

  AnimatedVisibility(visible = !online, modifier = modifier) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.fillMaxWidth()) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .padding(horizontal = 16.dp, vertical = 8.dp)
          .semantics { liveRegion = LiveRegionMode.Polite },
      ) {
        Icon(
          Icons.Default.CloudOff,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.size(18.dp),
        )
        Text(
          stringResource(R.string.common_offline_banner),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
        )
      }
    }
  }
}

private fun NetworkCapabilities?.isValidatedInternet(): Boolean =
  this != null &&
    hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
    hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
