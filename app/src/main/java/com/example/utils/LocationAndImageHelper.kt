package com.example.utils

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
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
import kotlinx.coroutines.withTimeoutOrNull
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
      var location: Location? = try {
        withTimeoutOrNull(8_000L) {
          runCatching {
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
          }.getOrNull()
        }
      } finally {
        cts.cancel()
      }

      if (location == null) {
        location = withTimeoutOrNull(3_000L) {
          runCatching { fusedClient.lastLocation.await() }.getOrNull()
        }
      }

      if (location == null) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        location = lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
          ?: lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
          ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
      }

      val resolved = location
        ?: throw IllegalStateException("Could not get your location. Turn on Location in your phone settings, go to an open area, and try again.")

      val addressText = withTimeoutOrNull(3_000L) {
        reverseGeocode(context, resolved.latitude, resolved.longitude)
      } ?: String.format(Locale.US, "%.5f, %.5f", resolved.latitude, resolved.longitude)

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
            if (cont.isActive) {
              cont.resume(line?.takeIf { it.isNotBlank() } ?: fallback)
            }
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

  fun createSelfieCaptureFile(context: Context): File {
    val selfieDir = File(context.cacheDir, "selfies").apply {
      if (!exists()) mkdirs()
    }
    val file = File(selfieDir, "selfie_${System.currentTimeMillis()}.jpg")
    runCatching { if (!file.exists()) file.createNewFile() }
    return file
  }

  fun createSelfieCaptureUri(context: Context): Uri {
    val file = createSelfieCaptureFile(context)
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
  }

  fun getUriForFile(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

  fun buildCameraCaptureIntent(context: Context, outputUri: Uri): Intent {
    val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
      putExtra(MediaStore.EXTRA_OUTPUT, outputUri)
      clipData = ClipData.newRawUri("attendance_selfie", outputUri)
      addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
      // Front-camera hints respected by most Android OEM camera apps
      putExtra("android.intent.extras.CAMERA_FACING", 1)
      putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
      putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
    }
    val resolvedApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      context.packageManager.queryIntentActivities(
        intent,
        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
      )
    } else {
      @Suppress("DEPRECATION")
      context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }
    resolvedApps.forEach { info ->
      val pkg = info.activityInfo?.packageName ?: return@forEach
      runCatching {
        context.grantUriPermission(
          pkg,
          outputUri,
          Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      }
    }
    return intent
  }

  fun createReceiptCaptureFile(context: Context): File {
    val dir = File(context.cacheDir, "receipts").apply {
      if (!exists()) mkdirs()
    }
    val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
    runCatching { if (!file.exists()) file.createNewFile() }
    return file
  }

  fun buildReceiptCameraIntent(context: Context, outputUri: Uri): Intent {
    val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
      putExtra(MediaStore.EXTRA_OUTPUT, outputUri)
      clipData = ClipData.newRawUri("expense_receipt", outputUri)
      addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val resolvedApps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      context.packageManager.queryIntentActivities(
        intent,
        PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
      )
    } else {
      @Suppress("DEPRECATION")
      context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }
    resolvedApps.forEach { info ->
      val pkg = info.activityInfo?.packageName ?: return@forEach
      runCatching {
        context.grantUriPermission(
          pkg,
          outputUri,
          Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
      }
    }
    return intent
  }

  suspend fun compressBitmapToBase64(
    bitmap: Bitmap,
    maxDimension: Int = 360,
    jpegQuality: Int = 55,
  ): String = withContext(Dispatchers.IO) {
    val maxSide = max(bitmap.width, bitmap.height).coerceAtLeast(1)
    val scaled = if (maxSide > maxDimension) {
      val ratio = maxDimension.toFloat() / maxSide.toFloat()
      Bitmap.createScaledBitmap(
        bitmap,
        (bitmap.width * ratio).toInt().coerceAtLeast(1),
        (bitmap.height * ratio).toInt().coerceAtLeast(1),
        true,
      )
    } else {
      bitmap
    }
    var quality = jpegQuality
    var bytes: ByteArray
    do {
      val baos = ByteArrayOutputStream()
      scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
      bytes = baos.toByteArray()
      quality -= 10
    } while (bytes.size > 50_000 && quality >= 20)

    if (scaled !== bitmap) scaled.recycle()
    Base64.encodeToString(bytes, Base64.NO_WRAP)
  }

  suspend fun compressFileToBase64(
    file: File,
    maxDimension: Int = 360,
    jpegQuality: Int = 55,
  ): String = withContext(Dispatchers.IO) {
    if (!file.exists() || file.length() <= 0L) {
      throw IllegalStateException("Captured photo file is empty. Please retry taking the selfie.")
    }
    val decoded: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      runCatching {
        val source = android.graphics.ImageDecoder.createSource(file)
        android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
          decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
          val w = info.size.width.coerceAtLeast(1)
          val h = info.size.height.coerceAtLeast(1)
          val maxSide = max(w, h)
          if (maxSide > maxDimension * 2) {
            val scale = (maxDimension * 2).toFloat() / maxSide.toFloat()
            decoder.setTargetSize(
              (w * scale).toInt().coerceAtLeast(1),
              (h * scale).toInt().coerceAtLeast(1),
            )
          }
        }
      }.getOrElse {
        decodeFileWithBitmapFactory(file, maxDimension)
      }
    } else {
      decodeFileWithBitmapFactory(file, maxDimension)
    }

    try {
      compressBitmapToBase64(decoded, maxDimension, jpegQuality)
    } finally {
      decoded.recycle()
    }
  }

  private fun decodeFileWithBitmapFactory(file: File, maxDimension: Int): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
      throw IllegalStateException("Captured photo file is empty. Please retry taking the selfie.")
    }
    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDimension * 2 || bounds.outHeight / sampleSize > maxDimension * 2) {
      sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return BitmapFactory.decodeFile(file.absolutePath, decodeOpts)
      ?: throw IllegalStateException("Could not decode captured photo.")
  }

  suspend fun compressUriToBase64(
    context: Context,
    uri: Uri,
    maxDimension: Int = 360,
    jpegQuality: Int = 55,
  ): String = withContext(Dispatchers.IO) {
    // Prefer EXIF-aware ImageDecoder on Android 9+ (automatically fixes front-camera rotation)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val imageDecoderBitmap = runCatching {
        val source = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
        android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
          decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
          val w = info.size.width.coerceAtLeast(1)
          val h = info.size.height.coerceAtLeast(1)
          val maxSide = max(w, h)
          if (maxSide > maxDimension * 2) {
            val scale = (maxDimension * 2).toFloat() / maxSide.toFloat()
            decoder.setTargetSize(
              (w * scale).toInt().coerceAtLeast(1),
              (h * scale).toInt().coerceAtLeast(1),
            )
          }
        }
      }.getOrNull()
      if (imageDecoderBitmap != null) {
        return@withContext try {
          compressBitmapToBase64(imageDecoderBitmap, maxDimension, jpegQuality)
        } finally {
          imageDecoderBitmap.recycle()
        }
      }
    }

    // Two-pass BitmapFactory fallback (note: decodeStream ALWAYS returns null when inJustDecodeBounds = true)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val boundsStream = context.contentResolver.openInputStream(uri)
      ?: throw IllegalStateException("Could not open captured image.")
    boundsStream.use { stream ->
      BitmapFactory.decodeStream(stream, null, bounds)
    }

    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
      throw IllegalStateException("Captured image file is empty. Please retry taking the selfie.")
    }

    var sampleSize = 1
    while (bounds.outWidth / sampleSize > maxDimension * 2 || bounds.outHeight / sampleSize > maxDimension * 2) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val decodeStream = context.contentResolver.openInputStream(uri)
      ?: throw IllegalStateException("Could not open captured image.")
    val decoded = decodeStream.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: throw IllegalStateException("Could not decode captured image.")

    try {
      compressBitmapToBase64(decoded, maxDimension, jpegQuality)
    } finally {
      decoded.recycle()
    }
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
