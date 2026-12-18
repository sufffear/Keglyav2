package com.velaris.wear

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.rotary.onPreRotaryScrollEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material.*
import com.example.domain.DemoProtocolConfig

@Composable
internal fun SetAudioPanel(back: () -> Unit) {
    val app = LocalContext.current.applicationContext as VelarisApplication
    val options by app.setOptions.collectAsStateWithLifecycle()
    val gain by app.gain.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    var motion by remember { mutableFloatStateOf(0f) }
    BackHandler(onBack = back)
    Box(Modifier.fillMaxSize().onPreRotaryScrollEvent {
        motion += it.verticalScrollPixels
        val steps = (motion / 24f).toInt()
        motion -= steps * 24f
        app.gain.value = (app.gain.value + steps * 5).coerceIn(0, 100)
        true
    }.focusRequester(focus).focusable()) {
        SignalList("Звук сета") {
            item { SignalToggle("Звуки фаз", options.sound) { app.setOptions.value = options.copy(sound = it) } }
            item { SignalToggle("Метроном", options.metronome) { app.setOptions.value = options.copy(metronome = it) } }
            item { NumberControl("Громкость", gain, 0..100, 5, "%") { app.gain.value = it } }
            item { SignalChip("К таймеру", onClick = back) }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

@Composable
internal fun ProgramEditor(program: DemoProtocolConfig, back: () -> Unit, save: (DemoProtocolConfig, Boolean) -> Unit) {
    var cycles by rememberSaveable(program.id) { mutableIntStateOf(program.repetitions) }
    var hold by rememberSaveable(program.id) { mutableIntStateOf((program.contractionMs / 1000).toInt()) }
    var rest by rememberSaveable(program.id) { mutableIntStateOf((program.relaxationMs / 1000).toInt()) }
    val draft = program.copy(repetitions = cycles, contractionMs = hold * 1000L, relaxationMs = rest * 1000L)
    val fits = draft.totalActiveDurationMs <= 600_000
    BackHandler(onBack = back)
    SignalList(program.titleRu) {
        item { NumberControl("Циклы", cycles, 1..300) { cycles = it } }
        item { NumberControl("Сжатие", hold, 1..120, suffix = " с") { hold = it } }
        item { NumberControl("Отдых", rest, 1..120, suffix = " с") { rest = it } }
        item { Text(formatDuration(draft.totalActiveDurationMs) + if (fits) "" else " · максимум 10:00") }
        item { SignalChip("Сохранить", enabled = fits) { save(draft, false) } }
        item { SignalChip("▶ Запустить", enabled = fits) { save(draft, true) } }
        item { SignalChip("По умолчанию") {
            val base = watchPrograms.first { it.id == program.id }
            cycles = base.repetitions
            hold = (base.contractionMs / 1000).toInt()
            rest = (base.relaxationMs / 1000).toInt()
        } }
    }
}

@Composable
internal fun NumberControl(label: String, value: Int, range: IntRange, step: Int = 1, suffix: String = "", change: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button({ change((value - step).coerceIn(range)) }, Modifier.size(44.dp), enabled = value > range.first) { Text("−") }
            Text("$value$suffix", Modifier.padding(horizontal = 4.dp))
            Button({ change((value + step).coerceIn(range)) }, Modifier.size(44.dp), enabled = value < range.last) { Text("+") }
        }
    }
}
