package com.example.data

import com.example.domain.MetronomeTickStyle
import com.example.domain.ReaderFontSize
import com.example.domain.ReaderLineSpacing
import com.example.domain.ReaderMode
import com.example.domain.SoundPack
import com.example.domain.VibrationProfile
import com.example.ui.theme.VelarisThemeId
import org.json.JSONArray
import org.json.JSONObject

/**
 * Метаданные резервной копии Velaris (Архитектура v1.2, п. 1–2).
 * Хранится в файле `manifest.json` внутри архива резервной копии.
 */
data class BackupManifest(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val appVersion: String,
    val appVersionCode: Int,
    val schemaVersion: Int,
    val createdAtEpochMs: Long,
    val createdAtRu: String,
    val workoutCount: Int,
    val hasBook: Boolean,
    val bookTitle: String?,
    val bookFileName: String?,
    val chapterCount: Int,
    val actCount: Int,
    val files: Map<String, String>, // relative path inside zip -> sha256 hex
    val customProgramCount: Int = 0,
    val hasOporaProgress: Boolean = false,
    val hasOporaNotes: Boolean = false,
    val hasReminderSettings: Boolean = false,
    val categories: List<String> = emptyList(),
    val isEmergency: Boolean = false,
    val emergencyIncomplete: Boolean = false,
    val emergencyWarnings: List<String> = emptyList(),
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 3
        const val MANIFEST_FILE_NAME = "manifest.json"
        const val DATABASE_EXPORT_FILE_NAME = "database_export.json"
        const val PREFERENCES_FILE_NAME = "preferences.json"
        const val BOOK_SOURCE_FILE_NAME = "book_source.md"
        const val CHANTAL_FILE_NAME = "chantal_progress.json"
        const val OPORA_PROGRESS_FILE_NAME = "opora_progress.json"
        const val OPORA_NOTES_FILE_NAME = "opora_notes.json"
        const val REMINDERS_FILE_NAME = "reminders.json"

        const val CATEGORY_TRAINING = "training"
        const val CATEGORY_PREFERENCES = "preferences"
        const val CATEGORY_BOOK = "book"
        const val CATEGORY_OPORA_PROGRESS = "opora_progress"
        const val CATEGORY_OPORA_NOTES = "opora_notes"
        const val CATEGORY_REMINDERS = "reminders"
        val KNOWN_CATEGORIES = setOf(
            CATEGORY_TRAINING,
            CATEGORY_PREFERENCES,
            CATEGORY_BOOK,
            CATEGORY_OPORA_PROGRESS,
            CATEGORY_OPORA_NOTES,
            CATEGORY_REMINDERS,
        )

        fun fromJson(jsonStr: String): BackupManifest {
            val root = JSONObject(jsonStr)
            val filesObj = root.optJSONObject("files") ?: JSONObject()
            val filesMap = mutableMapOf<String, String>()
            val keys = filesObj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                filesMap[key] = filesObj.getString(key)
            }
            val categories = root.optJSONArray("categories")?.let { array ->
                (0 until array.length()).map { array.getString(it) }
            } ?: emptyList()
            val emergencyWarnings = root.optJSONArray("emergencyWarnings")?.let { array ->
                (0 until array.length()).map { array.getString(it) }
            } ?: emptyList()
            return BackupManifest(
                formatVersion = root.getInt("formatVersion"),
                appVersion = root.optString("appVersion", "0.5.0-v1.2"),
                appVersionCode = root.optInt("appVersionCode", 5),
                schemaVersion = root.optInt("schemaVersion", 3),
                createdAtEpochMs = root.optLong("createdAtEpochMs", 0L),
                createdAtRu = root.optString("createdAtRu", ""),
                workoutCount = root.optInt("workoutCount", 0),
                hasBook = root.optBoolean("hasBook", false),
                bookTitle = if (root.has("bookTitle") && !root.isNull("bookTitle")) root.getString("bookTitle") else null,
                bookFileName = if (root.has("bookFileName") && !root.isNull("bookFileName")) root.getString("bookFileName") else null,
                chapterCount = root.optInt("chapterCount", 0),
                actCount = root.optInt("actCount", 0),
                files = filesMap,
                customProgramCount = root.optInt("customProgramCount", 0),
                hasOporaProgress = root.optBoolean("hasOporaProgress", false),
                hasOporaNotes = root.optBoolean("hasOporaNotes", false),
                hasReminderSettings = root.optBoolean("hasReminderSettings", false),
                categories = categories,
                isEmergency = root.optBoolean("isEmergency", false),
                emergencyIncomplete = root.optBoolean("emergencyIncomplete", false),
                emergencyWarnings = emergencyWarnings,
            )
        }
    }

    fun toJson(): String {
        val root = JSONObject()
        root.put("formatVersion", formatVersion)
        root.put("appVersion", appVersion)
        root.put("appVersionCode", appVersionCode)
        root.put("schemaVersion", schemaVersion)
        root.put("createdAtEpochMs", createdAtEpochMs)
        root.put("createdAtRu", createdAtRu)
        root.put("workoutCount", workoutCount)
        root.put("hasBook", hasBook)
        if (bookTitle != null) root.put("bookTitle", bookTitle)
        if (bookFileName != null) root.put("bookFileName", bookFileName)
        root.put("chapterCount", chapterCount)
        root.put("actCount", actCount)
        root.put("customProgramCount", customProgramCount)
        root.put("hasOporaProgress", hasOporaProgress)
        root.put("hasOporaNotes", hasOporaNotes)
        root.put("hasReminderSettings", hasReminderSettings)
        root.put("categories", JSONArray(categories))
        if (isEmergency) root.put("isEmergency", true)
        if (emergencyIncomplete) root.put("emergencyIncomplete", true)
        if (emergencyWarnings.isNotEmpty()) root.put("emergencyWarnings", JSONArray(emergencyWarnings))

        val filesObj = JSONObject()
        for ((k, v) in files) {
            filesObj.put(k, v)
        }
        root.put("files", filesObj)
        return root.toString(2)
    }
}

/**
 * Информация о содержимом архива перед подтверждением восстановления (v1.2 п. 2).
 */
data class BackupPreviewInfo(
    val formatVersion: Int,
    val appVersion: String,
    val createdAtEpochMs: Long,
    val createdAtRu: String,
    val workoutCount: Int,
    val hasBook: Boolean,
    val bookTitle: String?,
    val bookFileName: String?,
    val chapterCount: Int,
    val archiveSizeBytes: Long,
    val customProgramCount: Int = 0,
    val hasOporaProgress: Boolean = false,
    val hasOporaNotes: Boolean = false,
    val hasReminderSettings: Boolean = false,
    val categories: List<String> = emptyList(),
    val isEncrypted: Boolean = false,
    val isEmergency: Boolean = false,
    val emergencyIncomplete: Boolean = false,
    val emergencyWarnings: List<String> = emptyList(),
)

