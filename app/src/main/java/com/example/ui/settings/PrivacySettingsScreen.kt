package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Save
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun PrivacySettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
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

        SettingsGroup(title = "Как это устроено сейчас") {
            SettingsRow(
                icon = Icons.Default.Info,
                title = "Работает офлайн",
                summary = "Приложение не запрашивает доступ в интернет.",
                showChevron = false,
                testTag = "privacy_offline_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Lock,
                title = "Только на устройстве",
                summary = "Заметки «Опоры», история и настройки хранятся локально.",
                showChevron = false,
                testTag = "privacy_local_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Notifications,
                title = "Что видно на блокировке",
                summary = "На защищённом экране блокировки тренировка показывает «Velaris» и «Откройте приложение», напоминание — «Время для короткой паузы». Детали и кнопки доступны после разблокировки. Вид зависит от системных настроек экрана блокировки и разрешений.",
                showChevron = false,
                testTag = "privacy_notifications_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Save,
                title = "Копии — по вашей команде",
                summary = "Резервная копия создаётся только по кнопке и сохраняется туда, куда вы выберете.",
                showChevron = false,
                testTag = "privacy_backup_info",
            )
        }

        SettingsNote(
            text = "Защита входа и удаление отдельных категорий данных в эту версию не входят.",
        )
    }
}
