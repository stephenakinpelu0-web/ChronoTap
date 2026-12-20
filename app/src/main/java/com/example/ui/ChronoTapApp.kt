package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ClockHeroCard
import com.example.ui.components.ExecutionLogScreen
import com.example.ui.components.PowerOptimizationCard
import com.example.ui.components.ScheduleConfigCard
import com.example.ui.components.StatusModeBanner
import com.example.ui.components.TargetReticleStage
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald

private data class NavItem(
    val tab: ChronoTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val navItems = listOf(
    NavItem(
        tab = ChronoTab.CONTROL,
        labelRes = R.string.tab_control,
        selectedIcon = Icons.Rounded.Timer,
        unselectedIcon = Icons.Outlined.Timer,
        testTag = "nav_control",
    ),
    NavItem(
        tab = ChronoTab.TARGET,
        labelRes = R.string.tab_target,
        selectedIcon = Icons.Rounded.CenterFocusStrong,
        unselectedIcon = Icons.Outlined.CenterFocusStrong,
        testTag = "nav_target",
    ),
    NavItem(
        tab = ChronoTab.LOG,
        labelRes = R.string.tab_log,
        selectedIcon = Icons.Rounded.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_log",
    ),
)

@Composable
fun ChronoTapApp(
    uiState: ChronoTapUiState,
    onSelectTab: (ChronoTab) -> Unit,
    onSyncNtpClick: () -> Unit,
    onTargetTimeChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onQuickPresetClick: (Long) -> Unit,
    onToggleFloatingTarget: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onScheduleTap: () -> Unit,
    onCancelSchedule: () -> Unit,
    onTestTapNow: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onStageBoundsChanged: (Float, Float) -> Unit,
    onReticleMoved: (Float, Float) -> Unit,
    onToggleReticleLock: () -> Unit,
    onResetHitCounter: () -> Unit,
    onClearLogs: () -> Unit,
    onConsumeBanner: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusBannerMessage) {
        val message = uiState.statusBannerMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            onConsumeBanner()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBackground)) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = ObsidianBackground,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                            tonalElevation = 0.dp,
                        ) {
                            navItems.forEach { item ->
                                val selected = uiState.selectedTab == item.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { onSelectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = SignalCyan,
                                        selectedTextColor = SignalCyan,
                                        indicatorColor = SignalCyan.copy(alpha = 0.14f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(item.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.statusBars,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Image(
                                painter = painterResource(id = R.drawable.ic_chronotap_art_1797757053690),
                                contentDescription = stringResource(R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            navItems.forEach { item ->
                                val selected = uiState.selectedTab == item.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { onSelectTab(item.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = SignalCyan,
                                        selectedTextColor = SignalCyan,
                                        indicatorColor = SignalCyan.copy(alpha = 0.14f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(item.testTag),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars),
                    ) {
                        ChronoTopBar(
                            showLogo = !useNavigationRail,
                            isAccessibilityEnabled = uiState.isAccessibilityEnabled,
                        )

                        when (uiState.selectedTab) {
                            ChronoTab.CONTROL -> ControlDashboardScreen(
                                uiState = uiState,
                                onSyncNtpClick = onSyncNtpClick,
                                onTargetTimeChange = onTargetTimeChange,
                                onDurationChange = onDurationChange,
                                onQuickPresetClick = onQuickPresetClick,
                                onToggleFloatingTarget = onToggleFloatingTarget,
                                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                                onScheduleTap = onScheduleTap,
                                onCancelSchedule = onCancelSchedule,
                                onTestTapNow = onTestTapNow,
                                onOpenBatterySettings = onOpenBatterySettings,
                            )

                            ChronoTab.TARGET -> TargetReticleStage(
                                targetX = uiState.targetX,
                                targetY = uiState.targetY,
                                isReticleLocked = uiState.isReticleLocked,
                                hitCounter = uiState.hitCounter,
                                lastPulseEvent = uiState.lastPulseEvent,
                                scheduleState = uiState.scheduleState,
                                remainingCountdownMs = uiState.remainingCountdownMs,
                                isOverlayMode = false,
                                onBoundsChanged = onStageBoundsChanged,
                                onReticleMoved = onReticleMoved,
                                onLockOrReadyClick = onToggleReticleLock,
                                onCancelClick = {
                                    if (uiState.isArmedOrFiring) onCancelSchedule()
                                    else onSelectTab(ChronoTab.CONTROL)
                                },
                                onTestTapClick = onTestTapNow,
                                onResetCounterClick = onResetHitCounter,
                            )

                            ChronoTab.LOG -> ExecutionLogScreen(
                                logs = uiState.logs,
                                averageAbsDeltaMs = uiState.averageAbsDeltaMs,
                                bestAbsDeltaMs = uiState.bestAbsDeltaMs,
                                onClearLogs = onClearLogs,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChronoTopBar(
    showLogo: Boolean,
    isAccessibilityEnabled: Boolean,
) {
    val badgeColor = if (isAccessibilityEnabled) SignalEmerald else SignalAmber
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showLogo) {
                Image(
                    painter = painterResource(id = R.drawable.ic_chronotap_art_1797757053690),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp)),
                )
            }
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = badgeColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.40f)),
        ) {
            Text(
                text = "OVERLAY",
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ControlDashboardScreen(
    uiState: ChronoTapUiState,
    onSyncNtpClick: () -> Unit,
    onTargetTimeChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onQuickPresetClick: (Long) -> Unit,
    onToggleFloatingTarget: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onScheduleTap: () -> Unit,
    onCancelSchedule: () -> Unit,
    onTestTapNow: () -> Unit,
    onOpenBatterySettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            StatusModeBanner(
                isAccessibilityEnabled = uiState.isAccessibilityEnabled,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            )

            ClockHeroCard(
                currentClockFormatted = uiState.currentClockFormatted,
                ntpSyncState = uiState.ntpSyncState,
                scheduleState = uiState.scheduleState,
                remainingCountdownMs = uiState.remainingCountdownMs,
                onSyncNtpClick = onSyncNtpClick,
            )

            ScheduleConfigCard(
                targetTimeInput = uiState.targetTimeInput,
                targetTimeError = uiState.targetTimeError,
                rolledOverPreview = uiState.rolledOverPreview,
                durationInput = uiState.durationInput,
                durationError = uiState.durationError,
                targetX = uiState.targetX,
                targetY = uiState.targetY,
                isOverlayVisible = uiState.isOverlayVisible,
                isArmedOrFiring = uiState.isArmedOrFiring,
                onTargetTimeChange = onTargetTimeChange,
                onDurationChange = onDurationChange,
                onQuickPresetClick = onQuickPresetClick,
                onOpenFloatingTarget = onToggleFloatingTarget,
                onScheduleTap = onScheduleTap,
                onCancelSchedule = onCancelSchedule,
                onTestTapNow = onTestTapNow,
            )

            PowerOptimizationCard(
                onOpenBatterySettings = onOpenBatterySettings,
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
