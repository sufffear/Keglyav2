package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.DataCategory
import com.example.ui.theme.LocalVelarisPalette

private data class DataActionCopy(
    val category: DataCategory,
    val title: String,
    val deleted: String,
    val preserved: String,
    val icon: ImageVector,
    val testTag: String,
)

private val DATA_ACTIONS = listOf(
    DataActionCopy(
        category = DataCategory.WORKOUT_HISTORY,
        title = "Удалить историю тренировок",
        deleted = "Записи выполненных и прерванных тренировок, дневные планы и отметки выполнения.",
        preserved = "Пользовательские программы, личные интервалы, настройки, книга, «Опора» и напоминания.",
        icon = Icons.Default.History,
        testTag = "data_row_workout_history",
    ),
    DataActionCopy(
        category = DataCategory.OPORA_NOTES,
        title = "Удалить личные заметки «Опоры»",
        deleted = "Только ваши заметки к урокам «Опоры».",
        preserved = "Текущий урок, избранное, отметки «Попробовал», прогресс прежней библиотеки и остальные данные.",
        icon = Icons.Default.Edit,
        testTag = "data_row_opora_notes",
    ),
    DataActionCopy(
        category = DataCategory.OPORA_PROGRESS,
        title = "Сбросить прогресс «Опоры»",
        deleted = "Текущий урок, отметки «Попробовал», избранное и прогресс прежней библиотеки.",
        preserved = "Личные заметки к урокам «Опоры» и все остальные данные.",
        icon = Icons.Default.Refresh,
        testTag = "data_row_opora_progress",
    ),
    DataActionCopy(
        category = DataCategory.REMINDERS,
        title = "Очистить настройки и расписания напоминаний",
        deleted = "Расписания четырёх напоминаний, время, дни недели, повторы, интервал тишины и системные будильники.",
        preserved = "История тренировок, программы, настройки, «Опора» и книга.",
        icon = Icons.Default.Notifications,
        testTag = "data_row_reminders",
    ),
    DataActionCopy(
        category = DataCategory.ALL_LOCAL_DATA,
        title = "Удалить все локальные данные",
        deleted = "История тренировок, программы, личные интервалы, книга, заметки и прогресс «Опоры», напоминания, настройки оформления, звука и тренировок.",
        preserved = "Защита входа и настройки видимости на этом устройстве. Встроенные материалы приложения останутся доступны.",
        icon = Icons.Default.DeleteForever,
        testTag = "data_row_all_local_data",
    ),
)

