package com.museai.container.ui

import com.museai.container.tr
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private const val MAX_LABEL_LENGTH = 32

/** One form for both adding and editing an account. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountEditorContent(
    title: String,
    confirmLabel: String,
    initial: MuseAccount,
    onConfirm: (label: String, accentId: String, iconId: String, clearPhoto: Boolean) -> Unit
) {
    var label by remember(initial.id) { mutableStateOf(initial.label) }
    var accent by remember(initial.id) { mutableStateOf(AccentPreset.fromId(initial.accentId)) }
    var icon by remember(initial.id) { mutableStateOf(AvatarIconPreset.fromId(initial.avatarIconId)) }
    var keepPhoto by remember(initial.id) { mutableStateOf(initial.avatarPath != null) }
    val trimmed = label.trim()
    val preview = initial.copy(
        label = trimmed.ifEmpty { "M" },
        accentId = accent.id,
        avatarIconId = icon.id,
        avatarPath = initial.avatarPath.takeIf { keepPhoto }
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MuseColors.TextPrimary)
        AccountAvatar(preview, size = 72.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
        OutlinedTextField(
            value = label,
            onValueChange = { if (it.length <= MAX_LABEL_LENGTH) label = it },
            singleLine = true,
            label = { Text(tr("Nama akun", "Account name")) },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Text(tr("Warna", "Color"), style = MaterialTheme.typography.titleSmall, color = MuseColors.TextSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AccentPreset.entries.forEach { preset ->
                Choice(preset.label, preset == accent, { accent = preset }) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(preset.color),
                        contentAlignment = Alignment.Center
                    ) {
                        if (preset == accent) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        Text(
            if (keepPhoto) tr("Ikon, menggantikan foto", "Icon, replaces the photo") else tr("Ikon", "Icon"),
            style = MaterialTheme.typography.titleSmall,
            color = MuseColors.TextSecondary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            AvatarIconPreset.entries.forEach { preset ->
                val selected = !keepPhoto && preset == icon
                Choice(preset.label, selected, { icon = preset; keepPhoto = false }) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (selected) MuseColors.AccentSoft else MuseColors.SurfaceSoft)
                            .border(
                                2.dp,
                                if (selected) MuseColors.Accent else Color.Transparent,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val tint = if (selected) MuseColors.AccentText else MuseColors.TextSecondary
                        val vector = avatarPresetVector(preset)
                        if (vector != null) {
                            Icon(vector, null, tint = tint, modifier = Modifier.size(20.dp))
                        } else {
                            Text(preview.initials, style = MaterialTheme.typography.labelLarge, color = tint)
                        }
                    }
                }
            }
        }

        PillButton(
            onClick = { onConfirm(trimmed, accent.id, icon.id, initial.avatarPath != null && !keepPhoto) },
            enabled = trimmed.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(confirmLabel, style = MaterialTheme.typography.labelLarge) }
    }
}

/** 48dp radio target around a smaller visual. */
@Composable
private fun Choice(description: String, selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { content() }
}
