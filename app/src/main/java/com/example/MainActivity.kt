package com.example

import android.Manifest
import android.content.Intent
import android.os.Bundle
import com.example.notifications.NotificationNavigation
import com.example.notifications.markNotificationPermissionAsked
import com.example.notifications.shouldAskNotificationPermission
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.example.payments.RazorpayPaymentCoordinator
import com.example.ui.navigation.SalarySaathiApp
import com.example.ui.theme.SalarySaathiTheme
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
  // No result handling: Settings and the notification panel read the live state each time they resume.
  private val notificationPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    NotificationNavigation.ensureChannel(this)
    NotificationNavigation.fromIntent(intent)
    enableEdgeToEdge()
    setContent {
      SalarySaathiTheme {
        SalarySaathiApp()
      }
    }
    if (shouldAskNotificationPermission()) {
      markNotificationPermissionAsked()
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    NotificationNavigation.fromIntent(intent)
  }

  override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
    RazorpayPaymentCoordinator.dispatchSuccess(this, razorpayPaymentId, paymentData)
  }

  override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
    RazorpayPaymentCoordinator.dispatchError(this, code, response, paymentData)
  }
}

