package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan

@Composable
fun ScheduleConfigCard(
    targetTimeInput: String,
    targetTimeError: String?,
    rolledOverPreview: Boolean,
    durationInput: String,
    durationError: String?,
    targetX: Float,
    targetY: Float,
    isOverlayVisible: Boolean,
    isArmedOrFiring: Boolean,
    onTargetTimeChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onQuickPresetClick: (Long) -> Unit,
    onOpenFloatingTarget: () -> Unit,
    onScheduleTap: () -> Unit,
    onCancelSchedule: () -> Unit,
    onTestTapNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.section_schedule),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = onTestTapNow,
                    modifier = Modifier.testTag("test_tap_button"),
                ) {
                    Text(
                        text = stringResource(R.string.btn_test_tap_now),
                        style = MaterialTheme.typography.labelLarge,
                        color = SignalCyan,
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = targetTimeInput,
                onValueChange = onTargetTimeChange,
                enabled = !isArmedOrFiring,
                label = {
                    Text(
                        text = stringResource(R.string.label_target_time),
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = if (isArmedOrFiring) SignalAmber else SignalCyan,
                    )
                },
                supportingText = {
                    Text(
                        text = when {
                            targetTimeError != null -> targetTimeError
                            rolledOverPreview -> stringResource(R.string.label_rollover_tomorrow)
                            else -> stringResource(R.string.label_scheduled_today)
                        },
                        color = when {
                            targetTimeError != null -> MaterialTheme.colorScheme.error
                            rolledOverPreview -> SignalAmber
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                isError = targetTimeError != null,
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontFeatureSettings = "tnum",
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SignalCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedLabelColor = SignalCyan,
                    cursorColor = SignalCyan,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("target_time_input"),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetChip(
                    label = stringResource(R.string.preset_10s),
                    enabled = !isArmedOrFiring,
                    onClick = { onQuickPresetClick(10_000L) },
                    testTag = "preset_10s_chip",
                )
                PresetChip(
                    label = stringResource(R.string.preset_30s),
                    enabled = !isArmedOrFiring,
                    onClick = { onQuickPresetClick(30_000L) },
                    testTag = "preset_30s_chip",
                )
                PresetChip(
                    label = stringResource(R.string.preset_1m),
                    enabled = !isArmedOrFiring,
                    onClick = { onQuickPresetClick(60_000L) },
                    testTag = "preset_1m_chip",
                )
                PresetChip(
                    label = stringResource(R.string.preset_5m),
                    enabled = !isArmedOrFiring,
                    onClick = { onQuickPresetClick(300_000L) },
                    testTag = "preset_5m_chip",
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                OutlinedTextField(
                    value = durationInput,
                    onValueChange = onDurationChange,
                    enabled = !isArmedOrFiring,
                    label = {
                        Text(
                            text = stringResource(R.string.label_tap_duration),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    isError = durationError != null,
                    supportingText = durationError?.let { err ->
                        { Text(text = err, style = MaterialTheme.typography.bodySmall) }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontFeatureSettings = "tnum",
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SignalCyan,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("duration_input"),
                )

                Surface(
                    onClick = onOpenFloatingTarget,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 4.dp)
                        .testTag("coordinates_summary_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.section_target).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "X ${targetX.toInt()} · Y ${targetY.toInt()}",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontFeatureSettings = "tnum",
                            ),
                            color = SignalCyan,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onOpenFloatingTarget,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("show_floating_target_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = SignalCyan,
                ),
                border = BorderStroke(
                    1.dp,
                    if (isOverlayVisible) SignalAmber.copy(alpha = 0.65f) else SignalCyan.copy(alpha = 0.45f),
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.CenterFocusStrong,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = if (isOverlayVisible) SignalAmber else SignalCyan,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isOverlayVisible) {
                        stringResource(R.string.btn_hide_reticle)
                    } else {
                        stringResource(R.string.btn_show_reticle)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isOverlayVisible) SignalAmber else SignalCyan,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (isArmedOrFiring) {
                    Button(
                        onClick = onCancelSchedule,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("cancel_schedule_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCoral,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.btn_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Button(
                        onClick = onScheduleTap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("schedule_tap_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyan,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.btn_schedule_tap),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    FilterChip(
        selected = false,
        enabled = enabled,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
            )
        },
        shape = RoundedCornerShape(10.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            labelColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.testTag(testTag),
    )
}
