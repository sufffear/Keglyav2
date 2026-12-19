package com.velaris.wear

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Switch
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.ToggleChip
import kotlinx.coroutines.delay

private enum class WearSettingsPage(val title: String) {
    MAIN("Настройки"),
    SOUND("Звук"),
    VIBRATION("Вибрация"),
    METRONOME("Метроном"),
    WORKOUT("Параметры тренировки"),
    CHECK("Проверка сигналов"),
    ABOUT("О приложении"),
}

@Composable
internal fun SignalSettingsScreen(
    settings: SignalSettings,
    signals: WorkoutSignals,
    delayedTest: (WorkoutCue) -> Unit,
    onBack: () -> Unit
) {
    val options by settings.options.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(WearSettingsPage.MAIN) }
    var selected by rememberSaveable { mutableStateOf<WorkoutCue?>(null) }
    var guide by rememberSaveable { mutableStateOf(false) }
    val cue = selected
    val back = {
        when {
            guide -> guide = false
            selected != null -> selected = null
            page != WearSettingsPage.MAIN -> page = WearSettingsPage.MAIN
            else -> onBack()
        }
    }
    BackHandler(onBack = back)

    if (guide) {
        SignalList("Схема сигналов") {
            listOf(
                Triple("Сжатие · две метки", WorkoutCue.CONTRACTION, WorkoutCue.CONTRACTION_RHYTHM),
                Triple("Отдых · одна метка", WorkoutCue.RELAXATION, WorkoutCue.RELAXATION_RHYTHM)
            ).forEach { (title, start, rhythm) ->
                item { Text(title) }
                item { Text(if (start == WorkoutCue.CONTRACTION) "Жёлтый → розовый" else "Бирюза → фиолетовый") }
                item {
                    SignalChip("Начало фазы", enabled = options.vibration) {
                        signals.play(start, options.copy(sound = false))
                    }
                }
                item {
                    SignalChip("Каждые 5 секунд", enabled = options.vibration) {
                        signals.play(rhythm, options.copy(sound = false))
                    }
                }
            }
            item { SignalChip("Назад", onClick = back) }
        }
    } else if (cue != null) {
        CueDetailPage(
            cue = cue,
            options = options,
            signals = signals,
            delayedTest = delayedTest,
            onUpdate = settings::update,
            onBack = back,
        )
    } else {
        when (page) {
            WearSettingsPage.MAIN -> SignalList("Настройки") {
                item {
                    SignalChip("Звук", if (options.sound) "Профили и громкость" else "Выключен") {
                        page = WearSettingsPage.SOUND
                    }
                }
                item {
                    SignalChip("Вибрация", if (options.vibration) "Режим и события" else "Выключена") {
                        page = WearSettingsPage.VIBRATION
                    }
                }
                item {
                    SignalChip("Метроном", if (options.metronome) "Тик и громкость" else "Выключен") {
                        page = WearSettingsPage.METRONOME
                    }
                }
                item {
                    SignalChip("Параметры тренировки", "Подготовка 3 с · программы на часах") {
                        page = WearSettingsPage.WORKOUT
                    }
                }
                item {
                    SignalChip("Проверка сигналов", "События, ритм и тест через 5 с") {
                        page = WearSettingsPage.CHECK
                    }
                }
                item {
                    SignalChip("О приложении", "Velaris Wear OS 0.7.0") {
                        page = WearSettingsPage.ABOUT
                    }
                }
                item { SignalChip("К программам", onClick = onBack) }
            }

            WearSettingsPage.SOUND -> SignalList("Звук") {
                item {
                    SignalChip("Тихий", "Вибрация и ритм") {
                        signals.cancel()
                        settings.update(options.withProfile(SignalProfile.QUIET))
                    }
                }
                item {
                    SignalChip("С ритмом", "Звуки фаз и метроном") {
                        settings.update(options.withProfile(SignalProfile.RHYTHM))
                    }
                }
                item {
                    SignalToggle("Звуки фаз", options.sound) { checked ->
                        if (!checked) signals.cancel()
                        settings.update(options.copy(sound = checked))
                    }
                }
                item {
                    VolumeControl("Громкость фаз", options.cueVolume) {
                        settings.update(options.copy(cueVolume = it))
                    }
                }
                item { SignalChip("Схема сигналов") { guide = true } }
                item { SignalChip("Назад", onClick = back) }
            }

            WearSettingsPage.VIBRATION -> SignalList("Вибрация") {
                item {
                    SignalToggle("Вибрация", options.vibration) { checked ->
                        if (!checked) signals.cancel()
                        settings.update(options.copy(vibration = checked))
                    }
                }
                item {
                    SignalToggle("Тактильный ритм", options.tactileRhythm, enabled = options.vibration) { checked ->
                        if (!checked) signals.cancel()
                        settings.update(options.copy(tactileRhythm = checked))
                    }
                }
                item {
                    SignalChip("Режим вибрации", options.mode.title) {
                        val mode = if (options.mode == VibrationMode.TIMER) {
                            VibrationMode.NOTIFICATION
                        } else {
                            VibrationMode.TIMER
                        }
                        settings.update(options.copy(mode = mode))
                    }
                }
                item {
                    val view = LocalView.current
                    SignalChip("Системный отклик", enabled = options.vibration) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    }
                }
                WorkoutCue.entries.forEach { event ->
                    item(key = event.name) {
                        SignalChip(
                            event.title,
                            if (event.adjustable) {
                                options.pattern(event).let { "${it.count} × ${it.duration} мс" }
                            } else {
                                patternName(event in options.extended)
                            }
                        ) { selected = event }
                    }
                }
                item { SignalChip("Схема сигналов") { guide = true } }
                item { SignalChip("Назад", onClick = back) }
            }

            WearSettingsPage.METRONOME -> SignalList("Метроном") {
                item {
                    SignalToggle("Метроном", options.metronome) { checked ->
                        if (!checked) signals.cancel()
                        settings.update(options.copy(metronome = checked))
                    }
                }
                item {
                    VolumeControl("Громкость метронома", options.metronomeVolume) {
                        settings.update(options.copy(metronomeVolume = it))
                    }
                }
                item {
                    SignalChip("Проверить метроном", enabled = options.metronomeVolume > 0) {
                        signals.tick(options.copy(metronome = true))
                    }
                }
                item { SignalChip("Назад", onClick = back) }
            }

            WearSettingsPage.WORKOUT -> SignalList("Параметры тренировки") {
                item { Text("На часах", textAlign = TextAlign.Center) }
                item { Text("Подготовка перед стартом: 3 секунды", textAlign = TextAlign.Center) }
                item {
                    Text(
                        "Программы, история и настройки хранятся только на часах.",
                        modifier = Modifier.fillMaxWidth(0.78f),
                        textAlign = TextAlign.Center
                    )
                }
                item {
                    Text(
                        "Синхронизация с телефоном в эту версию не входит.",
                        modifier = Modifier.fillMaxWidth(0.78f),
                        textAlign = TextAlign.Center
                    )
                }
                item { SignalChip("Назад", onClick = back) }
            }

            WearSettingsPage.CHECK -> SignalList("Проверка сигналов") {
                item { SignalChip("Схема сигналов") { guide = true } }
                WorkoutCue.entries.forEach { event ->
                    item(key = event.name) {
                        SignalChip(
                            event.title,
                            if (event.adjustable) {
                                options.pattern(event).let { "${it.count} × ${it.duration} мс" }
                            } else {
                                patternName(event in options.extended)
                            }
                        ) {
                            signals.cancel()
                            selected = event
                        }
                    }
                }
                item { SignalChip("Назад", onClick = back) }
            }

            WearSettingsPage.ABOUT -> SignalList("О приложении") {
                item { Text("Velaris Wear OS", textAlign = TextAlign.Center) }
                item { Text("Версия 0.7.0", textAlign = TextAlign.Center) }
                item {
                    Text(
                        "Настройки, программы и история хранятся только на часах.",
                        modifier = Modifier.fillMaxWidth(0.78f),
                        textAlign = TextAlign.Center
                    )
                }
                item { SignalChip("Назад", onClick = back) }
            }
        }
    }
}

