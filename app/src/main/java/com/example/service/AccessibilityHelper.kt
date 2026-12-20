package com.example.service

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityManager

/**
 * Helpers for checking whether [AutoClickService] is enabled in system Accessibility Settings
 * and navigating the user to enable it.
 */
object AccessibilityHelper {

    fun isServiceEnabled(context: Context): Boolean {
        if (AutoClickService.isRunning) return true

        val expectedComponent = ComponentName(context, AutoClickService::class.java)
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        )
        if (!enabledServices.isNullOrBlank()) {
            val flattenedLong = expectedComponent.flattenToString()
            val flattenedShort = expectedComponent.flattenToShortString()
            val matched = enabledServices.split(':').any { entry ->
                entry.equals(flattenedLong, ignoreCase = true) ||
                    entry.equals(flattenedShort, ignoreCase = true)
            }
            if (matched) return true
        }

        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val running = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return running.any { info ->
            val serviceInfo = info.resolveInfo?.serviceInfo ?: return@any false
            serviceInfo.packageName == context.packageName &&
                serviceInfo.name == AutoClickService::class.java.name
        }
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        }
    }
}