/**
 * Снимок реальных тренировочных данных и романа для сериализации в JSON.
 * Демонстрационные данные (`isDemo == true`) строго исключены.
 */
data class BackupDatabaseSnapshot(
    val plans: List<TrainingPlanEntity> = emptyList(),
    val assignments: List<PlanAssignmentEntity> = emptyList(),
    val dailyPlans: List<DailyPlanEntity> = emptyList(),
    val slots: List<DailySlotEntity> = emptyList(),
    val runs: List<WorkoutRunEntity> = emptyList(),
    val completions: List<WorkoutCompletionEntity> = emptyList(),
    val novel: ImportedNovelEntity? = null,
    val novelChapters: List<NovelChapterEntity> = emptyList(),
    val novelBlocks: List<NovelBlockEntity> = emptyList(),
    val novelReadingProgress: NovelReadingProgressEntity? = null,
    val freeTemplates: List<FreeIntervalTemplateEntity> = emptyList(),
    val customPrograms: List<CustomProgramEntity>? = null
) {
    fun toJson(): String {
        val root = JSONObject()

        val plansArr = JSONArray()
        plans.forEach { p ->
            plansArr.put(JSONObject().apply {
                put("id", p.id)
                put("version", p.version)
                put("titleRu", p.titleRu)
                put("source", p.source)
                put("effectiveFromDate", p.effectiveFromDate)
                put("isDemo", p.isDemo)
            })
        }
        root.put("plans", plansArr)

        val assignArr = JSONArray()
        assignments.forEach { a ->
            assignArr.put(JSONObject().apply {
                put("id", a.id)
                put("planId", a.planId)
                put("planVersion", a.planVersion)
                put("groupCode", a.groupCode)
                put("sortOrder", a.sortOrder)
                put("titleRu", a.titleRu)
                put("contractionMs", a.contractionMs)
                put("relaxationMs", a.relaxationMs)
                put("repetitions", a.repetitions)
                put("isDemo", a.isDemo)
                put("setsCount", a.setsCount)
                put("restBetweenSetsMs", a.restBetweenSetsMs)
            })
        }
        root.put("assignments", assignArr)

        val dailyPlansArr = JSONArray()
        dailyPlans.forEach { dp ->
            dailyPlansArr.put(JSONObject().apply {
                put("id", dp.id)
                put("localDate", dp.localDate)
                put("planId", dp.planId)
                put("planVersion", dp.planVersion)
                put("isDemo", dp.isDemo)
            })
        }
        root.put("dailyPlans", dailyPlansArr)

        val slotsArr = JSONArray()
        slots.forEach { s ->
            slotsArr.put(JSONObject().apply {
                put("id", s.id)
                put("dailyPlanId", s.dailyPlanId)
                put("localDate", s.localDate)
                put("assignmentId", s.assignmentId)
                put("groupCode", s.groupCode)
                put("sortOrder", s.sortOrder)
                put("titleRu", s.titleRu)
                put("contractionMs", s.contractionMs)
                put("relaxationMs", s.relaxationMs)
                put("repetitions", s.repetitions)
                put("isLastInGroup", s.isLastInGroup)
                put("isDemo", s.isDemo)
                put("setsCount", s.setsCount)
                put("restBetweenSetsMs", s.restBetweenSetsMs)
            })
        }
        root.put("slots", slotsArr)

        val runsArr = JSONArray()
        runs.forEach { r ->
            runsArr.put(JSONObject().apply {
                put("id", r.id)
                put("slotId", r.slotId)
                put("status", r.status)
                put("startedAtEpochMs", r.startedAtEpochMs)
                put("startDate", r.startDate)
                put("zoneId", r.zoneId)
                put("planVersion", r.planVersion)
                put("titleRu", r.titleRu)
                put("groupCode", r.groupCode)
                put("contractionMs", r.contractionMs)
                put("relaxationMs", r.relaxationMs)
                put("repetitions", r.repetitions)
                put("isLastInGroup", r.isLastInGroup)
                put("soundPackIdSnapshot", r.soundPackIdSnapshot)
                put("metronomeStyleIdSnapshot", r.metronomeStyleIdSnapshot)
                put("confirmedActiveMs", r.confirmedActiveMs)
                put("currentRepetition", r.currentRepetition)
                put("currentPhase", r.currentPhase)
                put("phaseRemainingMs", r.phaseRemainingMs)
                put("checkpointWallEpochMs", r.checkpointWallEpochMs)
                put("bootSessionId", r.bootSessionId)
                if (r.interruptionReason != null) put("interruptionReason", r.interruptionReason)
                put("isDemo", r.isDemo)
                put("isFreeMode", r.isFreeMode)
                put("setsCount", r.setsCount)
                put("restBetweenSetsMs", r.restBetweenSetsMs)
                put("currentSet", r.currentSet)
                put("isInterSetRest", r.isInterSetRest)
                put("customBlocksJson", r.customBlocksJson)
                put("customStepIndex", r.customStepIndex)
            })
        }
        root.put("runs", runsArr)

        val completionsArr = JSONArray()
        completions.forEach { c ->
            completionsArr.put(JSONObject().apply {
                put("runId", c.runId)
                put("slotId", c.slotId)
                put("localDate", c.localDate)
                put("completedAtEpochMs", c.completedAtEpochMs)
                if (c.optionalDifficulty != null) put("optionalDifficulty", c.optionalDifficulty)
                put("isDemo", c.isDemo)
                put("isFreeMode", c.isFreeMode)
            })
        }
        root.put("completions", completionsArr)

        if (novel != null) {
            val novelObj = JSONObject().apply {
                put("slotKey", novel.slotKey)
                put("bookId", novel.bookId)
                put("fileName", novel.fileName)
                if (novel.explicitTitle != null) put("explicitTitle", novel.explicitTitle)
                put("displayTitle", novel.displayTitle)
                put("sha256Hex", novel.sha256Hex)
                put("byteSize", novel.byteSize)
                put("internalFilePath", novel.internalFilePath)
                put("actHeadingLevel", novel.actHeadingLevel)
                put("chapterHeadingLevel", novel.chapterHeadingLevel)
                put("actCount", novel.actCount)
                put("chapterCount", novel.chapterCount)
                put("totalBlockCount", novel.totalBlockCount)
                put("importedAtEpochMs", novel.importedAtEpochMs)
            }
            root.put("novel", novelObj)

            val chaptersArr = JSONArray()
            novelChapters.forEach { ch ->
                chaptersArr.put(JSONObject().apply {
                    put("chapterId", ch.chapterId)
                    put("bookId", ch.bookId)
                    put("chapterNumber", ch.chapterNumber)
                    put("actId", ch.actId)
                    put("actNumber", ch.actNumber)
                    put("actTitle", ch.actTitle)
                    put("title", ch.title)
                    put("blockCount", ch.blockCount)
                    put("stepCount", ch.stepCount)
                })
            }
            root.put("novelChapters", chaptersArr)

            val blocksArr = JSONArray()
            novelBlocks.forEach { b ->
                blocksArr.put(JSONObject().apply {
                    put("blockId", b.blockId)
                    put("bookId", b.bookId)
                    put("chapterId", b.chapterId)
                    put("orderInChapter", b.orderInChapter)
                    put("globalOrder", b.globalOrder)
                    put("stepIndex", b.stepIndex)
                    put("stepId", b.stepId)
                    put("blockType", b.blockType)
                    put("subheadingLevel", b.subheadingLevel)
                    put("plainText", b.plainText)
                    put("inlineSpansEncoded", b.inlineSpansEncoded)
                })
            }
            root.put("novelBlocks", blocksArr)

            if (novelReadingProgress != null) {
                val progressObj = JSONObject().apply {
                    put("bookId", novelReadingProgress.bookId)
                    put("currentActId", novelReadingProgress.currentActId)
                    put("currentChapterId", novelReadingProgress.currentChapterId)
                    put("currentBlockId", novelReadingProgress.currentBlockId)
                    put("currentStepIndex", novelReadingProgress.currentStepIndex)
                    put("readerModeId", novelReadingProgress.readerModeId)
                    put("isCompleted", novelReadingProgress.isCompleted)
                    put("updatedAtEpochMs", novelReadingProgress.updatedAtEpochMs)
                }
                root.put("novelReadingProgress", progressObj)
            }
        }

        val ftArr = JSONArray()
        freeTemplates.forEach { t ->
            ftArr.put(JSONObject().apply {
                put("slotIndex", t.slotIndex)
                put("name", t.name)
                put("targetDurationMinutes", t.targetDurationMinutes)
                put("targetDurationSeconds", t.targetDurationSeconds)
                put("contractionSec", t.contractionSec)
                put("relaxationSec", t.relaxationSec)
                put("isConfigured", t.isConfigured)
                put("updatedAtEpochMs", t.updatedAtEpochMs)
            })
        }
        root.put("freeTemplates", ftArr)
        customPrograms?.let { programs ->
            root.put("customPrograms", JSONArray().apply {
                programs.forEach { p -> put(JSONObject().apply {
                    put("id", p.id)
                    put("title", p.title)
                    put("description", p.description)
                    put("sortOrder", p.sortOrder)
                    put("blocksJson", p.blocksJson)
                    put("createdAtEpochMs", p.createdAtEpochMs)
                    put("updatedAtEpochMs", p.updatedAtEpochMs)
                }) }
            })
        }

        return root.toString()
    }

    companion object {
        fun fromJson(jsonStr: String): BackupDatabaseSnapshot {
            val root = JSONObject(jsonStr)

            val plans = mutableListOf<TrainingPlanEntity>()
            val plansArr = root.optJSONArray("plans") ?: JSONArray()
            for (i in 0 until plansArr.length()) {
                val obj = plansArr.getJSONObject(i)
                plans.add(
                    TrainingPlanEntity(
                        id = obj.getString("id"),
                        version = obj.getInt("version"),
                        titleRu = obj.getString("titleRu"),
                        source = obj.getString("source"),
                        effectiveFromDate = obj.getString("effectiveFromDate"),
                        isDemo = obj.optBoolean("isDemo", false)
                    )
                )
            }

            val assignments = mutableListOf<PlanAssignmentEntity>()
            val assignArr = root.optJSONArray("assignments") ?: JSONArray()
            for (i in 0 until assignArr.length()) {
                val obj = assignArr.getJSONObject(i)
                assignments.add(
                    PlanAssignmentEntity(
                        id = obj.getString("id"),
                        planId = obj.getString("planId"),
                        planVersion = obj.getInt("planVersion"),
                        groupCode = obj.getString("groupCode"),
                        sortOrder = obj.getInt("sortOrder"),
                        titleRu = obj.getString("titleRu"),
                        contractionMs = obj.getLong("contractionMs"),
                        relaxationMs = obj.getLong("relaxationMs"),
                        repetitions = obj.getInt("repetitions"),
                        isDemo = obj.optBoolean("isDemo", false),
                        setsCount = obj.optInt("setsCount", 1).coerceIn(1, 20),
                        restBetweenSetsMs = obj.optLong("restBetweenSetsMs", 15_000L).coerceIn(0L, 180_000L)
                    )
                )
            }

            val dailyPlans = mutableListOf<DailyPlanEntity>()
            val dpArr = root.optJSONArray("dailyPlans") ?: JSONArray()
            for (i in 0 until dpArr.length()) {
                val obj = dpArr.getJSONObject(i)
                dailyPlans.add(
                    DailyPlanEntity(
                        id = obj.getString("id"),
                        localDate = obj.getString("localDate"),
                        planId = obj.getString("planId"),
                        planVersion = obj.getInt("planVersion"),
                        isDemo = obj.optBoolean("isDemo", false)
                    )
                )
            }

            val slots = mutableListOf<DailySlotEntity>()
            val slotsArr = root.optJSONArray("slots") ?: JSONArray()
            for (i in 0 until slotsArr.length()) {
                val obj = slotsArr.getJSONObject(i)
                slots.add(
                    DailySlotEntity(
                        id = obj.getString("id"),
                        dailyPlanId = obj.getString("dailyPlanId"),
                        localDate = obj.getString("localDate"),
                        assignmentId = obj.getString("assignmentId"),
                        groupCode = obj.getString("groupCode"),
                        sortOrder = obj.getInt("sortOrder"),
                        titleRu = obj.getString("titleRu"),
                        contractionMs = obj.getLong("contractionMs"),
                        relaxationMs = obj.getLong("relaxationMs"),
                        repetitions = obj.getInt("repetitions"),
                        isLastInGroup = obj.optBoolean("isLastInGroup", false),
                        isDemo = obj.optBoolean("isDemo", false),
                        setsCount = obj.optInt("setsCount", 1).coerceIn(1, 20),
                        restBetweenSetsMs = obj.optLong("restBetweenSetsMs", 15_000L).coerceIn(0L, 180_000L)
                    )
                )
            }

            val runs = mutableListOf<WorkoutRunEntity>()
            val runsArr = root.optJSONArray("runs") ?: JSONArray()
            for (i in 0 until runsArr.length()) {
                val obj = runsArr.getJSONObject(i)
                runs.add(
                    WorkoutRunEntity(
                        id = obj.getString("id"),
                        slotId = obj.getString("slotId"),
                        status = obj.getString("status"),
                        startedAtEpochMs = obj.getLong("startedAtEpochMs"),
                        startDate = obj.getString("startDate"),
                        zoneId = obj.optString("zoneId", "Europe/Moscow"),
                        planVersion = obj.getInt("planVersion"),
                        titleRu = obj.getString("titleRu"),
                        groupCode = obj.getString("groupCode"),
                        contractionMs = obj.getLong("contractionMs"),
                        relaxationMs = obj.getLong("relaxationMs"),
                        repetitions = obj.getInt("repetitions"),
                        isLastInGroup = obj.optBoolean("isLastInGroup", false),
                        soundPackIdSnapshot = obj.optString("soundPackIdSnapshot", "SOFT"),
                        metronomeStyleIdSnapshot = obj.optString("metronomeStyleIdSnapshot", "SOFT"),
                        confirmedActiveMs = obj.optLong("confirmedActiveMs", 0L),
                        currentRepetition = obj.optInt("currentRepetition", 1),
                        currentPhase = obj.optString("currentPhase", "DONE"),
                        phaseRemainingMs = obj.optLong("phaseRemainingMs", 0L),
                        checkpointWallEpochMs = obj.optLong("checkpointWallEpochMs", 0L),
                        bootSessionId = obj.optString("bootSessionId", ""),
                        interruptionReason = if (obj.has("interruptionReason") && !obj.isNull("interruptionReason")) obj.getString("interruptionReason") else null,
                        isDemo = obj.optBoolean("isDemo", false),
                        isFreeMode = obj.optBoolean("isFreeMode", false),
                        setsCount = obj.optInt("setsCount", 1).coerceIn(1, 20),
                        restBetweenSetsMs = obj.optLong("restBetweenSetsMs", 15_000L).coerceIn(0L, 180_000L),
                        currentSet = obj.optInt("currentSet", 1).coerceIn(1, 20),
                        isInterSetRest = obj.optBoolean("isInterSetRest", false),
                        customBlocksJson = obj.optString("customBlocksJson").takeUnless { obj.isNull("customBlocksJson") },
                        customStepIndex = obj.optInt("customStepIndex").takeUnless { obj.isNull("customStepIndex") }
                    )
                )
            }

            val completions = mutableListOf<WorkoutCompletionEntity>()
            val compArr = root.optJSONArray("completions") ?: JSONArray()
            for (i in 0 until compArr.length()) {
                val obj = compArr.getJSONObject(i)
                completions.add(
                    WorkoutCompletionEntity(
                        runId = obj.getString("runId"),
                        slotId = obj.getString("slotId"),
                        localDate = obj.getString("localDate"),
                        completedAtEpochMs = obj.getLong("completedAtEpochMs"),
                        optionalDifficulty = if (obj.has("optionalDifficulty") && !obj.isNull("optionalDifficulty")) obj.getString("optionalDifficulty") else null,
                        isDemo = obj.optBoolean("isDemo", false),
                        isFreeMode = obj.optBoolean("isFreeMode", false)
                    )
                )
            }

            val novelObj = root.optJSONObject("novel")
            val novel = if (novelObj != null) {
                ImportedNovelEntity(
                    slotKey = novelObj.optString("slotKey", ImportedNovelEntity.ACTIVE_SLOT_KEY),
                    bookId = novelObj.getString("bookId"),
                    fileName = novelObj.getString("fileName"),
                    explicitTitle = if (novelObj.has("explicitTitle") && !novelObj.isNull("explicitTitle")) novelObj.getString("explicitTitle") else null,
                    displayTitle = novelObj.getString("displayTitle"),
                    sha256Hex = novelObj.getString("sha256Hex"),
                    byteSize = novelObj.getInt("byteSize"),
                    internalFilePath = novelObj.optString("internalFilePath", ""),
                    actHeadingLevel = novelObj.optInt("actHeadingLevel", 0),
                    chapterHeadingLevel = novelObj.optInt("chapterHeadingLevel", 2),
                    actCount = novelObj.optInt("actCount", 0),
                    chapterCount = novelObj.optInt("chapterCount", 0),
                    totalBlockCount = novelObj.optInt("totalBlockCount", 0),
                    importedAtEpochMs = novelObj.optLong("importedAtEpochMs", 0L)
                )
            } else {
                null
            }

            val chapters = mutableListOf<NovelChapterEntity>()
            val chArr = root.optJSONArray("novelChapters") ?: JSONArray()
            for (i in 0 until chArr.length()) {
                val obj = chArr.getJSONObject(i)
                chapters.add(
                    NovelChapterEntity(
                        chapterId = obj.getString("chapterId"),
                        bookId = obj.getString("bookId"),
                        chapterNumber = obj.getInt("chapterNumber"),
                        actId = obj.optString("actId", ""),
                        actNumber = obj.optInt("actNumber", 0),
                        actTitle = obj.optString("actTitle", ""),
                        title = obj.getString("title"),
                        blockCount = obj.optInt("blockCount", 0),
                        stepCount = obj.optInt("stepCount", 0)
                    )
                )
            }

            val blocks = mutableListOf<NovelBlockEntity>()
            val blkArr = root.optJSONArray("novelBlocks") ?: JSONArray()
            for (i in 0 until blkArr.length()) {
                val obj = blkArr.getJSONObject(i)
                blocks.add(
                    NovelBlockEntity(
                        blockId = obj.getString("blockId"),
                        bookId = obj.getString("bookId"),
                        chapterId = obj.getString("chapterId"),
                        orderInChapter = obj.getInt("orderInChapter"),
                        globalOrder = obj.getInt("globalOrder"),
                        stepIndex = obj.getInt("stepIndex"),
                        stepId = obj.getString("stepId"),
                        blockType = obj.getString("blockType"),
                        subheadingLevel = obj.optInt("subheadingLevel", 0),
                        plainText = obj.getString("plainText"),
                        inlineSpansEncoded = obj.optString("inlineSpansEncoded", "")
                    )
                )
            }

            val progressObj = root.optJSONObject("novelReadingProgress")
            val progress = if (progressObj != null) {
                NovelReadingProgressEntity(
                    bookId = progressObj.getString("bookId"),
                    currentActId = progressObj.optString("currentActId", ""),
                    currentChapterId = progressObj.getString("currentChapterId"),
                    currentBlockId = progressObj.getString("currentBlockId"),
                    currentStepIndex = progressObj.optInt("currentStepIndex", 0),
                    readerModeId = progressObj.optString("readerModeId", "BOOK"),
                    isCompleted = progressObj.optBoolean("isCompleted", false),
                    updatedAtEpochMs = progressObj.optLong("updatedAtEpochMs", 0L)
                )
            } else {
                null
            }

            val freeTemplates = mutableListOf<FreeIntervalTemplateEntity>()
            val ftArr = root.optJSONArray("freeTemplates")
            if (ftArr != null) {
                for (i in 0 until ftArr.length()) {
                    val obj = ftArr.getJSONObject(i)
                    freeTemplates.add(
                        FreeIntervalTemplateEntity(
                            slotIndex = obj.getInt("slotIndex"),
                            name = obj.getString("name"),
                            targetDurationMinutes = obj.optInt("targetDurationMinutes", 3),
                            targetDurationSeconds = obj.optInt("targetDurationSeconds", 0),
                            contractionSec = obj.optInt("contractionSec", 0),
                            relaxationSec = obj.optInt("relaxationSec", 0),
                            isConfigured = obj.optBoolean("isConfigured", false),
                            updatedAtEpochMs = obj.optLong("updatedAtEpochMs", 0L)
                        )
                    )
                }
            }

            return BackupDatabaseSnapshot(
                plans = plans,
                assignments = assignments,
                dailyPlans = dailyPlans,
                slots = slots,
                runs = runs,
                completions = completions,
                novel = novel,
                novelChapters = chapters,
                novelBlocks = blocks,
                novelReadingProgress = progress,
                freeTemplates = freeTemplates,
                customPrograms = root.optJSONArray("customPrograms")?.let { a ->
                    (0 until a.length()).map { index ->
                        val p = a.getJSONObject(index)
                        val blocksJson = p.getString("blocksJson")
                        JSONArray(blocksJson)
                        CustomProgramEntity(p.getString("id"), p.getString("title"),
                            p.optString("description", ""), p.optInt("sortOrder", 0), blocksJson,
                            p.optLong("createdAtEpochMs", 0), p.optLong("updatedAtEpochMs", 0))
                    }
                }
            )
        }
    }
}