@Composable
private fun CueDetailPage(
    cue: WorkoutCue,
    options: SignalOptions,
    signals: WorkoutSignals,
    delayedTest: (WorkoutCue) -> Unit,
    onUpdate: (SignalOptions) -> Unit,
    onBack: () -> Unit,
) {
    var waiting by remember(cue) { mutableStateOf(false) }
    LaunchedEffect(waiting) {
        if (waiting) {
            delay(WorkoutService.TEST_DELAY_MS)
            waiting = false
        }
    }
    val hasOutput = (options.sound && options.cueVolume > 0 && cue.audio != null) || options.vibration
    SignalList(cue.title + " · проверка") {
        if (cue.adjustable) {
            val pattern = options.pattern(cue)
            fun applyPattern(next: PulsePattern) {
                onUpdate(options.copy(custom = options.custom + (cue to next)))
            }
            item {
                NumberControl("Импульсы", pattern.count, 1..4) { count ->
                    val limit = maxPulseDuration(count, cue.gap)
                    applyPattern(pattern.copy(count = count, duration = minOf(pattern.duration, limit)))
                }
            }
            val limit = maxPulseDuration(pattern.count, cue.gap)
            item {
                NumberControl("Длительность", pattern.duration, 40..limit, 10, " мс") {
                    applyPattern(pattern.copy(duration = it))
                }
            }
            item { Text("До $limit мс на импульс", textAlign = TextAlign.Center) }
            if (signals.supportsIntensity) {
                item {
                    NumberControl("Интенсивность", pattern.strength, 1..100, 5, "%") {
                        applyPattern(pattern.copy(strength = it))
                    }
                }
            } else {
                item {
                    Text(
                        "На этих часах сила фиксирована. Меняйте длительность.",
                        Modifier.fillMaxWidth(0.75f),
                        textAlign = TextAlign.Center
                    )
                }
            }
            item {
                SignalChip("Почувствовать", enabled = options.vibration && !waiting) {
                    signals.play(cue, options.copy(sound = false))
                }
            }
            item {
                SignalChip("По умолчанию") {
                    onUpdate(
                        options.copy(
                            custom = options.custom - cue,
                            extended = options.extended - cue
                        )
                    )
                }
            }
        } else {
            item {
                SignalChip("Рисунок", patternName(cue in options.extended)) {
                    val extended = if (cue in options.extended) options.extended - cue else options.extended + cue
                    onUpdate(options.copy(extended = extended))
                }
            }
        }
        item {
            SignalChip("Проверить", enabled = hasOutput && !waiting) { signals.play(cue, options) }
        }
        item {
            SignalChip("Тест через 5 с", enabled = hasOutput && !waiting) {
                delayedTest(cue)
                waiting = true
            }
        }
        if (waiting || !hasOutput) {
            item {
                Text(
                    if (waiting) "Можно погасить экран" else "Включите звук или вибрацию",
                    modifier = Modifier.fillMaxWidth(0.76f),
                    textAlign = TextAlign.Center
                )
            }
        }
        item { SignalChip("Назад", onClick = onBack) }
    }
}

