package com.example

import android.content.Context
import android.content.pm.PackageManager
import com.example.data.StudioPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CleanupPolishUnitTest {

  @Test
  fun appNameIsAkibukiInResources() {
    val context: Context = RuntimeEnvironment.getApplication()
    assertEquals("আঁকিবুঁকি", context.getString(R.string.app_name))
  }

  @Test
  fun onboardingFlagPersistsAndDefaultsFalse() {
    val context: Context = RuntimeEnvironment.getApplication()
    StudioPreferences.setOnboardingCompleted(context, false)
    assertFalse(StudioPreferences.hasCompletedOnboarding(context))
    StudioPreferences.setOnboardingCompleted(context, true)
    assertTrue(StudioPreferences.hasCompletedOnboarding(context))
  }

  @Test
  fun cameraPermissionRemovedAndRequiredPermissionsPreserved() {
    val context: Context = RuntimeEnvironment.getApplication()
    val pkgInfo = context.packageManager.getPackageInfo(
      context.packageName,
      PackageManager.GET_PERMISSIONS
    )
    val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertFalse("CAMERA permission should be removed", "android.permission.CAMERA" in perms)
    assertTrue("RECORD_AUDIO must remain", "android.permission.RECORD_AUDIO" in perms)
    assertTrue("POST_NOTIFICATIONS must remain", "android.permission.POST_NOTIFICATIONS" in perms)
    assertTrue("FOREGROUND_SERVICE must remain", "android.permission.FOREGROUND_SERVICE" in perms)
    assertTrue("WAKE_LOCK must remain", "android.permission.WAKE_LOCK" in perms)
    assertTrue(
      "REQUEST_IGNORE_BATTERY_OPTIMIZATIONS must remain",
      "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" in perms
    )
  }

  @Test
  fun splashLogoDrawableExists() {
    val context: Context = RuntimeEnvironment.getApplication()
    val logoId = context.resources.getIdentifier("logo_akibuki_green", "drawable", context.packageName)
    assertTrue("logo_akibuki_green must exist for splash and header", logoId != 0)
  }
}
