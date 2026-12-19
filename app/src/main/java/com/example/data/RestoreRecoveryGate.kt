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
        val journalDir = File(app.filesDir, "restore_journal")
        val journalPending = if (journalDir.exists()) {
            val children = journalDir.listFiles()
            children == null || children.isNotEmpty()
        } else {
            false
        }
        return journalPending || DataManagementManager.isFullDeletionPending(app)
    }
}
