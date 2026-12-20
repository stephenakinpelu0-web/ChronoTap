package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.time.TimeFormatUtils
import com.example.ui.NtpSyncState
import com.example.ui.TapScheduleState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald

@Composable
fun ClockHeroCard(
    currentClockFormatted: String,
    ntpSyncState: NtpSyncState,
    scheduleState: TapScheduleState,
    remainingCountdownMs: Long,
    onSyncNtpClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isArmed = scheduleState is TapScheduleState.Armed
    val isFiring = scheduleState is TapScheduleState.Firing
    val isCompleted = scheduleState is TapScheduleState.Completed
    val isSynced = ntpSyncState is NtpSyncState.Synced

    val accentColor = when {
        isArmed -> SignalAmber
        isFiring || isCompleted -> SignalEmerald
        isSynced -> SignalCyan
        else -> MaterialTheme.colorScheme.outline
    }

    val statusText = when (scheduleState) {
        is TapScheduleState.Armed -> stringResource(R.string.status_armed)
        is TapScheduleState.Firing -> stringResource(R.string.status_firing)
        is TapScheduleState.Completed -> stringResource(R.string.status_fired)
        TapScheduleState.Idle -> stringResource(R.string.status_ready)
    }

    val pulseTransition = rememberInfiniteTransition(label = "status_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = if (isArmed || isFiring) 1f else 0.7f,
        targetValue = if (isArmed || isFiring) 0.25f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isFiring) 260 else 800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    val gradientBg = Brush.verticalGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.10f),
            MaterialTheme.colorScheme.surface,
        ),
    )

    val statusCd = stringResource(R.string.cd_status_indicator)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradientBg)
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isSynced) {
                        stringResource(R.string.clock_label_ntp)
                    } else {
                        stringResource(R.string.clock_label_device)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSynced) SignalCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.sp,
                )

                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
                    modifier = Modifier.semantics { contentDescription = "$statusCd: $statusText" },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(accentColor),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = currentClockFormatted,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 36.sp,
                    lineHeight = 42.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag("live_clock_text"),
            )

            AnimatedVisibility(
                visible = scheduleState is TapScheduleState.Armed,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                if (scheduleState is TapScheduleState.Armed) {
                    val progress = (
                        1f - (remainingCountdownMs.toFloat() / scheduleState.totalWindowMs.coerceAtLeast(1L))
                        ).coerceIn(0f, 1f)
                    Column(modifier = Modifier.padding(top = 14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = stringResource(R.string.label_countdown).uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalAmber,
                            )
                            Text(
                                text = TimeFormatUtils.formatCountdown(remainingCountdownMs),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = SignalAmber,
                                modifier = Modifier.testTag("countdown_text"),
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                            color = SignalAmber,
                            trackColor = SignalAmber.copy(alpha = 0.18f),
                            strokeCap = StrokeCap.Round,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    when (ntpSyncState) {
                        is NtpSyncState.Synced -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SignalEmerald,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.ntp_synced_via,
                                        ntpSyncState.result.serverHost,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${stringResource(R.string.ntp_offset_label)}: ${
                                    TimeFormatUtils.formatSignedMs(ntpSyncState.result.offsetMs)
                                }  ·  RTT: ${ntpSyncState.result.roundTripMs} ms",
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalCyan,
                            )
                        }

                        is NtpSyncState.Syncing -> {
                            Text(
                                text = stringResource(R.string.btn_syncing),
                                style = MaterialTheme.typography.bodySmall,
                                color = SignalCyan,
                            )
                        }

                        is NtpSyncState.Failed -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.ntp_error_prefix,
                                        ntpSyncState.message,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 2,
                                )
                            }
                        }

                        NtpSyncState.Unsynced -> {
                            Text(
                                text = stringResource(R.string.ntp_unsynced),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                val syncCd = stringResource(R.string.cd_sync_clock)
                OutlinedButton(
                    onClick = onSyncNtpClick,
                    enabled = ntpSyncState !is NtpSyncState.Syncing,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.55f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = SignalCyan,
                    ),
                    modifier = Modifier
                        .testTag("sync_ntp_button")
                        .semantics { contentDescription = syncCd },
                ) {
                    if (ntpSyncState is NtpSyncState.Syncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = SignalCyan,
                        )
                    } else {
                        Icon(
                            imageVector = if (isSynced) Icons.Rounded.Sync else Icons.Outlined.CloudSync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (ntpSyncState is NtpSyncState.Syncing) {
                            stringResource(R.string.btn_syncing)
                        } else {
                            stringResource(R.string.btn_sync_ntp)
                        },
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
