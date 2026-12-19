package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Watch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable
internal fun WearSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("wear_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Часы Wear OS",
            onBack = onBack,
        )

        SettingsNote(
            text = "Velaris на часах работает отдельно: у него свои программы, история и настройки. Синхронизации с телефоном сейчас нет.",
            modifier = Modifier.testTag("wear_no_sync_note"),
        )

        SettingsGroup(title = "Что можно делать на часах") {
            SettingsRow(
                icon = Icons.Default.PlayArrow,
                title = "Запуск тренировки",
                summary = "Выберите программу на часах и нажмите ▶. Нажатие на название открывает изменение программы.",
                showChevron = false,
                testTag = "wear_info_start",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.MusicNote,
                title = "Звук и метроном",
                summary = "В разделе «Настройки» на часах есть громкость, звуки фаз и метроном.",
                showChevron = false,
                testTag = "wear_info_sound",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Vibration,
                title = "Вибрация",
                summary = "Там же выбираются режим вибрации и рисунок сигналов для удержания и отдыха.",
                showChevron = false,
                testTag = "wear_info_vibration",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.CalendarMonth,
                title = "История",
                summary = "Пункт «История» внизу списка программ. Записи хранятся только на часах.",
                showChevron = false,
                testTag = "wear_info_history",
            )
        }

        SettingsGroup(title = "Как открыть настройки часов") {
            SettingsRow(
                icon = Icons.Default.Info,
                title = "С главного экрана",
                summary = "Пролистайте список программ до пункта «Настройки» и нажмите на него. Возврат — свайп назад или кнопка на часах.",
                showChevron = false,
                testTag = "wear_info_howto",
            )
        }

        SettingsNote(
            text = "Изменения на часах не отображаются на телефоне, а настройки телефона не меняют часы. Это честное состояние текущей версии: подключение и обмен данными не имитируются.",
        )
    }
}
