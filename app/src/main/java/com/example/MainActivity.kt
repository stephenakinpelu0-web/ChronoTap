package com.example

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.ChronoTapApp
import com.example.ui.ChronoTapViewModel
import com.example.ui.theme.ChronoTapTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ChronoTapViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            ChronoTapTheme(darkTheme = true) {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                // Keep screen awake automatically while a precision tap countdown is armed.
                LaunchedEffect(uiState.isArmedOrFiring) {
                    if (uiState.isArmedOrFiring) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                ChronoTapApp(
                    uiState = uiState,
                    onSelectTab = viewModel::selectTab,
                    onSyncNtpClick = viewModel::syncNtpClock,
                    onTargetTimeChange = viewModel::updateTargetTimeInput,
                    onDurationChange = viewModel::updateDurationInput,
                    onQuickPresetClick = viewModel::applyQuickPreset,
                    onToggleFloatingTarget = viewModel::toggleFloatingTargetOverlay,
                    onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                    onScheduleTap = viewModel::scheduleTap,
                    onCancelSchedule = viewModel::cancelSchedule,
                    onTestTapNow = viewModel::triggerTestTapNow,
                    onOpenBatterySettings = ::openBatteryOptimizationSettings,
                    onStageBoundsChanged = viewModel::onStageBoundsChanged,
                    onReticleMoved = viewModel::updateReticlePosition,
                    onToggleReticleLock = viewModel::toggleReticleLock,
                    onResetHitCounter = viewModel::resetHitCounter,
                    onClearLogs = viewModel::clearLogs,
                    onConsumeBanner = viewModel::consumeBannerMessage,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshAccessibilityStatus()
    }

    private fun openBatteryOptimizationSettings() {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            val fallback = Intent(Settings.ACTION_SETTINGS)
            if (fallback.resolveActivity(packageManager) != null) {
                startActivity(fallback)
            }
        }
    }
}