@Composable
private fun VolumeControl(title: String, value: Int, change: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, textAlign = TextAlign.Center)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { change((value - 5).coerceAtLeast(0)) },
                enabled = value > 0,
                modifier = Modifier.size(43.dp).semantics { contentDescription = "Уменьшить · $title" }
            ) { Text("−") }
            Text("$value%", textAlign = TextAlign.Center)
            Button(
                onClick = { change((value + 5).coerceAtMost(100)) },
                enabled = value < 100,
                modifier = Modifier.size(43.dp).semantics { contentDescription = "Увеличить · $title" }
            ) { Text("+") }
        }
    }
}

private fun patternName(extended: Boolean): String = if (extended) "Длиннее" else "Обычный"

@Composable
internal fun SignalList(title: String, items: ScalingLazyListScope.() -> Unit) {
    val state = rememberScalingLazyListState()
    val focusRequester = remember { FocusRequester() }
    val rotaryBehavior = RotaryScrollableDefaults.snapBehavior(state)
    Scaffold(positionIndicator = { PositionIndicator(scalingLazyListState = state) }) {
        ScalingLazyColumn(
            state = state,
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .rotaryScrollable(rotaryBehavior, focusRequester),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item { ListHeader { Text(title) } }
            items()
        }
    }
}

@Composable
internal fun SignalToggle(title: String, checked: Boolean, enabled: Boolean = true, change: (Boolean) -> Unit) {
    ToggleChip(
        checked = checked,
        enabled = enabled,
        onCheckedChange = change,
        modifier = Modifier.fillMaxWidth(0.82f),
        label = { Text(title) },
        toggleControl = { Switch(checked = checked) }
    )
}

@Composable
internal fun SignalChip(
    title: String,
    detail: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Chip(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(0.82f),
        label = { Text(title) },
        secondaryLabel = detail?.let { { Text(it) } },
        colors = ChipDefaults.secondaryChipColors()
    )
}
