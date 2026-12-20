package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.time.TimeFormatUtils
import com.example.ui.TapPulseEvent
import com.example.ui.TapScheduleState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import kotlin.math.roundToInt

@Composable
fun TargetReticleStage(
    targetX: Float,
    targetY: Float,
    isReticleLocked: Boolean,
    hitCounter: Int,
    lastPulseEvent: TapPulseEvent?,
    scheduleState: TapScheduleState,
    remainingCountdownMs: Long,
    isOverlayMode: Boolean,
    onBoundsChanged: (Float, Float) -> Unit,
    onReticleMoved: (Float, Float) -> Unit,
    onLockOrReadyClick: () -> Unit,
    onCancelClick: () -> Unit,
    onTestTapClick: () -> Unit,
    onResetCounterClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isOverlayMode) {
        BackHandler(onBack = onCancelClick)
    }

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val currentX by rememberUpdatedState(targetX)
    val currentY by rememberUpdatedState(targetY)
    val currentLocked by rememberUpdatedState(isReticleLocked)

    val rippleProgress = remember { Animatable(0f) }
    LaunchedEffect(lastPulseEvent?.eventId) {
        if (lastPulseEvent != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
            )
        }
    }

    val reticleColor = when {
        scheduleState is TapScheduleState.Armed -> SignalAmber
        isReticleLocked -> SignalEmerald
        else -> SignalCyan
    }

    val bgAlpha = if (isOverlayMode) 0.94f else 1f
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val majorGridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.50f)
    val rulerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val reticleCd = stringResource(R.string.cd_reticle_crosshair)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBackground.copy(alpha = bgAlpha))
            .onSizeChanged { size ->
                onBoundsChanged(size.width.toFloat(), size.height.toFloat())
            },
    ) {
        val stageWidthPx = with(density) { maxWidth.toPx() }
        val stageHeightPx = with(density) { maxHeight.toPx() }
        val pulseAlpha = (1f - rippleProgress.value).coerceIn(0f, 1f)
        val pulseEvent = lastPulseEvent

        // Full-bleed precision coordinate grid, ruler ticks, guidelines, reticle, and tap shockwave.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = "$reticleCd X ${targetX.toInt()} Y ${targetY.toInt()}" }
                .pointerInput(isReticleLocked) {
                    if (!currentLocked) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onReticleMoved(currentX + dragAmount.x, currentY + dragAmount.y)
                        }
                    }
                },
        ) {
            val minorStep = 32.dp.toPx()
            val majorStep = minorStep * 4f

            // Minor vertical grid lines
            var gx = 0f
            var index = 0
            while (gx <= size.width) {
                val isMajor = index % 4 == 0
                drawLine(
                    color = if (isMajor) majorGridColor else gridColor,
                    start = Offset(gx, 0f),
                    end = Offset(gx, size.height),
                    strokeWidth = if (isMajor) 1.dp.toPx() else 0.6.dp.toPx(),
                )
                // Top ruler tick
                val tickH = if (isMajor) 12.dp.toPx() else 6.dp.toPx()
                drawLine(
                    color = rulerColor,
                    start = Offset(gx, 0f),
                    end = Offset(gx, tickH),
                    strokeWidth = 1.dp.toPx(),
                )
                gx += minorStep
                index++
            }

            // Minor horizontal grid lines
            var gy = 0f
            var yIndex = 0
            while (gy <= size.height) {
                val isMajor = yIndex % 4 == 0
                drawLine(
                    color = if (isMajor) majorGridColor else gridColor,
                    start = Offset(0f, gy),
                    end = Offset(size.width, gy),
                    strokeWidth = if (isMajor) 1.dp.toPx() else 0.6.dp.toPx(),
                )
                // Left ruler tick
                val tickW = if (isMajor) 12.dp.toPx() else 6.dp.toPx()
                drawLine(
                    color = rulerColor,
                    start = Offset(0f, gy),
                    end = Offset(tickW, gy),
                    strokeWidth = 1.dp.toPx(),
                )
                gy += minorStep
                yIndex++
            }

            val cx = targetX.coerceIn(0f, size.width)
            val cy = targetY.coerceIn(0f, size.height)

            // Dashed full-span alignment axes
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
            drawLine(
                color = reticleColor.copy(alpha = 0.42f),
                start = Offset(cx, 0f),
                end = Offset(cx, size.height),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect,
            )
            drawLine(
                color = reticleColor.copy(alpha = 0.42f),
                start = Offset(0f, cy),
                end = Offset(size.width, cy),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect,
            )

            // Expanding tap shockwave ripple on fire
            if (pulseEvent != null && rippleProgress.value > 0f && rippleProgress.value < 1f) {
                val px = pulseEvent.xPx.coerceIn(0f, size.width)
                val py = pulseEvent.yPx.coerceIn(0f, size.height)
                val maxR = 110.dp.toPx()
                drawCircle(
                    color = SignalEmerald.copy(alpha = 0.35f * pulseAlpha),
                    radius = 16.dp.toPx() + maxR * rippleProgress.value,
                    center = Offset(px, py),
                )
                drawCircle(
                    color = SignalEmerald.copy(alpha = 0.9f * pulseAlpha),
                    radius = 12.dp.toPx() + maxR * 0.72f * rippleProgress.value,
                    center = Offset(px, py),
                    style = Stroke(width = 3.dp.toPx()),
                )
            }

            // Reticle concentric optical rings & crosshair arms
            val outerR = 40.dp.toPx()
            val innerR = 18.dp.toPx()
            val armGap = 8.dp.toPx()
            val armLen = 54.dp.toPx()

            // Soft halo
            drawCircle(
                color = reticleColor.copy(alpha = 0.12f),
                radius = outerR + 8.dp.toPx(),
                center = Offset(cx, cy),
            )
            // Outer ring
            drawCircle(
                color = reticleColor,
                radius = outerR,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx()),
            )
            // Inner ring
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = innerR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx()),
            )

            // 4 cardinal crosshair arms
            drawLine(reticleColor, Offset(cx - armLen, cy), Offset(cx - armGap, cy), 2.dp.toPx())
            drawLine(reticleColor, Offset(cx + armGap, cy), Offset(cx + armLen, cy), 2.dp.toPx())
            drawLine(reticleColor, Offset(cx, cy - armLen), Offset(cx, cy - armGap), 2.dp.toPx())
            drawLine(reticleColor, Offset(cx, cy + armGap), Offset(cx, cy + armLen), 2.dp.toPx())

            // Amber 12-o-clock calibration marker
            drawLine(
                color = SignalAmber,
                start = Offset(cx, cy - outerR + 2.dp.toPx()),
                end = Offset(cx, cy - innerR - 4.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
            )

            // Center pinpoint dot
            drawCircle(
                color = reticleColor,
                radius = 4.dp.toPx(),
                center = Offset(cx, cy),
            )
            drawCircle(
                color = Color.White,
                radius = 1.8.dp.toPx(),
                center = Offset(cx, cy),
            )
        }

        // Floating live X/Y badge anchored smoothly near the reticle
        val badgeOffsetX = with(density) {
            val raw = targetX - 68.dp.toPx()
            raw.coerceIn(12.dp.toPx(), (stageWidthPx - 148.dp.toPx()).coerceAtLeast(12.dp.toPx()))
        }
        val badgeOffsetY = with(density) {
            val below = targetY + 58.dp.toPx()
            val above = targetY - 88.dp.toPx()
            if (below < stageHeightPx - 190.dp.toPx()) below else above.coerceAtLeast(80.dp.toPx())
        }

        Surface(
            modifier = Modifier.offset {
                IntOffset(badgeOffsetX.roundToInt(), badgeOffsetY.roundToInt())
            },
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, reticleColor.copy(alpha = 0.65f)),
            shadowElevation = 6.dp,
        ) {
            Text(
                text = "X:${targetX.toInt()}  Y:${targetY.toInt()}",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = reticleColor,
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("reticle_coord_pill"),
            )
        }

        // Top instructional & countdown pill
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(
                    if (isOverlayMode) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier,
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(reticleColor, CircleShape),
                    )
                    Text(
                        text = when {
                            scheduleState is TapScheduleState.Armed ->
                                "ARMED · ${TimeFormatUtils.formatCountdown(remainingCountdownMs)}"
                            isReticleLocked -> stringResource(R.string.reticle_locked)
                            else -> stringResource(R.string.reticle_hint)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = if (scheduleState is TapScheduleState.Armed) {
                                JetBrainsMonoFontFamily
                            } else {
                                MaterialTheme.typography.labelMedium.fontFamily
                            },
                        ),
                        color = if (scheduleState is TapScheduleState.Armed) {
                            SignalAmber
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
        }

        // Floating Mini Control Panel ("Lock Position / Ready", "Test", and "Cancel")
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .then(
                    if (isOverlayMode) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier,
                )
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 10.dp,
            tonalElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.reticle_title).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "X ${targetX.toInt()} px  ·  Y ${targetY.toInt()} px",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontFeatureSettings = "tnum",
                            ),
                            color = reticleColor,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TouchApp,
                                    contentDescription = null,
                                    tint = SignalEmerald,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "$hitCounter",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("hit_counter_text"),
                                )
                            }
                        }
                        IconButton(
                            onClick = onResetCounterClick,
                            modifier = Modifier.testTag("reset_hit_counter_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.reticle_reset_counter),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onLockOrReadyClick,
                        modifier = Modifier
                            .weight(1.35f)
                            .height(48.dp)
                            .testTag("lock_position_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isReticleLocked && !isOverlayMode) {
                                SignalEmerald
                            } else {
                                SignalCyan
                            },
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(
                            imageVector = if (isReticleLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isOverlayMode) {
                                stringResource(R.string.btn_lock_position)
                            } else if (isReticleLocked) {
                                "Unlock"
                            } else {
                                stringResource(R.string.btn_lock_position)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }

                    OutlinedButton(
                        onClick = onTestTapClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("stage_test_tap_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Text(
                            text = "Test",
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalCyan,
                        )
                    }

                    OutlinedButton(
                        onClick = onCancelClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("stage_cancel_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SignalCoral.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.btn_cancel),
                            tint = SignalCoral,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
