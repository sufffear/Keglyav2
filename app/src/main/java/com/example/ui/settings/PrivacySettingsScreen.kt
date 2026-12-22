package com.example.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.security.AppLockTimeout
import com.example.security.AppSecuritySettings
import com.example.security.SystemAuthInfo
import com.example.security.describeSystemAuth
import com.example.ui.theme.LocalVelarisPalette

@Composable
internal fun PrivacySettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    security: AppSecuritySettings = AppSecuritySettings(),
    onRequestAuth: ((onSuccess: () -> Unit, onFailure: (String) -> Unit) -> Unit)? = null,
    onAppLockEnabledChange: (Boolean) -> Unit = {},
    onAutoLockTimeoutChange: (Int) -> Unit = {},
    onHideRecentAppsChange: (Boolean) -> Unit = {},
    onBlockScreenshotsChange: (Boolean) -> Unit = {},
    onOpenDataManagement: () -> Unit = {},
) {
    val context = LocalContext.current
    val palette = LocalVelarisPalette.current
    var authInfo by remember { mutableStateOf(describeSystemAuth(context)) }
    var showTimeoutDialog by remember { mutableStateOf(false) }
    var showUnavailableDialog by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var authNotice by remember { mutableStateOf<String?>(null) }
    val preAndroid13 = Build.VERSION.SDK_INT < 33

    LifecycleResumeEffect(context) {
        authInfo = describeSystemAuth(context)
        onPauseOrDispose { }
    }

    fun requestAuth(onSuccess: () -> Unit) {
        authNotice = null
        if (!authInfo.available) {
            showUnavailableDialog = true
            return
        }
        val launcher = onRequestAuth
        if (launcher == null) {
            authError = "Системное подтверждение недоступно в этом окне."
            return
        }
        authNotice = "Ожидание системного подтверждения…"
        launcher(
            {
                authNotice = null
                authError = null
                onSuccess()
                authInfo = describeSystemAuth(context)
            },
            { message ->
                authNotice = null
                authError = message
            },
        )
    }

    if (showTimeoutDialog) {
        SettingsChoiceDialog(
            title = "Автоматическая блокировка",
            options = AppLockTimeout.entries.map { SettingsChoice(it.seconds.toString(), it.titleRu) },
            selectedId = security.timeout.seconds.toString(),
            onSelect = { id ->
                id.toIntOrNull()?.let(onAutoLockTimeoutChange)
            },
            onDismiss = { showTimeoutDialog = false },
            optionTestTag = { "lock_timeout_option_$it" },
            testTag = "lock_timeout_dialog",
        )
    }

    if (showUnavailableDialog) {
        SettingsConfirmationDialog(
            title = "Защита недоступна",
            text = authInfo.descriptionRu + " Блокировка приложения не отключится автоматически, данные сохранятся.",
            confirmLabel = "Открыть настройки",
            onConfirm = {
                showUnavailableDialog = false
                runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
            },
            onDismiss = { showUnavailableDialog = false },
            modifier = Modifier.testTag("privacy_auth_unavailable_dialog"),
            confirmTestTag = "btn_open_security_settings_dialog",
            dismissTestTag = "btn_dismiss_security_dialog",
        )
    }

    authError?.let { message ->
        SettingsConfirmationDialog(
            title = "Подтверждение не выполнено",
            text = message,
            confirmLabel = "Понятно",
            onConfirm = { authError = null },
            onDismiss = { authError = null },
            modifier = Modifier.testTag("privacy_auth_error_dialog"),
            confirmTestTag = "btn_dismiss_auth_error",
            dismissTestTag = "btn_dismiss_auth_error_2",
            dismissLabel = "Закрыть",
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("privacy_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Конфиденциальность",
            onBack = onBack,
        )

        if (!authInfo.available) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("privacy_auth_unavailable_banner"),
                shape = RoundedCornerShape(14.dp),
                color = palette.warningAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.warningAccent.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = authInfo.descriptionRu,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAccent,
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) }
                        },
                        modifier = Modifier.testTag("btn_privacy_open_security_settings"),
                    ) {
                        Text("Открыть настройки безопасности", color = palette.textPrimary)
                    }
                }
            }
        }

        SettingsGroup(title = "Защита приложения") {
            SettingsSwitchRow(
                icon = Icons.Default.Lock,
                title = "Блокировка приложения",
                summary = if (security.lockEnabled) {
                    "Включена · ${security.timeout.titleRu.lowercase()}"
                } else {
                    "Выключена. Для включения потребуется подтверждение личности."
                },
                checked = security.lockEnabled,
                onCheckedChange = { enabled ->
                    requestAuth { onAppLockEnabledChange(enabled) }
                },
                testTag = "switch_app_lock",
            )
            if (security.lockEnabled) {
                SettingsDivider()
                SettingsRow(
                    icon = Icons.Default.Shield,
                    title = "Автоматическая блокировка",
                    value = security.timeout.titleRu,
                    onClick = { showTimeoutDialog = true },
                    testTag = "row_auto_lock_timeout",
                )
            }
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Fingerprint,
                title = "Проверить способ разблокировки",
                summary = when {
                    authInfo.biometricAndCredential -> "Биометрия или код устройства"
                    authInfo.hasBiometric -> "Биометрия устройства"
                    authInfo.hasDeviceCredential -> "Код, ключ или пароль устройства"
                    else -> "Экран блокировки не настроен"
                },
                onClick = {
                    requestAuth {
                        authNotice = "Подтверждение выполнено. Системный способ разблокировки работает."
                    }
                },
                enabled = authInfo.available,
                testTag = "row_verify_auth",
            )
            if (authNotice != null) {
                Text(
                    text = authNotice.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("privacy_auth_notice"),
                )
            }
        }

        var showAuthDetails by rememberSaveable { mutableStateOf(false) }
        SettingsGroup {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAuthDetails = !showAuthDetails }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Как работает защита",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
                Text(
                    text = if (showAuthDetails) "⌃" else "⌄",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
            if (showAuthDetails) {
                SettingsDivider()
                Text(
                    text = "Используется системный экран подтверждения Android: отпечаток пальца, поддерживаемая биометрия, PIN-код, графический ключ или пароль устройства. Приложение не получает и не хранит биометрические данные и PIN-коды. При запуске нового процесса разблокировка требуется всегда; поворот экрана и пересоздание окна её не сбрасывают.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("privacy_auth_description"),
                )
            }
        }

        SettingsGroup(title = "Видимость данных") {
            val recentsForced = security.lockEnabled
            SettingsSwitchRow(
                icon = Icons.Default.VisibilityOff,
                title = "Скрывать в списке недавних приложений",
                summary = when {
                    recentsForced -> "Включено, пока действует блокировка приложения"
                    preAndroid13 -> "На Android до 13 связано с запретом снимков"
                    else -> "Система не покажет снимок экрана приложения в списке недавних"
                },
                checked = recentsForced || security.hideRecentApps,
                enabled = !recentsForced,
                onCheckedChange = { enabled ->
                    onHideRecentAppsChange(enabled)
                    if (preAndroid13) onBlockScreenshotsChange(enabled)
                },
                testTag = "switch_hide_recents",
            )
            SettingsDivider()
            SettingsSwitchRow(
                icon = Icons.Default.VisibilityOff,
                title = "Запретить снимки и запись экрана",
                summary = if (preAndroid13) {
                    "Системный запрет снимков и записи экрана; на старых версиях связан со скрытием в недавних"
                } else {
                    "Блокирует снимки экрана и запись экрана в системе"
                },
                checked = security.blockScreenshots,
                onCheckedChange = { enabled ->
                    onBlockScreenshotsChange(enabled)
                    if (preAndroid13) onHideRecentAppsChange(enabled)
                },
                testTag = "switch_block_screenshots",
            )
        }

        if (preAndroid13) {
            SettingsNote(
                text = "На Android версий ниже 13 приложение не может независимо управлять скрытием в списке недавних и запретом снимков: используется общий системный флаг, поэтому эти два параметра включаются и выключаются вместе.",
                modifier = Modifier.testTag("privacy_visibility_legacy_note"),
            )
        }

        SettingsGroup(title = "Управление данными") {
            SettingsRow(
                icon = Icons.Default.DeleteForever,
                title = "Управление данными",
                summary = "История, заметки, прогресс или полный сброс",
                onClick = onOpenDataManagement,
                testTag = "privacy_open_data_management",
            )
        }

        SettingsGroup(title = "Как это устроено") {
            SettingsRow(
                icon = Icons.Default.Info,
                title = "Работает офлайн",
                summary = "Приложение не запрашивает доступ в интернет и не использует облачные сервисы.",
                showChevron = false,
                testTag = "privacy_offline_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Lock,
                title = "Только на устройстве",
                summary = "Заметки «Опоры», история, книга и настройки хранятся локально. Системное облачное резервирование и перенос Android для данных приложения отключены.",
                showChevron = false,
                testTag = "privacy_local_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Notifications,
                title = "Что видно на блокировке",
                summary = "Только нейтральный заголовок. Подробности доступны после разблокировки.",
                showChevron = false,
                testTag = "privacy_notifications_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Save,
                title = "Копии — по вашей команде",
                summary = "Сохраняются только вручную. Пароль от защищённой копии не хранится.",
                showChevron = false,
                testTag = "privacy_backup_info",
            )
        }

        SettingsNote(
            text = "Защита входа и настройки видимости не включаются в резервные копии и не переносятся на другое устройство. При удалении личных данных они сохраняются на этом устройстве.",
        )
    }
}
