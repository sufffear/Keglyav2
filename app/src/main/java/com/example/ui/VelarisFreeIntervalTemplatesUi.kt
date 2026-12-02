package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FreeIntervalTemplateEntity
import com.example.domain.calculateFreeCycles
import com.example.ui.theme.LocalVelarisPalette

/**
 * Секция «Мои интервалы» с 5 сохраняемыми шаблонами.
 */
@Composable
fun FreeIntervalTemplatesSection(
    templates: List<FreeIntervalTemplateEntity>,
    isSessionLocked: Boolean,
    onStartTemplate: (FreeIntervalTemplateEntity) -> Unit,
    onEditTemplate: (FreeIntervalTemplateEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalVelarisPalette.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.outline.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
            .testTag("free_interval_templates_section"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Мои интервалы (5 шаблонов)",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.surfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("free_intervals_disclaimer_caption")
            ) {
                Text(
                    text = "Ваши интервалы. Приложение не оценивает подходящую нагрузку",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryAccent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            if (isSessionLocked) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.warningAccent.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = palette.warningAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Сейчас уже выполняется или стоит на паузе другая тренировка.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warningAccent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            templates.forEach { template ->
                val calc = calculateFreeCycles(
                    targetMinutes = template.targetDurationMinutes,
                    targetSeconds = template.targetDurationSeconds,
                    contractionSec = template.contractionSec,
                    relaxationSec = template.relaxationSec
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.surfaceElevated)
                        .border(
                            width = 1.dp,
                            color = if (calc.isValid) palette.outline.copy(alpha = 0.30f) else palette.errorAccent.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(12.dp)
                        .testTag("free_template_card_${template.slotIndex}"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = template.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPillBadge(
                            text = "#${template.slotIndex + 1}",
                            accentColor = palette.secondaryAccent
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WorkoutMetricMiniTile(
                            label = "Удержание",
                            value = "${template.contractionSec} сек",
                            accent = palette.primaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                        WorkoutMetricMiniTile(
                            label = "Отдых",
                            value = "${template.relaxationSec} сек",
                            accent = palette.secondaryAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = calc.summaryRu,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (calc.isValid) palette.secondaryAccent else palette.errorAccent,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.testTag("free_template_summary_${template.slotIndex}")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onStartTemplate(template) },
                            enabled = !isSessionLocked && calc.isValid && template.isValid,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryAccent,
                                contentColor = palette.onPrimaryAccent,
                                disabledContainerColor = palette.disabledContainer,
                                disabledContentColor = palette.disabledContent
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 40.dp)
                                .testTag("btn_start_free_${template.slotIndex}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Начать", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                        }

                        OutlinedButton(
                            onClick = { onEditTemplate(template) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .testTag("btn_edit_free_${template.slotIndex}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Изменить",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Редактор шаблона «Мои интервалы».
 */
@Composable
internal fun FreeTemplateEditorCard(
    template: FreeIntervalTemplateEntity,
    onDismiss: () -> Unit,
    onSave: (FreeIntervalTemplateEntity) -> Unit
) {
    val palette = LocalVelarisPalette.current

    var nameInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.name) }
    var minutesInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.targetDurationMinutes.toString()) }
    var secondsInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.targetDurationSeconds.toString()) }
    var contractionInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.contractionSec.toString()) }
    var relaxationInput by rememberSaveable(template.slotIndex) { mutableStateOf(template.relaxationSec.toString()) }
    var showUnsavedConfirm by rememberSaveable(template.slotIndex) { mutableStateOf(false) }

    val parsedMin = minutesInput.trim().toIntOrNull()
    val parsedSec = secondsInput.trim().toIntOrNull()
    val parsedCon = contractionInput.trim().toIntOrNull()
    val parsedRel = relaxationInput.trim().toIntOrNull()

    val nameError = if (nameInput.trim().isEmpty()) "Введите название шаблона" else null
    val minutesError = when {
        parsedMin == null -> "Укажите целое число минут (0–90)"
        parsedMin !in 0..90 -> "Минуты должны быть от 0 до 90"
        else -> null
    }
    val secondsError = when {
        parsedSec == null -> "Укажите секунды (0–59)"
        parsedSec !in 0..59 -> "Секунды должны быть от 0 до 59"
        else -> null
    }
    val contractionError = when {
        parsedCon == null -> "Укажите секунды удержания (1–120)"
        parsedCon !in 1..120 -> "Удержание должно быть от 1 до 120 секунд"
        else -> null
    }
    val relaxationError = when {
        parsedRel == null -> "Укажите секунды отдыха (1–120)"
        parsedRel !in 1..120 -> "Отдых должен быть от 1 до 120 секунд"
        else -> null
    }

    val calc = calculateFreeCycles(
        targetMinutes = parsedMin ?: -1,
        targetSeconds = parsedSec ?: -1,
        contractionSec = parsedCon ?: -1,
        relaxationSec = parsedRel ?: -1
    )

    val fieldError = nameError ?: minutesError ?: secondsError ?: contractionError ?: relaxationError
    val isFormValid = fieldError == null && calc.isValid

    val hasUnsavedChanges = nameInput.trim() != template.name ||
        minutesInput.trim() != template.targetDurationMinutes.toString() ||
        secondsInput.trim() != template.targetDurationSeconds.toString() ||
        contractionInput.trim() != template.contractionSec.toString() ||
        relaxationInput.trim() != template.relaxationSec.toString()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .border(1.5.dp, palette.primaryAccent, RoundedCornerShape(18.dp))
            .testTag("free_template_editor_dialog"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Настройка шаблона ${template.slotIndex + 1}",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = nameInput,
                onValueChange = {
                    nameInput = it
                    showUnsavedConfirm = false
                },
                label = { Text("Название шаблона") },
                isError = nameError != null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_template_name_input")
            )

            Text(
                text = "Желаемая продолжительность (до 90 минут):",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = minutesInput,
                    onValueChange = {
                        minutesInput = it.filter { ch -> ch.isDigit() }.take(3)
                        showUnsavedConfirm = false
                    },
                    label = { Text("Мин (0–90)") },
                    isError = minutesError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_template_minutes_input")
                )
                OutlinedTextField(
                    value = secondsInput,
                    onValueChange = {
                        secondsInput = it.filter { ch -> ch.isDigit() }.take(2)
                        showUnsavedConfirm = false
                    },
                    label = { Text("Сек (0–59)") },
                    isError = secondsError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_template_seconds_input")
                )
            }

            Text(
                text = "Интервалы одного цикла (в секундах):",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = contractionInput,
                    onValueChange = {
                        contractionInput = it.filter { ch -> ch.isDigit() }.take(3)
                        showUnsavedConfirm = false
                    },
                    label = { Text("Удержание (с)") },
                    isError = contractionError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_template_contraction_input")
                )
                OutlinedTextField(
                    value = relaxationInput,
                    onValueChange = {
                        relaxationInput = it.filter { ch -> ch.isDigit() }.take(3)
                        showUnsavedConfirm = false
                    },
                    label = { Text("Отдых (с)") },
                    isError = relaxationError != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_template_relaxation_input")
                )
            }

            val displayMessage = fieldError ?: calc.summaryRu
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isFormValid) {
                    palette.primaryAccent.copy(alpha = 0.16f)
                } else {
                    palette.errorAccent.copy(alpha = 0.18f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(if (isFormValid) "free_template_calc_preview" else "free_template_validation_error")
            ) {
                Text(
                    text = displayMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isFormValid) palette.secondaryAccent else palette.errorAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(10.dp)
                )
            }

            if (showUnsavedConfirm && hasUnsavedChanges) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.warningAccent.copy(alpha = 0.18f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unsaved_changes_confirm_bar")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "В шаблоне есть несохранённые изменения. Закрыть без сохранения?",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warningAccent,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showUnsavedConfirm = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                            ) {
                                Text("Остаться", color = palette.textPrimary)
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.errorAccent,
                                    contentColor = palette.onPrimaryAccent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("btn_discard_unsaved_template")
                            ) {
                                Text("Сбросить", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (hasUnsavedChanges) {
                            showUnsavedConfirm = true
                        } else {
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .testTag("btn_cancel_free_template")
                ) {
                    Text("Отмена", color = palette.textPrimary)
                }

                Button(
                    onClick = {
                        if (isFormValid && parsedMin != null && parsedSec != null && parsedCon != null && parsedRel != null) {
                            onSave(
                                template.copy(
                                    name = nameInput.trim(),
                                    targetDurationMinutes = parsedMin,
                                    targetDurationSeconds = parsedSec,
                                    contractionSec = parsedCon,
                                    relaxationSec = parsedRel,
                                    isConfigured = true
                                )
                            )
                        }
                    },
                    enabled = isFormValid,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = palette.onPrimaryAccent,
                        disabledContainerColor = palette.disabledContainer,
                        disabledContentColor = palette.disabledContent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .testTag("btn_save_free_template")
                ) {
                    Text("Сохранить", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