/**
 * Снимок настроек темы, звуков, метронома и чтения для резервной копии (DataStore).
 */
data class BackupPreferencesSnapshot(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val metronomeEnabled: Boolean = true,
    val signalVolume: Float = 0.80f,
    val metronomeVolume: Float = 0.35f,
    val soundPackId: String = "SOFT",
    val metronomeTickStyleId: String = "SOFT",
    val themeId: String = "DAWN",
    val readerModeId: String = "STEP_BY_STEP",
    val readerFontSizeId: String = "NORMAL",
    val readerLineSpacingId: String = "COMFORTABLE",
    val isRealProgramEnabled: Boolean = false,
    val realProgramSource: String = BenchSignalSettings.DEFAULT_REAL_PROGRAM_SOURCE,
    val duckOtherApps: Boolean = false,
    val frozenDates: Set<String> = emptySet(),
    val unlockedPsychologyTilesCount: Int = 3,
    val lastPsychologyUnlockDate: String = "",
    val pinnedPsychologyTileNumber: Int = 1,
    val favoritePsychologyTiles: Set<Int> = setOf(1),
    val readPsychologyTiles: Set<Int> = emptySet(),
    val customExtraPresetCyclesCsv: String = "",
    val customExtraPresetConfigsCsv: String = "",
    val completedExtraPresetIdsCycle: Set<Int> = emptySet(),
    val autoAdvancePeriodWorkouts: Boolean = true,
    val autoAdvanceDelaySeconds: Int = 12,
    val transitionVibrationEnabled: Boolean = true,
    val preparationDurationSeconds: Int = 3,
    val showCountdown: Boolean = true,
    val keepScreenOn: Boolean = false,
    val showBreathHints: Boolean = true,
    val showNextPhase: Boolean = true,
    val pocketModeEnabled: Boolean = false,
    val soundPreparationEnabled: Boolean = true,
    val soundContractionEnabled: Boolean = true,
    val soundRelaxationEnabled: Boolean = true,
    val soundMidpointEnabled: Boolean = true,
    val soundLastRepetitionEnabled: Boolean = true,
    val soundCompletionEnabled: Boolean = true,
    val vibrationMasterEnabled: Boolean = true,
    val vibrationPreparationEnabled: Boolean = true,
    val vibrationContractionEnabled: Boolean = true,
    val vibrationRelaxationEnabled: Boolean = true,
    val vibrationTransitionEnabled: Boolean = true,
    val vibrationCompletionEnabled: Boolean = true,
    val vibrationProfileId: String = "STANDARD",
    val vibrationCustomPulses: Int = 2,
    val vibrationCustomPulseMs: Int = 100,
    val vibrationCustomGapMs: Int = 60,
    val vibrationCustomAmplitudePercent: Int = 65,
    val presentKeys: Set<String> = emptySet(),
) {
    fun toJson(): String {
        val root = JSONObject().apply {
            put("soundEnabled", soundEnabled)
            put("vibrationEnabled", vibrationEnabled)
            put("metronomeEnabled", metronomeEnabled)
            put("signalVolume", signalVolume.toDouble())
            put("metronomeVolume", metronomeVolume.toDouble())
            put("soundPackId", soundPackId)
            put("metronomeTickStyleId", metronomeTickStyleId)
            put("themeId", themeId)
            put("readerModeId", readerModeId)
            put("readerFontSizeId", readerFontSizeId)
            put("readerLineSpacingId", readerLineSpacingId)
            put("isRealProgramEnabled", isRealProgramEnabled)
            put("realProgramSource", realProgramSource)
            put("duckOtherApps", duckOtherApps)
            put("frozenDates", JSONArray(frozenDates.sorted()))
            put("unlockedPsychologyTilesCount", unlockedPsychologyTilesCount.coerceIn(1, 100))
            put("lastPsychologyUnlockDate", lastPsychologyUnlockDate)
            put("pinnedPsychologyTileNumber", pinnedPsychologyTileNumber.coerceIn(1, 100))
            put("favoritePsychologyTiles", JSONArray(favoritePsychologyTiles.sorted()))
            put("readPsychologyTiles", JSONArray(readPsychologyTiles.sorted()))
            put("customExtraPresetCyclesCsv", customExtraPresetCyclesCsv)
            put("customExtraPresetConfigsCsv", customExtraPresetConfigsCsv)
            put("completedExtraPresetIdsCsv", JSONArray(completedExtraPresetIdsCycle.sorted()))
            put("autoAdvancePeriodWorkouts", autoAdvancePeriodWorkouts)
            put("autoAdvanceDelaySeconds", autoAdvanceDelaySeconds)
            put("transitionVibrationEnabled", transitionVibrationEnabled)
            put("preparationDurationSeconds", preparationDurationSeconds)
            put("showCountdown", showCountdown)
            put("keepScreenOn", keepScreenOn)
            put("showBreathHints", showBreathHints)
            put("showNextPhase", showNextPhase)
            put("pocketModeEnabled", pocketModeEnabled)
            put("soundPreparationEnabled", soundPreparationEnabled)
            put("soundContractionEnabled", soundContractionEnabled)
            put("soundRelaxationEnabled", soundRelaxationEnabled)
            put("soundMidpointEnabled", soundMidpointEnabled)
            put("soundLastRepetitionEnabled", soundLastRepetitionEnabled)
            put("soundCompletionEnabled", soundCompletionEnabled)
            put("vibrationMasterEnabled", vibrationMasterEnabled)
            put("vibrationPreparationEnabled", vibrationPreparationEnabled)
            put("vibrationContractionEnabled", vibrationContractionEnabled)
            put("vibrationRelaxationEnabled", vibrationRelaxationEnabled)
            put("vibrationTransitionEnabled", vibrationTransitionEnabled)
            put("vibrationCompletionEnabled", vibrationCompletionEnabled)
            put("vibrationProfileId", vibrationProfileId)
            put("vibrationCustomPulses", vibrationCustomPulses)
            put("vibrationCustomPulseMs", vibrationCustomPulseMs)
            put("vibrationCustomGapMs", vibrationCustomGapMs)
            put("vibrationCustomAmplitudePercent", vibrationCustomAmplitudePercent)
        }
        return root.toString(2)
    }

    /** Применяет только реально присутствующие в архиве поля, сохраняя новые поля текущего устройства. */
    fun applyTo(current: BenchSignalSettings): BenchSignalSettings {
        fun has(key: String) = key in presentKeys
        fun bool(key: String, value: Boolean, fallback: Boolean) =
            if (has(key)) value else fallback
        fun int(key: String, value: Int, fallback: Int) = if (has(key)) value else fallback
        fun str(key: String, value: String, fallback: String) = if (has(key)) value else fallback

        val mergedCycles = if (has("completedExtraPresetIdsCsv")) {
            completedExtraPresetIdsCycle
        } else {
            current.completedExtraPresetIdsCycle
        }
        return current.copy(
            soundEnabled = bool("soundEnabled", soundEnabled, current.soundEnabled),
            vibrationEnabled = bool("vibrationEnabled", vibrationEnabled, current.vibrationEnabled),
            metronomeEnabled = bool("metronomeEnabled", metronomeEnabled, current.metronomeEnabled),
            signalVolume = if (has("signalVolume")) signalVolume.coerceIn(0f, 1f) else current.signalVolume,
            metronomeVolume = if (has("metronomeVolume")) metronomeVolume.coerceIn(0f, 1f) else current.metronomeVolume,
            soundPack = if (has("soundPackId")) SoundPack.fromId(soundPackId) else current.soundPack,
            metronomeTickStyle = if (has("metronomeTickStyleId")) {
                MetronomeTickStyle.fromId(metronomeTickStyleId)
            } else current.metronomeTickStyle,
            themeId = if (has("themeId")) VelarisThemeId.fromId(themeId) else current.themeId,
            readerMode = if (has("readerModeId")) ReaderMode.fromId(readerModeId) else current.readerMode,
            readerFontSize = if (has("readerFontSizeId")) {
                ReaderFontSize.fromId(readerFontSizeId)
            } else current.readerFontSize,
            readerLineSpacing = if (has("readerLineSpacingId")) {
                ReaderLineSpacing.fromId(readerLineSpacingId)
            } else current.readerLineSpacing,
            isRealProgramEnabled = bool("isRealProgramEnabled", isRealProgramEnabled, current.isRealProgramEnabled),
            realProgramSource = str("realProgramSource", realProgramSource, current.realProgramSource),
            duckOtherApps = bool("duckOtherApps", duckOtherApps, current.duckOtherApps),
            frozenDates = if (has("frozenDates")) frozenDates else current.frozenDates,
            unlockedPsychologyTilesCount = if (has("unlockedPsychologyTilesCount")) {
                unlockedPsychologyTilesCount.coerceIn(1, 100)
            } else current.unlockedPsychologyTilesCount,
            lastPsychologyUnlockDate = str("lastPsychologyUnlockDate", lastPsychologyUnlockDate, current.lastPsychologyUnlockDate),
            pinnedPsychologyTileNumber = if (has("pinnedPsychologyTileNumber")) {
                pinnedPsychologyTileNumber.coerceIn(1, 100)
            } else current.pinnedPsychologyTileNumber,
            favoritePsychologyTiles = if (has("favoritePsychologyTiles")) {
                favoritePsychologyTiles
            } else current.favoritePsychologyTiles,
            readPsychologyTiles = if (has("readPsychologyTiles")) readPsychologyTiles else current.readPsychologyTiles,
            completedExtraPresetIdsCycle = mergedCycles,
            customExtraPresetCycles = if (has("customExtraPresetCyclesCsv")) {
                parseCustomExtraCycles(customExtraPresetCyclesCsv)
            } else current.customExtraPresetCycles,
            customExtraPresetConfigs = if (has("customExtraPresetConfigsCsv")) {
                parseCustomExtraConfigs(customExtraPresetConfigsCsv)
            } else current.customExtraPresetConfigs,
            autoAdvancePeriodWorkouts = bool("autoAdvancePeriodWorkouts", autoAdvancePeriodWorkouts, current.autoAdvancePeriodWorkouts),
            autoAdvanceDelaySeconds = int("autoAdvanceDelaySeconds", autoAdvanceDelaySeconds.coerceIn(5, 30), current.autoAdvanceDelaySeconds),
            transitionVibrationEnabled = bool("transitionVibrationEnabled", transitionVibrationEnabled, current.transitionVibrationEnabled),
            preparationDurationSeconds = if (has("preparationDurationSeconds")) {
                listOf(3, 5, 10, 15).minByOrNull { kotlin.math.abs(it - preparationDurationSeconds) } ?: 3
            } else current.preparationDurationSeconds,
            showCountdown = bool("showCountdown", showCountdown, current.showCountdown),
            keepScreenOn = bool("keepScreenOn", keepScreenOn, current.keepScreenOn),
            showBreathHints = bool("showBreathHints", showBreathHints, current.showBreathHints),
            showNextPhase = bool("showNextPhase", showNextPhase, current.showNextPhase),
            pocketModeEnabled = bool("pocketModeEnabled", pocketModeEnabled, current.pocketModeEnabled),
            soundPreparationEnabled = bool("soundPreparationEnabled", soundPreparationEnabled, current.soundPreparationEnabled),
            soundContractionEnabled = bool("soundContractionEnabled", soundContractionEnabled, current.soundContractionEnabled),
            soundRelaxationEnabled = bool("soundRelaxationEnabled", soundRelaxationEnabled, current.soundRelaxationEnabled),
            soundMidpointEnabled = bool("soundMidpointEnabled", soundMidpointEnabled, current.soundMidpointEnabled),
            soundLastRepetitionEnabled = bool("soundLastRepetitionEnabled", soundLastRepetitionEnabled, current.soundLastRepetitionEnabled),
            soundCompletionEnabled = bool("soundCompletionEnabled", soundCompletionEnabled, current.soundCompletionEnabled),
            vibrationMasterEnabled = bool("vibrationMasterEnabled", vibrationMasterEnabled, current.vibrationMasterEnabled),
            vibrationPreparationEnabled = bool("vibrationPreparationEnabled", vibrationPreparationEnabled, current.vibrationPreparationEnabled),
            vibrationContractionEnabled = bool("vibrationContractionEnabled", vibrationContractionEnabled, current.vibrationContractionEnabled),
            vibrationRelaxationEnabled = bool("vibrationRelaxationEnabled", vibrationRelaxationEnabled, current.vibrationRelaxationEnabled),
            vibrationTransitionEnabled = bool("vibrationTransitionEnabled", vibrationTransitionEnabled, current.vibrationTransitionEnabled),
            vibrationCompletionEnabled = bool("vibrationCompletionEnabled", vibrationCompletionEnabled, current.vibrationCompletionEnabled),
            vibrationProfile = if (has("vibrationProfileId")) {
                com.example.domain.VibrationProfile.fromId(vibrationProfileId)
            } else current.vibrationProfile,
            vibrationCustomPulses = if (has("vibrationCustomPulses")) vibrationCustomPulses.coerceIn(1, 4) else current.vibrationCustomPulses,
            vibrationCustomPulseMs = if (has("vibrationCustomPulseMs")) vibrationCustomPulseMs.coerceIn(40, 200) else current.vibrationCustomPulseMs,
            vibrationCustomGapMs = if (has("vibrationCustomGapMs")) vibrationCustomGapMs.coerceIn(40, 100) else current.vibrationCustomGapMs,
            vibrationCustomAmplitudePercent = if (has("vibrationCustomAmplitudePercent")) {
                vibrationCustomAmplitudePercent.coerceIn(1, 100)
            } else current.vibrationCustomAmplitudePercent,
        )
    }

    companion object {
        fun fromJson(jsonStr: String): BackupPreferencesSnapshot {
            val root = JSONObject(jsonStr)
            val present = root.keys().asSequence().toSet()
            return BackupPreferencesSnapshot(
                soundEnabled = root.optBoolean("soundEnabled", true),
                vibrationEnabled = root.optBoolean("vibrationEnabled", true),
                metronomeEnabled = root.optBoolean("metronomeEnabled", true),
                signalVolume = root.optDouble("signalVolume", 0.80).toFloat().coerceIn(0f, 1f),
                metronomeVolume = root.optDouble("metronomeVolume", 0.35).toFloat().coerceIn(0f, 1f),
                soundPackId = root.optString("soundPackId", "SOFT"),
                metronomeTickStyleId = root.optString("metronomeTickStyleId", "SOFT"),
                themeId = root.optString("themeId", "DAWN"),
                readerModeId = root.optString("readerModeId", "STEP_BY_STEP"),
                readerFontSizeId = root.optString("readerFontSizeId", "NORMAL"),
                readerLineSpacingId = root.optString("readerLineSpacingId", "COMFORTABLE"),
                isRealProgramEnabled = root.optBoolean("isRealProgramEnabled", false),
                realProgramSource = root.optString("realProgramSource", BenchSignalSettings.DEFAULT_REAL_PROGRAM_SOURCE),
                duckOtherApps = root.optBoolean("duckOtherApps", false),
                frozenDates = root.optJSONArray("frozenDates")?.let { a ->
                    (0 until a.length()).map { a.getString(it) }.toSet()
                } ?: emptySet(),
                unlockedPsychologyTilesCount = root.optInt("unlockedPsychologyTilesCount", 3).coerceIn(1, 100),
                lastPsychologyUnlockDate = root.optString("lastPsychologyUnlockDate", ""),
                pinnedPsychologyTileNumber = root.optInt("pinnedPsychologyTileNumber", 1).coerceIn(1, 100),
                favoritePsychologyTiles = root.optJSONArray("favoritePsychologyTiles")?.let { a ->
                    (0 until a.length()).map { a.optInt(it, 1) }.filter { it in 1..100 }.toSet()
                } ?: setOf(1),
                readPsychologyTiles = root.optJSONArray("readPsychologyTiles")?.let { a ->
                    (0 until a.length()).map { a.optInt(it, 0) }.filter { it in 1..100 }.toSet()
                } ?: emptySet(),
                customExtraPresetCyclesCsv = root.optString("customExtraPresetCyclesCsv", ""),
                customExtraPresetConfigsCsv = root.optString("customExtraPresetConfigsCsv", ""),
                completedExtraPresetIdsCycle = root.optJSONArray("completedExtraPresetIdsCsv")?.let { a ->
                    (0 until a.length()).map { a.optInt(it, 0) }.filter { it in 101..103 }.toSet()
                } ?: emptySet(),
                autoAdvancePeriodWorkouts = root.optBoolean("autoAdvancePeriodWorkouts", true),
                autoAdvanceDelaySeconds = root.optInt("autoAdvanceDelaySeconds", 12).coerceIn(5, 30),
                transitionVibrationEnabled = root.optBoolean("transitionVibrationEnabled", true),
                preparationDurationSeconds = listOf(3, 5, 10, 15).let { allowed ->
                    allowed.minByOrNull { kotlin.math.abs(it - root.optInt("preparationDurationSeconds", 3)) } ?: 3
                },
                showCountdown = root.optBoolean("showCountdown", true),
                keepScreenOn = root.optBoolean("keepScreenOn", false),
                showBreathHints = root.optBoolean("showBreathHints", true),
                showNextPhase = root.optBoolean("showNextPhase", true),
                pocketModeEnabled = root.optBoolean("pocketModeEnabled", false),
                soundPreparationEnabled = root.optBoolean("soundPreparationEnabled", true),
                soundContractionEnabled = root.optBoolean("soundContractionEnabled", true),
                soundRelaxationEnabled = root.optBoolean("soundRelaxationEnabled", true),
                soundMidpointEnabled = root.optBoolean("soundMidpointEnabled", true),
                soundLastRepetitionEnabled = root.optBoolean("soundLastRepetitionEnabled", true),
                soundCompletionEnabled = root.optBoolean("soundCompletionEnabled", true),
                vibrationMasterEnabled = root.optBoolean("vibrationMasterEnabled", true),
                vibrationPreparationEnabled = root.optBoolean("vibrationPreparationEnabled", true),
                vibrationContractionEnabled = root.optBoolean("vibrationContractionEnabled", true),
                vibrationRelaxationEnabled = root.optBoolean("vibrationRelaxationEnabled", true),
                vibrationTransitionEnabled = root.optBoolean("vibrationTransitionEnabled", true),
                vibrationCompletionEnabled = root.optBoolean("vibrationCompletionEnabled", true),
                vibrationProfileId = root.optString("vibrationProfileId", "STANDARD"),
                vibrationCustomPulses = root.optInt("vibrationCustomPulses", 2).coerceIn(1, 4),
                vibrationCustomPulseMs = root.optInt("vibrationCustomPulseMs", 100).coerceIn(40, 200),
                vibrationCustomGapMs = root.optInt("vibrationCustomGapMs", 60).coerceIn(40, 100),
                vibrationCustomAmplitudePercent = root.optInt("vibrationCustomAmplitudePercent", 65).coerceIn(1, 100),
                presentKeys = present,
            )
        }

        internal fun parseCustomExtraCycles(csv: String): Map<Int, Int> =
            csv.split(',').mapNotNull { entry ->
                val p = entry.split(':')
                if (p.size == 2) {
                    val s = p[0].trim().toIntOrNull()
                    val r = p[1].trim().toIntOrNull()
                    if (s != null && s in 101..103 && r != null && r in 1..300) s to r else null
                } else null
            }.toMap()

        internal fun parseCustomExtraConfigs(csv: String): Map<Int, ExtraPresetConfig> =
            csv.split(',').mapNotNull { entry ->
                val p = entry.split(':')
                if (p.size == 6) {
                    val s = p[0].trim().toIntOrNull()
                    val c = p[1].trim().toIntOrNull()
                    val r = p[2].trim().toIntOrNull()
                    val reps = p[3].trim().toIntOrNull()
                    val sets = p[4].trim().toIntOrNull()
                    val rest = p[5].trim().toIntOrNull()
                    if (s != null && s in 101..103 && c != null && r != null && reps != null && sets != null && rest != null) {
                        val cClamped = c.coerceIn(1, 120)
                        val rClamped = r.coerceIn(1, 120)
                        s to ExtraPresetConfig(
                            slotIndex = s,
                            contractionSec = cClamped,
                            relaxationSec = rClamped,
                            repetitions = reps.coerceIn(1, ExtraWorkoutPresets.maxCyclesFor(cClamped, rClamped)),
                            setsCount = sets.coerceIn(1, 20),
                            restBetweenSetsSec = rest.coerceIn(0, 180),
                        )
                    } else null
                } else null
            }.toMap()
    }
}

