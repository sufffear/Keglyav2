package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.MarkdownNovelParser
import com.example.domain.TimeProvider
import com.example.reminders.ALL_DAYS_MASK
import com.example.reminders.QuietHours
import com.example.reminders.ReminderConfig
import com.example.reminders.ReminderKind
import com.example.reminders.ReminderScheduler
import com.example.reminders.ReminderState
import com.example.reminders.ReminderStore
import com.example.ui.readOporaCourse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupCreationOptions(
    val password: CharArray? = null,
    val includeOporaNotes: Boolean = false,
) {
    val isEncrypted: Boolean get() = password != null && password.isNotEmpty()
}

/**
 * Менеджер резервного копирования и атомарного восстановления Velaris.
 *
 * Гарантии:
 * - формат архива версионируется (текущая версия 3), старые ZIP-архивы версий 1–2 открываются;
 * - отсутствующая в старом архиве категория сохраняет текущие данные устройства;
 * - защищённые копии используют стандартные PBKDF2-HMAC-SHA256 и AES-GCM, пароль не сохраняется;
 * - перед изменением данных выполняется полная проверка формата, версии, целостности и структуры;
 * - журнал отката восстанавливает согласованное состояние при ошибке или завершении процесса.
 */
class BackupRestoreManager(
    private val context: Context,
    private val dao: VelarisDao,
    private val preferencesRepository: PreferencesRepository,
    private val storyRepository: StoryRepository,
    private val timeProvider: TimeProvider,
) {
    private val appContext = context.applicationContext
    private val targetBooksDir = File(appContext.filesDir, "imported_books")
    private val targetBookFile = File(targetBooksDir, StoryRepository.ACTIVE_SOURCE_FILE_NAME)
    private val journalDir = File(appContext.filesDir, "restore_journal")
    private val previousJournalDir = File(appContext.filesDir, "restore_journal_previous")
    private val cacheDir = appContext.cacheDir
    @Volatile
    internal var beforeApplyHookForTests: (() -> Unit)? = null

    @Volatile
    internal var afterExternalWritesHookForTests: (() -> Unit)? = null

    @Volatile
    internal var beforeRollbackHookForTests: (() -> Unit)? = null

    /** Тестовый хук: возврат false имитирует ошибку удаления файла/каталога. */
    @Volatile
    internal var deleteFileHookForTests: ((File) -> Boolean)? = null

    private val validOporaIds: Set<String> by lazy {
        appContext.assets.open("opora-course.tsv").bufferedReader().useLines { lines ->
            readOporaCourse(lines).map { it.id }.toSet()
        }
    }

    suspend fun createBackup(
        outputStream: OutputStream,
        appVersion: String = APP_VERSION,
        appVersionCode: Int = APP_VERSION_CODE,
        options: BackupCreationOptions = BackupCreationOptions(),
    ): Result<BackupManifest> = createBackupInternal(
        outputStream, appVersion, appVersionCode, options, emergency = false
    )

    /**
     * Аварийная копия доступных данных из состояния после прерванного восстановления.
     * Всегда помечается как неполная; недоступные категории пропускаются с явным предупреждением,
     * повреждённые данные не маскируются под полноценную копию.
     */
    suspend fun createEmergencyBackup(
        outputStream: OutputStream,
        appVersion: String = APP_VERSION,
        appVersionCode: Int = APP_VERSION_CODE,
        options: BackupCreationOptions = BackupCreationOptions(),
    ): Result<BackupManifest> = createBackupInternal(
        outputStream, appVersion, appVersionCode, options, emergency = true
    )

    private suspend fun createBackupInternal(
        outputStream: OutputStream,
        appVersion: String,
        appVersionCode: Int,
        options: BackupCreationOptions,
        emergency: Boolean,
    ): Result<BackupManifest> = serialized {
        runCatching {
            if (options.isEncrypted && (options.password == null || options.password.isEmpty())) {
                throw IllegalArgumentException("Пароль защищённой копии не может быть пустым.")
            }
            val nowEpochMs = timeProvider.currentWallTimeMs()
            val dateRu = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(nowEpochMs))
            val warnings = mutableListOf<String>()
            if (emergency) {
                warnings += "Аварийная копия создана после прерванного восстановления и может быть неполной."
            }

            // 1. Реальные данные Room (демо-записи не экспортируются).
            val plans = dao.getRealTrainingPlans()
            val assignments = dao.getRealPlanAssignments()
            val dailyPlans = dao.getRealDailyPlans()
            val slots = dao.getRealDailySlots()
            val runs = dao.getRealWorkoutRuns()
            val completions = dao.getRealWorkoutCompletions()
            val freeTemplates = dao.getAllFreeTemplates()
            val customPrograms = dao.getAllCustomPrograms()

            var activeNovel = dao.getActiveNovel()
            var chapters: List<NovelChapterEntity> = emptyList()
            var blocks: List<NovelBlockEntity> = emptyList()
            var progress: NovelReadingProgressEntity? = null
            var novelSourceBytes: ByteArray? = null
            if (activeNovel != null) {
                try {
                    val novelId = activeNovel!!.bookId
                    chapters = dao.getNovelChapters(novelId)
                    blocks = dao.getNovelBlocksForBook(novelId)
                    progress = dao.getNovelReadingProgress(novelId)
                    novelSourceBytes = requireNotNull(storyRepository.readStoredOriginalBytes()) {
                        "Файл импортированной книги недоступен для резервного копирования."
                    }
                } catch (e: Exception) {
                    if (!emergency) throw e
                    warnings += "Книга недоступна для безопасного извлечения и не включена в аварийную копию."
                    activeNovel = null
                    chapters = emptyList()
                    blocks = emptyList()
                    progress = null
                    novelSourceBytes = null
                }
            }

            // 2. Пользовательские настройки DataStore.
            val currentSettings = preferencesRepository.signalSettingsFlow.first()
            val prefsSnapshot = prefsSnapshotFrom(currentSettings)

            // 3. Прогресс и (по согласию/в защищённой копии) личные заметки «Опоры».
            val oporaPrefs = appContext.getSharedPreferences(OPORA_PREFS_NAME, Context.MODE_PRIVATE)
            val oporaProgress = try {
                readOporaProgress(oporaPrefs)
            } catch (e: Exception) {
                if (!emergency) throw e
                warnings += "Прогресс «Опоры» недоступен и не включён в аварийную копию."
                null
            }
            val includeNotes = options.isEncrypted || options.includeOporaNotes
            val oporaNotes = if (includeNotes) {
                try {
                    BackupOporaNotesSnapshot(readOporaNotes(oporaPrefs))
                } catch (e: Exception) {
                    if (!emergency) throw e
                    warnings += "Личные заметки «Опоры» недоступны и не включены в аварийную копию."
                    null
                }
            } else null
            if (emergency && !includeNotes) {
                warnings += "Личные заметки «Опоры» не включены в обычную аварийную копию."
            }

            // 4. Настройки и расписания напоминаний без активных будильников и истории событий.
            val remindersSnapshot: BackupRemindersSnapshot? = try {
                val reminderState = ReminderStore.preferencesSnapshot(appContext)
                BackupRemindersSnapshot(
                    configs = ReminderKind.entries.map { kind ->
                        val cfg = reminderState.config(kind)
                        BackupReminderConfig(
                            kindId = kind.id,
                            enabled = cfg.enabled,
                            hour = cfg.hour,
                            minute = cfg.minute,
                            daysMask = cfg.daysMask and ALL_DAYS_MASK,
                            repeatMinutes = cfg.repeatMinutes,
                        )
                    },
                    quiet = BackupQuietHours(
                        enabled = reminderState.quiet.enabled,
                        startHour = reminderState.quiet.startHour,
                        startMinute = reminderState.quiet.startMinute,
                        endHour = reminderState.quiet.endHour,
                        endMinute = reminderState.quiet.endMinute,
                    ),
                )
            } catch (e: Exception) {
                if (!emergency) throw e
                warnings += "Настройки напоминаний недоступны и не включены в аварийную копию."
                null
            }

            val dbSnapshot = BackupDatabaseSnapshot(
                plans = plans,
                assignments = assignments,
                dailyPlans = dailyPlans,
                slots = slots,
                runs = runs,
                completions = completions,
                novel = activeNovel,
                novelChapters = chapters,
                novelBlocks = blocks,
                novelReadingProgress = progress,
                freeTemplates = freeTemplates,
                customPrograms = customPrograms,
            )

            val entries = linkedMapOf<String, ByteArray>()
            val dbBytes = dbSnapshot.toJson().toByteArray(Charsets.UTF_8)
            val prefsBytes = prefsSnapshot.toJson().toByteArray(Charsets.UTF_8)
            entries[BackupManifest.DATABASE_EXPORT_FILE_NAME] = dbBytes
            entries[BackupManifest.PREFERENCES_FILE_NAME] = prefsBytes
            val oporaProgressBytes = oporaProgress?.toJson()?.toByteArray(Charsets.UTF_8)
            if (oporaProgressBytes != null) {
                entries[BackupManifest.OPORA_PROGRESS_FILE_NAME] = oporaProgressBytes
            }
            val remindersBytes = remindersSnapshot?.toJson()?.toByteArray(Charsets.UTF_8)
            if (remindersBytes != null) {
                entries[BackupManifest.REMINDERS_FILE_NAME] = remindersBytes
            }
            if (oporaNotes != null) {
                entries[BackupManifest.OPORA_NOTES_FILE_NAME] = oporaNotes.toJson().toByteArray(Charsets.UTF_8)
            }
            if (novelSourceBytes != null && activeNovel != null) {
                entries[BackupManifest.BOOK_SOURCE_FILE_NAME] = novelSourceBytes
            }

            val filesMap = entries.mapValues { (_, bytes) ->
                MarkdownNovelParser.computeSha256Hex(bytes)
            }
            val categories = buildList {
                add(BackupManifest.CATEGORY_TRAINING)
                add(BackupManifest.CATEGORY_PREFERENCES)
                if (activeNovel != null) add(BackupManifest.CATEGORY_BOOK)
                if (oporaProgress != null) add(BackupManifest.CATEGORY_OPORA_PROGRESS)
                if (oporaNotes != null) add(BackupManifest.CATEGORY_OPORA_NOTES)
                if (remindersSnapshot != null) add(BackupManifest.CATEGORY_REMINDERS)
            }
            val manifest = BackupManifest(
                formatVersion = BackupManifest.CURRENT_FORMAT_VERSION,
                appVersion = appVersion,
                appVersionCode = appVersionCode,
                schemaVersion = 7,
                createdAtEpochMs = nowEpochMs,
                createdAtRu = dateRu,
                workoutCount = completions.size,
                hasBook = activeNovel != null,
                bookTitle = activeNovel?.displayTitle,
                bookFileName = activeNovel?.fileName,
                chapterCount = chapters.size,
                actCount = activeNovel?.actCount ?: 0,
                files = filesMap,
                customProgramCount = customPrograms.size,
                hasOporaProgress = oporaProgress != null,
                hasOporaNotes = oporaNotes != null,
                hasReminderSettings = remindersSnapshot != null,
                categories = categories,
                isEmergency = emergency,
                emergencyIncomplete = emergency,
                emergencyWarnings = warnings.toList(),
            )
            val manifestBytes = manifest.toJson().toByteArray(Charsets.UTF_8)

            fun writeZipEntries(zip: ZipOutputStream) {
                zip.putNextEntry(ZipEntry(BackupManifest.MANIFEST_FILE_NAME))
                zip.write(manifestBytes)
                zip.closeEntry()
                for ((name, bytes) in entries) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(bytes)
                    zip.closeEntry()
                }
            }

            val password = options.password
            if (options.isEncrypted && password != null) {
                // Шифруем поток напрямую: временный незашифрованный ZIP не создаётся.
                BackupCrypto.encryptStreamToStream(
                    password = password,
                    manifestFormatVersion = manifest.formatVersion,
                    output = outputStream,
                    writePlaintext = { zip -> writeZipEntries(zip) },
                )
            } else {
                ZipOutputStream(outputStream).use { zip ->
                    writeZipEntries(zip)
                    zip.finish()
                    zip.flush()
                }
            }
            manifest
        }
    }

    suspend fun inspectBackup(
        inputStream: InputStream,
        archiveSizeBytes: Long = 0L,
        password: CharArray? = null,
    ): Result<BackupPreviewInfo> = serialized {
        runCatching {
            val validated = validateContainer(inputStream, password)
            try {
                validated.preview.copy(archiveSizeBytes = archiveSizeBytes)
            } finally {
                if (!cleanupWorkDir(validated.workDir)) {
                    throw IllegalStateException("Не удалось удалить временные файлы проверки резервной копии.")
                }
            }
        }
    }

    suspend fun restoreBackup(
        inputStream: InputStream,
        isWorkoutActiveOrPaused: Boolean,
        password: CharArray? = null,
        replacePendingJournal: Boolean = false,
    ): Result<BackupManifest> = serialized {
        if (isWorkoutActiveOrPaused) {
            @Suppress("UNUSED_VARIABLE")
            val result = Result.failure<BackupManifest>(
                IllegalStateException("Нельзя восстанавливать данные во время активной тренировки. Завершите или остановите подход.")
            )
            return@serialized result
        }
        var validated: ValidatedArchive? = null
        var journalWritten = false
        var archivedPreviousJournal = false
        try {
            val archive = validateContainer(inputStream, password)
            validated = archive
            val categories = archive.effectiveCategories
            val replaceOporaProgress = BackupManifest.CATEGORY_OPORA_PROGRESS in categories
            val replaceOporaNotes = BackupManifest.CATEGORY_OPORA_NOTES in categories
            val replaceReminders = BackupManifest.CATEGORY_REMINDERS in categories
            val initialSettings = preferencesRepository.signalSettingsFlow.first()

            if (appContext.filesDir.usableSpace < MIN_FREE_SPACE_BYTES) {
                throw IllegalStateException("Недостаточно свободного места для безопасного восстановления данных.")
            }
            // Журнал отката создаётся до первого изменения пользовательских данных.
            // При выборе другой копии предыдущий аварийный журнал сохраняется отдельно
            // до успешной фиксации нового результата и не теряется при сбое подготовки.
            if (replacePendingJournal) {
                archivedPreviousJournal = archiveCurrentJournalForReplacement()
            }
            try {
                writeJournal()
                journalWritten = true
            } catch (e: Exception) {
                if (archivedPreviousJournal) {
                    withContext(NonCancellable) {
                        runCatching { restorePreviousJournalAfterPrepareFailure() }
                            .onFailure { e.addSuppressed(it) }
                    }
                    archivedPreviousJournal = false
                }
                throw e
            }
            beforeApplyHookForTests?.invoke()

            val preparedNovel = archive.dbSnapshot.novel?.let { novel ->
                novel.copy(
                    internalFilePath = targetBookFile.absolutePath,
                    byteSize = archive.bookBytes?.size ?: novel.byteSize,
                )
            }
            val updatedSettings = archive.prefsSnapshot.applyTo(initialSettings)

            dao.restoreUserDataAtomically(
                plans = archive.dbSnapshot.plans,
                assignments = archive.dbSnapshot.assignments,
                dailyPlans = archive.dbSnapshot.dailyPlans,
                slots = archive.dbSnapshot.slots,
                runs = archive.dbSnapshot.runs,
                completions = archive.dbSnapshot.completions,
                novel = preparedNovel,
                chapters = archive.dbSnapshot.novelChapters,
                blocks = archive.dbSnapshot.novelBlocks,
                progress = archive.dbSnapshot.novelReadingProgress,
                freeTemplates = archive.dbSnapshot.freeTemplates,
                customPrograms = archive.dbSnapshot.customPrograms,
                beforeCommit = {
                    preferencesRepository.updateSettings(updatedSettings)
                    if (replaceOporaProgress || replaceOporaNotes) {
                        applyOpora(
                            replaceProgress = replaceOporaProgress,
                            progress = archive.oporaProgress,
                            replaceNotes = replaceOporaNotes,
                            notes = archive.oporaNotes,
                        )
                    }
                    if (replaceReminders && archive.reminders != null) {
                        applyRemindersSnapshot(archive.reminders)
                    }
                    check(targetBooksDir.isDirectory || targetBooksDir.mkdirs()) {
                        "Не удалось открыть каталог книги"
                    }
                    if (archive.bookBytes != null) {
                        targetBookFile.writeBytes(archive.bookBytes)
                    } else if (targetBookFile.exists()) {
                        check(targetBookFile.delete()) { "Не удалось заменить файл книги" }
                    }
                    afterExternalWritesHookForTests?.invoke()
                },
            )

            if (replaceReminders) {
                ReminderScheduler.cancelAllNotifications(appContext)
                ReminderScheduler.rescheduleAll(appContext)
            }
            // Фиксируем завершение восстановления до очистки: сбой удаления журнала не должен
            // запускать повторный ошибочный откат уже успешно восстановленных данных.
            markJournalCompleted()
            journalWritten = false
            cleanupJournalDir()
            Result.success(archive.manifest)
        } catch (e: Exception) {
            var recoveryOutcome: JournalRecoveryOutcome? = null
            var recoveryFailure: Throwable? = null
            if (journalWritten) {
                withContext(NonCancellable) {
                    try {
                        recoveryOutcome = recoverJournalLocked()
                    } catch (t: Throwable) {
                        recoveryFailure = t
                        if (t is Error) throw t
                    }
                }
            }
            if (e is CancellationException) throw e
            val requiresAttention = recoveryFailure != null ||
                recoveryOutcome?.status == JournalRecoveryStatus.REQUIRES_ATTENTION
            val failure = if (requiresAttention) {
                val message = recoveryOutcome?.messageRu
                    ?: "Аварийный откат восстановления не завершён. Данные и журнал сохранены для повторной попытки."
                IllegalStateException(message, e).apply {
                    recoveryFailure?.let(::addSuppressed)
                }
            } else e
            Result.failure(failure)
        } finally {
            validated?.let {
                if (!cleanupWorkDir(it.workDir)) {
                    // Временный каталог будет очищен при следующем запуске cleanupTemporaryFiles.
                }
            }
        }
    }

    fun hasPendingJournalOnDisk(): Boolean {
        return dirHasEntries(journalDir) || dirHasEntries(previousJournalDir)
    }

    private fun dirHasEntries(dir: File): Boolean {
        if (!dir.exists()) return false
        val children = dir.listFiles() ?: return true
        return children.isNotEmpty()
    }

    private fun archivedJournalEntries(): List<File> {
        if (!previousJournalDir.isDirectory) return emptyList()
        return previousJournalDir.listFiles().orEmpty()
            .sortedWith(compareBy<File>({ it.lastModified() }, { it.name }))
    }

    /** Переносит текущий аварийный журнал в отдельное хранилище перед новой попыткой восстановления. */
    private fun archiveCurrentJournalForReplacement(): Boolean {
        if (!journalDir.exists()) return false
        val entries = journalDir.listFiles()
            ?: throw IllegalStateException("Не удалось прочитать предыдущий журнал восстановления.")
        if (entries.isEmpty()) {
            check(journalDir.delete()) { "Не удалось очистить пустой каталог журнала восстановления." }
            return false
        }
        check(previousJournalDir.isDirectory || previousJournalDir.mkdirs()) {
            "Не удалось создать хранилище предыдущего журнала восстановления."
        }
        val target = File(
            previousJournalDir,
            "journal_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        )
        check(journalDir.renameTo(target)) {
            "Не удалось сохранить предыдущий журнал восстановления до завершения нового восстановления."
        }
        return true
    }

    /** Возвращает сохранённый предыдущий журнал в работу, если новый журнал не успел записаться. */
    private fun restorePreviousJournalAfterPrepareFailure(): Boolean {
        if (journalDir.exists()) {
            if (!cleanupCurrentJournalDir()) return false
        }
        return promoteLatestArchivedJournal()
    }

    private fun cleanupCurrentJournalDir(): Boolean {
        if (!journalDir.exists()) return true
        val ok = cleanupWorkDir(journalDir)
        return ok && !journalDir.exists()
    }

    private fun cleanupPreviousJournalDir(): Boolean {
        if (!previousJournalDir.exists()) return true
        val ok = cleanupWorkDir(previousJournalDir)
        return ok && !previousJournalDir.exists()
    }

    private fun promoteLatestArchivedJournal(): Boolean {
        val entries = archivedJournalEntries()
        val latest = entries.lastOrNull()
        if (latest == null) {
            cleanupPreviousJournalDir()
            return false
        }
        if (journalDir.exists() && !cleanupCurrentJournalDir()) return false
        for (older in entries.dropLast(1)) {
            cleanupWorkDir(older)
        }
        if (!latest.exists()) return false
        if (!latest.renameTo(journalDir)) return false
        val remaining = previousJournalDir.listFiles().orEmpty()
        for (item in remaining) cleanupWorkDir(item)
        cleanupPreviousJournalDir()
        return journalDir.exists()
    }

    /** Восстанавливает согласованное состояние, если прошлый процесс был завершён во время восстановления. */
    suspend fun recoverInterruptedRestore(): JournalRecoveryOutcome = serialized {
        recoverJournalLocked()
    }

    fun cleanupTemporaryFiles(): Boolean {
        var allDeleted = true
        cacheDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("velaris_backup_plain_") ||
                file.name.startsWith("velaris_decrypted_") ||
                file.name.startsWith("velaris_restore_work_")
            ) {
                if (!cleanupWorkDir(file)) allDeleted = false
            }
        }
        return allDeleted
    }

    private fun prefsSnapshotFrom(settings: BenchSignalSettings): BackupPreferencesSnapshot =
        BackupPreferencesSnapshot(
            soundEnabled = settings.soundEnabled,
            vibrationEnabled = settings.vibrationEnabled,
            metronomeEnabled = settings.metronomeEnabled,
            signalVolume = settings.signalVolume,
            metronomeVolume = settings.metronomeVolume,
            soundPackId = settings.soundPack.id,
            metronomeTickStyleId = settings.metronomeTickStyle.id,
            themeId = settings.themeId.id,
            readerModeId = settings.readerMode.id,
            readerFontSizeId = settings.readerFontSize.id,
            readerLineSpacingId = settings.readerLineSpacing.id,
            isRealProgramEnabled = settings.isRealProgramEnabled,
            realProgramSource = settings.realProgramSource,
            duckOtherApps = settings.duckOtherApps,
            frozenDates = settings.frozenDates,
            unlockedPsychologyTilesCount = settings.unlockedPsychologyTilesCount,
            lastPsychologyUnlockDate = settings.lastPsychologyUnlockDate,
            pinnedPsychologyTileNumber = settings.pinnedPsychologyTileNumber,
            favoritePsychologyTiles = settings.favoritePsychologyTiles,
            readPsychologyTiles = settings.readPsychologyTiles,
            customExtraPresetCyclesCsv = settings.customExtraPresetCycles.entries
                .sortedBy { it.key }
                .joinToString(",") { "${it.key}:${it.value}" },
            customExtraPresetConfigsCsv = settings.customExtraPresetConfigs.entries
                .sortedBy { it.key }
                .joinToString(",") { (_, cfg) ->
                    "${cfg.slotIndex}:${cfg.contractionSec}:${cfg.relaxationSec}:${cfg.repetitions}:${cfg.setsCount}:${cfg.restBetweenSetsSec}"
                },
            completedExtraPresetIdsCycle = settings.completedExtraPresetIdsCycle,
            autoAdvancePeriodWorkouts = settings.autoAdvancePeriodWorkouts,
            autoAdvanceDelaySeconds = settings.autoAdvanceDelaySeconds,
            transitionVibrationEnabled = settings.transitionVibrationEnabled,
            preparationDurationSeconds = settings.preparationDurationSeconds,
            showCountdown = settings.showCountdown,
            keepScreenOn = settings.keepScreenOn,
            showBreathHints = settings.showBreathHints,
            showNextPhase = settings.showNextPhase,
            pocketModeEnabled = settings.pocketModeEnabled,
            soundPreparationEnabled = settings.soundPreparationEnabled,
            soundContractionEnabled = settings.soundContractionEnabled,
            soundRelaxationEnabled = settings.soundRelaxationEnabled,
            soundMidpointEnabled = settings.soundMidpointEnabled,
            soundLastRepetitionEnabled = settings.soundLastRepetitionEnabled,
            soundCompletionEnabled = settings.soundCompletionEnabled,
            vibrationMasterEnabled = settings.vibrationMasterEnabled,
            vibrationPreparationEnabled = settings.vibrationPreparationEnabled,
            vibrationContractionEnabled = settings.vibrationContractionEnabled,
            vibrationRelaxationEnabled = settings.vibrationRelaxationEnabled,
            vibrationTransitionEnabled = settings.vibrationTransitionEnabled,
            vibrationCompletionEnabled = settings.vibrationCompletionEnabled,
            vibrationProfileId = settings.vibrationProfile.id,
            vibrationCustomPulses = settings.vibrationCustomPulses,
            vibrationCustomPulseMs = settings.vibrationCustomPulseMs,
            vibrationCustomGapMs = settings.vibrationCustomGapMs,
            vibrationCustomAmplitudePercent = settings.vibrationCustomAmplitudePercent,
            presentKeys = ALL_PREF_KEYS,
        )

    private fun readOporaProgress(prefs: SharedPreferences): BackupOporaProgressSnapshot {
        val current = prefs.getString(OPORA_KEY_CURRENT, null)?.takeIf { it in validOporaIds } ?: "opora-1"
        val favorites = prefs.getStringSet(OPORA_KEY_FAVORITES, emptySet()).orEmpty()
            .filterTo(sortedSetOf()) { it in validOporaIds }
        val tried = prefs.getStringSet(OPORA_KEY_TRIED, emptySet()).orEmpty()
            .filterTo(sortedSetOf()) { it in validOporaIds }
        return BackupOporaProgressSnapshot(
            currentId = current,
            favorites = favorites.toList(),
            tried = tried.toList(),
        )
    }

    private fun readOporaNotes(prefs: SharedPreferences): Map<String, String> {
        val notes = linkedMapOf<String, String>()
        for ((key, value) in prefs.all) {
            if (!key.startsWith(OPORA_NOTE_PREFIX)) continue
            val id = key.removePrefix(OPORA_NOTE_PREFIX)
            if (id !in validOporaIds) continue
            val text = value as? String ?: continue
            if (text.isNotBlank()) notes[id] = text
        }
        return notes
    }

    private fun applyOpora(
        replaceProgress: Boolean,
        progress: BackupOporaProgressSnapshot?,
        replaceNotes: Boolean,
        notes: BackupOporaNotesSnapshot?,
    ) {
        val prefs = appContext.getSharedPreferences(OPORA_PREFS_NAME, Context.MODE_PRIVATE)
        val existingNoteKeys = prefs.all.keys.filter { it.startsWith(OPORA_NOTE_PREFIX) }
        val editor = prefs.edit()
        if (replaceProgress) {
            editor.remove(OPORA_KEY_CURRENT)
            editor.remove(OPORA_KEY_FAVORITES)
            editor.remove(OPORA_KEY_TRIED)
            if (progress != null) {
                editor.putString(OPORA_KEY_CURRENT, progress.currentId)
                editor.putStringSet(OPORA_KEY_FAVORITES, progress.favorites.toSet())
                editor.putStringSet(OPORA_KEY_TRIED, progress.tried.toSet())
            }
        }
        if (replaceNotes) {
            existingNoteKeys.forEach { editor.remove(it) }
            notes?.notes?.forEach { (id, text) -> editor.putString("$OPORA_NOTE_PREFIX$id", text) }
        }
        check(editor.commit()) { "Не удалось сохранить данные «Опоры»." }
    }

    private fun applyRemindersSnapshot(snapshot: BackupRemindersSnapshot) {
        val configs = ReminderKind.entries.associateWith { kind ->
            val c = snapshot.configs.firstOrNull { it.kindId == kind.id }
                ?: throw IllegalArgumentException("В копии отсутствует расписание напоминания.")
            ReminderConfig(
                kind = kind,
                enabled = c.enabled,
                hour = c.hour,
                minute = c.minute,
                daysMask = c.daysMask and ALL_DAYS_MASK,
                repeatMinutes = c.repeatMinutes,
            )
        }
        val state = ReminderState(
            configs = configs,
            quiet = QuietHours(
                enabled = snapshot.quiet.enabled,
                startHour = snapshot.quiet.startHour,
                startMinute = snapshot.quiet.startMinute,
                endHour = snapshot.quiet.endHour,
                endMinute = snapshot.quiet.endMinute,
            ),
            skippedDates = emptyMap(),
            lastDelivered = emptyMap(),
            events = emptyList(),
        )
        ReminderStore.save(appContext, state)
    }

    private data class ValidatedArchive(
        val manifest: BackupManifest,
        val preview: BackupPreviewInfo,
        val effectiveCategories: Set<String>,
        val dbSnapshot: BackupDatabaseSnapshot,
        val prefsSnapshot: BackupPreferencesSnapshot,
        val oporaProgress: BackupOporaProgressSnapshot?,
        val oporaNotes: BackupOporaNotesSnapshot?,
        val reminders: BackupRemindersSnapshot?,
        val bookBytes: ByteArray?,
        val workDir: File,
    )

    private suspend fun validateContainer(
        inputStream: InputStream,
        password: CharArray?,
    ): ValidatedArchive {
        val buffered = if (inputStream is BufferedInputStream) inputStream else BufferedInputStream(inputStream)
        val format = BackupCrypto.detectFormat(buffered)
        var encryptedTemp: File? = null
        val workDir = File(cacheDir, "velaris_restore_work_${UUID.randomUUID()}")
        var primaryFailure: Throwable? = null
        try {
            val zipInput: InputStream = when (format) {
                BackupContainerFormat.ZIP -> buffered
                BackupContainerFormat.ENCRYPTED -> {
                    if (password == null || password.isEmpty()) throw BackupPasswordRequiredException()
                    val temp = File(cacheDir, "velaris_decrypted_${UUID.randomUUID()}.zip")
                    encryptedTemp = temp
                    BackupCrypto.decryptToFile(buffered, temp, password)
                    temp.inputStream()
                }
                BackupContainerFormat.UNKNOWN ->
                    throw IllegalArgumentException("Файл не является резервной копией Velaris.")
            }
            val isEncrypted = format == BackupContainerFormat.ENCRYPTED
            return zipInput.use { stream ->
                extractAndValidateZip(stream, workDir, isEncrypted)
            }
        } catch (e: Exception) {
            primaryFailure = e
            if (!cleanupWorkDir(workDir)) {
                e.addSuppressed(IllegalStateException("Не удалось удалить временный каталог проверки копии."))
            }
            throw e
        } finally {
            encryptedTemp?.let { temp ->
                if (temp.exists() && !temp.delete()) {
                    val failure = IllegalStateException("Не удалось удалить временный расшифрованный файл копии.")
                    if (primaryFailure != null) primaryFailure.addSuppressed(failure) else throw failure
                }
            }
        }
    }

    private fun extractAndValidateZip(
        zipStream: InputStream,
        workDir: File,
        isEncrypted: Boolean,
    ): ValidatedArchive {
        check(workDir.isDirectory || workDir.mkdirs()) { "Не удалось создать временный каталог проверки." }
        if (workDir.usableSpace < MIN_FREE_SPACE_BYTES) {
            throw IllegalStateException("Недостаточно свободного места для проверки резервной копии.")
        }
        val extractedFiles = mutableMapOf<String, File>()
        var totalUncompressedBytes = 0L

        ZipInputStream(zipStream).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                val entryName = entry.name
                if (entryName.contains("..") || entryName.startsWith("/") || entryName.startsWith("\\")) {
                    throw SecurityException("Обнаружена недопустимая относительная ссылка в архиве: $entryName")
                }
                if (entry.isDirectory || entryName !in ALLOWED_BACKUP_ENTRY_NAMES) {
                    throw IllegalArgumentException("Архив содержит неизвестный файл: $entryName")
                }
                require(!extractedFiles.containsKey(entryName)) { "Повторяющийся файл в архиве: $entryName" }
                val destFile = File(workDir, entryName)
                if (!destFile.canonicalPath.startsWith(workDir.canonicalPath + File.separator)) {
                    throw SecurityException("Недопустимый путь распаковки файла: $entryName")
                }
                val isManifest = entryName == BackupManifest.MANIFEST_FILE_NAME
                FileOutputStream(destFile).use { fos ->
                    val buffer = ByteArray(8192)
                    var read: Int
                    var entryBytes = 0L
                    while (zip.read(buffer).also { read = it } != -1) {
                        entryBytes += read
                        totalUncompressedBytes += read
                        if (isManifest && entryBytes > MAX_MANIFEST_SIZE_BYTES) {
                            throw IllegalStateException("Размер манифеста превышает допустимый лимит.")
                        }
                        if (totalUncompressedBytes > MAX_TOTAL_UNCOMPRESSED_SIZE_BYTES) {
                            throw IllegalStateException("Размер содержимого архива превышает лимит безопасности (60 МБ).")
                        }
                        fos.write(buffer, 0, read)
                    }
                    fos.flush()
                }
                extractedFiles[entryName] = destFile
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val manifestFile = extractedFiles[BackupManifest.MANIFEST_FILE_NAME]
            ?: throw IllegalArgumentException("Архив не содержит обязательного файла манифеста (manifest.json).")
        val manifest = BackupManifest.fromJson(manifestFile.readText(Charsets.UTF_8))
        if (manifest.formatVersion !in 1..BackupManifest.CURRENT_FORMAT_VERSION) {
            throw IllegalArgumentException(
                "Неподдерживаемая версия формата резервной копии: ${manifest.formatVersion} " +
                    "(поддерживаются 1–${BackupManifest.CURRENT_FORMAT_VERSION})."
            )
        }
        require(manifest.files.keys.contains(BackupManifest.DATABASE_EXPORT_FILE_NAME)) {
            "В манифесте отсутствуют обязательные контрольные суммы"
        }
        require(manifest.files.keys.contains(BackupManifest.PREFERENCES_FILE_NAME)) {
            "В манифесте отсутствуют обязательные контрольные суммы"
        }
        if (manifest.hasBook) {
            require(manifest.files.keys.contains(BackupManifest.BOOK_SOURCE_FILE_NAME)) {
                "В манифесте отсутствуют обязательные контрольные суммы"
            }
        }
        val nonManifestExtracted = extractedFiles.keys - BackupManifest.MANIFEST_FILE_NAME
        require(nonManifestExtracted == manifest.files.keys) {
            "Список файлов архива не совпадает с манифестом"
        }
        for ((relPath, expectedSha) in manifest.files) {
            val file = extractedFiles[relPath]
                ?: throw IllegalArgumentException("В архиве отсутствует файл, указанный в манифесте: $relPath")
            val actualSha = MarkdownNovelParser.computeSha256Hex(file.readBytes())
            if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                throw IllegalStateException("Нарушена целостность файла «$relPath»: контрольная сумма SHA-256 не совпадает.")
            }
        }

        val categories = manifest.categories
        if (categories.isNotEmpty()) {
            require(categories.size == categories.toSet().size) { "Повреждён список категорий резервной копии." }
            require(categories.all { it in BackupManifest.KNOWN_CATEGORIES }) {
                "Резервная копия содержит неизвестные категории данных."
            }
            require(BackupManifest.CATEGORY_TRAINING in categories &&
                BackupManifest.CATEGORY_PREFERENCES in categories) {
                "В копии отсутствуют обязательные категории данных."
            }
            require((BackupManifest.CATEGORY_BOOK in categories) == manifest.hasBook) {
                "Метаданные книги не согласованы с категориями копии."
            }
            val oporaFilePresent = BackupManifest.OPORA_PROGRESS_FILE_NAME in manifest.files
            require(oporaFilePresent == (BackupManifest.CATEGORY_OPORA_PROGRESS in categories)) {
                "Категория прогресса «Опоры» не согласована с содержимым архива."
            }
            val notesFilePresent = BackupManifest.OPORA_NOTES_FILE_NAME in manifest.files
            require(notesFilePresent == (BackupManifest.CATEGORY_OPORA_NOTES in categories)) {
                "Категория заметок «Опоры» не согласована с содержимым архива."
            }
            val remindersFilePresent = BackupManifest.REMINDERS_FILE_NAME in manifest.files
            require(remindersFilePresent == (BackupManifest.CATEGORY_REMINDERS in categories)) {
                "Категория напоминаний не согласована с содержимым архива."
            }
            require(manifest.hasOporaProgress == (BackupManifest.CATEGORY_OPORA_PROGRESS in categories)) {
                "Метаданные прогресса «Опоры» не согласованы."
            }
            require(manifest.hasOporaNotes == (BackupManifest.CATEGORY_OPORA_NOTES in categories)) {
                "Метаданные заметок «Опоры» не согласованы."
            }
            require(manifest.hasReminderSettings == (BackupManifest.CATEGORY_REMINDERS in categories)) {
                "Метаданные напоминаний не согласованы."
            }
        } else {
            // Старый архив: новые категории отсутствуют и при восстановлении должны сохранить текущие данные.
            require(manifest.files.keys.none {
                it in setOf(
                    BackupManifest.OPORA_PROGRESS_FILE_NAME,
                    BackupManifest.OPORA_NOTES_FILE_NAME,
                    BackupManifest.REMINDERS_FILE_NAME,
                )
            }) { "Старый формат копии не может содержать новые категории." }
        }
        val effectiveCategories: Set<String> = if (categories.isNotEmpty()) {
            categories.toSet()
        } else {
            buildSet {
                add(BackupManifest.CATEGORY_TRAINING)
                add(BackupManifest.CATEGORY_PREFERENCES)
                if (manifest.hasBook) add(BackupManifest.CATEGORY_BOOK)
            }
        }

        val prefsFile = extractedFiles[BackupManifest.PREFERENCES_FILE_NAME]
            ?: throw IllegalArgumentException("Архив не содержит настроек пользователя (preferences.json).")
        val prefsSnapshot = BackupPreferencesSnapshot.fromJson(prefsFile.readText(Charsets.UTF_8))

        val dbFile = extractedFiles[BackupManifest.DATABASE_EXPORT_FILE_NAME]
            ?: throw IllegalArgumentException("Архив не содержит данных базы (database_export.json).")
        val dbSnapshot = BackupDatabaseSnapshot.fromJson(dbFile.readText(Charsets.UTF_8))
        validateDbStructure(dbSnapshot)
        require(manifest.hasBook == (dbSnapshot.novel != null)) { "Метаданные книги не согласованы" }

        var bookBytes: ByteArray? = null
        if (manifest.hasBook && dbSnapshot.novel != null) {
            val bookFile = extractedFiles[BackupManifest.BOOK_SOURCE_FILE_NAME]
                ?: throw IllegalArgumentException("В резервной копии заявлена книга, но файл book_source.md отсутствует.")
            val bytes = bookFile.readBytes()
            val sha = MarkdownNovelParser.computeSha256Hex(bytes)
            if (!sha.equals(dbSnapshot.novel.sha256Hex, ignoreCase = true)) {
                throw IllegalStateException("Контрольная сумма текста книги book_source.md не совпадает с метаданными романа.")
            }
            bookBytes = bytes
        }

        val oporaProgress = if (BackupManifest.CATEGORY_OPORA_PROGRESS in effectiveCategories) {
            val file = extractedFiles[BackupManifest.OPORA_PROGRESS_FILE_NAME]
                ?: throw IllegalArgumentException("В архиве отсутствует файл прогресса «Опоры».")
            BackupOporaProgressSnapshot.fromJson(file.readText(Charsets.UTF_8), validOporaIds)
        } else null
        val oporaNotes = if (BackupManifest.CATEGORY_OPORA_NOTES in effectiveCategories) {
            val file = extractedFiles[BackupManifest.OPORA_NOTES_FILE_NAME]
                ?: throw IllegalArgumentException("В архиве отсутствует файл заметок «Опоры».")
            BackupOporaNotesSnapshot.fromJson(file.readText(Charsets.UTF_8), validOporaIds)
        } else null
        val reminders = if (BackupManifest.CATEGORY_REMINDERS in effectiveCategories) {
            val file = extractedFiles[BackupManifest.REMINDERS_FILE_NAME]
                ?: throw IllegalArgumentException("В архиве отсутствует файл настроек напоминаний.")
            BackupRemindersSnapshot.fromJson(file.readText(Charsets.UTF_8))
        } else null

        val customProgramsCount = manifest.customProgramCount.takeIf { it > 0 }
            ?: dbSnapshot.customPrograms?.size ?: 0
        val preview = BackupPreviewInfo(
            formatVersion = manifest.formatVersion,
            appVersion = manifest.appVersion,
            createdAtEpochMs = manifest.createdAtEpochMs,
            createdAtRu = manifest.createdAtRu.ifBlank {
                SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(manifest.createdAtEpochMs))
            },
            workoutCount = manifest.workoutCount,
            hasBook = manifest.hasBook,
            bookTitle = manifest.bookTitle,
            bookFileName = manifest.bookFileName,
            chapterCount = manifest.chapterCount,
            archiveSizeBytes = 0L,
            customProgramCount = customProgramsCount,
            hasOporaProgress = BackupManifest.CATEGORY_OPORA_PROGRESS in effectiveCategories,
            hasOporaNotes = BackupManifest.CATEGORY_OPORA_NOTES in effectiveCategories,
            hasReminderSettings = BackupManifest.CATEGORY_REMINDERS in effectiveCategories,
            categories = effectiveCategories.toList(),
            isEncrypted = isEncrypted,
            isEmergency = manifest.isEmergency,
            emergencyIncomplete = manifest.emergencyIncomplete,
            emergencyWarnings = manifest.emergencyWarnings,
        )
        return ValidatedArchive(
            manifest = manifest,
            preview = preview,
            effectiveCategories = effectiveCategories,
            dbSnapshot = dbSnapshot,
            prefsSnapshot = prefsSnapshot,
            oporaProgress = oporaProgress,
            oporaNotes = oporaNotes,
            reminders = reminders,
            bookBytes = bookBytes,
            workDir = workDir,
        )
    }

    private fun validateDbStructure(snapshot: BackupDatabaseSnapshot) {
        fun <T> unique(items: List<T>, key: (T) -> Any, label: String) {
            val seen = HashSet<Any>()
            for (item in items) {
                require(seen.add(key(item))) { "Повреждённая структура копии: дублирующиеся записи ($label)." }
            }
        }
        unique(snapshot.plans, { it.id }, "планы")
        unique(snapshot.assignments, { it.id }, "назначения")
        unique(snapshot.dailyPlans, { it.id }, "дневные планы")
        unique(snapshot.slots, { it.id }, "слоты")
        unique(snapshot.runs, { it.id }, "попытки")
        unique(snapshot.completions, { it.slotId }, "завершения")
        unique(snapshot.freeTemplates, { it.slotIndex }, "шаблоны")
        snapshot.customPrograms?.let { unique(it, { p -> p.id }, "программы") }
        require(snapshot.plans.all { it.id.isNotBlank() } && snapshot.slots.all { it.id.isNotBlank() }) {
            "Повреждённая структура копии: пустые идентификаторы."
        }
    }

    private suspend fun writeJournal() {
        // Не затираем предыдущий незавершённый или не очищенный журнал.
        if (journalDir.exists()) {
            val existing = journalDir.listFiles()
            if (existing == null || existing.isNotEmpty()) {
                throw IllegalStateException(
                    "Найдена незавершённая предыдущая операция восстановления. Сначала завершите или проверьте её."
                )
            }
            check(journalDir.delete()) { "Не удалось очистить пустой каталог журнала восстановления." }
        }
        check(journalDir.mkdirs()) { "Не удалось создать журнал восстановления." }
        try {
            val settings = preferencesRepository.signalSettingsFlow.first()
            val prefsJson = prefsSnapshotFrom(settings).toJson()
            val activeNovel = dao.getActiveNovel()
            val dbSnapshot = BackupDatabaseSnapshot(
                plans = dao.getRealTrainingPlans(),
                assignments = dao.getRealPlanAssignments(),
                dailyPlans = dao.getRealDailyPlans(),
                slots = dao.getRealDailySlots(),
                runs = dao.getRealWorkoutRuns(),
                completions = dao.getRealWorkoutCompletions(),
                novel = activeNovel,
                novelChapters = activeNovel?.let { dao.getNovelChapters(it.bookId) } ?: emptyList(),
                novelBlocks = activeNovel?.let { dao.getNovelBlocksForBook(it.bookId) } ?: emptyList(),
                novelReadingProgress = activeNovel?.let { dao.getNovelReadingProgress(it.bookId) },
                freeTemplates = dao.getAllFreeTemplates(),
                customPrograms = dao.getAllCustomPrograms(),
            )
            val dbJson = dbSnapshot.toJson()
            val oldBookExisted = targetBookFile.exists()
            var oldBookSize = 0L
            var oldBookSha = ""
            if (oldBookExisted) {
                val journalBookFile = File(journalDir, JOURNAL_BOOK_FILE)
                targetBookFile.copyTo(journalBookFile, overwrite = true)
                val copiedBytes = journalBookFile.readBytes()
                oldBookSize = copiedBytes.size.toLong()
                oldBookSha = MarkdownNovelParser.computeSha256Hex(copiedBytes)
                check(oldBookSize == targetBookFile.length()) {
                    "Сохранённая копия книги в журнале не совпадает с исходным файлом."
                }
            }
            val oporaPrefs = appContext.getSharedPreferences(OPORA_PREFS_NAME, Context.MODE_PRIVATE)
            val oporaRaw = encodePreferences(oporaPrefs)
            val remindersRaw = ReminderStore.snapshotState(appContext)
            val root = JSONObject()
                .put("journalVersion", JOURNAL_VERSION)
                .put("dbSnapshot", dbJson)
                .put("dbSnapshotSha256", MarkdownNovelParser.computeSha256Hex(dbJson.toByteArray(Charsets.UTF_8)))
                .put("prefsSnapshot", prefsJson)
                .put("prefsSnapshotSha256", MarkdownNovelParser.computeSha256Hex(prefsJson.toByteArray(Charsets.UTF_8)))
                .put("oporaPrefs", oporaRaw)
                .put("oporaPrefsSha256", MarkdownNovelParser.computeSha256Hex(oporaRaw.toByteArray(Charsets.UTF_8)))
                .put("remindersState", remindersRaw)
                .put("remindersStateSha256", MarkdownNovelParser.computeSha256Hex(remindersRaw.toByteArray(Charsets.UTF_8)))
                .put("oldBookExisted", oldBookExisted)
                .put("oldBookByteSize", oldBookSize)
                .put("oldBookSha256", oldBookSha)
            val text = root.toString()
            val temp = File(journalDir, "journal.json.tmp")
            FileOutputStream(temp).use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
                out.flush()
                out.fd.sync()
            }
            check(temp.renameTo(File(journalDir, JOURNAL_FILE_NAME))) {
                "Не удалось зафиксировать журнал восстановления."
            }
            val writtenJournal = File(journalDir, JOURNAL_FILE_NAME)
            check(writtenJournal.isFile && writtenJournal.length() > 0L) {
                "Журнал восстановления записан не полностью."
            }
            if (oldBookExisted) {
                val journalBookFile = File(journalDir, JOURNAL_BOOK_FILE)
                check(journalBookFile.isFile && journalBookFile.length() == oldBookSize) {
                    "Сохранённая копия книги в журнале недоступна."
                }
            }
        } catch (e: Throwable) {
            cleanupJournalDir()
            throw e
        }
    }

    enum class JournalRecoveryStatus {
        /** Журнала нет, изменять данные не требуется. */
        NONE,
        /** Прерванное восстановление откатано. */
        RECOVERED,
        /** Восстановление уже было успешно завершено, остатки журнала очищены. */
        COMPLETED,
        /** Журнал неполный или повреждён: данные и материалы сохранены для повторной попытки. */
        REQUIRES_ATTENTION,
    }

    data class JournalRecoveryOutcome(
        val status: JournalRecoveryStatus,
        val messageRu: String? = null,
    )

    private data class ParsedJournal(
        val dbSnapshot: BackupDatabaseSnapshot,
        val prefsSnapshot: BackupPreferencesSnapshot,
        val oporaPrefsRaw: String,
        val remindersStateRaw: String,
        val oldBookExisted: Boolean,
        val oldBookByteSize: Long,
        val oldBookSha256: String,
    )

    private fun parseAndValidateJournal(root: JSONObject): ParsedJournal? = runCatching {
        require(root.optInt("journalVersion", -1) == JOURNAL_VERSION) { "Неизвестная версия журнала." }
        fun requiredString(key: String): String = root.getString(key)
        fun verifyDigest(key: String, raw: String) {
            val expected = root.getString("${key}Sha256")
            val actual = MarkdownNovelParser.computeSha256Hex(raw.toByteArray(Charsets.UTF_8))
            require(actual.equals(expected, ignoreCase = true)) { "Повреждён снимок журнала: $key" }
        }
        val dbJson = requiredString("dbSnapshot")
        verifyDigest("dbSnapshot", dbJson)
        val prefsJson = requiredString("prefsSnapshot")
        verifyDigest("prefsSnapshot", prefsJson)
        val oporaRaw = requiredString("oporaPrefs")
        verifyDigest("oporaPrefs", oporaRaw)
        val remindersRaw = requiredString("remindersState")
        verifyDigest("remindersState", remindersRaw)
        val oldBookExisted = root.getBoolean("oldBookExisted")
        val oldBookByteSize = root.getLong("oldBookByteSize")
        val oldBookSha256 = root.getString("oldBookSha256")
        val dbSnapshot = BackupDatabaseSnapshot.fromJson(dbJson)
        val prefsSnapshot = BackupPreferencesSnapshot.fromJson(prefsJson)
        JSONArray(oporaRaw)
        val remindersJson = JSONObject(remindersRaw)
        require(remindersJson.has("reminders") && remindersJson.has("quiet_enabled")) {
            "Повреждён снимок напоминаний."
        }
        if (oldBookExisted) {
            require(oldBookByteSize >= 0L && oldBookSha256.isNotBlank()) {
                "Отсутствуют сведения о сохранённой книге."
            }
        }
        ParsedJournal(
            dbSnapshot = dbSnapshot,
            prefsSnapshot = prefsSnapshot,
            oporaPrefsRaw = oporaRaw,
            remindersStateRaw = remindersRaw,
            oldBookExisted = oldBookExisted,
            oldBookByteSize = oldBookByteSize,
            oldBookSha256 = oldBookSha256,
        )
    }.getOrNull()

    private suspend fun recoverJournalLocked(): JournalRecoveryOutcome {
        val hasMain = dirHasEntries(journalDir)
        val hasArchived = archivedJournalEntries().isNotEmpty()
        if (!hasMain && !hasArchived) {
            if (journalDir.exists()) cleanupCurrentJournalDir()
            if (previousJournalDir.exists()) cleanupPreviousJournalDir()
            return JournalRecoveryOutcome(JournalRecoveryStatus.NONE)
        }
        if (!hasMain && hasArchived) {
            // Процесс был прерван между сохранением предыдущего журнала и записью нового.
            return if (promoteLatestArchivedJournal()) {
                JournalRecoveryOutcome(
                    JournalRecoveryStatus.REQUIRES_ATTENTION,
                    "Предыдущий аварийный журнал восстановления сохранён: подготовка нового восстановления была прервана. " +
                        "Повторите восстановление, выберите другую копию или выполните полный сброс."
                )
            } else {
                JournalRecoveryOutcome(
                    JournalRecoveryStatus.REQUIRES_ATTENTION,
                    "Предыдущий журнал восстановления сохранён, но его не удалось вернуть в работу. Повторите попытку."
                )
            }
        }
        val completedMarker = File(journalDir, JOURNAL_COMPLETED_MARKER)
        val journalFile = File(journalDir, JOURNAL_FILE_NAME)
        if (completedMarker.exists()) {
            val markerValue = runCatching { completedMarker.readText(Charsets.US_ASCII) }
                .getOrNull()
            if (markerValue != MARKER_COMPLETED && markerValue != MARKER_ROLLED_BACK) {
                return JournalRecoveryOutcome(
                    JournalRecoveryStatus.REQUIRES_ATTENTION,
                    "Статус восстановления прочитать не удалось. Журналы сохранены. Повторите попытку или выберите другую копию."
                )
            }
            if (markerValue == MARKER_ROLLED_BACK && hasArchived) {
                // Новое восстановление было отменено откатом; основная часть журнала уже не нужна,
                // предыдущий аварийный журнал возвращается в работу.
                if (!cleanupCurrentJournalDir()) {
                    return JournalRecoveryOutcome(
                        JournalRecoveryStatus.REQUIRES_ATTENTION,
                        "Не удалось очистить журнал отменённого восстановления. Повторите попытку."
                    )
                }
                return if (promoteLatestArchivedJournal()) {
                    JournalRecoveryOutcome(
                        JournalRecoveryStatus.REQUIRES_ATTENTION,
                        "Новое восстановление было прервано и отменено; данные возвращены к состоянию до попытки. " +
                            "Сохранён предыдущий аварийный журнал — повторите восстановление, выберите другую копию или выполните полный сброс."
                    )
                } else {
                    JournalRecoveryOutcome(
                        JournalRecoveryStatus.REQUIRES_ATTENTION,
                        "Новое восстановление отменено, но предыдущий журнал не удалось вернуть в работу. Повторите попытку."
                    )
                }
            }
            // Успешное восстановление уже зафиксировано маркером: старый журнал нельзя применять поверх него.
            val cleaned = cleanupJournalDir()
            return if (cleaned) {
                JournalRecoveryOutcome(JournalRecoveryStatus.COMPLETED)
            } else {
                JournalRecoveryOutcome(
                    JournalRecoveryStatus.REQUIRES_ATTENTION,
                    "Предыдущее восстановление завершено, но не удалось очистить временные файлы журнала. Повторите попытку."
                )
            }
        }
        if (!journalFile.isFile) {
            if (hasArchived) {
                if (!cleanupCurrentJournalDir()) {
                    return JournalRecoveryOutcome(
                        JournalRecoveryStatus.REQUIRES_ATTENTION,
                        "Не удалось очистить неполный журнал нового восстановления. Повторите попытку."
                    )
                }
                return if (promoteLatestArchivedJournal()) {
                    JournalRecoveryOutcome(
                        JournalRecoveryStatus.REQUIRES_ATTENTION,
                        "Подготовка нового восстановления была прервана; предыдущий аварийный журнал сохранён. " +
                            "Повторите восстановление, выберите другую копию или выполните полный сброс."
                    )
                } else {
                    JournalRecoveryOutcome(
                        JournalRecoveryStatus.REQUIRES_ATTENTION,
                        "Предыдущий журнал восстановления сохранён, но его не удалось вернуть в работу. Повторите попытку."
                    )
                }
            }
            // Журнал ещё не был зафиксирован: пользовательские данные не изменялись.
            return if (cleanupJournalDir()) {
                JournalRecoveryOutcome(JournalRecoveryStatus.NONE)
            } else {
                JournalRecoveryOutcome(
                    JournalRecoveryStatus.REQUIRES_ATTENTION,
                    "Не удалось очистить неполный журнал восстановления. Повторите попытку."
                )
            }
        }
        val root = try {
            JSONObject(journalFile.readText(Charsets.UTF_8))
        } catch (e: Exception) {
            return JournalRecoveryOutcome(
                JournalRecoveryStatus.REQUIRES_ATTENTION,
                "Журнал восстановления повреждён. Текущие данные и файл книги сохранены без изменений; повторите восстановление или проверьте резервную копию."
            )
        }
        val parsed = parseAndValidateJournal(root)
            ?: return JournalRecoveryOutcome(
                JournalRecoveryStatus.REQUIRES_ATTENTION,
                "Журнал восстановления неполный или повреждён. Текущие данные и материалы сохранены без изменений для повторного восстановления."
            )
        val journalBookFile = File(journalDir, JOURNAL_BOOK_FILE)
        if (parsed.oldBookExisted) {
            if (!journalBookFile.isFile) {
                // Не удаляем существующий файл книги при отсутствии обязательного файла отката.
                return JournalRecoveryOutcome(
                    JournalRecoveryStatus.REQUIRES_ATTENTION,
                    "В журнале отсутствует сохранённая копия книги. Текущие данные и файл книги сохранены без изменений."
                )
            }
            val bookIntegrityOk = runCatching {
                val bytes = journalBookFile.readBytes()
                bytes.size.toLong() == parsed.oldBookByteSize &&
                    MarkdownNovelParser.computeSha256Hex(bytes).equals(parsed.oldBookSha256, ignoreCase = true)
            }.getOrDefault(false)
            if (!bookIntegrityOk) {
                return JournalRecoveryOutcome(
                    JournalRecoveryStatus.REQUIRES_ATTENTION,
                    "Сохранённая копия книги в журнале повреждена. Текущие данные и файл книги сохранены без изменений."
                )
            }
        }
        try {
            val currentSettings = preferencesRepository.signalSettingsFlow.first()
            val oldNovel = parsed.dbSnapshot.novel?.copy(
                internalFilePath = targetBookFile.absolutePath,
                byteSize = if (parsed.oldBookExisted) {
                    parsed.oldBookByteSize.toInt()
                } else parsed.dbSnapshot.novel.byteSize,
            )
            beforeRollbackHookForTests?.invoke()
            dao.restoreUserDataAtomically(
                plans = parsed.dbSnapshot.plans,
                assignments = parsed.dbSnapshot.assignments,
                dailyPlans = parsed.dbSnapshot.dailyPlans,
                slots = parsed.dbSnapshot.slots,
                runs = parsed.dbSnapshot.runs,
                completions = parsed.dbSnapshot.completions,
                novel = oldNovel,
                chapters = parsed.dbSnapshot.novelChapters,
                blocks = parsed.dbSnapshot.novelBlocks,
                progress = parsed.dbSnapshot.novelReadingProgress,
                freeTemplates = parsed.dbSnapshot.freeTemplates,
                customPrograms = parsed.dbSnapshot.customPrograms ?: emptyList(),
                beforeCommit = {
                    preferencesRepository.updateSettings(parsed.prefsSnapshot.applyTo(currentSettings))
                    val oporaPrefs = appContext.getSharedPreferences(OPORA_PREFS_NAME, Context.MODE_PRIVATE)
                    restorePreferences(oporaPrefs, parsed.oporaPrefsRaw)
                    ReminderStore.restoreSnapshot(appContext, parsed.remindersStateRaw)
                    if (parsed.oldBookExisted) {
                        check(targetBooksDir.isDirectory || targetBooksDir.mkdirs()) {
                            "Не удалось открыть каталог книги при откате"
                        }
                        val restoredBookBytes = journalBookFile.readBytes()
                        targetBookFile.writeBytes(restoredBookBytes)
                        check(targetBookFile.length() == parsed.oldBookByteSize &&
                            MarkdownNovelParser.computeSha256Hex(targetBookFile.readBytes())
                                .equals(parsed.oldBookSha256, ignoreCase = true)
                        ) { "Не удалось проверить сохранённую книгу после отката." }
                    } else if (targetBookFile.exists()) {
                        check(targetBookFile.delete()) { "Не удалось восстановить отсутствие файла книги при откате" }
                        check(!targetBookFile.exists()) { "Файл книги не удалён при откате." }
                    }
                },
            )
            runCatching { ReminderScheduler.rescheduleAll(appContext) }
            val hasArchivedNow = archivedJournalEntries().isNotEmpty()
            if (hasArchivedNow) {
                // Сначала фиксируем отмену нового восстановления, затем возвращаем предыдущий
                // аварийный журнал: повторное прерывание процесса не приведёт к повторному откату.
                markJournalRolledBack()
                if (!cleanupCurrentJournalDir()) {
                    return JournalRecoveryOutcome(
                        JournalRecoveryStatus.REQUIRES_ATTENTION,
                        "Данные возвращены к состоянию до попытки, но журнал отменённого восстановления не удалён. Повторите попытку."
                    )
                }
                return if (promoteLatestArchivedJournal()) {
                    JournalRecoveryOutcome(
                        JournalRecoveryStatus.REQUIRES_ATTENTION,
                        "Новое восстановление было прервано и отменено; данные возвращены к состоянию до попытки. " +
                            "Сохранён предыдущий аварийный журнал — повторите восстановление, выберите другую копию или выполните полный сброс."
                    )
                } else {
                    JournalRecoveryOutcome(
                        JournalRecoveryStatus.REQUIRES_ATTENTION,
                        "Данные возвращены к состоянию до попытки, но предыдущий журнал не удалось вернуть в работу. Повторите попытку."
                    )
                }
            }
            // Сначала фиксируем завершение отката, затем очищаем файлы: сбой очистки не должен
            // приводить к повторному откату уже согласованных данных.
            markJournalCompleted()
            val cleaned = cleanupJournalDir()
            return JournalRecoveryOutcome(
                JournalRecoveryStatus.RECOVERED,
                if (cleaned) null else "Данные восстановлены; временные файлы журнала будут очищены при следующей проверке.",
            )
        } catch (e: Error) {
            throw e
        } catch (e: Exception) {
            return JournalRecoveryOutcome(
                JournalRecoveryStatus.REQUIRES_ATTENTION,
                "Не удалось завершить аварийное восстановление: ${e.message ?: "неизвестный сбой"}. Данные и журнал сохранены для повторной попытки."
            )
        }
    }

    private fun markJournalCompleted() = writeJournalMarker(MARKER_COMPLETED)

    private fun markJournalRolledBack() = writeJournalMarker(MARKER_ROLLED_BACK)

    private fun writeJournalMarker(value: String) {
        check(journalDir.isDirectory || journalDir.mkdirs()) { "Не удалось открыть журнал восстановления." }
        val marker = File(journalDir, JOURNAL_COMPLETED_MARKER)
        val temp = File(journalDir, "$JOURNAL_COMPLETED_MARKER.tmp")
        FileOutputStream(temp).use { out ->
            out.write(value.toByteArray(Charsets.US_ASCII))
            out.flush()
            out.fd.sync()
        }
        check(temp.renameTo(marker)) { "Не удалось зафиксировать завершение восстановления." }
        check(marker.isFile) { "Не удалось зафиксировать завершение восстановления." }
    }

    private fun cleanupJournalDir(): Boolean {
        if (!journalDir.exists()) return cleanupPreviousJournalDir()
        val marker = File(journalDir, JOURNAL_COMPLETED_MARKER)
        val journal = File(journalDir, JOURNAL_FILE_NAME)
        val entries = journalDir.listFiles() ?: return false
        var ok = true
        // Сначала удаляем книгу, временные файлы и journal.json, оставляя маркер завершения
        // до удаления сохранённого предыдущего журнала: сбой очистки не должен позволить
        // применить старый журнал поверх успешно восстановленных данных.
        val ordered = entries.filter { it != marker }.sortedBy { file ->
            when {
                file == journal -> 2
                file.isDirectory -> 0
                else -> 1
            }
        }
        for (file in ordered) {
            if (file.isDirectory) {
                if (!cleanupWorkDir(file)) ok = false
            } else if (file.exists() && !deleteFileChecked(file)) {
                ok = false
            }
        }
        if (!ok) return false
        if (!cleanupPreviousJournalDir()) return false
        if (marker.exists() && !deleteFileChecked(marker)) return false
        if (journalDir.exists() && !deleteFileChecked(journalDir)) return false
        return !journalDir.exists()
    }

    private fun encodePreferences(prefs: SharedPreferences): String {
        val arr = JSONArray()
        for ((key, value) in prefs.all) {
            val obj = JSONObject().put("key", key)
            when (value) {
                is String -> obj.put("type", "string").put("value", value)
                is Set<*> -> obj.put("type", "string_set").put(
                    "value",
                    JSONArray(value.map { it?.toString().orEmpty() }.sorted()),
                )
                is Boolean -> obj.put("type", "boolean").put("value", value)
                is Int -> obj.put("type", "int").put("value", value)
                is Long -> obj.put("type", "long").put("value", value)
                is Float -> obj.put("type", "float").put("value", value.toDouble())
                else -> obj.put("type", "string").put("value", value?.toString().orEmpty())
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun restorePreferences(prefs: SharedPreferences, raw: String) {
        val arr = JSONArray(raw)
        val editor = prefs.edit().clear()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val key = obj.getString("key")
            when (obj.getString("type")) {
                "string" -> editor.putString(key, obj.getString("value"))
                "string_set" -> {
                    val set = JSONArray(obj.getString("value")).let { values ->
                        (0 until values.length()).map { values.getString(it) }.toSet()
                    }
                    editor.putStringSet(key, set)
                }
                "boolean" -> editor.putBoolean(key, obj.getBoolean("value"))
                "int" -> editor.putInt(key, obj.getInt("value"))
                "long" -> editor.putLong(key, obj.getLong("value"))
                "float" -> editor.putFloat(key, obj.getDouble("value").toFloat())
            }
        }
        check(editor.commit()) { "Не удалось восстановить локальные настройки при откате." }
    }

    private fun cleanupWorkDir(dir: File): Boolean {
        if (!dir.exists()) return true
        val children = dir.listFiles()
        if (children == null) return false
        var ok = true
        for (file in children) {
            if (file.isDirectory) {
                if (!cleanupWorkDir(file)) ok = false
            } else if (file.exists() && !deleteFileChecked(file)) {
                ok = false
            }
        }
        if (dir.exists() && !deleteFileChecked(dir)) ok = false
        if (dir.exists()) ok = false
        return ok
    }

    private fun deleteFileChecked(file: File): Boolean {
        if (!file.exists()) return true
        val hook = deleteFileHookForTests
        if (hook != null && !hook(file)) return false
        val deleted = file.delete()
        return deleted && !file.exists()
    }

    private suspend fun <T> serialized(block: suspend () -> T): T = withContext(Dispatchers.IO) {
        operationMutex.withLock { block() }
    }

    companion object {
        private val operationMutex = Mutex()
        const val APP_VERSION = "0.5.0-v1.2"
        const val APP_VERSION_CODE = 5

        const val MAX_MANIFEST_SIZE_BYTES = 64 * 1024L
        const val MAX_TOTAL_UNCOMPRESSED_SIZE_BYTES = 60 * 1024 * 1024L // 60 МБ
        const val MIN_FREE_SPACE_BYTES = 2L * 1024L * 1024L // минимальный запас 2 МБ

        private const val OPORA_PREFS_NAME = "opora_week"
        private const val OPORA_NOTE_PREFIX = "note_"
        private const val OPORA_KEY_CURRENT = "current"
        private const val OPORA_KEY_FAVORITES = "favorites"
        private const val OPORA_KEY_TRIED = "tried"

        private const val JOURNAL_VERSION = 2
        private const val JOURNAL_FILE_NAME = "journal.json"
        private const val JOURNAL_BOOK_FILE = "book_source.bin"
        private const val JOURNAL_COMPLETED_MARKER = "restore_completed.marker"
        private const val MARKER_COMPLETED = "completed"
        private const val MARKER_ROLLED_BACK = "rolled_back"

        val ALLOWED_BACKUP_ENTRY_NAMES = setOf(
            BackupManifest.MANIFEST_FILE_NAME,
            BackupManifest.DATABASE_EXPORT_FILE_NAME,
            BackupManifest.PREFERENCES_FILE_NAME,
            BackupManifest.BOOK_SOURCE_FILE_NAME,
            BackupManifest.CHANTAL_FILE_NAME,
            BackupManifest.OPORA_PROGRESS_FILE_NAME,
            BackupManifest.OPORA_NOTES_FILE_NAME,
            BackupManifest.REMINDERS_FILE_NAME,
        )

        internal val ALL_PREF_KEYS = setOf(
            "soundEnabled", "vibrationEnabled", "metronomeEnabled", "signalVolume", "metronomeVolume",
            "soundPackId", "metronomeTickStyleId", "themeId", "readerModeId", "readerFontSizeId",
            "readerLineSpacingId", "isRealProgramEnabled", "realProgramSource", "duckOtherApps",
            "frozenDates", "unlockedPsychologyTilesCount", "lastPsychologyUnlockDate",
            "pinnedPsychologyTileNumber", "favoritePsychologyTiles", "readPsychologyTiles",
            "customExtraPresetCyclesCsv", "customExtraPresetConfigsCsv", "completedExtraPresetIdsCsv",
            "autoAdvancePeriodWorkouts", "autoAdvanceDelaySeconds", "transitionVibrationEnabled",
            "preparationDurationSeconds", "showCountdown", "keepScreenOn", "showBreathHints",
            "showNextPhase", "pocketModeEnabled", "soundPreparationEnabled", "soundContractionEnabled",
            "soundRelaxationEnabled", "soundMidpointEnabled", "soundLastRepetitionEnabled",
            "soundCompletionEnabled", "vibrationMasterEnabled", "vibrationPreparationEnabled",
            "vibrationContractionEnabled", "vibrationRelaxationEnabled", "vibrationTransitionEnabled",
            "vibrationCompletionEnabled", "vibrationProfileId", "vibrationCustomPulses",
            "vibrationCustomPulseMs", "vibrationCustomGapMs", "vibrationCustomAmplitudePercent",
        )
    }
}
