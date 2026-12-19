package com.example.data

import android.content.Context
import java.io.File

/**
 * Синхронная проверка для фоновых компонентов (BroadcastReceiver, службы) до инициализации координатора.
 * Если на диске остался журнал восстановления или признак незавершённой полной очистки,
 * такие компоненты не должны менять пользовательские хранилища до возобновления операции в приложении.
 */
object RestoreRecoveryGate {
    fun hasPendingRecoveryOrCleanup(context: Context): Boolean {
        val app = context.applicationContext
        fun hasEntries(dir: File): Boolean {
            if (!dir.exists()) return false
            val children = dir.listFiles()
            return children == null || children.isNotEmpty()
        }
        val journalPending = hasEntries(File(app.filesDir, "restore_journal")) ||
            hasEntries(File(app.filesDir, "restore_journal_previous"))
        return journalPending || DataManagementManager.isFullDeletionPending(app)
    }
}
