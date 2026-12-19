package com.velaris.wear

import android.content.Intent
import android.database.sqlite.SQLiteException
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import com.example.domain.RunStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    private val app get() = application as VelarisApplication

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        app.signals.preloadAudio()
        setContent {
            var ready by remember { mutableStateOf(false) }
            var failed by remember { mutableStateOf(false) }
            var attempt by remember { mutableStateOf(0) }
            LaunchedEffect(attempt) {
                try {
                    app.restoreSession()
                    ready = true
                } catch (_: SQLiteException) {
                    failed = true
                }
            }
            val state by app.session.state.collectAsStateWithLifecycle()
            val lastProgram by app.lastProgram.collectAsStateWithLifecycle()
            var showingHistory by rememberSaveable { mutableStateOf(false) }
            var showingSettings by rememberSaveable { mutableStateOf(false) }
            var editing by rememberSaveable { mutableStateOf<String?>(null) }
            MaterialTheme(colors = VelarisColors) {
                when {
                    failed -> ActionChip("Повторить загрузку", { failed = false; attempt++ })
                    !ready -> CenterText("Загрузка…")
                    state.status != RunStatus.IDLE -> WorkoutScreen(state, app.session) {
                        ContextCompat.startForegroundService(
                            this, Intent(this, WorkoutService::class.java).setAction(WorkoutService.ACTION_CONTINUE)
                        )
                    }
                    editing != null -> ProgramEditor(app.programs().first { it.id == editing }, { editing = null }) { p, launch ->
                        app.saveProgram(p)
                        editing = null
                        if (launch) startProgram(p.id)
                    }
                    showingHistory -> HistoryScreen(app.history) { showingHistory = false }
                    showingSettings -> SignalSettingsScreen(
                        settings = app.signalSettings,
                        signals = app.signals,
                        delayedTest = { cue ->
                            ContextCompat.startForegroundService(
                                this,
                                Intent(this, WorkoutService::class.java)
                                    .putExtra(WorkoutService.EXTRA_TEST_CUE, cue.name)
                            )
                        },
                        onBack = { showingSettings = false }
                    )
                    else -> ProgramsScreen(
                        programs = app.programs(), onEdit = { editing = it },
                        onProgram = ::startProgram,
                        onHistory = { showingHistory = true },
                        onSettings = { showingSettings = true },
                        onNotifications = ::configureNotifications,
                        lastProgramId = lastProgram
                    )
                }
            }
        }
        if (savedInstanceState != null) clearTileExtras()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onPostResume() {
        super.onPostResume()
        val programId = intent.getStringExtra(WorkoutTileService.EXTRA_TILE_PROGRAM)
        val token = intent.getStringExtra(WorkoutTileService.EXTRA_TILE_TOKEN)
        clearTileExtras()
        if (programId == null || token == null || token != app.tileToken || programId != app.lastProgram.value) return
        lifecycleScope.launch {
            try {
                app.restoreSession()
            } catch (_: SQLiteException) {
                return@launch
            }
            val state = app.session.state.value
            if (state.status == RunStatus.INTERRUPTED || state.saving || state.historyError) return@launch
            app.session.dismissResult()
            if (app.session.state.value.status == RunStatus.IDLE) startProgram(programId)
        }
    }

    private fun clearTileExtras() {
        intent.removeExtra(WorkoutTileService.EXTRA_TILE_PROGRAM)
        intent.removeExtra(WorkoutTileService.EXTRA_TILE_TOKEN)
    }

    private val requestNotifications = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            android.widget.Toast.makeText(
                this, "Тренировка доступна. Уведомления можно включить в настройках часов.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun configureNotifications() {
        val permission = android.Manifest.permission.POST_NOTIFICATIONS
        val prefs = getPreferences(MODE_PRIVATE)
        if (checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            (!prefs.getBoolean("notificationsRequested", false) || shouldShowRequestPermissionRationale(permission))
        ) {
            prefs.edit().putBoolean("notificationsRequested", true).apply()
            requestNotifications.launch(permission)
            return
        }
        val settings = Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
        try {
            startActivity(settings)
        } catch (_: android.content.ActivityNotFoundException) {
            android.widget.Toast.makeText(this, "Откройте настройки уведомлений на часах", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    private fun startProgram(programId: String) {
        ContextCompat.startForegroundService(
            this,
            Intent(this, WorkoutService::class.java).putExtra(WorkoutService.EXTRA_PROGRAM, programId)
        )
    }
}

private val VelarisColors = Colors(
    primary = Color(0xFFA8EDCB),
    onPrimary = Color(0xFF08251B),
    secondary = Color(0xFFB4C7E9),
    surface = Color(0xFF1D2725),
    onSurface = Color(0xFFEDF5F0),
    onSurfaceVariant = Color(0xFFB9CBC4),
    background = Color(0xFF090F0D),
    onBackground = Color(0xFFF0F7F2),
    error = Color(0xFFFFB4AB)
)

@Composable
internal fun ProgramsScreen(
    onProgram: (String) -> Unit,
    onHistory: () -> Unit,
    onSettings: () -> Unit,
    programs: List<com.example.domain.DemoProtocolConfig> = watchPrograms,
    onEdit: (String) -> Unit = onProgram,
    onNotifications: (() -> Unit)? = null,
    lastProgramId: String? = null
) {
    val listState = rememberScalingLazyListState()
    Scaffold(positionIndicator = { PositionIndicator(scalingLazyListState = listState) }) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item { ListHeader { Text("Velaris") } }
            val last = programs.firstOrNull { it.id == lastProgramId }
            if (last != null) {
                item(key = "repeat") {
                    Chip(
                        modifier = Modifier.fillMaxWidth(0.82f),
                        onClick = { onProgram(last.id) },
                        label = { Text("Повторить") },
                        secondaryLabel = { Text(last.titleRu + " · " + formatDuration(last.totalActiveDurationMs)) },
                        colors = ChipDefaults.primaryChipColors()
                    )
                }
            }
            programs.forEach { program ->
                item(key = program.id) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Chip(
                        modifier = Modifier.fillMaxWidth(0.82f),
                        onClick = { onEdit(program.id) },
                        label = { Text(program.titleRu) },
                        secondaryLabel = { Text("Изменить · " + formatDuration(program.totalActiveDurationMs)) },
                        colors = ChipDefaults.secondaryChipColors()
                    )
                    TimerButton("▶", "Запустить " + program.titleRu, { onProgram(program.id) })
                    }
                }
            }
            item { ActionChip("История", onHistory) }
            item { ActionChip("Настройки", onSettings) }
            onNotifications?.let { configure ->
                item { ActionChip("Уведомления", configure) }
            }
        }
    }
}

