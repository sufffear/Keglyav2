package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BackupCreationOptions
import com.example.data.BackupManifest
import com.example.data.BackupPasswordRequiredException
import com.example.data.BackupPreviewInfo
import com.example.data.BackupWrongPasswordException
import com.example.service.RestoreRecoveryIssue
import com.example.service.RestoreRecoveryState
import com.example.ui.settings.SettingsConfirmationDialog
import com.example.ui.theme.LocalVelarisPalette
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RECOVERY_BACKUP_MIME_TYPES = arrayOf(
    "application/zip",
    "application/x-zip-compressed",
    "application/octet-stream",
    "application/x-velaris-backup",
)

/**
 * Экран проверки/восстановления данных после аварийного завершения процесса.
 * Не показывает личные данные и даёт безопасные пути выхода: повтор, выбор другой копии,
 * аварийное сохранение доступных данных и полный сброс с подтверждением.
 */
@Composable
internal fun RestoreRecoveryScreen(
    state: RestoreRecoveryState,
    message: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    issue: RestoreRecoveryIssue = RestoreRecoveryIssue.RESTORE_JOURNAL,
    lockEnabled: Boolean = false,
    onRequestAuth: ((onSuccess: () -> Unit, onFailure: (String) -> Unit) -> Unit)? = null,
    onInspectBackup: (suspend (Uri, CharArray?) -> Result<BackupPreviewInfo>)? = null,
    onRestoreBackup: (suspend (Uri, CharArray?) -> Result<BackupManifest>)? = null,
    onCreateBackup: (suspend (Uri, BackupCreationOptions) -> Result<BackupManifest>)? = null,
    onResetAll: (suspend (Boolean) -> Result<String>)? = null,
) {
    val palette = LocalVelarisPalette.current
    val scope = rememberCoroutineScope()

    var actionError by remember { mutableStateOf<String?>(null) }
    var actionBusy by remember { mutableStateOf(false) }
    var busyLabel by remember { mutableStateOf("Выполняется операция…") }
    var lastSavedMessage by remember { mutableStateOf<String?>(null) }

    // Выбор другой резервной копии
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var restorePreview by remember { mutableStateOf<BackupPreviewInfo?>(null) }
    var passwordDialogVisible by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var showRestorePassword by remember { mutableStateOf(false) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var pendingRestorePassword by remember { mutableStateOf<String?>(null) }

    // Аварийное сохранение доступных данных
    var showEmergencyChoice by remember { mutableStateOf(false) }
    var showEmergencyPassword by remember { mutableStateOf(false) }
    var emergencyPassword by remember { mutableStateOf("") }
    var emergencyPasswordConfirm by remember { mutableStateOf("") }
    var showEmergencyPasswordVisible by remember { mutableStateOf(false) }
    var pendingEmergencyProtectedPassword by remember { mutableStateOf<CharArray?>(null) }
    var pendingEmergencyEncrypted by remember { mutableStateOf(false) }

    // Полный сброс
    var resetStage by remember { mutableStateOf(0) }
    var resetAcknowledged by remember { mutableStateOf(false) }

    fun inspectSelected(uri: Uri, password: String?) {
        val inspector = onInspectBackup
        if (inspector == null) {
            actionError = "Проверка резервной копии сейчас недоступна."
            return
        }
        actionBusy = true
        busyLabel = "Проверка выбранной резервной копии…"
        actionError = null
        lastSavedMessage = null
        scope.launch {
            val chars = password?.toCharArray()
            val result = try {
                inspector(uri, chars)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                chars?.fill('\u0000')
            }
            actionBusy = false
            result.fold(
                onSuccess = { preview ->
                    restorePreview = preview
                    passwordDialogVisible = false
                    passwordError = null
                    pendingRestorePassword = password
                    passwordInput = ""
                },
                onFailure = { err ->
                    when (err) {
                        is BackupPasswordRequiredException -> {
                            passwordDialogVisible = true
                            passwordError = null
                            pendingRestorePassword = null
                        }
                        is BackupWrongPasswordException -> {
                            passwordDialogVisible = true
                            passwordError = "Неверный пароль или повреждённая защищённая копия."
                            restorePreview = null
                            pendingRestorePassword = null
                        }
                        else -> {
                            passwordDialogVisible = false
                            restorePreview = null
                            pendingRestorePassword = null
                            selectedUri = null
                            passwordInput = ""
                            actionError = "Не удалось проверить выбранную копию: ${err.message ?: "неизвестный сбой"}. Данные не изменены."
                        }
                    }
                },
            )
        }
    }

    val inspectBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            selectedUri = uri
            restorePreview = null
            pendingRestorePassword = null
            passwordInput = ""
            passwordError = null
            passwordDialogVisible = false
            inspectSelected(uri, null)
        }
    }

    fun performRestore(uri: Uri, password: String?) {
        val restorer = onRestoreBackup
        if (restorer == null) {
            actionError = "Восстановление выбранной копии сейчас недоступно."
            return
        }
        actionBusy = true
        busyLabel = "Восстановление выбранной копии…"
        actionError = null
        lastSavedMessage = null
        scope.launch {
            val chars = password?.toCharArray()
            val result = try {
                restorer(uri, chars)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                chars?.fill('\u0000')
            }
            actionBusy = false
            result.fold(
                onSuccess = {
                    restorePreview = null
                    selectedUri = null
                    pendingRestorePassword = null
                    passwordInput = ""
                    passwordError = null
                },
                onFailure = { err ->
                    restorePreview = null
                    selectedUri = null
                    pendingRestorePassword = null
                    passwordInput = ""
                    passwordError = null
                    actionError = "Не удалось восстановить выбранную копию: ${err.message ?: "неизвестный сбой"}. " +
                        "Прежние данные и журнал сохранены, если операция не завершилась."
                },
            )
        }
    }

    fun normalizedStamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        val encrypted = pendingEmergencyEncrypted
        val protectedPassword = pendingEmergencyProtectedPassword
        pendingEmergencyProtectedPassword = null
        pendingEmergencyEncrypted = false
        if (uri != null) {
            val creator = onCreateBackup
            when {
                creator == null -> {
                    protectedPassword?.fill('\u0000')
                    actionError = "Аварийное сохранение сейчас недоступно."
                }
                encrypted && protectedPassword == null -> {
                    actionError = "Параметры защищённой копии были сброшены системой. Повторите сохранение защищённой копии."
                }
                else -> {
                    actionBusy = true
                    busyLabel = "Сохранение аварийной копии…"
                    actionError = null
                    lastSavedMessage = null
                    scope.launch {
                        val passwordCopy = if (encrypted) protectedPassword?.copyOf() else null
                        val options = BackupCreationOptions(
                            password = passwordCopy,
                            includeOporaNotes = encrypted,
                        )
                        val result = try {
                            creator(uri, options)
                        } catch (e: Exception) {
                            Result.failure(e)
                        } finally {
                            passwordCopy?.fill('\u0000')
                            protectedPassword?.fill('\u0000')
                        }
                        actionBusy = false
                        result.fold(
                            onSuccess = { manifest ->
                                val notesNote = if (manifest.hasOporaNotes) {
                                    " Личные заметки включены и защищены паролем."
                                } else {
                                    " Личные заметки «Опоры» в неё не включены."
                                }
                                lastSavedMessage = "Аварийная копия сохранена, но может быть неполной.$notesNote"
                            },
                            onFailure = { err ->
                                actionError = "Не удалось сохранить аварийную копию: ${err.message ?: "неизвестный сбой"}."
                            },
                        )
                    }
                }
            }
        } else {
            protectedPassword?.fill('\u0000')
        }
    }

    fun launchChosenBackup(protected: Boolean) {
        if (protected) {
            pendingEmergencyEncrypted = true
            showEmergencyChoice = false
            emergencyPassword = ""
            emergencyPasswordConfirm = ""
            showEmergencyPasswordVisible = false
            showEmergencyPassword = true
        } else {
            pendingEmergencyEncrypted = false
            pendingEmergencyProtectedPassword?.fill('\u0000')
            pendingEmergencyProtectedPassword = null
            showEmergencyChoice = false
            createBackupLauncher.launch("velaris_emergency_${normalizedStamp()}.zip")
        }
    }

    fun launchReset() {
        val reset = onResetAll
        if (reset == null) {
            actionError = "Полный сброс сейчас недоступен."
            return
        }
        actionBusy = true
        busyLabel = "Полное удаление локальных данных…"
        actionError = null
        lastSavedMessage = null
        scope.launch {
            val result = try {
                reset(true)
            } catch (e: Exception) {
                Result.failure(e)
            }
            actionBusy = false
            result.fold(
                onSuccess = {},
                onFailure = { err ->
                    actionError = "Полный сброс не завершён: ${err.message ?: "неизвестный сбой"}. Повторите попытку."
                },
            )
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("restore_recovery_screen"),
        color = palette.backgroundTop,
        contentColor = palette.textPrimary,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state == RestoreRecoveryState.REQUIRES_ATTENTION) {
                            val isDeletion = issue == RestoreRecoveryIssue.FULL_DELETION
                            Icon(
                                imageVector = if (isDeletion) Icons.Default.DeleteForever else Icons.Default.Restore,
                                contentDescription = null,
                                tint = palette.primaryAccent,
                                modifier = Modifier.size(42.dp),
                            )
                            Text(
                                text = if (isDeletion) {
                                    "Удаление данных не завершено"
                                } else {
                                    "Восстановление требует внимания"
                                },
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("restore_recovery_title"),
                            )
                            Text(
                                text = message ?: if (isDeletion) {
                                    "Полное удаление данных было прервано. Признак незавершённой очистки сохранён; повторите удаление."
                                } else {
                                    "Прерванное восстановление данных не завершено. Текущие данные и файл книги сохранены без изменений."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("restore_recovery_message"),
                            )
                            Text(
                                text = if (isDeletion) {
                                    "Приложение завершит уже начатое полное удаление. Удалённые данные не должны появиться снова."
                                } else {
                                    "Если копия повреждена постоянно, повторите попытку позже, выберите другую резервную копию, " +
                                        "сохраните доступные данные или выполните полный сброс приложения."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center,
                            )
                            lastSavedMessage?.let { saved ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recovery_saved_banner"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.successAccent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, palette.successAccent.copy(alpha = 0.45f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = palette.successAccent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = saved,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = { lastSavedMessage = null },
                                            modifier = Modifier.testTag("recovery_saved_dismiss"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Скрыть сообщение",
                                                tint = palette.textSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                            actionError?.let { error ->
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recovery_action_error"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.errorAccent.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, palette.errorAccent.copy(alpha = 0.45f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = palette.errorAccent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = error,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = { actionError = null },
                                            modifier = Modifier.testTag("recovery_error_dismiss"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Скрыть сообщение",
                                                tint = palette.textSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                            if (actionBusy) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("recovery_action_progress"),
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.surfaceElevated,
                                    border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.3f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = palette.primaryAccent,
                                            strokeWidth = 2.5.dp,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = busyLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = onRetry,
                                enabled = !actionBusy,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = palette.onPrimaryAccent,
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("btn_retry_restore_recovery"),
                            ) {
                                Text(
                                    text = if (isDeletion) "Повторить удаление данных" else "Повторить восстановление",
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            if (!isDeletion) {
                                OutlinedButton(
                                    onClick = {
                                        actionError = null
                                        lastSavedMessage = null
                                        selectedUri = null
                                        restorePreview = null
                                        passwordDialogVisible = false
                                        passwordInput = ""
                                        passwordError = null
                                        pendingRestorePassword = null
                                        inspectBackupLauncher.launch(RECOVERY_BACKUP_MIME_TYPES)
                                    },
                                    enabled = !actionBusy,
                                    shape = RoundedCornerShape(16.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                        .testTag("btn_choose_other_backup"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restore,
                                        contentDescription = null,
                                        tint = palette.textPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Выбрать другую резервную копию",
                                        color = palette.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    actionError = null
                                    lastSavedMessage = null
                                    showEmergencyChoice = true
                                },
                                enabled = !actionBusy,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("btn_emergency_save"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = null,
                                    tint = palette.textPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Сохранить доступные данные",
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    actionError = null
                                    resetAcknowledged = false
                                    resetStage = 1
                                },
                                enabled = !actionBusy,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag("btn_full_reset"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteForever,
                                    contentDescription = null,
                                    tint = palette.errorAccent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Сбросить приложение полностью",
                                    color = palette.errorAccent,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        } else {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag("restore_recovery_progress"),
                                color = palette.primaryAccent,
                                strokeWidth = 3.dp,
                            )
                            Text(
                                text = when (state) {
                                    RestoreRecoveryState.CHECKING -> "Проверка данных после прошлого запуска…"
                                    RestoreRecoveryState.IN_PROGRESS -> if (issue == RestoreRecoveryIssue.FULL_DELETION) {
                                        "Удаление локальных данных…"
                                    } else {
                                        "Восстановление данных…"
                                    }
                                    else -> "Подготовка данных…"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("restore_recovery_title"),
                            )
                            Text(
                                text = message ?: "Дождитесь завершения операции. Пользовательские данные защищены.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("restore_recovery_message"),
                            )
                        }
                    }
                }
            }
        }
    }

    if (passwordDialogVisible) {
        val uri = selectedUri
        Dialog(
            onDismissRequest = {
                if (!actionBusy) {
                    passwordDialogVisible = false
                    passwordInput = ""
                    passwordError = null
                    pendingRestorePassword = null
                    selectedUri = null
                }
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = palette.backgroundTop.copy(alpha = 0.94f),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.9f)
                            .testTag("recovery_backup_password_dialog"),
                        shape = RoundedCornerShape(24.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Пароль защищённой копии",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Выбранная резервная копия защищена паролем. Введите пароль, чтобы проверить архив до изменения данных.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary,
                            )
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                singleLine = true,
                                label = { Text("Пароль") },
                                visualTransformation = if (showRestorePassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showRestorePassword = !showRestorePassword }) {
                                        Icon(
                                            imageVector = if (showRestorePassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showRestorePassword) "Скрыть пароль" else "Показать пароль",
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_password_field"),
                            )
                            passwordError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.errorAccent,
                                    modifier = Modifier.testTag("recovery_password_error"),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        passwordDialogVisible = false
                                        passwordInput = ""
                                        passwordError = null
                                        pendingRestorePassword = null
                                        selectedUri = null
                                    },
                                    modifier = Modifier.testTag("recovery_password_cancel"),
                                ) { Text("Отмена", color = palette.textPrimary) }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (uri != null) {
                                            val pwd = passwordInput
                                            passwordInput = ""
                                            passwordError = null
                                            actionError = null
                                            passwordDialogVisible = false
                                            inspectSelected(uri, pwd)
                                        }
                                    },
                                    enabled = passwordInput.isNotEmpty() && !actionBusy && uri != null,
                                    modifier = Modifier.testTag("recovery_password_confirm"),
                                ) { Text("Проверить", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }

    restorePreview?.let { preview ->
        val uri = selectedUri
        val categoryTitles = mapOf(
            BackupManifest.CATEGORY_TRAINING to "история тренировок, дневные планы и программы",
            BackupManifest.CATEGORY_PREFERENCES to "настройки приложения",
            BackupManifest.CATEGORY_BOOK to "книга и позиция чтения",
            BackupManifest.CATEGORY_OPORA_PROGRESS to "прогресс «Опоры»",
            BackupManifest.CATEGORY_OPORA_NOTES to "личные заметки «Опоры»",
            BackupManifest.CATEGORY_REMINDERS to "настройки и расписания напоминаний",
        )
        AlertDialog(
            onDismissRequest = {
                if (!actionBusy) {
                    restorePreview = null
                    selectedUri = null
                    pendingRestorePassword = null
                }
            },
            modifier = Modifier.testTag("recovery_restore_preview_dialog"),
            containerColor = palette.surface,
            title = { Text("Восстановить из выбранной копии?", fontWeight = FontWeight.Bold, color = palette.textPrimary) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Архив полностью проверен до изменения данных. Текущие данные будут заменены данными из копии; " +
                            "при сбое приложение вернёт прежнее состояние и сохранит журнал.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                    if (preview.isEmergency || preview.emergencyIncomplete) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("recovery_preview_emergency_warning"),
                            shape = RoundedCornerShape(12.dp),
                            color = palette.warningAccent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, palette.warningAccent.copy(alpha = 0.45f)),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Это аварийная копия: она может быть неполной (создана после прерванного восстановления).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                preview.emergencyWarnings
                                    .filterNot { it.contains("создана после прерванного восстановления", ignoreCase = true) }
                                    .forEach { warning ->
                                        Text(
                                            text = "• $warning",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary,
                                        )
                                    }
                            }
                        }
                    }
                    if (preview.isEncrypted) {
                        Text(
                            text = "Защищённая копия (пароль подтверждён).",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                    }
                    Text(
                        text = "Дата: ${preview.createdAtRu}\n" +
                            "Тренировок: ${preview.workoutCount}\n" +
                            "Программ: ${preview.customProgramCount}\n" +
                            "Книга: ${if (preview.hasBook) preview.bookTitle ?: "есть" else "нет"}\n" +
                            "Формат: ${preview.formatVersion}\n" +
                            "Состав: " + preview.categories.joinToString(", ") { categoryTitles[it] ?: it },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { if (uri != null) performRestore(uri, pendingRestorePassword) },
                    enabled = !actionBusy && uri != null,
                    modifier = Modifier.testTag("recovery_confirm_restore"),
                ) { Text(if (actionBusy) "Восстановление…" else "Восстановить", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        if (!actionBusy) {
                            restorePreview = null
                            selectedUri = null
                            pendingRestorePassword = null
                        }
                    },
                    enabled = !actionBusy,
                    modifier = Modifier.testTag("recovery_cancel_restore"),
                ) { Text("Отмена", color = palette.textPrimary) }
            },
        )
    }

    if (showEmergencyChoice) {
        Dialog(onDismissRequest = { if (!actionBusy) showEmergencyChoice = false }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recovery_emergency_choice_dialog"),
                shape = RoundedCornerShape(24.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.35f)),
                tonalElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Сохранить доступные данные",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Будет создана аварийная копия только доступных и проверенных данных. " +
                            "Она может быть неполной и будет явно помечена как аварийная — не считайте её полноценной резервной копией.\n\n" +
                            "Обычная аварийная копия не включает личные заметки «Опоры». Защищённая аварийная копия включает заметки " +
                            "и шифруется паролем.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                    )
                    Button(
                        onClick = { launchChosenBackup(protected = true) },
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("btn_emergency_protected"),
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Защищённая копия (с заметками)", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                    OutlinedButton(
                        onClick = { launchChosenBackup(protected = false) },
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("btn_emergency_plain"),
                    ) {
                        Text("Обычная копия (без заметок)", color = palette.textPrimary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    }
                    TextButton(
                        onClick = { showEmergencyChoice = false },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_emergency_cancel"),
                    ) {
                        Text("Отмена", color = palette.textSecondary)
                    }
                }
            }
        }
    }

    if (showEmergencyPassword) {
        Dialog(
            onDismissRequest = {
                if (!actionBusy) {
                    showEmergencyPassword = false
                    emergencyPassword = ""
                    emergencyPasswordConfirm = ""
                }
            },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = palette.backgroundTop.copy(alpha = 0.94f),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(0.9f)
                            .testTag("recovery_emergency_password_dialog"),
                        shape = RoundedCornerShape(24.dp),
                        color = palette.surface,
                        border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Пароль защищённой копии",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Защищённая аварийная копия включает личные заметки «Опоры» и шифруется. " +
                                    "Пароль не сохраняется — запомните его для восстановления.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                            )
                            OutlinedTextField(
                                value = emergencyPassword,
                                onValueChange = { emergencyPassword = it },
                                singleLine = true,
                                label = { Text("Пароль (не короче 4 символов)") },
                                visualTransformation = if (showEmergencyPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showEmergencyPasswordVisible = !showEmergencyPasswordVisible }) {
                                        Icon(
                                            imageVector = if (showEmergencyPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showEmergencyPasswordVisible) "Скрыть пароль" else "Показать пароль",
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_emergency_password_field"),
                            )
                            OutlinedTextField(
                                value = emergencyPasswordConfirm,
                                onValueChange = { emergencyPasswordConfirm = it },
                                singleLine = true,
                                label = { Text("Повторите пароль") },
                                visualTransformation = if (showEmergencyPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("recovery_emergency_password_confirm_field"),
                            )
                            val mismatch = emergencyPasswordConfirm.isNotEmpty() && emergencyPassword != emergencyPasswordConfirm
                            val tooShort = emergencyPassword.isNotEmpty() && emergencyPassword.length < 4
                            if (mismatch) {
                                Text("Пароли не совпадают.", style = MaterialTheme.typography.bodySmall, color = palette.errorAccent)
                            } else if (tooShort) {
                                Text("Пароль слишком короткий.", style = MaterialTheme.typography.bodySmall, color = palette.errorAccent)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        showEmergencyPassword = false
                                        emergencyPassword = ""
                                        emergencyPasswordConfirm = ""
                                    },
                                    modifier = Modifier.testTag("recovery_emergency_password_cancel"),
                                ) { Text("Отмена", color = palette.textPrimary) }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        val chars = emergencyPassword.toCharArray()
                                        pendingEmergencyProtectedPassword?.fill('\u0000')
                                        pendingEmergencyProtectedPassword = chars
                                        emergencyPassword = ""
                                        emergencyPasswordConfirm = ""
                                        showEmergencyPassword = false
                                        pendingEmergencyEncrypted = true
                                        createBackupLauncher.launch("velaris_emergency_${normalizedStamp()}.velx")
                                    },
                                    enabled = emergencyPassword.length >= 4 && emergencyPassword == emergencyPasswordConfirm,
                                    modifier = Modifier.testTag("recovery_emergency_password_confirm"),
                                ) { Text("Создать копию", fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (resetStage == 1) {
        SettingsConfirmationDialog(
            title = "Сбросить приложение полностью?",
            text = "Будут удалены все локальные данные на этом устройстве: история тренировок, программы, личные интервалы, " +
                "книга, заметки и прогресс «Опоры», напоминания, настройки, а также незавершённый журнал восстановления. " +
                "Отменить это действие будет нельзя.\n\n" +
                "Сохранятся: защита входа и настройки видимости, если они включены. Встроенные материалы приложения останутся доступны.\n\n" +
                "Рекомендуем сначала сохранить доступные данные.",
            confirmLabel = "Продолжить",
            onConfirm = {
                if (resetAcknowledged) {
                    resetStage = 2
                }
            },
            onDismiss = {
                resetStage = 0
                resetAcknowledged = false
            },
            modifier = Modifier.testTag("recovery_reset_first_dialog"),
            confirmTestTag = "recovery_reset_continue",
            dismissTestTag = "recovery_reset_cancel_1",
            destructive = true,
            confirmEnabled = resetAcknowledged,
            extraContent = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { resetAcknowledged = !resetAcknowledged }
                        .padding(vertical = 4.dp)
                        .testTag("recovery_reset_ack_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = resetAcknowledged,
                        onCheckedChange = { resetAcknowledged = it },
                        modifier = Modifier.testTag("recovery_reset_ack_checkbox"),
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.errorAccent,
                            uncheckedColor = palette.textSecondary,
                        ),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Я понимаю, что данные нельзя будет восстановить без резервной копии.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                    )
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            resetStage = 0
                            resetAcknowledged = false
                            showEmergencyChoice = true
                        }
                        .testTag("recovery_reset_open_save"),
                    shape = RoundedCornerShape(12.dp),
                    color = palette.surfaceElevated,
                    border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = "Сначала сохранить доступные данные",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
                if (lockEnabled) {
                    Text(
                        text = "Перед удалением потребуется системное подтверждение личности.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                }
            },
        )
    }

    if (resetStage == 2) {
        SettingsConfirmationDialog(
            title = "Удалить все данные безвозвратно?",
            text = "Отменить удаление будет нельзя. Личные заметки, история, настройки, журнал восстановления и прогресс " +
                "будут стёрты с этого устройства. После подтверждения приложение выполнит полный сброс.",
            confirmLabel = "Удалить навсегда",
            onConfirm = {
                resetStage = 0
                resetAcknowledged = false
                if (lockEnabled) {
                    val request = onRequestAuth
                    if (request == null) {
                        actionError = "Для полного сброса требуется системное подтверждение личности."
                    } else {
                        request(
                            { launchReset() },
                            { messageRu -> actionError = "Подтверждение не выполнено: $messageRu" },
                        )
                    }
                } else {
                    launchReset()
                }
            },
            onDismiss = {
                resetStage = 0
                resetAcknowledged = false
            },
            modifier = Modifier.testTag("recovery_reset_second_dialog"),
            confirmTestTag = "recovery_reset_confirm_forever",
            dismissTestTag = "recovery_reset_cancel_2",
            destructive = true,
            extraContent = {
                if (lockEnabled) {
                    Text(
                        text = "Потребуется системное подтверждение личности. Локальная защита входа сохранится.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                    )
                }
            },
        )
    }
}
