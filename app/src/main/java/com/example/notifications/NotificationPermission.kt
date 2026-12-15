package com.example.notifications

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

// The permission belongs to the app on this phone, not to a user, so one flag per install is enough.
// This file is excluded from backup, so a reinstall asks again.
private fun Context.notificationPrefs() = getSharedPreferences("notification_permission", Context.MODE_PRIVATE)

fun Context.markNotificationPermissionAsked() {
  notificationPrefs().edit().putBoolean("asked", true).apply()
}

fun Context.notificationPermissionAsked(): Boolean = notificationPrefs().getBoolean("asked", false)

/** True only until the first request of this install. Before Android 13 there is no runtime permission. */
fun Context.shouldAskNotificationPermission(): Boolean =
  Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
    !notificationPermissionAsked() &&
    ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
