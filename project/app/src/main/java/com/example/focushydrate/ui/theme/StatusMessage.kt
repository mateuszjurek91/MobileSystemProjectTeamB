package com.example.focushydrate.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal enum class MessageTone { Info, Success, Error }

@Composable
internal fun StatusMessage(
    text: String,
    modifier: Modifier = Modifier,
    tone: MessageTone = MessageTone.Error,
    iconOverride: ImageVector? = null,
    action: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val (background, foreground, icon) = when (tone) {
        MessageTone.Info -> Triple(colors.surfaceVariant, colors.onSurfaceVariant, Icons.Outlined.Info)
        MessageTone.Success -> Triple(colors.primaryContainer, colors.onPrimaryContainer, Icons.Outlined.CheckCircle)
        MessageTone.Error -> Triple(colors.errorContainer, colors.onErrorContainer, Icons.Outlined.ErrorOutline)
    }

    Surface(
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.small,
        color = background,
        contentColor = foreground,
        border = BorderStroke(1.dp, foreground.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = iconOverride ?: icon,
                    contentDescription = null,
                    modifier = Modifier.size(if (iconOverride == null) 20.dp else 24.dp)
                )
                Text(text, style = MaterialTheme.typography.bodyMedium)
            }
            action?.invoke()
        }
    }
}
