package com.example.focushydrate.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val ConfirmationHoldMillis = 950L

/**
 * Runs [onConfirm] after a continuous hold. Short taps show a fill preview and
 * report [onShortPress]. An unavailable action can still report [onUnavailable].
 */
@Composable
internal fun HoldConfirmationButton(
    text: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    available: Boolean = true,
    icon: ImageVector? = null,
    accessibilityLabel: String = text,
    confirmationLabel: String = text,
    onShortPress: () -> Unit = {},
    onUnavailable: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val buttonColors = ButtonDefaults.filledTonalButtonColors()
    val fill = remember { Animatable(0f) }
    var touching by remember { mutableStateOf(false) }
    var shortPress by remember { mutableIntStateOf(0) }
    var previewedPress by remember { mutableIntStateOf(0) }
    val currentOnConfirm by rememberUpdatedState(audible(onConfirm))
    val currentOnShortPress by rememberUpdatedState(onShortPress)
    val currentOnUnavailable by rememberUpdatedState(onUnavailable)
    val recordShortPress = {
        if (available) {
            shortPress++
            currentOnShortPress()
        } else {
            currentOnUnavailable()
        }
    }
    val interactive = enabled && !busy
    LaunchedEffect(interactive, available, touching, shortPress) {
        if (!interactive || !available) {
            fill.snapTo(0f)
        } else if (touching) {
            previewedPress = shortPress
            val fullPauseMillis = 100
            fill.snapTo(0.30f)
            fill.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ConfirmationHoldMillis.toInt() - fullPauseMillis,
                    easing = Easing { fraction -> fraction * (2f - fraction) }
                )
            )
        } else {
            if (previewedPress != shortPress) {
                previewedPress = shortPress
                if (fill.value <= 0.35f) {
                    if (fill.value < 0.30f) fill.snapTo(0.30f)
                    delay(130)
                }
            }
            val returnMillis = (fill.value * 420).roundToInt()
            fill.animateTo(0f, tween(returnMillis, easing = LinearEasing))
        }
    }
    val contentColor = if (enabled && available) buttonColors.contentColor else buttonColors.disabledContentColor
    val containerColor = when {
        enabled && available -> buttonColors.containerColor
        enabled && touching -> colors.outlineVariant
        else -> buttonColors.disabledContainerColor
    }

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.small)
            .background(containerColor)
            .drawBehind {
                if (interactive) {
                    val fillWidth = size.width * fill.value
                    val startX = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - fillWidth
                    drawRect(
                        color = colors.primary.copy(alpha = 0.26f),
                        topLeft = Offset(startX, 0f),
                        size = Size(fillWidth, size.height)
                    )
                }
            }
            .semantics {
                contentDescription = accessibilityLabel
                role = Role.Button
                if (interactive) {
                    onClick {
                        recordShortPress()
                        true
                    }
                    if (available) {
                        onLongClick(label = confirmationLabel) {
                            currentOnConfirm()
                            true
                        }
                    }
                } else {
                    disabled()
                }
            }
            .pointerInput(interactive, available) {
                if (!interactive) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown().consume()
                    touching = true
                    try {
                        val waitForRelease: suspend AwaitPointerEventScope.() -> Boolean = {
                            val up = waitForUpOrCancellation()
                            up?.consume()
                            up != null
                        }
                        val released = if (available) withTimeoutOrNull(ConfirmationHoldMillis, waitForRelease)
                        else waitForRelease()
                        when (released) {
                            null -> currentOnConfirm()
                            true -> recordShortPress()
                            false -> Unit
                        }
                    } finally {
                        touching = false
                    }
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = contentColor
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            textAlign = TextAlign.Center
        )
    }
}
