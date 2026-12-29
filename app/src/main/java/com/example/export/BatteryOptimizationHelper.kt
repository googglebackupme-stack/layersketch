package com.example.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/**
 * Checks and requests battery-optimization exemption so aggressive OEM battery savers
 * (such as TECNO HiOS, Xiaomi MIUI, etc.) do not kill VideoExportService mid-encode.
 */
object BatteryOptimizationHelper {

  /**
   * Returns true if this app is exempted from Doze / battery optimization,
   * or on Android versions below API 23 where battery optimization does not exist.
   */
  fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
    return try {
      val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
      pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    } catch (_: Exception) {
      true
    }
  }

  /**
   * Opens the system battery-optimization exemption prompt for this app.
   * Falls back to the system battery optimization settings list if the direct
   * dialog intent is unavailable on a specific ROM.
   */
  fun openExemptionRequest(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
    val pkgUri = Uri.parse("package:${context.packageName}")
    val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
      data = pkgUri
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
      context.startActivity(directIntent)
      return true
    } catch (_: Exception) {
      // Fallback for ROMs restricting direct ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
    }
    return try {
      val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(fallbackIntent)
      true
    } catch (_: Exception) {
      false
    }
  }
}
