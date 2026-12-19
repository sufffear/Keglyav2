package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.MetronomeTickStyle
import com.example.domain.SignalType
import com.example.domain.SoundCueEvent
import com.example.domain.SoundPack
import com.example.ui.theme.LocalVelarisPalette
import kotlin.math.roundToInt

@Composable
internal fun SoundSettingsScreen(
    soundEnabled: Boolean,
    soundPack: SoundPack,
    signalVolume: Float,
    metronomeEnabled: Boolean,
    metronomeTickStyle: MetronomeTickStyle,
    metronomeVolume: Float,
    duckOtherApps: Boolean,
    isPreviewBlocked: Boolean,
    soundCueStates: Map<SoundCueEvent, Boolean> = SoundCueEvent.entries.associateWith { true },
    onSoundEnabledChange: (Boolean) -> Unit,
    onSignalVolumeChange: (Float) -> Unit,
    onMetronomeEnabledChange: (Boolean) -> Unit,
    onMetronomeTickStyleChange: (MetronomeTickStyle) -> Unit,
    onMetronomeVolumeChange: (Float) -> Unit,
    onDuckOtherAppsChange: (Boolean) -> Unit,
    onSoundCueChange: (SoundCueEvent, Boolean) -> Unit = { _, _ -> },
    onPlaySample: (SignalType, SoundPack) -> Unit,
    onStopSamplePreview: () -> Unit,
    onOpenSoundProfile: () -> Unit,
    onOpenSoundCheck: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    var showMetronomeStyleDialog by rememberSaveable { mutableStateOf(false) }
    val previewAllowed = soundEnabled && !isPreviewBlocked
    StopSampleOnLeave(onStopSamplePreview)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sound_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Звук",
            onBack = onBack,
        )

        SettingsGroup(title = "Команды") {
            SettingsSwitchRow(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = "Звук тренировок",
                summary = "Команды фаз и звуковые сигналы",
                checked = soundEnabled,
                onCheckedChange = onSoundEnabledChange,
                testTag = "switch_sound_enabled",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.MusicNote,
                title = "Звуковой профиль",
                value = soundPack.displayTitleRu(),
                onClick = onOpenSoundProfile,
                testTag = "settings_row_sound_profile",
            )
            SettingsDivider()
            SettingsSliderRow(
                title = "Громкость команд",
                value = signalVolume,
                valueLabel = "${(signalVolume * 100).roundToInt()}%",
                onValueChange = onSignalVolumeChange,
                testTag = "slider_signal_volume",
            )
            Button(
                onClick = { onPlaySample(SignalType.CONTRACTION, soundPack) },
                enabled = previewAllowed,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.selectedContainer,
                    contentColor = palette.primaryAccent,
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .heightIn(min = 46.dp)
                    .testTag("btn_preview_sound"),
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = when {
                        !soundEnabled -> "Звук выключен"
                        isPreviewBlocked -> "Недоступно в тренировке"
                        else -> "Прослушать"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        SettingsGroup(title = "Сигналы тренировки") {
            SoundCueEvent.entries.forEachIndexed { index, cue ->
                SettingsSwitchRow(
                    title = cue.titleRu,
                    checked = soundCueStates[cue] ?: true,
                    onCheckedChange = { enabled -> onSoundCueChange(cue, enabled) },
                    testTag = "switch_sound_cue_${cue.id}",
                )
                if (index != SoundCueEvent.entries.lastIndex) SettingsDivider()
            }
        }

        SettingsGroup(title = "Метроном") {
            SettingsSwitchRow(
                icon = Icons.Default.Timer,
                title = "Секундный метроном",
                summary = "Тихий тик внутри каждой фазы",
                checked = metronomeEnabled,
                onCheckedChange = onMetronomeEnabledChange,
                testTag = "switch_metronome_enabled",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.MusicNote,
                title = "Звук метронома",
                value = metronomeTickStyle.titleRu,
                onClick = { showMetronomeStyleDialog = true },
                testTag = "settings_row_metronome_style",
            )
            SettingsDivider()
            SettingsSliderRow(
                title = "Громкость метронома",
                value = metronomeVolume,
                valueLabel = "${(metronomeVolume * 100).roundToInt()}%",
                onValueChange = onMetronomeVolumeChange,
                testTag = "slider_metronome_volume",
            )
        }

        SettingsGroup(title = "Дополнительно") {
            SettingsSwitchRow(
                icon = Icons.AutoMirrored.Filled.VolumeUp,
                title = "Приглушать другие приложения",
                summary = "Кратковременно снижать громкость музыки и видео во время сигнала",
                checked = duckOtherApps,
                onCheckedChange = onDuckOtherAppsChange,
                testTag = "switch_duck_other_apps",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.PlayArrow,
                title = "Проверить звуковые сигналы",
                summary = "Удержание, отдых, метроном и завершение",
                onClick = onOpenSoundCheck,
                testTag = "settings_row_sound_check",
            )
        }

        if (!soundEnabled) {
            SettingsNote(text = "Звук тренировок выключен. Включите его, чтобы слушать профиль и сигналы.")
        } else if (isPreviewBlocked) {
            SettingsNote(text = "Во время тренировки прослушивание образцов недоступно.")
        } else {
            SettingsNote(text = "Звуковой профиль и стиль метронома применяются со следующего запуска тренировки.")
        }
    }

    if (showMetronomeStyleDialog) {
        SettingsChoiceDialog(
            title = "Звук метронома",
            options = MetronomeTickStyle.entries.map { style ->
                SettingsChoice(id = style.id, title = style.titleRu)
            },
            selectedId = metronomeTickStyle.id,
            onSelect = { id ->
                val style = MetronomeTickStyle.fromId(id)
                onMetronomeTickStyleChange(style)
            },
            onDismiss = { showMetronomeStyleDialog = false },
            optionTestTag = { id -> "metronome_style_$id" },
            testTag = "metronome_style_dialog",
        )
    }
}
