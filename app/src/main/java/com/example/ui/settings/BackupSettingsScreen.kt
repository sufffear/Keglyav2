package com.example.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BackupPreviewInfo
import com.example.domain.PhaseEngineSnapshot
import com.example.ui.theme.LocalVelarisPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BACKUP_DOCUMENT_MIME_TYPES = arrayOf(
    "application/zip",
    "application/x-zip-compressed",
    "application/octet-stream",
)

private val BACKUP_ITEMS = listOf(
    "История тренировок и дневной план",
    "Мои интервалы и созданные программы",
    "Основные настройки: звук, тема, чтение",
    "Импортированная книга и позиция чтения",
    "Прогресс «Шанталь»",
    "Избранное и прочитанное прежней библиотеки",
)

@Composable
internal fun BackupSettingsScreen(
    snapshot: PhaseEngineSnapshot,
    pendingRestorePreview: BackupPreviewInfo?,
    backupOperationBanner: String?,
    backupErrorMessage: String?,
    onCreateBackupUri: (Uri) -> Unit,
    onInspectBackupUri: (Uri) -> Unit,
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onDismissBackupBanners: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    val isLocked = snapshot.isActiveOrPaused
    var showBackupNoticeDialog by remember { mutableStateOf(false) }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri: Uri? ->
        if (uri != null) {
            onCreateBackupUri(uri)
        }
    }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            onInspectBackupUri(uri)
        }
    }

    if (showBackupNoticeDialog) {
        SettingsConfirmationDialog(
            title = "Создать резервную копию",
            text = "В архив войдут история тренировок, планы и программы, основные настройки, книга и прогресс «Шанталь». Файл сохранится туда, куда вы выберете.",
            confirmLabel = "Выбрать куда сохранить",
            onConfirm = {
                showBackupNoticeDialog = false
                val dateSuffix = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                createBackupLauncher.launch("velaris_backup_$dateSuffix.zip")
            },
            onDismiss = { showBackupNoticeDialog = false },
            modifier = Modifier.testTag("export_confirm_dialog"),
            confirmTestTag = "btn_confirm_export_dialog",
            dismissTestTag = "btn_cancel_export_dialog",
        )
    }

    if (pendingRestorePreview != null) {
        val preview = pendingRestorePreview
        SettingsConfirmationDialog(
            title = "Восстановление данных",
            text = "Текущие данные приложения будут заменены данными из резервной копии. Если восстановление не удастся, приложение постарается сохранить прежние данные.",
            confirmLabel = "Восстановить",
            onConfirm = onConfirmRestore,
            onDismiss = onCancelRestore,
            modifier = Modifier.testTag("restore_confirm_dialog"),
            confirmTestTag = "btn_confirm_restore",
            dismissTestTag = "btn_cancel_restore",
            destructive = true,
            extraContent = {
                Text(
                    text = "Дата копии: ${preview.createdAtRu}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                    modifier = Modifier.testTag("restore_preview_date"),
                )
                Text(
                    text = "Тренировок в копии: ${preview.workoutCount}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.primaryAccent,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("restore_preview_workouts"),
                )
                if (preview.hasBook && preview.bookTitle != null) {
                    Text(
                        text = "Книга: ${preview.bookTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            },
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Резервное копирование",
            onBack = onBack,
        )

        if (backupOperationBanner != null) {
            BackupBanner(
                text = backupOperationBanner,
                color = palette.successAccent,
                icon = Icons.Default.CheckCircle,
                onDismiss = onDismissBackupBanners,
                testTag = "backup_success_banner",
            )
        }
        if (backupErrorMessage != null) {
            BackupBanner(
                text = backupErrorMessage,
                color = palette.errorAccent,
                icon = Icons.Default.Warning,
                onDismiss = onDismissBackupBanners,
                testTag = "backup_error_banner",
            )
        }
        if (isLocked) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_active_workout_warning"),
                shape = RoundedCornerShape(14.dp),
                color = palette.warningAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.warningAccent.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = palette.warningAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Завершите или остановите текущую тренировку перед резервным копированием и восстановлением.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAccent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { showBackupNoticeDialog = true },
                enabled = !isLocked,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.onPrimaryAccent,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_create_backup"),
            ) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Создать резервную копию",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            OutlinedButton(
                onClick = { restoreBackupLauncher.launch(BACKUP_DOCUMENT_MIME_TYPES) },
                enabled = !isLocked,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_restore_backup"),
            ) {
                Icon(
                    imageVector = Icons.Default.SettingsBackupRestore,
                    contentDescription = null,
                    tint = if (isLocked) palette.textSecondary else palette.textPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Восстановить из файла",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isLocked) palette.textSecondary else palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        SettingsGroup(title = "Что сохраняется") {
            BACKUP_ITEMS.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = palette.successAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                    )
                }
                if (index != BACKUP_ITEMS.lastIndex) {
                    SettingsDivider()
                }
            }
        }

        SettingsNote(
            text = "В копию пока не входят: прогресс курса «Опора», личные заметки, настройки напоминаний и данные часов Wear OS. Часы хранят свою историю отдельно.",
        )
    }
}

@Composable
private fun BackupBanner(
    text: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onDismiss: () -> Unit,
    testTag: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.14f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = color,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Закрыть",
                    tint = color,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
