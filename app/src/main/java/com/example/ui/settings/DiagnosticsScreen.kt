package com.example.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AudioDiagnosticEntry
import com.example.data.AudioHardwareStatus
import com.example.domain.AppBuildInfo
import com.example.domain.BenchEventLogEntry
import com.example.domain.PhaseEngineSnapshot
import com.example.ui.OporaReminder
import com.example.ui.theme.LocalVelarisPalette

@Composable
internal fun DiagnosticsScreen(
    buildInfo: AppBuildInfo,
    snapshot: PhaseEngineSnapshot,
    hardwareStatus: AudioHardwareStatus,
    audioDiagnostics: List<AudioDiagnosticEntry>,
    eventLog: List<BenchEventLogEntry>,
    isWakeLockHeld: Boolean,
    isServiceForeground: Boolean,
    isZeroSlotDemoMode: Boolean,
    demoCompletionsCount: Int,
    realCompletionsCount: Int,
    onZeroSlotDemoModeChange: (Boolean) -> Unit,
    onImportNeutralTestMarkdown: () -> Unit,
    onRefreshHardware: () -> Unit,
    onClearAudioDiagnostics: () -> Unit,
    onClearEventLog: () -> Unit,
    onBackToSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    val context = LocalContext.current
    val notificationsAllowed = OporaReminder.notificationsAllowed(context)
    val notificationsEnabled = context.getSystemService(Context.NOTIFICATION_SERVICE)
        ?.let { (it as android.app.NotificationManager).areNotificationsEnabled() } ?: false
    val notificationPermission = if (Build.VERSION.SDK_INT >= 33) {
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 18.dp)
            .testTag("diagnostics_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Диагностика",
            subtitle = "Технические сведения без личных данных и текста заметок",
            onBack = onBackToSettings,
            backTestTag = "btn_back_from_diagnostics",
        )

        SettingsGroup(
            title = "Звук и аудио",
            modifier = Modifier.testTag("audio_diagnostics_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Проверка звукового движка",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    DiagnosticsActionButton(
                        label = "Очистить",
                        onClick = onClearAudioDiagnostics,
                        testTag = "btn_clear_audio_diag",
                    )
                }
                Text(
                    text = "Маршрут: ${hardwareStatus.outputRouteLabelRu} · Режим звонка: ${hardwareStatus.ringerModeLabelRu} · DND: ${if (hardwareStatus.isDndActive) "ВКЛ" else "ВЫКЛ"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Text(
                    text = "Тракт: USAGE_MEDIA + CONTENT_TYPE_MUSIC · AUDIOFOCUS_GAIN_TRANSIENT · AudioTrack gain=1.0",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.secondaryAccent,
                )
                if (audioDiagnostics.isEmpty()) {
                    Text(
                        text = "Событий пока нет. Нажмите «Прослушать» в настройках звука или запустите тренировку.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.backgroundTop)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        audioDiagnostics.take(12).forEach { entry ->
                            Text(
                                text = entry.formatCompactLine(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = palette.textPrimary,
                            )
                        }
                    }
                }
            }
        }

        SettingsGroup(
            title = "Разрешения и уведомления",
            modifier = Modifier.testTag("permissions_info_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Уведомления в системе: ${if (notificationsEnabled) "разрешены" else "запрещены"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                )
                Text(
                    text = "Разрешение POST_NOTIFICATIONS: ${if (notificationPermission) "предоставлено" else "не предоставлено"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textPrimary,
                )
                Text(
                    text = "Доставка напоминаний Velaris: ${if (notificationsAllowed) "доступна" else "недоступна"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (notificationsAllowed) palette.successAccent else palette.warningAccent,
                )
            }
        }

        SettingsGroup(title = "Служба и сборка") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
                    .testTag("diagnostics_build_info_card"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Сведения о сборке и фоновой службе",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    DiagnosticsActionButton(
                        label = "Обновить",
                        onClick = onRefreshHardware,
                        testTag = "btn_refresh_hardware",
                    )
                }
                Text(
                    text = "Application ID: ${buildInfo.applicationId} · Версия: ${buildInfo.versionName} (code ${buildInfo.versionCode})",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Text(
                    text = "Устройство: ${buildInfo.deviceManufacturer} ${buildInfo.deviceModel} · Android ${buildInfo.androidRelease} (API ${buildInfo.androidSdkInt})",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
                Text(
                    text = "Foreground Service: ${if (isServiceForeground) "АКТИВЕН" else "ОСТАНОВЛЕН"} · WakeLock: ${if (isWakeLockHeld) "УДЕРЖИВАЕТСЯ" else "СВОБОДЕН"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.secondaryAccent,
                )
                Text(
                    text = "Задержка тика: ${snapshot.lastSchedulerDriftMs} мс (макс. ${snapshot.maxSchedulerDriftMs} мс)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        if (BuildConfig.DEBUG) {
            SettingsGroup(
                title = "Инженерные тесты (debug)",
                modifier = Modifier.testTag("diagnostics_test_tools_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SettingsSwitchRow(
                        title = "Тестовый режим N=0 («Сегодня без тренировок»)",
                        checked = isZeroSlotDemoMode,
                        onCheckedChange = onZeroSlotDemoModeChange,
                        testTag = "switch_zero_slot_mode",
                    )
                    OutlinedButton(
                        onClick = onImportNeutralTestMarkdown,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_load_neutral_test_markdown"),
                    ) {
                        Text(
                            text = "Загрузить нейтральный тестовый Markdown (3 акта, 12 глав)",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary,
                        )
                    }
                    Text(
                        text = "Счётчики Room: демо-завершений = $demoCompletionsCount, реальных завершений = $realCompletionsCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.testTag("persistence_isolation_summary"),
                    )
                }
            }
        }

        SettingsGroup(
            title = "Журнал сигналов",
            modifier = Modifier.testTag("event_log_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Журнал событий (${eventLog.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DiagnosticsActionButton(
                            label = "Копировать",
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val text = eventLog.joinToString("\n") {
                                    "[+${it.elapsedMs}ms][${it.category}] ${it.message}"
                                }
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Velaris Log", text))
                            },
                            testTag = "btn_copy_log",
                        )
                        DiagnosticsActionButton(
                            label = "Очистить",
                            onClick = onClearEventLog,
                            testTag = "btn_clear_log",
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.backgroundTop)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (eventLog.isEmpty()) {
                        Text(
                            text = "Журнал пуст.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    } else {
                        eventLog.take(20).forEach { item ->
                            Text(
                                text = "[+${item.elapsedMs}ms][${item.category}] ${item.message}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = palette.textPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsActionButton(
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val palette = LocalVelarisPalette.current
    FilledTonalButton(
        onClick = onClick,
        colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
            containerColor = palette.surfaceVariant,
            contentColor = palette.textPrimary,
        ),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .testTag(testTag),
    ) {
        Icon(
            imageVector = when (label) {
                "Копировать" -> Icons.Default.ContentCopy
                "Обновить" -> Icons.Default.Refresh
                else -> Icons.Default.DeleteOutline
            },
            contentDescription = label,
            modifier = Modifier.size(16.dp),
        )
        androidx.compose.foundation.layout.Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall)
    }
}
