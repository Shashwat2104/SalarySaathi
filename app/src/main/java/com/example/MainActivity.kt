package com.example

import android.os.Bundle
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
    enableEdgeToEdge()
    setContent {
      SalarySaathiTheme {
        SalarySaathiApp()
      }
    }
  }

  override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
    RazorpayPaymentCoordinator.dispatchSuccess(razorpayPaymentId, paymentData)
  }

  override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
    RazorpayPaymentCoordinator.dispatchError(code, response, paymentData)
  }
}

