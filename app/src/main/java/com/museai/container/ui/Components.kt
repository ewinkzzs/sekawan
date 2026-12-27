package com.museai.container.ui

import com.museai.container.tr
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun quotaColor(level: QuotaLevel): Color = when (level) {
    QuotaLevel.OK -> MuseColors.StatusLive
    QuotaLevel.LOW -> MuseColors.StatusWarn
    QuotaLevel.EMPTY -> MuseColors.StatusDanger
    QuotaLevel.UNKNOWN -> MuseColors.TextMuted
}

/** Bar whose filled part is what is left, so a full bar always means a usable account. */
@Composable
fun QuotaBar(
    leftPercent: Int,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    track: Color = MuseColors.SurfaceMuted
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(track)
            .clearAndSetSemantics { }
    ) {
        if (leftPercent > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth((leftPercent / 100f).coerceIn(0.03f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun UnreadBadge(count: Int) {
    if (count <= 0) return
    Surface(shape = CircleShape, color = MuseColors.StatusDanger) {
        Text(
            text = if (count > 99) "99+" else "$count",
            style = MaterialTheme.typography.labelMedium,
            color = MuseColors.InkOnDanger,
            modifier = Modifier
                .padding(horizontal = 7.dp, vertical = 2.dp)
                .semantics { contentDescription = tr("$count pesan baru", "$count new messages") }
        )
    }
}

/** 48dp round icon button used in every header. */
@Composable
fun HeaderIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = MuseColors.TextPrimary,
    container: Color = Color.Transparent
) {
    Surface(onClick = onClick, shape = CircleShape, color = container) {
        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun PillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    container: Color = MuseColors.Accent,
    contentColor: Color = MuseColors.InkOnAccent,
    content: @Composable RowScope.() -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = if (enabled) container else MuseColors.SurfaceSoft,
        contentColor = if (enabled) contentColor else MuseColors.TextMuted,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(
                8.dp,
                Alignment.CenterHorizontally
            ),
            content = content
        )
    }
}

/** One choice out of a few short ones, as a sliding pill. */
@Composable
fun <T> SegmentedPicker(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    track: Color = MuseColors.SurfaceSoft
) {
    val position by animateFloatAsState(options.indexOf(selected).toFloat(), tween(180), label = "segment")
    val thumb = if (MuseColors.isDark) MuseColors.SurfaceMuted else MuseColors.SurfaceWhite
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(track)
            .drawBehind {
                // Read while drawing, so the slide never recomposes the row.
                val inset = 4.dp.toPx()
                val width = (size.width - inset * 2) / options.size
                val height = size.height - inset * 2
                drawRoundRect(
                    thumb,
                    topLeft = Offset(inset + width * position, inset),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(height / 2)
                )
            }
            .padding(4.dp)
            .selectableGroup()
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .selectable(selected = on, role = Role.RadioButton, onClick = { onChange(option) })
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) MuseColors.TextPrimary else MuseColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MuseColors.SurfaceWhite,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = MuseColors.TextPrimary) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium, color = MuseColors.TextSecondary) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel, color = MuseColors.StatusDanger) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Batal", "Cancel"), color = MuseColors.TextSecondary) }
        }
    )
}
