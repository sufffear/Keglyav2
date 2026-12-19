package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.SignalType
import com.example.domain.SoundPack
import com.example.ui.theme.LocalVelarisPalette
import java.util.Locale

/** Название профиля из библиотеки без ведущего эмодзи — для спокойного списка настроек. */
internal fun SoundPack.displayTitleRu(): String =
    titleRu.replace(Regex("^[^\\p{L}\\p{N}]+"), "").trim()

/** Останавливает образец при уходе с экрана и при сворачивании приложения. */
@Composable
internal fun StopSampleOnLeave(onStop: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnStop by rememberUpdatedState(onStop)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) currentOnStop()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            currentOnStop()
        }
    }
}

@Composable
internal fun SoundProfileScreen(
    selectedPack: SoundPack,
    soundEnabled: Boolean,
    isPreviewBlocked: Boolean,
    onSelectPack: (SoundPack) -> Unit,
    onPlaySample: (SignalType, SoundPack) -> Unit,
    onStopSamplePreview: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    val canPreview = soundEnabled && !isPreviewBlocked
    StopSampleOnLeave(onStopSamplePreview)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sound_profile_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Звуковой профиль",
            onBack = onBack,
        )
        Text(
            text = "Нажмите на название, чтобы выбрать профиль. ▶ — короткий пример выбранного для прослушивания профиля.",
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        SettingsGroup {
            SoundPack.entries.forEachIndexed { index, pack ->
                val selected = pack == selectedPack
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (selected) palette.selectedContainer else Color.Transparent)
                        .clickable { onSelectPack(pack) }
                        .heightIn(min = 56.dp)
                        .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("sound_pack_${pack.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onSelectPack(pack) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = palette.primaryAccent,
                            unselectedColor = palette.textSecondary,
                        ),
                        modifier = Modifier.testTag("sound_pack_radio_${pack.id}"),
                    )
                    Text(
                        text = pack.displayTitleRu(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textPrimary,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { onPlaySample(SignalType.CONTRACTION, pack) },
                        enabled = canPreview,
                        modifier = Modifier.testTag("sound_pack_play_${pack.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Прослушать ${pack.displayTitleRu()}",
                            tint = if (canPreview) palette.primaryAccent else palette.disabledContent,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                if (index != SoundPack.entries.lastIndex) {
                    SettingsDivider()
                }
            }
        }
        if (!soundEnabled) {
            SettingsNote(text = "Звук тренировок выключен. Включите его в разделе «Звук», чтобы слушать профили.")
        } else if (isPreviewBlocked) {
            SettingsNote(text = "Во время тренировки прослушивание образцов недоступно.")
        }
    }
}

@Composable
internal fun SoundCheckScreen(
    selectedPack: SoundPack,
    soundEnabled: Boolean,
    isPreviewBlocked: Boolean,
    onPlaySample: (SignalType, SoundPack) -> Unit,
    onStopSamplePreview: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    val canPreview = soundEnabled && !isPreviewBlocked
    StopSampleOnLeave(onStopSamplePreview)
    val signals = listOf(
        SignalType.CONTRACTION,
        SignalType.RELAXATION,
        SignalType.METRONOME_TICK,
        SignalType.SET_COMPLETED,
        SignalType.GROUP_COMPLETED,
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sound_check_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Проверка сигналов",
            onBack = onBack,
        )
        SettingsNote(
            text = buildString {
                append("Образцы звучат с профилем «${selectedPack.displayTitleRu()}». ")
                append(
                    when {
                        !soundEnabled -> "Звук тренировок выключен."
                        isPreviewBlocked -> "Во время тренировки образцы недоступны."
                        else -> "Нажмите ▶ для проверки."
                    }
                )
            },
        )
        SettingsGroup(title = "Образцы команд") {
            signals.forEachIndexed { index, signal ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = signalFriendlyTitle(signal),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = signalFriendlySummary(signal),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                    IconButton(
                        onClick = { onPlaySample(signal, selectedPack) },
                        enabled = canPreview,
                        modifier = Modifier.testTag("btn_sample_${signal.name.lowercase(Locale.ROOT)}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Прослушать: ${signalFriendlyTitle(signal)}",
                            tint = if (canPreview) palette.primaryAccent else palette.disabledContent,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                if (index != signals.lastIndex) {
                    SettingsDivider()
                }
            }
        }
    }
}

private fun signalFriendlyTitle(signal: SignalType): String = when (signal) {
    SignalType.CONTRACTION -> "Удержание"
    SignalType.RELAXATION -> "Отдых"
    SignalType.METRONOME_TICK -> "Метроном"
    SignalType.SET_COMPLETED -> "Упражнение завершено"
    SignalType.GROUP_COMPLETED -> "Серия завершена"
    else -> signal.labelRu
}

private fun signalFriendlySummary(signal: SignalType): String = when (signal) {
    SignalType.CONTRACTION -> "Команда начать удержание"
    SignalType.RELAXATION -> "Команда расслабиться"
    SignalType.METRONOME_TICK -> "Секундный тик внутри фазы"
    SignalType.SET_COMPLETED -> "Короткий сигнал в конце упражнения"
    SignalType.GROUP_COMPLETED -> "Сигнал завершения всей серии"
    else -> ""
}