@Composable
private fun HistoryScreen(history: WorkoutHistory, onBack: () -> Unit) {
    var loaded by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<CompletedWorkout>>(emptyList()) }
    var loadError by remember { mutableStateOf(false) }
    LaunchedEffect(history) {
        try {
            entries = withContext(Dispatchers.IO) { history.list() }
        } catch (_: SQLiteException) {
            loadError = true
        } finally {
            loaded = true
        }
    }
    BackHandler(onBack = onBack)
    val listState = rememberScalingLazyListState()
    Scaffold(positionIndicator = { PositionIndicator(scalingLazyListState = listState) }) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { ListHeader { Text("История") } }
            if (entries.isEmpty()) {
                item {
                    Text(
                        when {
                            loadError -> "История недоступна"
                            loaded -> "Завершённых тренировок пока нет"
                            else -> "Загрузка…"
                        },
                        modifier = Modifier.fillMaxWidth(0.77f),
                        textAlign = TextAlign.Center
                    )
                }
            }
            entries.forEach { workout ->
                item(key = workout.id) {
                    Column(
                        Modifier.fillMaxWidth(0.78f).padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(workout.title, textAlign = TextAlign.Center)
                        Text(
                            "${DateFormat.getDateInstance(DateFormat.SHORT).format(Date(workout.completedAtMs))} · " +
                                formatDuration(workout.durationMs),
                            color = MaterialTheme.colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            item { ActionChip("К программам", onBack) }
        }
    }
}

@Composable
internal fun WorkoutScreen(
    state: WorkoutScreenState,
    session: WorkoutSession,
    onContinue: () -> Unit = {}
) {
    val terminal = state.status == RunStatus.COMPLETED || state.status == RunStatus.STOPPED ||
        state.status == RunStatus.INTERRUPTED
    BackHandler(enabled = terminal || state.confirmingStop) {
        if (state.confirmingStop) session.cancelStop()
        else if (!state.historyError && state.status != RunStatus.INTERRUPTED) session.dismissResult()
    }

    if (!terminal && !state.confirmingStop) {
        WorkoutDial(state, session)
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colors.background),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
    ) {
        when {
            state.confirmingStop -> {
                CenterText("Завершить без записи?")
                ActionChip("Завершить", session::confirmStop, primary = true)
                ActionChip("Остаться", session::cancelStop)
            }
            state.saving -> CenterText("Сохраняем…")
            state.historyError -> {
                CenterText("Не удалось сохранить")
                ActionChip("Повторить", session::retrySave, primary = true)
                ActionChip("Без записи", session::dismissResult)
            }
            state.status == RunStatus.INTERRUPTED -> {
                CenterText("Пауза · ${state.cycle}/${state.cycles}")
                ActionChip("Продолжить", onContinue, primary = true)
                ActionChip("Завершить", session::requestStop)
            }
            terminal -> {
                val title = when (state.status) {
                    RunStatus.COMPLETED -> "Тренировка завершена"
                    RunStatus.STOPPED -> "Тренировка остановлена"
                    else -> "Тренировка прервана"
                }
                CenterText(title)
                ActionChip("К программам", session::dismissResult, primary = true)
            }

        }
    }
}

@Composable
private fun CenterText(text: String) {
    Text(
        text = text,
        modifier = Modifier.widthIn(max = 132.dp),
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.title3
    )
}

@Composable
private fun ActionChip(text: String, onClick: () -> Unit, primary: Boolean = false) {
    Chip(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(0.68f),
        label = { Text(text, Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        colors = if (primary) ChipDefaults.primaryChipColors() else ChipDefaults.secondaryChipColors()
    )
}

@Composable
internal fun TimerButton(symbol: String, description: String, onClick: () -> Unit, primary: Boolean = false) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(48.dp).semantics { contentDescription = description },
        colors = if (primary) ButtonDefaults.primaryButtonColors() else ButtonDefaults.secondaryButtonColors()
    ) {
        Text(symbol, Modifier.clearAndSetSemantics {}, fontSize = 23.sp)
    }
}

internal fun formatDuration(durationMs: Long): String {
    val seconds = durationMs / 1_000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