/** Переносимый прогресс «Опоры» без личных заметок. */
data class BackupOporaProgressSnapshot(
    val currentId: String = "opora-1",
    val favorites: List<String> = emptyList(),
    val tried: List<String> = emptyList(),
) {
    fun toJson(): String = JSONObject().apply {
        put("currentId", currentId)
        put("favorites", JSONArray(favorites.sorted()))
        put("tried", JSONArray(tried.sorted()))
    }.toString(2)

    companion object {
        fun fromJson(jsonStr: String, validIds: Set<String>): BackupOporaProgressSnapshot {
            val root = JSONObject(jsonStr)
            val current = root.getString("currentId")
            require(current in validIds) { "Неизвестный урок «Опоры» в копии." }
            fun readSet(name: String): List<String> {
                val arr = root.getJSONArray(name)
                val result = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val id = arr.getString(i)
                    require(id in validIds) { "Неизвестный идентификатор «Опоры» в копии." }
                    if (id !in result) result += id
                }
                return result
            }
            return BackupOporaProgressSnapshot(
                currentId = current,
                favorites = readSet("favorites"),
                tried = readSet("tried"),
            )
        }
    }
}

/** Личные заметки «Опоры». Содержимое никогда не пишется в журналы и не показывается в предпросмотре. */
data class BackupOporaNotesSnapshot(
    val notes: Map<String, String>,
) {
    fun toJson(): String = JSONObject().apply {
        val obj = JSONObject()
        notes.toSortedMap().forEach { (id, text) -> obj.put(id, text) }
        put("notes", obj)
    }.toString()

    companion object {
        const val MAX_NOTE_LENGTH = 20_000
        fun fromJson(jsonStr: String, validIds: Set<String>): BackupOporaNotesSnapshot {
            val root = JSONObject(jsonStr)
            val obj = root.getJSONObject("notes")
            val keys = obj.keys()
            val notes = linkedMapOf<String, String>()
            var total = 0
            while (keys.hasNext()) {
                val id = keys.next()
                require(id in validIds) { "Неизвестный урок в заметках копии." }
                val text = obj.getString(id)
                require(text.length <= MAX_NOTE_LENGTH) { "Слишком длинная заметка в копии." }
                total += text.length
                require(total <= 500_000) { "Слишком большой объём заметок в копии." }
                if (text.isNotBlank()) notes[id] = text
            }
            return BackupOporaNotesSnapshot(notes)
        }
    }
}

