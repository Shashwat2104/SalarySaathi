package com.example.utils

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max

data class LocationCapture(
  val latitude: Double,
  val longitude: Double,
  val address: String,
)

object LocationAndImageHelper {

  @SuppressLint("MissingPermission")
  suspend fun fetchCurrentLocation(context: Context): Result<LocationCapture> = withContext(Dispatchers.IO) {
    runCatching {
      val fusedClient = LocationServices.getFusedLocationProviderClient(context)
      val cts = CancellationTokenSource()
      var location: Location? = runCatching {
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
      }.getOrNull()

      if (location == null) {
        location = runCatching { fusedClient.lastLocation.await() }.getOrNull()
      }

      if (location == null) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        location = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
          ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
      }

      val resolved = location
        ?: throw IllegalStateException("Unable to read GPS location. Enable Location services on device/emulator and retry.")

      val addressText = reverseGeocode(context, resolved.latitude, resolved.longitude)
      LocationCapture(
        latitude = resolved.latitude,
        longitude = resolved.longitude,
        address = addressText,
      )
    }
  }

  private suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): String {
    val fallback = String.format(Locale.US, "%.5f, %.5f", lat, lng)
    if (!Geocoder.isPresent()) return fallback
    val geocoder = Geocoder(context, Locale.getDefault())
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        suspendCancellableCoroutine { cont ->
          geocoder.getFromLocation(lat, lng, 1) { addresses ->
            val line = addresses.firstOrNull()?.getAddressLine(0)
            cont.resume(line?.takeIf { it.isNotBlank() } ?: fallback)
          }
        }
      } else {
        @Suppress("DEPRECATION")
        val list = geocoder.getFromLocation(lat, lng, 1)
        list?.firstOrNull()?.getAddressLine(0)?.takeIf { it.isNotBlank() } ?: fallback
      }
    } catch (_: Exception) {
      fallback
    }
  }

  fun createSelfieCaptureUri(context: Context): Uri {
    val file = File(context.cacheDir, "selfie_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  }

  suspend fun compressUriToBase64(
    context: Context,
    uri: Uri,
    maxDimension: Int = 360,
    jpegQuality: Int = 55,
  ): String = withContext(Dispatchers.IO) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, bounds)
    } ?: throw IllegalStateException("Could not open captured image.")

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDimension * 2 || bounds.outHeight / sampleSize > maxDimension * 2) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: throw IllegalStateException("Could not decode image.")

    val maxSide = max(decoded.width, decoded.height)
    val scaled = if (maxSide > maxDimension) {
      val ratio = maxDimension.toFloat() / maxSide.toFloat()
      Bitmap.createScaledBitmap(
        decoded,
        (decoded.width * ratio).toInt().coerceAtLeast(1),
        (decoded.height * ratio).toInt().coerceAtLeast(1),
        true,
      )
    } else {
      decoded
    }

    var quality = jpegQuality
    var bytes: ByteArray
    do {
      val baos = ByteArrayOutputStream()
      scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
      bytes = baos.toByteArray()
      quality -= 10
    } while (bytes.size > 50_000 && quality >= 20)

    if (scaled !== decoded) decoded.recycle()
    scaled.recycle()

    Base64.encodeToString(bytes, Base64.NO_WRAP)
  }

  fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank()) return null
    return try {
      val bytes = Base64.decode(base64, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
      null
    }
  }
}
