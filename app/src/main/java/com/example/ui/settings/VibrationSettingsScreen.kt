package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalVelarisPalette

@Composable
internal fun VibrationSettingsScreen(
    phaseVibrationEnabled: Boolean,
    transitionVibrationEnabled: Boolean,
    onPhaseVibrationChange: (Boolean) -> Unit,
    onTransitionVibrationChange: (Boolean) -> Unit,
    onTestVibration: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    val anyEnabled = phaseVibrationEnabled || transitionVibrationEnabled

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("vibration_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Вибрация",
            onBack = onBack,
        )

        SettingsGroup(title = "Сигналы") {
            SettingsSwitchRow(
                icon = Icons.Default.Vibration,
                title = "Удержание и отдых",
                summary = "Вибрировать при каждой смене фазы",
                checked = phaseVibrationEnabled,
                onCheckedChange = onPhaseVibrationChange,
                testTag = "switch_vibration_enabled",
            )
            SettingsDivider()
            SettingsSwitchRow(
                icon = Icons.Default.CheckCircle,
                title = "Переход между упражнениями",
                summary = "Перед следующим упражнением и в конце тренировки",
                checked = transitionVibrationEnabled,
                onCheckedChange = onTransitionVibrationChange,
                testTag = "switch_transition_vibration_enabled",
            )
        }

        SettingsNote(
            text = "Вибрация работает, если она разрешена в системе и не включён беззвучный режим или режим «Не беспокоить». Рисунок зависит от устройства.",
        )

        Button(
            onClick = onTestVibration,
            enabled = anyEnabled,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primaryAccent,
                contentColor = palette.onPrimaryAccent,
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("btn_test_vibration"),
        ) {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (anyEnabled) "Проверить вибрацию" else "Сначала включите вибрацию",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