/** Настройки и расписания напоминаний без активных будильников, событий и истории доставки. */
data class BackupReminderConfig(
    val kindId: String,
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val daysMask: Int,
    val repeatMinutes: Int,
)

data class BackupQuietHours(
    val enabled: Boolean,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
)

data class BackupRemindersSnapshot(
    val configs: List<BackupReminderConfig>,
    val quiet: BackupQuietHours,
) {
    fun toJson(): String = JSONObject().apply {
        val arr = JSONArray()
        configs.sortedBy { it.kindId }.forEach { c ->
            arr.put(JSONObject().apply {
                put("kind", c.kindId)
                put("enabled", c.enabled)
                put("hour", c.hour)
                put("minute", c.minute)
                put("daysMask", c.daysMask)
                put("repeatMinutes", c.repeatMinutes)
            })
        }
        put("configs", arr)
        put("quiet", JSONObject().apply {
            put("enabled", quiet.enabled)
            put("startHour", quiet.startHour)
            put("startMinute", quiet.startMinute)
            put("endHour", quiet.endHour)
            put("endMinute", quiet.endMinute)
        })
    }.toString(2)

    companion object {
        val ALLOWED_KINDS = setOf("morning", "noon", "evening", "opora")
        val ALLOWED_REPEATS = setOf(0, 15, 30, 60)

        fun fromJson(jsonStr: String): BackupRemindersSnapshot {
            val root = JSONObject(jsonStr)
            val arr = root.getJSONArray("configs")
            val configs = mutableListOf<BackupReminderConfig>()
            val seen = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val kind = obj.getString("kind")
                require(kind in ALLOWED_KINDS && seen.add(kind)) { "Повреждённые настройки напоминаний." }
                val hour = obj.getInt("hour")
                val minute = obj.getInt("minute")
                val daysMask = obj.getInt("daysMask")
                val repeat = obj.getInt("repeatMinutes")
                require(hour in 0..23 && minute in 0..59) { "Недопустимое время напоминания." }
                require(daysMask in 0..127) { "Недопустимые дни напоминания." }
                require(repeat in ALLOWED_REPEATS) { "Недопустимый интервал повтора." }
                configs += BackupReminderConfig(
                    kindId = kind,
                    enabled = obj.getBoolean("enabled"),
                    hour = hour,
                    minute = minute,
                    daysMask = daysMask,
                    repeatMinutes = repeat,
                )
            }
            require(seen == ALLOWED_KINDS) { "В копии отсутствуют настройки одного из напоминаний." }
            val quietObj = root.getJSONObject("quiet")
            val quiet = BackupQuietHours(
                enabled = quietObj.getBoolean("enabled"),
                startHour = quietObj.getInt("startHour"),
                startMinute = quietObj.getInt("startMinute"),
                endHour = quietObj.getInt("endHour"),
                endMinute = quietObj.getInt("endMinute"),
            )
            require(quiet.startHour in 0..23 && quiet.endHour in 0..23 &&
                quiet.startMinute in 0..59 && quiet.endMinute in 0..59) {
                "Недопустимый интервал тишины."
            }
            return BackupRemindersSnapshot(configs, quiet)
        }
    }
}