@Composable
internal fun DataManagementScreen(
    lockEnabled: Boolean,
    isWorkoutActiveOrPaused: Boolean,
    isBackupOperationInProgress: Boolean,
    deletionInProgress: Boolean,
    message: String?,
    errorMessage: String?,
    onRequestAuth: ((onSuccess: () -> Unit, onFailure: (String) -> Unit) -> Unit)?,
    onDelete: (DataCategory, Boolean) -> Unit,
    onDismissBanners: () -> Unit,
    onOpenBackup: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    var dialogCategory by remember { mutableStateOf<DataActionCopy?>(null) }
    var allStage by remember { mutableStateOf(0) }
    var allAcknowledged by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var pendingDeleteAfterAuth by remember { mutableStateOf<DataCategory?>(null) }

    val blockedReason = when {
        deletionInProgress -> "Выполняется удаление данных. Дождитесь завершения."
        isWorkoutActiveOrPaused -> "Завершите или остановите тренировку перед удалением данных."
        isBackupOperationInProgress -> "Дождитесь завершения операции с резервной копией."
        else -> null
    }

    fun startDelete(category: DataCategory) {
        if (blockedReason != null) return
        if (lockEnabled) {
            if (onRequestAuth == null) {
                authError = "Для удаления требуется системное подтверждение личности."
                return
            }
            pendingDeleteAfterAuth = category
            onRequestAuth(
                {
                    pendingDeleteAfterAuth = null
                    onDelete(category, true)
                },
                { message ->
                    pendingDeleteAfterAuth = null
                    authError = message
                },
            )
        } else {
            onDelete(category, true)
        }
    }

    authError?.let { message ->
        SettingsConfirmationDialog(
            title = "Подтверждение не выполнено",
            text = message,
            confirmLabel = "Понятно",
            onConfirm = { authError = null },
            onDismiss = { authError = null },
            modifier = Modifier.testTag("data_auth_error_dialog"),
            confirmTestTag = "data_auth_error_ok",
            dismissTestTag = "data_auth_error_close",
            dismissLabel = "Закрыть",
        )
    }

    dialogCategory?.let { action ->
        if (action.category == DataCategory.ALL_LOCAL_DATA && allStage == 1) {
            SettingsConfirmationDialog(
                title = "Удалить все данные безвозвратно?",
                text = "Отменить удаление будет нельзя. Личные заметки, история, настройки и прогресс будут стёрты с этого устройства.",
                confirmLabel = "Удалить навсегда",
                onConfirm = {
                    dialogCategory = null
                    allStage = 0
                    allAcknowledged = false
                    startDelete(action.category)
                },
                onDismiss = {
                    dialogCategory = null
                    allStage = 0
                    allAcknowledged = false
                },
                modifier = Modifier.testTag("data_all_second_dialog"),
                confirmTestTag = "data_all_delete_forever",
                dismissTestTag = "data_all_cancel_second",
                destructive = true,
                extraContent = {
                    Text(
                        text = "Что сохранится: ${action.preserved}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                dialogCategory = null
                                allStage = 0
                                allAcknowledged = false
                                onOpenBackup()
                            }
                            .testTag("data_all_open_backup"),
                        shape = RoundedCornerShape(12.dp),
                        color = palette.surfaceElevated,
                        border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = "Сначала создать резервную копию",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.primaryAccent,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                },
            )
        } else {
            val isAllFirstStage = action.category == DataCategory.ALL_LOCAL_DATA
            SettingsConfirmationDialog(
                title = if (isAllFirstStage) "Удалить все локальные данные?" else action.title,
                text = if (isAllFirstStage) {
                    "Будут удалены: ${action.deleted}\n\nСохранятся: ${action.preserved}"
                } else {
                    "Будут удалены: ${action.deleted}\n\nСохранятся: ${action.preserved}"
                },
                confirmLabel = if (isAllFirstStage) {
                    "Продолжить"
                } else {
                    "Удалить"
                },
                onConfirm = {
                    if (isAllFirstStage) {
                        if (allAcknowledged) {
                            allStage = 1
                        }
                    } else {
                        dialogCategory = null
                        startDelete(action.category)
                    }
                },
                onDismiss = {
                    dialogCategory = null
                    allStage = 0
                    allAcknowledged = false
                },
                modifier = Modifier.testTag("data_confirm_dialog"),
                confirmTestTag = "data_confirm_delete",
                dismissTestTag = "data_cancel_delete",
                destructive = true,
                confirmEnabled = if (isAllFirstStage) allAcknowledged else true,
                extraContent = {
                    if (isAllFirstStage) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { allAcknowledged = !allAcknowledged }
                                .padding(vertical = 4.dp)
                                .testTag("data_all_ack_row"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = allAcknowledged,
                                onCheckedChange = { allAcknowledged = it },
                                modifier = Modifier.testTag("data_all_ack_checkbox"),
                                colors = CheckboxDefaults.colors(
                                    checkedColor = palette.errorAccent,
                                    uncheckedColor = palette.textSecondary,
                                ),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Я понимаю, что данные нельзя будет восстановить без резервной копии.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary,
                            )
                        }
                    }
                    if (lockEnabled) {
                        Text(
                            text = "Перед удалением потребуется системное подтверждение личности.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                },
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("data_management_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Управление данными",
            onBack = onBack,
        )

        if (message != null) {
            DataManagementBanner(
                text = message,
                color = palette.successAccent,
                icon = Icons.Default.CheckCircle,
                onDismiss = onDismissBanners,
                testTag = "data_success_banner",
            )
        }
        if (errorMessage != null) {
            DataManagementBanner(
                text = errorMessage,
                color = palette.errorAccent,
                icon = Icons.Default.Warning,
                onDismiss = onDismissBanners,
                testTag = "data_error_banner",
            )
        }
        if (blockedReason != null) {
            DataManagementBanner(
                text = blockedReason,
                color = palette.warningAccent,
                icon = Icons.Default.Warning,
                onDismiss = null,
                testTag = "data_operation_blocked",
            )
        }
        if (deletionInProgress) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("data_operation_progress"),
                shape = RoundedCornerShape(14.dp),
                color = palette.surfaceElevated,
                border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.3f)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = palette.primaryAccent,
                        strokeWidth = 2.5.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Удаление данных…",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        SettingsNote(
            text = "Каждая операция затрагивает только выбранную категорию. Перед удалением показывается список того, что будет удалено и что сохранится.",
        )

        SettingsGroup(title = "Очистка отдельных категорий") {
            DATA_ACTIONS.dropLast(1).forEachIndexed { index, action ->
                DataActionRow(
                    action = action,
                    enabled = blockedReason == null,
                    onClick = {
                        dialogCategory = action
                        allStage = 0
                        allAcknowledged = false
                    },
                )
                if (index != DATA_ACTIONS.dropLast(1).lastIndex) SettingsDivider()
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = palette.errorAccent.copy(alpha = 0.07f),
            border = BorderStroke(1.dp, palette.errorAccent.copy(alpha = 0.4f)),
        ) {
            Column(modifier = Modifier.padding(4.dp)) {
                Text(
                    text = "ОПАСНОЕ ДЕЙСТВИЕ",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.errorAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 4.dp),
                )
                val allAction = DATA_ACTIONS.last()
                DataActionRow(
                    action = allAction,
                    enabled = blockedReason == null,
                    destructive = true,
                    onClick = {
                        dialogCategory = allAction
                        allStage = 0
                        allAcknowledged = false
                    },
                )
                Text(
                    text = "Полное удаление требует дополнительного подтверждения. При включённой защите входа потребуется подтверждение личности. Защита входа и видимость данных сохранятся.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun DataActionRow(
    action: DataActionCopy,
    enabled: Boolean,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = LocalVelarisPalette.current
    SettingsRow(
        icon = action.icon,
        title = action.title,
        summary = "Удаляет: ${action.deleted}",
        onClick = onClick,
        enabled = enabled,
        testTag = action.testTag,
    )
    if (destructive) {
        val color = if (enabled) palette.errorAccent else palette.disabledContent
        Text(
            text = action.preserved,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DataManagementBanner(
    text: String,
    color: Color,
    icon: ImageVector,
    onDismiss: (() -> Unit)?,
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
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
            if (onDismiss != null) {
                Text(
                    text = "Скрыть",
                    style = MaterialTheme.typography.labelMedium,
                    color = color,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clickable(onClick = onDismiss)
                        .padding(6.dp),
                )
            }
        }
    }
}
