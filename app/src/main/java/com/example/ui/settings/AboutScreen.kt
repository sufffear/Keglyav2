package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.AppBuildInfo
import com.example.ui.theme.LocalVelarisPalette

@Composable
internal fun AboutScreen(
    buildInfo: AppBuildInfo,
    onOpenPrivacy: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    var infoDialog by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("about_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "О приложении",
            onBack = onBack,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = palette.surface,
            border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.28f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Velaris",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.primaryAccent,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag("about_app_title"),
                )
                Text(
                    text = "Версия ${buildInfo.versionName}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Офлайн-тренер и спокойная опора на каждый день",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                )
            }
        }

        SettingsGroup(title = "Приложение") {
            SettingsRow(
                icon = Icons.Default.Info,
                title = "Возможности приложения",
                onClick = { infoDialog = "features" },
                testTag = "about_row_features",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = "Как пользоваться",
                onClick = { infoDialog = "howto" },
                testTag = "about_row_howto",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                title = "Источники материалов",
                onClick = { infoDialog = "sources" },
                testTag = "about_row_sources",
            )
        }

        SettingsGroup(title = "Данные и система") {
            SettingsRow(
                icon = Icons.Default.Lock,
                title = "Конфиденциальность",
                onClick = onOpenPrivacy,
                testTag = "about_row_privacy",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Build,
                title = "Диагностика",
                summary = "Звук, служба, журнал и сведения о сборке",
                onClick = onOpenDiagnostics,
                testTag = "btn_open_diagnostics",
            )
        }
    }

    infoDialog?.let { key ->
        val (title, text) = when (key) {
            "features" -> "Возможности приложения" to
                "• Интервальные тренировки: план дня, серии и свободные интервалы.\n" +
                "• Таймер с сигналами при выключенном экране.\n" +
                "• «Опора»: восемь недель и 56 коротких уроков.\n" +
                "• Резервные копии и восстановление данных.\n" +
                "• Отдельное приложение для часов Wear OS."
            "howto" -> "Как пользоваться" to
                "Выберите тренировку на вкладке «Тренировки» или запустите следующую с главного экрана. " +
                "Во время занятия экран можно выключить: звук и вибрация подскажут фазы. " +
                "В разделе «Опора» уроки доступны в своём темпе. Настройки открываются значком шестерёнки в шапке."
            else -> "Источники материалов" to
                "Уроки «Опоры» — авторские учебные тексты. В уроках есть ссылки на материалы Centre for Clinical Interventions (CCI) и Всемирной организации здравоохранения (ВОЗ). " +
                "Приложение не заменяет консультацию специалиста и экстренную помощь."
        }
        AlertDialog(
            onDismissRequest = { infoDialog = null },
            modifier = Modifier.testTag("about_info_dialog"),
            containerColor = palette.surface,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(text = title, fontWeight = FontWeight.Bold) },
            text = { Text(text = text, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { infoDialog = null }) {
                    Text(text = "Закрыть", color = palette.primaryAccent, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}
