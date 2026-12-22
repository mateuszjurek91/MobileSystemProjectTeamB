package com.example.focushydrate.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp

internal enum class ActionStyle { Primary, Secondary, Tonal, Muted, Destructive }

@Composable
internal fun ActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    style: ActionStyle = ActionStyle.Primary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    interactionSource: MutableInteractionSource? = null,
    busy: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.small
    val touchTarget = modifier.heightIn(min = 48.dp)
    val keepColors = enabled && busy
    if (style == ActionStyle.Secondary) {
        val buttonColors = ButtonDefaults.outlinedButtonColors()
        OutlinedButton(
            onClick = audible(onClick),
            modifier = touchTarget,
            enabled = enabled && !busy,
            shape = shape,
            border = BorderStroke(1.dp, if (enabled) colors.outline else colors.outlineVariant),
            colors = if (keepColors) buttonColors.copy(disabledContentColor = buttonColors.contentColor)
                else buttonColors,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content
        )
    } else {
        val buttonColors: ButtonColors = when (style) {
            ActionStyle.Tonal -> ButtonDefaults.buttonColors(
                containerColor = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer
            )
            ActionStyle.Muted -> ButtonDefaults.buttonColors(
                containerColor = colors.onSurface.copy(alpha = 0.14f)
                    .compositeOver(colors.surface).copy(alpha = 0.70f),
                contentColor = colors.onSurface
            )
            ActionStyle.Destructive -> ButtonDefaults.buttonColors(
                containerColor = colors.errorContainer,
                contentColor = colors.onErrorContainer
            )
            else -> ButtonDefaults.buttonColors()
        }
        Button(
            onClick = audible(onClick),
            modifier = touchTarget,
            enabled = enabled && !busy,
            shape = shape,
            colors = if (keepColors) buttonColors.copy(
                disabledContainerColor = buttonColors.containerColor,
                disabledContentColor = buttonColors.contentColor
            ) else buttonColors,
            contentPadding = contentPadding,
            interactionSource = interactionSource,
            content = content
        )
    }
}

@Composable
internal fun ActionIconButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    busy: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = IconButtonDefaults.filledTonalIconButtonColors()
    FilledTonalIconButton(
        onClick = audible(onClick),
        enabled = enabled && !busy,
        shape = MaterialTheme.shapes.small,
        colors = if (enabled && busy) colors.copy(
            disabledContainerColor = colors.containerColor,
            disabledContentColor = colors.contentColor
        ) else colors,
        content = content
    )
}

@Composable
internal fun ChoiceChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = audible(onClick),
        label = label,
        leadingIcon = leadingIcon,
        modifier = modifier,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = colors.primary,
            selectedLabelColor = colors.onPrimary,
            selectedLeadingIconColor = colors.onPrimary
        )
    )
}
