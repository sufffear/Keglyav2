package com.example.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.reminders.DAY_LABELS_RU
import com.example.reminders.ReminderConfig
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderScheduler
import com.example.reminders.ReminderState
import com.example.reminders.ReminderStore
import com.example.ui.theme.LocalVelarisPalette

private val REPEAT_OPTIONS = listOf(0, 15, 30, 60)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReminderSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalVelarisPalette.current
    var state by remember { mutableStateOf(ReminderStore.load(context)) }
    var notificationsOk by remember { mutableStateOf(ReminderScheduler.notificationsAllowed(context)) }
    var pendingKind by remember { mutableStateOf<ReminderKind?>(null) }

    LifecycleResumeEffect(context) {
        state = ReminderStore.load(context)
        notificationsOk = ReminderScheduler.notificationsAllowed(context)
        onPauseOrDispose { }
    }

    fun commit(updated: ReminderState) {
        state = updated
        ReminderStore.save(context, updated)
        ReminderScheduler.rescheduleAll(context)
        notificationsOk = ReminderScheduler.notificationsAllowed(context)
    }

    fun updateConfig(kind: ReminderKind, transform: (ReminderConfig) -> ReminderConfig) {
        val current = state.config(kind)
        commit(state.withConfig(transform(current)))
    }

    fun updateQuiet(transform: (com.example.reminders.QuietHours) -> com.example.reminders.QuietHours) {
        commit(state.copy(quiet = transform(state.quiet)))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsOk = ReminderScheduler.notificationsAllowed(context)
        val kind = pendingKind
        pendingKind = null
        if (granted && kind != null) {
            updateConfig(kind) { it.copy(enabled = true) }
        }
    }

    fun toggleReminder(kind: ReminderKind, enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingKind = kind
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            updateConfig(kind) { it.copy(enabled = enabled) }
        }
    }

    fun showTimePicker(hour: Int, minute: Int, onPicked: (Int, Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, h, m -> onPicked(h, m) },
            hour,
            minute,
            true,
        ).show()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("reminder_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Напоминания",
            onBack = onBack,
        )

        if (!notificationsOk) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.warningAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.warningAccent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reminder_permission_warning"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Уведомления отключены в системе или для канала «Напоминания Velaris». Расписание сохранено, но уведомления не появятся, пока разрешение не включено.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAccent,
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.testTag("btn_open_notification_settings"),
                    ) {
                        Text("Открыть настройки уведомлений", color = palette.textPrimary)
                    }
                }
            }
        }

        SettingsNote(
            text = "Время доставки приблизительное. Напоминания не создают тренировку и не меняют историю; в дни отдыха и после выполнения плана тренировочные напоминания пропускаются.",
            modifier = Modifier.testTag("reminder_approx_note"),
        )

        ReminderKind.entries.forEach { kind ->
            val cfg = state.config(kind)
            SettingsGroup(title = kind.titleRu) {
                SettingsSwitchRow(
                    title = if (cfg.enabled) "Включено" else "Выключено",
                    summary = "${cfg.summaryRu()} · время приблизительное",
                    checked = cfg.enabled,
                    onCheckedChange = { enabled -> toggleReminder(kind, enabled) },
                    testTag = if (kind == ReminderKind.OPORA_READING) {
                        "opora_reminder_switch"
                    } else {
                        "reminder_switch_${kind.id}"
                    },
                )
                SettingsDivider()
                SettingsRow(
                    icon = null,
                    title = "Время",
                    value = cfg.timeLabel(),
                    onClick = {
                        showTimePicker(cfg.hour, cfg.minute) { h, m ->
                            updateConfig(kind) { it.copy(hour = h, minute = m) }
                        }
                    },
                    testTag = "reminder_time_${kind.id}",
                )
                SettingsDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Дни недели",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DAY_LABELS_RU.forEachIndexed { index, label ->
                            val selected = cfg.isDayEnabled(index)
                            SettingsMiniChip(
                                text = label,
                                selected = selected,
                                onClick = {
                                    val bit = 1 shl index
                                    updateConfig(kind) {
                                        it.copy(daysMask = (it.daysMask xor bit) and 0b1111111)
                                    }
                                },
                                testTag = "reminder_day_${kind.id}_$index",
                            )
                        }
                    }
                }
                SettingsDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Повтор после напоминания",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        REPEAT_OPTIONS.forEach { minutes ->
                            SettingsMiniChip(
                                text = if (minutes == 0) "Нет" else "$minutes мин",
                                selected = cfg.repeatMinutes == minutes,
                                onClick = {
                                    updateConfig(kind) { it.copy(repeatMinutes = minutes) }
                                },
                                testTag = "reminder_repeat_${kind.id}_$minutes",
                            )
                        }
                    }
                }
            }
        }

        SettingsGroup(title = "Интервал тишины") {
            SettingsSwitchRow(
                title = "Не беспокоить",
                summary = "В выбранные часы уведомления напоминаний не показываются",
                checked = state.quiet.enabled,
                onCheckedChange = { enabled -> updateQuiet { it.copy(enabled = enabled) } },
                testTag = "switch_quiet_hours",
            )
            SettingsDivider()
            SettingsRow(
                icon = null,
                title = "Начало тишины",
                value = state.quiet.startLabel(),
                onClick = {
                    showTimePicker(state.quiet.startHour, state.quiet.startMinute) { h, m ->
                        updateQuiet { it.copy(startHour = h, startMinute = m) }
                    }
                },
                testTag = "quiet_start_time",
            )
            SettingsDivider()
            SettingsRow(
                icon = null,
                title = "Конец тишины",
                value = state.quiet.endLabel(),
                onClick = {
                    showTimePicker(state.quiet.endHour, state.quiet.endMinute) { h, m ->
                        updateQuiet { it.copy(endHour = h, endMinute = m) }
                    }
                },
                testTag = "quiet_end_time",
            )
        }

        SettingsNote(
            text = "Напоминание «Опоры» сохраняет прежний выбор и время 20:00. Все новые напоминания по умолчанию выключены.",
            modifier = Modifier.testTag("reminder_migration_note"),
        )
    }
}

@Composable
private fun SettingsMiniChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val palette = LocalVelarisPalette.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) palette.selectedContainer else palette.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (selected) palette.selectedBorder else palette.outline.copy(alpha = 0.3f),
        ),
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) palette.primaryAccent else palette.textPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}
