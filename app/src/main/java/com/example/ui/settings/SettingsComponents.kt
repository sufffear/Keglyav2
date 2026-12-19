package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalVelarisPalette

/** Узкий экран или крупный системный шрифт: значения переносим под заголовок. */
@Composable
internal fun isCompactSettingsLayout(): Boolean {
    val widthDp = LocalConfiguration.current.screenWidthDp
    val fontScale = LocalDensity.current.fontScale
    return widthDp / fontScale < 340f
}

/** Верхняя панель вложенного экрана настроек с кнопкой возврата. */
@Composable
internal fun SettingsHeader(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    backTestTag: String = "settings_back",
) {
    val palette = LocalVelarisPalette.current
    val compact = isCompactSettingsLayout()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag(backTestTag),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = palette.textPrimary,
                )
            }
        } else {
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.headlineSmall,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }
    }
}

/** Группа настроек в виде скруглённой карточки с заголовком раздела. */
@Composable
internal fun SettingsGroup(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalVelarisPalette.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = palette.secondaryAccent,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 6.dp),
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.28f)),
        ) {
            Column(
                modifier = Modifier.padding(vertical = 4.dp),
                content = content,
            )
        }
    }
}

@Composable
internal fun SettingsDivider() {
    val palette = LocalVelarisPalette.current
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = palette.outline.copy(alpha = 0.22f),
    )
}

@Composable
private fun SettingsLeadingIcon(icon: ImageVector) {
    val palette = LocalVelarisPalette.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.primaryAccent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.primaryAccent,
            modifier = Modifier.size(19.dp),
        )
    }
}

/** Строка перехода или информационная строка настроек. */
@Composable
internal fun SettingsRow(
    icon: ImageVector?,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    testTag: String = "",
    enabled: Boolean = true,
    showChevron: Boolean = onClick != null,
) {
    val palette = LocalVelarisPalette.current
    val compact = isCompactSettingsLayout()
    val rowModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .let { base ->
            if (onClick != null) {
                base.clickable(enabled = enabled, onClick = onClick)
            } else {
                base
            }
        }
        .padding(horizontal = 14.dp, vertical = 10.dp)
        .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it }
    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null && !compact) {
            SettingsLeadingIcon(icon)
            Spacer(modifier = Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) palette.textPrimary else palette.disabledContent,
                fontWeight = FontWeight.SemiBold,
            )
            if (compact && value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (enabled) palette.primaryAccent else palette.disabledContent,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (summary != null) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
            }
        }
        if (!compact && value != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) palette.textSecondary else palette.disabledContent,
                textAlign = TextAlign.End,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 128.dp),
            )
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Строка с переключателем: вся строка является одной доступной целью нажатия. */
@Composable
internal fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    testTag: String = "",
    enabled: Boolean = true,
) {
    val palette = LocalVelarisPalette.current
    val compact = isCompactSettingsLayout()
    val toggleModifier = modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        )
        .padding(horizontal = 14.dp, vertical = 10.dp)
        .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it }
    if (compact) {
        Column(modifier = toggleModifier) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) palette.textPrimary else palette.disabledContent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = checked,
                    onCheckedChange = null,
                    enabled = enabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onPrimaryAccent,
                        checkedTrackColor = palette.primaryAccent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.surfaceVariant,
                    ),
                )
            }
            if (summary != null) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    } else {
        Row(
            modifier = toggleModifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                SettingsLeadingIcon(icon)
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (enabled) palette.textPrimary else palette.disabledContent,
                    fontWeight = FontWeight.SemiBold,
                )
                if (summary != null) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.onPrimaryAccent,
                    checkedTrackColor = palette.primaryAccent,
                    uncheckedThumbColor = palette.textSecondary,
                    uncheckedTrackColor = palette.surfaceVariant,
                ),
            )
        }
    }
}

/** Строка с ползунком громкости. */
@Composable
internal fun SettingsSliderRow(
    title: String,
    value: Float,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    testTag: String = "",
    enabled: Boolean = true,
) {
    val palette = LocalVelarisPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) palette.textPrimary else palette.disabledContent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) palette.primaryAccent else palette.disabledContent,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = palette.primaryAccent,
                activeTrackColor = palette.primaryAccent,
                inactiveTrackColor = palette.surfaceVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = title }
                .let { if (testTag.isNotEmpty()) it.testTag(testTag) else it },
        )
    }
}

/** Короткое пояснение под группой настроек. */
@Composable
internal fun SettingsNote(
    text: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.24f)),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

/** Универсальный диалог выбора одного значения. */
@Composable
internal fun SettingsChoiceDialog(
    title: String,
    options: List<SettingsChoice>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    optionTestTag: (String) -> String,
    testTag: String = "settings_choice_dialog",
) {
    val palette = LocalVelarisPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(testTag),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(text = title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                options.forEach { option ->
                    val selected = option.id == selectedId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.selectedContainer else palette.surfaceElevated)
                            .clickable {
                                onSelect(option.id)
                                onDismiss()
                            }
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag(optionTestTag(option.id)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = palette.primaryAccent,
                                unselectedColor = palette.textSecondary,
                            ),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                            if (option.summary != null) {
                                Text(
                                    text = option.summary,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Отмена", color = palette.textPrimary)
            }
        },
    )
}

data class SettingsChoice(
    val id: String,
    val title: String,
    val summary: String? = null,
)

/** Единый диалог подтверждения действия. */
@Composable
internal fun SettingsConfirmationDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = "Отмена",
    confirmTestTag: String = "settings_confirm_button",
    dismissTestTag: String = "settings_cancel_button",
    destructive: Boolean = false,
    confirmEnabled: Boolean = true,
    extraContent: @Composable ColumnScope.() -> Unit = {},
) {
    val palette = LocalVelarisPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text(text = title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = text, style = MaterialTheme.typography.bodyMedium)
                extraContent()
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = confirmEnabled,
                modifier = Modifier.testTag(confirmTestTag),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) palette.errorAccent else palette.primaryAccent,
                    contentColor = palette.onPrimaryAccent,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text(text = confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag(dismissTestTag),
            ) {
                Text(text = dismissLabel, color = palette.textPrimary)
            }
        },
    )
}
