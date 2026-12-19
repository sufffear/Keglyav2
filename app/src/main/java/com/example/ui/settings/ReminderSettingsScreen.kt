package com.example.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.ui.OporaReminder
import com.example.ui.theme.LocalVelarisPalette

@Composable
internal fun ReminderSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalVelarisPalette.current
    var enabled by remember(context) { mutableStateOf(OporaReminder.enabled(context)) }
    var denied by rememberSaveable { mutableStateOf(false) }

    LifecycleResumeEffect(context) {
        enabled = OporaReminder.enabled(context)
        if (enabled && !OporaReminder.notificationsAllowed(context)) {
            OporaReminder.setEnabled(context, false)
            enabled = false
            denied = true
        } else if (OporaReminder.notificationsAllowed(context)) {
            denied = false
        }
        onPauseOrDispose { }
    }

    fun update(value: Boolean) {
        denied = value && !OporaReminder.notificationsAllowed(context)
        enabled = value && !denied
        OporaReminder.setEnabled(context, enabled)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        update(granted)
        denied = denied || !granted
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

        SettingsGroup(title = "Опора") {
            SettingsSwitchRow(
                icon = Icons.Default.Notifications,
                title = "Вечернее напоминание «Опоры»",
                summary = "Каждый день около 20:00",
                checked = enabled,
                onCheckedChange = { value ->
                    denied = false
                    if (value && Build.VERSION.SDK_INT >= 33 &&
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) {
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        update(value)
                    }
                },
                testTag = "opora_reminder_switch",
            )
        }

        if (denied) {
            Text(
                text = "Разрешите уведомления Velaris и канал «Вечерние напоминания» в настройках Android, затем включите напоминание здесь.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.warningAccent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .testTag("opora_reminder_denied"),
            )
        }

        SettingsGroup(title = "Конфиденциальность") {
            SettingsRow(
                icon = Icons.Default.Notifications,
                title = "Нейтральный текст",
                summary = "На экране блокировки видно только: Velaris · Время для короткой паузы. Личные заметки не показываются.",
                showChevron = false,
                testTag = "reminder_privacy_note",
            )
        }

        SettingsNote(
            text = "Напоминание приходит один раз в день около 20:00 и включает только по вашему желанию. После перезагрузки телефона расписание восстанавливается автоматически.",
        )
    }
}
