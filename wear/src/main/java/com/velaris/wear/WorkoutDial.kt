package com.velaris.wear

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.wear.compose.material.Text
import com.example.domain.PhaseType
import com.example.domain.RunStatus

private val warm = listOf(Color(0xFFFFDF4A), Color(0xFFFF783A), Color(0xFFFF3BA9), Color(0xFFFFDF4A))
private val cool = listOf(Color(0xFF38FFE3), Color(0xFF48A4FF), Color(0xFFAF6AFF), Color(0xFF38FFE3))
private val neutral = List(2) { Color(0xFF939AA8) }

@Composable
internal fun WorkoutDial(state: WorkoutScreenState, session: WorkoutSession) {
    var audioOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (audioOpen) {
        SetAudioPanel { audioOpen = false }
        return
    }
    val running = state.status == RunStatus.RUNNING
    val preparing = state.status == RunStatus.PREPARING
    val contraction = state.phase == PhaseType.CONTRACTION
    val palette = if (!running) neutral else if (contraction) warm else cool
    val duration = state.phaseDurationMs.coerceAtLeast(1)
    val deadline = state.snapshotTimeMs + state.phaseRemainingMs
    val progress = remember { mutableFloatStateOf(1f) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, running, deadline, duration, state.cycle, state.phase) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (running) {
                do {
                    val left = (deadline - SystemClock.elapsedRealtime()).coerceIn(0, duration)
                    progress.floatValue = left.toFloat() / duration
                    if (left > 0) withFrameNanos { }
                } while (left > 0)
            } else {
                progress.floatValue = state.phaseRemainingMs.coerceIn(0, duration).toFloat() / duration
            }
        }
    }
    val brush = remember(palette) { Brush.sweepGradient(palette) }
    val previousBrush = remember(contraction, state.cycle) {
        Brush.sweepGradient(if (!contraction) warm else if (state.cycle > 1) cool else neutral)
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF07080C)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(5.dp)) {
            val stroke = 4.dp.toPx()
            val diameter = size.minDimension - stroke
            val origin = Offset(center.x - diameter / 2, center.y - diameter / 2)
            drawCircle(Color(0xFF242531), diameter / 2, style = Stroke(stroke))
            val fraction = if (preparing) 1f else progress.floatValue
            val elapsed = ((1f - fraction) * duration).toLong()
            val flash = if (running) (1f - elapsed / 220f).coerceIn(0f, 1f) else 0f
            val arcStroke = Stroke(stroke + flash * 1.dp.toPx(), cap = StrokeCap.Round)
            val arcSize = Size(diameter, diameter)
            rotate(-90f) {
                drawArc(brush, 0f, 360f * fraction, false, origin, arcSize, style = arcStroke)
                if (flash > 0f) {
                    drawArc(previousBrush, 0f, 360f * fraction, false, origin, arcSize,
                        alpha = flash, style = arcStroke)
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
            if (running) {
                Canvas(Modifier.size(32.dp, 13.dp).semantics {
                    contentDescription = if (contraction) "Сжатие" else "Отдых"
                }) {
                    val elapsed = ((1f - progress.floatValue) * duration).toLong()
                    val pulse = (1f - (elapsed % 5000) / 300f).coerceIn(0f, 1f)
                    val radius = (2.8f + pulse).dp.toPx()
                    if (contraction) {
                        drawCircle(palette.first(), radius, center.copy(x = center.x - 6.dp.toPx()))
                        drawCircle(palette[2], radius, center.copy(x = center.x + 6.dp.toPx()))
                    } else drawCircle(palette.first(), radius)
                }
            } else Text(if (preparing) "Приготовьтесь" else "Пауза", fontSize = 13.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(state.seconds.toString(), color = Color.White,
                    style = TextStyle(fontSize = 43.sp, lineHeight = 45.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as VelarisApplication
                val options by app.setOptions.collectAsStateWithLifecycle()
                val gain by app.gain.collectAsStateWithLifecycle()
                val audible = gain > 0 && (options.sound || options.metronome)
                androidx.wear.compose.material.Button(onClick = { audioOpen = true }, modifier = Modifier.size(40.dp)) {
                    androidx.wear.compose.material.Icon(
                        painter = androidx.compose.ui.res.painterResource(if (audible) R.drawable.sound_on else R.drawable.sound_off),
                        contentDescription = if (audible) "Звук включён" else "Звук выключен",
                        modifier = Modifier.size(20.dp))
                }
            }
            if (!preparing) Text("${state.cycle}/${state.cycles}", color = Color.White, fontSize = 14.sp)
            Text("До конца ${formatDuration(state.remainingSeconds * 1000)}", color = Color(0xFFBCC1CE), fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (running) TimerButton("Ⅱ", "Пауза", session::pause, primary = true)
                if (state.status == RunStatus.PAUSED) TimerButton("▶", "Продолжить", session::resume, primary = true)
                TimerButton("■", "Остановить", session::requestStop)
            }
        }
    }
}
