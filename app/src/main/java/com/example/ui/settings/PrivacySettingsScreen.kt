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
                summary = "Приложение не запрашивает разрешение на доступ в интернет.",
                showChevron = false,
                testTag = "privacy_offline_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Lock,
                title = "Только на устройстве",
                summary = "Личные заметки «Опоры», история тренировок и настройки хранятся локально.",
                showChevron = false,
                testTag = "privacy_local_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Notifications,
                title = "Нейтральные уведомления",
                summary = "На экране блокировки не показываются заметки и содержание тренировок: только «Velaris · Время для короткой паузы».",
                showChevron = false,
                testTag = "privacy_notifications_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Save,
                title = "Копии — по вашей команде",
                summary = "Резервная копия создаётся только после нажатия кнопки и сохраняется туда, куда вы выберете.",
                showChevron = false,
                testTag = "privacy_backup_info",
            )
        }

        SettingsNote(
            text = "Экран создан как короткая справка о текущих свойствах Velaris. Защита входа и удаление отдельных категорий данных в эту версию не входят.",
        )
    }
}
