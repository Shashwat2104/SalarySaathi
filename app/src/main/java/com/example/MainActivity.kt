package com.example

import android.content.Intent
import android.os.Bundle
import com.example.notifications.NotificationNavigation
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.payments.RazorpayPaymentCoordinator
import com.example.ui.navigation.SalarySaathiApp
import com.example.ui.theme.SalarySaathiTheme
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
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
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    NotificationNavigation.fromIntent(intent)
  }

  override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
    RazorpayPaymentCoordinator.dispatchSuccess(razorpayPaymentId, paymentData)
  }

  override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
    RazorpayPaymentCoordinator.dispatchError(code, response, paymentData)
  }
}

