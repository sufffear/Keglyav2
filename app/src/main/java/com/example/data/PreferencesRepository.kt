package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.MetronomeTickStyle
import com.example.domain.ReaderFontSize
import com.example.domain.ReaderLineSpacing
import com.example.domain.ReaderMode
import com.example.domain.SoundPack
import com.example.ui.theme.VelarisThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.velarisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "velaris_preferences"
)

data class BenchSignalSettings(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val metronomeEnabled: Boolean = true,
    val signalVolume: Float = 0.95f,
    val metronomeVolume: Float = 0.45f,
    val soundPack: SoundPack = SoundPack.VELVET_BOWL,
    val metronomeTickStyle: MetronomeTickStyle = MetronomeTickStyle.SOFT,
    val themeId: VelarisThemeId = VelarisThemeId.DAWN,
    val readerMode: ReaderMode = ReaderMode.STEP_BY_STEP,
    val readerFontSize: ReaderFontSize = ReaderFontSize.NORMAL,
    val readerLineSpacing: ReaderLineSpacing = ReaderLineSpacing.COMFORTABLE,
    val isRealProgramEnabled: Boolean = true,
    val realProgramSource: String = DEFAULT_REAL_PROGRAM_SOURCE,
    val duckOtherApps: Boolean = false,
    val frozenDates: Set<String> = emptySet(),
    val unlockedPsychologyTilesCount: Int = 3,
    val lastPsychologyUnlockDate: String = "",
    val pinnedPsychologyTileNumber: Int = 1,
    val favoritePsychologyTiles: Set<Int> = setOf(1),
    val readPsychologyTiles: Set<Int> = emptySet(),
    val completedExtraPresetIdsCycle: Set<Int> = emptySet(),
    val customExtraPresetCycles: Map<Int, Int> = emptyMap(),
    val customExtraPresetConfigs: Map<Int, ExtraPresetConfig> = emptyMap(),
    val autoAdvancePeriodWorkouts: Boolean = true,
    val autoAdvanceDelaySeconds: Int = 12,
    val transitionVibrationEnabled: Boolean = true
) {
    companion object {
        const val DEFAULT_REAL_PROGRAM_SOURCE = "Личный базовый протокол (Утро / Обед / Вечер)"
    }
}

/**
 * Хранилище пользовательских настроек звука, вибрации, звукового набора, тика метронома,
 * темы оформления, режима программы и прогресса «100 Плиток Внутренней Опоры» в DataStore.
 */
class PreferencesRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.velarisDataStore)

    val signalSettingsFlow: Flow<BenchSignalSettings> = dataStore.data.map { prefs ->
        val rawFrozen = prefs[KEY_FROZEN_DATES_CSV].orEmpty()
        val parsedFrozen = rawFrozen.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        val parsedFavs = prefs[KEY_PSYCHOLOGY_FAV_CSV]
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.filter { it in 1..100 }
            ?.toSet()
            ?: setOf(1)
        val parsedRead = prefs[KEY_PSYCHOLOGY_READ_CSV].orEmpty()
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..100 }
            .toSet()
        val parsedExtraCycle = prefs[KEY_EXTRA_PRESETS_CYCLE_CSV].orEmpty()
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 101..103 }
            .toSet()
        val parsedCustomExtraCycles = prefs[KEY_EXTRA_PRESETS_CUSTOM_CYCLES_CSV].orEmpty()
            .split(',')
            .mapNotNull { entry ->
                val parts = entry.split(':')
                if (parts.size == 2) {
                    val slotIdx = parts[0].trim().toIntOrNull()
                    val reps = parts[1].trim().toIntOrNull()
                    if (slotIdx != null && slotIdx in 101..103 && reps != null && reps in 1..300) {
                        slotIdx to reps
                    } else null
                } else null
            }
            .toMap()
        val parsedCustomExtraConfigs = prefs[KEY_EXTRA_PRESETS_CUSTOM_CONFIGS_CSV].orEmpty()
            .split(',')
            .mapNotNull { entry ->
                val parts = entry.split(':')
                if (parts.size == 6) {
                    val slotIdx = parts[0].trim().toIntOrNull()
                    val cSec = parts[1].trim().toIntOrNull()
                    val rSec = parts[2].trim().toIntOrNull()
                    val reps = parts[3].trim().toIntOrNull()
                    val sets = parts[4].trim().toIntOrNull()
                    val restSets = parts[5].trim().toIntOrNull()
                    if (slotIdx != null && slotIdx in 101..103 &&
                        cSec != null && rSec != null && reps != null && sets != null && restSets != null
                    ) {
                        val clampedC = cSec.coerceIn(1, 120)
                        val clampedR = rSec.coerceIn(1, 120)
                        val maxC = ExtraWorkoutPresets.maxCyclesFor(clampedC, clampedR)
                        slotIdx to ExtraPresetConfig(
                            slotIndex = slotIdx,
                            contractionSec = clampedC,
                            relaxationSec = clampedR,
                            repetitions = reps.coerceIn(1, maxC),
                            setsCount = sets.coerceIn(1, 20),
                            restBetweenSetsSec = restSets.coerceIn(0, 180)
                        )
                    } else null
                } else null
            }
            .toMap()

        BenchSignalSettings(
            soundEnabled = prefs[KEY_SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[KEY_VIBRATION_ENABLED] ?: true,
            metronomeEnabled = prefs[KEY_METRONOME_ENABLED] ?: true,
            signalVolume = (prefs[KEY_SIGNAL_VOLUME] ?: 0.95f).coerceIn(0f, 1f),
            metronomeVolume = (prefs[KEY_METRONOME_VOLUME] ?: 0.45f).coerceIn(0f, 1f),
            soundPack = SoundPack.fromId(prefs[KEY_SOUND_PACK_ID]),
            metronomeTickStyle = MetronomeTickStyle.fromId(prefs[KEY_METRONOME_STYLE_ID]),
            themeId = VelarisThemeId.fromId(prefs[KEY_THEME_ID]),
            readerMode = ReaderMode.fromId(prefs[KEY_READER_MODE_ID]),
            readerFontSize = ReaderFontSize.fromId(prefs[KEY_READER_FONT_SIZE_ID]),
            readerLineSpacing = ReaderLineSpacing.fromId(prefs[KEY_READER_LINE_SPACING_ID]),
            isRealProgramEnabled = prefs[KEY_REAL_PROGRAM_ENABLED] ?: true,
            realProgramSource = prefs[KEY_REAL_PROGRAM_SOURCE]
                ?: BenchSignalSettings.DEFAULT_REAL_PROGRAM_SOURCE,
            duckOtherApps = prefs[KEY_DUCK_OTHER_APPS] ?: false,
            frozenDates = parsedFrozen,
            unlockedPsychologyTilesCount = (prefs[KEY_PSYCHOLOGY_UNLOCKED_COUNT] ?: 3).coerceIn(1, 100),
            lastPsychologyUnlockDate = prefs[KEY_PSYCHOLOGY_LAST_DATE].orEmpty(),
            pinnedPsychologyTileNumber = (prefs[KEY_PSYCHOLOGY_PINNED_NUMBER] ?: 1).coerceIn(1, 100),
            favoritePsychologyTiles = parsedFavs,
            readPsychologyTiles = parsedRead,
            completedExtraPresetIdsCycle = parsedExtraCycle,
            customExtraPresetCycles = parsedCustomExtraCycles,
            customExtraPresetConfigs = parsedCustomExtraConfigs,
            autoAdvancePeriodWorkouts = prefs[KEY_AUTO_ADVANCE_PERIOD_WORKOUTS] ?: true,
            autoAdvanceDelaySeconds = (prefs[KEY_AUTO_ADVANCE_DELAY_SECONDS] ?: 12).coerceIn(5, 30),
            transitionVibrationEnabled = prefs[KEY_TRANSITION_VIBRATION_ENABLED] ?: true
        )
    }

    suspend fun setDuckOtherApps(enabled: Boolean) {
        dataStore.edit { it[KEY_DUCK_OTHER_APPS] = enabled }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_VIBRATION_ENABLED] = enabled }
    }

    suspend fun setMetronomeEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_METRONOME_ENABLED] = enabled }
    }

    suspend fun setSignalVolume(volume: Float) {
        dataStore.edit { it[KEY_SIGNAL_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setMetronomeVolume(volume: Float) {
        dataStore.edit { it[KEY_METRONOME_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setSoundPack(pack: SoundPack) {
        dataStore.edit { it[KEY_SOUND_PACK_ID] = pack.id }
    }

    suspend fun setMetronomeTickStyle(style: MetronomeTickStyle) {
        dataStore.edit { it[KEY_METRONOME_STYLE_ID] = style.id }
    }

    suspend fun setThemeId(themeId: VelarisThemeId) {
        dataStore.edit { it[KEY_THEME_ID] = themeId.id }
    }

    suspend fun setReaderMode(mode: ReaderMode) {
        dataStore.edit { it[KEY_READER_MODE_ID] = mode.id }
    }

    suspend fun setReaderFontSize(size: ReaderFontSize) {
        dataStore.edit { it[KEY_READER_FONT_SIZE_ID] = size.id }
    }

    suspend fun setReaderLineSpacing(spacing: ReaderLineSpacing) {
        dataStore.edit { it[KEY_READER_LINE_SPACING_ID] = spacing.id }
    }

    suspend fun setRealProgramEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_REAL_PROGRAM_ENABLED] = enabled }
    }

    suspend fun updateSettings(settings: BenchSignalSettings) {
        dataStore.edit { prefs ->
            prefs[KEY_SOUND_ENABLED] = settings.soundEnabled
            prefs[KEY_VIBRATION_ENABLED] = settings.vibrationEnabled
            prefs[KEY_METRONOME_ENABLED] = settings.metronomeEnabled
            prefs[KEY_SIGNAL_VOLUME] = settings.signalVolume.coerceIn(0f, 1f)
            prefs[KEY_METRONOME_VOLUME] = settings.metronomeVolume.coerceIn(0f, 1f)
            prefs[KEY_SOUND_PACK_ID] = settings.soundPack.id
            prefs[KEY_METRONOME_STYLE_ID] = settings.metronomeTickStyle.id
            prefs[KEY_THEME_ID] = settings.themeId.id
            prefs[KEY_READER_MODE_ID] = settings.readerMode.id
            prefs[KEY_READER_FONT_SIZE_ID] = settings.readerFontSize.id
            prefs[KEY_READER_LINE_SPACING_ID] = settings.readerLineSpacing.id
            prefs[KEY_REAL_PROGRAM_ENABLED] = settings.isRealProgramEnabled
            prefs[KEY_REAL_PROGRAM_SOURCE] = settings.realProgramSource
            prefs[KEY_DUCK_OTHER_APPS] = settings.duckOtherApps
            prefs[KEY_FROZEN_DATES_CSV] = settings.frozenDates.sorted().joinToString(",")
            prefs[KEY_PSYCHOLOGY_UNLOCKED_COUNT] = settings.unlockedPsychologyTilesCount.coerceIn(1, 100)
            prefs[KEY_PSYCHOLOGY_LAST_DATE] = settings.lastPsychologyUnlockDate
            prefs[KEY_PSYCHOLOGY_PINNED_NUMBER] = settings.pinnedPsychologyTileNumber.coerceIn(1, 100)
            prefs[KEY_PSYCHOLOGY_FAV_CSV] = settings.favoritePsychologyTiles.sorted().joinToString(",")
            prefs[KEY_PSYCHOLOGY_READ_CSV] = settings.readPsychologyTiles.sorted().joinToString(",")
            prefs[KEY_EXTRA_PRESETS_CYCLE_CSV] = settings.completedExtraPresetIdsCycle.sorted().joinToString(",")
            prefs[KEY_EXTRA_PRESETS_CUSTOM_CYCLES_CSV] = settings.customExtraPresetCycles.entries
                .sortedBy { it.key }
                .joinToString(",") { "${it.key}:${it.value}" }
            prefs[KEY_EXTRA_PRESETS_CUSTOM_CONFIGS_CSV] = settings.customExtraPresetConfigs.entries
                .sortedBy { it.key }
                .joinToString(",") { (_, cfg) ->
                    "${cfg.slotIndex}:${cfg.contractionSec}:${cfg.relaxationSec}:${cfg.repetitions}:${cfg.setsCount}:${cfg.restBetweenSetsSec}"
                }
            prefs[KEY_AUTO_ADVANCE_PERIOD_WORKOUTS] = settings.autoAdvancePeriodWorkouts
            prefs[KEY_AUTO_ADVANCE_DELAY_SECONDS] = settings.autoAdvanceDelaySeconds.coerceIn(5, 30)
            prefs[KEY_TRANSITION_VIBRATION_ENABLED] = settings.transitionVibrationEnabled
        }
    }

    companion object {
        private val KEY_SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        private val KEY_VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        private val KEY_METRONOME_ENABLED = booleanPreferencesKey("metronome_enabled")
        private val KEY_SIGNAL_VOLUME = floatPreferencesKey("signal_volume")
        private val KEY_METRONOME_VOLUME = floatPreferencesKey("metronome_volume")
        private val KEY_SOUND_PACK_ID = stringPreferencesKey("sound_pack_id")
        private val KEY_METRONOME_STYLE_ID = stringPreferencesKey("metronome_tick_style_id")
        private val KEY_THEME_ID = stringPreferencesKey("theme_id")
        private val KEY_READER_MODE_ID = stringPreferencesKey("reader_mode_id")
        private val KEY_READER_FONT_SIZE_ID = stringPreferencesKey("reader_font_size_id")
        private val KEY_READER_LINE_SPACING_ID = stringPreferencesKey("reader_line_spacing_id")
        private val KEY_REAL_PROGRAM_ENABLED = booleanPreferencesKey("real_program_enabled")
        private val KEY_REAL_PROGRAM_SOURCE = stringPreferencesKey("real_program_source")
        private val KEY_DUCK_OTHER_APPS = booleanPreferencesKey("duck_other_apps")
        private val KEY_FROZEN_DATES_CSV = stringPreferencesKey("frozen_dates_csv")
        private val KEY_PSYCHOLOGY_UNLOCKED_COUNT = intPreferencesKey("psychology_unlocked_count")
        private val KEY_PSYCHOLOGY_LAST_DATE = stringPreferencesKey("psychology_last_unlock_date")
        private val KEY_PSYCHOLOGY_PINNED_NUMBER = intPreferencesKey("psychology_pinned_number")
        private val KEY_PSYCHOLOGY_FAV_CSV = stringPreferencesKey("psychology_fav_csv")
        private val KEY_PSYCHOLOGY_READ_CSV = stringPreferencesKey("psychology_read_csv")
        private val KEY_EXTRA_PRESETS_CYCLE_CSV = stringPreferencesKey("extra_presets_cycle_csv")
        private val KEY_EXTRA_PRESETS_CUSTOM_CYCLES_CSV = stringPreferencesKey("extra_presets_custom_cycles_csv")
        private val KEY_EXTRA_PRESETS_CUSTOM_CONFIGS_CSV = stringPreferencesKey("extra_presets_custom_configs_csv")
        private val KEY_AUTO_ADVANCE_PERIOD_WORKOUTS = booleanPreferencesKey("auto_advance_period_workouts")
        private val KEY_AUTO_ADVANCE_DELAY_SECONDS = intPreferencesKey("auto_advance_delay_seconds")
        private val KEY_TRANSITION_VIBRATION_ENABLED = booleanPreferencesKey("transition_vibration_enabled")
    }
}
