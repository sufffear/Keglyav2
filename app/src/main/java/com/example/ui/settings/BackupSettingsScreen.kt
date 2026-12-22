package com.example.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.BackupCreationOptions
import com.example.data.BackupManifest
import com.example.data.BackupPreviewInfo
import com.example.domain.PhaseEngineSnapshot
import com.example.ui.theme.LocalVelarisPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BACKUP_DOCUMENT_MIME_TYPES = arrayOf(
    "application/zip",
    "application/x-zip-compressed",
    "application/octet-stream",
    "application/x-velaris-backup",
)

private val BACKUP_ITEMS = listOf(
    "История тренировок и дневной план",
    "Личные интервалы и созданные программы",
    "Настройки звука, вибрации, метронома, карманного режима и тренировок",
    "Оформление, размер шрифта и режим чтения",
    "Импортированная книга и позиция чтения",
    "Прогресс «Опоры» и прогресс прежней библиотеки",
    "Личные заметки «Опоры»: всегда в защищённой копии, в обычной — по согласию",
    "Настройки и расписания напоминаний",
    "Остальные переносимые настройки приложения",
)

/**
 * Параметры создаваемой копии на время системного выбора файла.
 * Пароль хранится только в памяти процесса и очищается после использования или отмены.
 */
private object PendingBackupCreation {
    var password: CharArray? = null
        private set
    var includeNotes: Boolean = false

    fun stageProtected(password: CharArray) {
        this.password?.fill('\u0000')
        this.password = password.copyOf()
        includeNotes = true
    }

    fun stagePlain(includeNotes: Boolean) {
        this.password?.fill('\u0000')
        this.password = null
        this.includeNotes = includeNotes
    }

    fun clear() {
        password?.fill('\u0000')
        password = null
        includeNotes = false
    }
}

private enum class CreateKind { PROTECTED, PLAIN }
private enum class CreateStep { CHOOSE, PASSWORD, PLAIN }

@Composable
internal fun BackupSettingsScreen(
    snapshot: PhaseEngineSnapshot,
    pendingRestorePreview: BackupPreviewInfo?,
    backupOperationBanner: String?,
    backupErrorMessage: String?,
    backupOperationInProgress: Boolean = false,
    pendingBackupPasswordRequest: Boolean = false,
    onCreateBackupUri: (Uri, BackupCreationOptions) -> Unit,
    onInspectBackupUri: (Uri) -> Unit,
    onSubmitBackupPassword: (CharArray) -> Unit = {},
    onCancelBackupPassword: () -> Unit = {},
    onConfirmRestore: () -> Unit,
    onCancelRestore: () -> Unit,
    onDismissBackupBanners: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    val isLocked = snapshot.isActiveOrPaused

    var showCreateDialog by remember { mutableStateOf(false) }
    var createStep by remember { mutableStateOf(CreateStep.CHOOSE) }
    var createKind by remember { mutableStateOf(CreateKind.PROTECTED) }
    var password by remember { mutableStateOf("") }
    var passwordConfirm by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var includeNotesInPlain by remember { mutableStateOf(false) }

    var pendingEncrypted by rememberSaveable { mutableStateOf(false) }
    var pendingIncludeNotes by rememberSaveable { mutableStateOf(false) }
    var creationError by rememberSaveable { mutableStateOf<String?>(null) }

    var restorePassword by remember { mutableStateOf("") }
    var showRestorePassword by remember { mutableStateOf(false) }

    LaunchedEffect(pendingBackupPasswordRequest) {
        if (pendingBackupPasswordRequest) {
            restorePassword = ""
            showRestorePassword = false
        }
    }

    fun resetCreateState() {
        if (!pendingEncrypted) PendingBackupCreation.clear()
        createStep = CreateStep.CHOOSE
        createKind = CreateKind.PROTECTED
        password = ""
        passwordConfirm = ""
        showPassword = false
        includeNotesInPlain = false
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
    ) { uri: Uri? ->
        if (uri != null) {
            if (pendingEncrypted) {
                val stagedPassword = PendingBackupCreation.password
                if (stagedPassword == null) {
                    creationError = "Параметры защищённой копии были сброшены системой. Повторите создание защищённой копии."
                } else {
                    creationError = null
                    onCreateBackupUri(
                        uri,
                        BackupCreationOptions(password = stagedPassword.copyOf(), includeOporaNotes = true),
                    )
                }
            } else {
                creationError = null
                onCreateBackupUri(
                    uri,
                    BackupCreationOptions(password = null, includeOporaNotes = pendingIncludeNotes),
                )
            }
        }
        PendingBackupCreation.clear()
        pendingEncrypted = false
        pendingIncludeNotes = false
    }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            onInspectBackupUri(uri)
        }
    }

    if (showCreateDialog) {
        when (createStep) {
            CreateStep.CHOOSE -> CreateChooserDialog(
                selected = createKind,
                onSelect = { createKind = it },
                onNext = {
                    createStep = if (createKind == CreateKind.PROTECTED) CreateStep.PASSWORD else CreateStep.PLAIN
                },
                onDismiss = {
                    showCreateDialog = false
                    resetCreateState()
                },
            )

            CreateStep.PASSWORD -> PasswordCreationDialog(
                password = password,
                confirm = passwordConfirm,
                visible = showPassword,
                onPasswordChange = { password = it },
                onConfirmChange = { passwordConfirm = it },
                onToggleVisible = { showPassword = !showPassword },
                onBack = { createStep = CreateStep.CHOOSE },
                onConfirm = {
                    if (password.length >= 4 && password == passwordConfirm) {
                        PendingBackupCreation.stageProtected(password.toCharArray())
                        pendingEncrypted = true
                        pendingIncludeNotes = true
                        creationError = null
                        showCreateDialog = false
                        resetCreateState()
                        val suffix = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        createBackupLauncher.launch("velaris_backup_$suffix.velx")
                    }
                },
                onDismiss = {
                    showCreateDialog = false
                    resetCreateState()
                },
            )

            CreateStep.PLAIN -> PlainCreationDialog(
                includeNotes = includeNotesInPlain,
                onIncludeNotesChange = { includeNotesInPlain = it },
                onBack = { createStep = CreateStep.CHOOSE },
                onConfirm = {
                    PendingBackupCreation.stagePlain(includeNotesInPlain)
                    pendingEncrypted = false
                    pendingIncludeNotes = includeNotesInPlain
                    creationError = null
                    showCreateDialog = false
                    resetCreateState()
                    val suffix = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    createBackupLauncher.launch("velaris_backup_$suffix.zip")
                },
                onDismiss = {
                    showCreateDialog = false
                    resetCreateState()
                },
            )
        }
    }

    if (pendingBackupPasswordRequest) {
        RestorePasswordDialog(
            password = restorePassword,
            visible = showRestorePassword,
            busy = backupOperationInProgress,
            onPasswordChange = { restorePassword = it },
            onToggleVisible = { showRestorePassword = !showRestorePassword },
            onConfirm = {
                if (restorePassword.isNotEmpty()) {
                    val chars = restorePassword.toCharArray()
                    restorePassword = ""
                    showRestorePassword = false
                    onSubmitBackupPassword(chars)
                    chars.fill('\u0000')
                }
            },
            onDismiss = {
                restorePassword = ""
                showRestorePassword = false
                onCancelBackupPassword()
            },
        )
    }

    if (pendingRestorePreview != null) {
        val preview = pendingRestorePreview
        RestorePreviewDialog(
            preview = preview,
            busy = backupOperationInProgress,
            onConfirm = onConfirmRestore,
            onDismiss = onCancelRestore,
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_settings_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SettingsHeader(
            title = "Резервное копирование",
            onBack = onBack,
        )

        if (backupOperationBanner != null) {
            BackupBanner(
                text = backupOperationBanner,
                color = palette.successAccent,
                icon = Icons.Default.CheckCircle,
                onDismiss = onDismissBackupBanners,
                testTag = "backup_success_banner",
            )
        }
        if (backupErrorMessage != null) {
            BackupBanner(
                text = backupErrorMessage,
                color = palette.errorAccent,
                icon = Icons.Default.Warning,
                onDismiss = onDismissBackupBanners,
                testTag = "backup_error_banner",
            )
        }
        if (creationError != null) {
            BackupBanner(
                text = creationError.orEmpty(),
                color = palette.errorAccent,
                icon = Icons.Default.Warning,
                onDismiss = { creationError = null },
                testTag = "backup_creation_error_banner",
            )
        }
        if (isLocked) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_active_workout_warning"),
                shape = RoundedCornerShape(14.dp),
                color = palette.warningAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, palette.warningAccent.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = palette.warningAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Завершите или остановите текущую тренировку перед резервным копированием и восстановлением.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAccent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        if (backupOperationInProgress) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_operation_progress"),
                shape = RoundedCornerShape(14.dp),
                color = palette.surfaceElevated,
                border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.3f)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = palette.primaryAccent,
                        strokeWidth = 2.5.dp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Выполняется операция с резервной копией…",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        val actionsEnabled = !isLocked && !backupOperationInProgress
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = {
                    resetCreateState()
                    showCreateDialog = true
                },
                enabled = actionsEnabled,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.onPrimaryAccent,
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_create_backup"),
            ) {
                Icon(
                    imageVector = Icons.Default.Save,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Создать резервную копию",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            OutlinedButton(
                onClick = { restoreBackupLauncher.launch(BACKUP_DOCUMENT_MIME_TYPES) },
                enabled = actionsEnabled,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_restore_backup"),
            ) {
                Icon(
                    imageVector = Icons.Default.SettingsBackupRestore,
                    contentDescription = null,
                    tint = if (actionsEnabled) palette.textPrimary else palette.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Восстановить из файла",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (actionsEnabled) palette.textPrimary else palette.textSecondary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        var showBackupItems by rememberSaveable { mutableStateOf(false) }
        SettingsGroup {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showBackupItems = !showBackupItems }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Состав резервной копии (${BACKUP_ITEMS.size})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = if (showBackupItems) "⌃" else "⌄",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
            if (showBackupItems) {
                SettingsDivider()
                BACKUP_ITEMS.forEachIndexed { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = palette.successAccent,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                        )
                    }
                    if (index != BACKUP_ITEMS.lastIndex) {
                        SettingsDivider()
                    }
                }
            }
        }

        SettingsGroup(title = "Защита паролем") {
            SettingsRow(
                icon = Icons.Default.Lock,
                title = "Защищённая копия",
                summary = "Шифруется паролем. Забытый пароль восстановить нельзя.",
                showChevron = false,
                testTag = "backup_protection_info",
            )
            SettingsDivider()
            SettingsRow(
                icon = Icons.Default.Warning,
                title = "Обычная копия",
                summary = "Без шифрования. Личные заметки — только по отдельному согласию.",
                showChevron = false,
                testTag = "backup_plain_warning_info",
            )
        }

        var showCryptoDetails by rememberSaveable { mutableStateOf(false) }
        SettingsGroup {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showCryptoDetails = !showCryptoDetails }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Подробнее о шифровании и исключениях",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (showCryptoDetails) "⌃" else "⌄",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary,
                )
            }
            if (showCryptoDetails) {
                SettingsDivider()
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Защищённая копия использует AES-GCM с ключом из пароля (PBKDF2-HMAC-SHA256). Пароль нигде не сохраняется — на другом устройстве откроется тем же паролем.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                    )
                    Text(
                        text = "В копию не входят: биометрия, системные ключи и идентификаторы устройства, состояние разблокировки, защита входа и видимость данных этого устройства, технические кеши, активные системные будильники, устаревшие события доставки уведомлений и данные часов Wear OS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.testTag("backup_exclusions_note"),
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateChooserDialog(
    selected: CreateKind,
    onSelect: (CreateKind) -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVelarisPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("backup_create_choice_dialog"),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Создать резервную копию", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Выберите способ защиты файла. Защищённая копия рекомендуется.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                ChoiceCard(
                    selected = selected == CreateKind.PROTECTED,
                    title = "Защищённая копия паролем (рекомендуется)",
                    summary = "Содержимое и метаданные архива шифруются. Личные заметки «Опоры» включаются. Для восстановления на другом устройстве понадобится тот же пароль.",
                    onClick = { onSelect(CreateKind.PROTECTED) },
                    testTag = "backup_choice_protected",
                    accent = true,
                )
                ChoiceCard(
                    selected = selected == CreateKind.PLAIN,
                    title = "Обычная копия без пароля",
                    summary = "Предупреждение: файл не шифруется, и его содержимое доступно любому, у кого есть доступ к файлу. Личные заметки можно включить только отдельным согласием.",
                    onClick = { onSelect(CreateKind.PLAIN) },
                    testTag = "backup_choice_plain",
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onNext,
                modifier = Modifier.testTag("btn_backup_choice_next"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.onPrimaryAccent,
                ),
            ) {
                Text("Далее", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_backup_choice_cancel")) {
                Text("Отмена", color = palette.textPrimary)
            }
        },
    )
}

@Composable
private fun ChoiceCard(
    selected: Boolean,
    title: String,
    summary: String,
    onClick: () -> Unit,
    testTag: String,
    accent: Boolean = false,
) {
    val palette = LocalVelarisPalette.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.selectedContainer else palette.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (selected) palette.primaryAccent else palette.outline.copy(alpha = 0.35f),
        ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            RadioButton(
                selected = selected,
                onClick = null,
                colors = RadioButtonDefaults.colors(
                    selectedColor = if (accent) palette.primaryAccent else palette.secondaryAccent,
                    unselectedColor = palette.textSecondary,
                ),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun PasswordCreationDialog(
    password: String,
    confirm: String,
    visible: Boolean,
    onPasswordChange: (String) -> Unit,
    onConfirmChange: (String) -> Unit,
    onToggleVisible: () -> Unit,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVelarisPalette.current
    val mismatch = confirm.isNotEmpty() && password != confirm
    val canConfirm = password.length >= 4 && password == confirm
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = palette.backgroundTop.copy(alpha = 0.94f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_password_create_dialog"),
                    shape = RoundedCornerShape(24.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.3f)),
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
                            text = "Пароль нужен для шифрования файла и не сохраняется в приложении, настройках или в самой копии.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                        PasswordInput(
                            label = "Пароль",
                            value = password,
                            visible = visible,
                            onValueChange = onPasswordChange,
                            onToggleVisible = onToggleVisible,
                            testTag = "backup_password_input",
                            toggleTestTag = "backup_password_visibility",
                        )
                        PasswordInput(
                            label = "Повторите пароль",
                            value = confirm,
                            visible = visible,
                            onValueChange = onConfirmChange,
                            onToggleVisible = onToggleVisible,
                            testTag = "backup_password_confirm_input",
                            toggleTestTag = "backup_password_confirm_visibility",
                        )
                        if (mismatch) {
                            Text(
                                text = "Пароли не совпадают.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.errorAccent,
                                modifier = Modifier.testTag("backup_password_mismatch"),
                            )
                        }
                        if (password.isNotEmpty() && password.length < 4) {
                            Text(
                                text = "Используйте не менее 4 символов; длинный пароль надёжнее.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.warningAccent,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.warningAccent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, palette.warningAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("backup_password_forgot_warning"),
                        ) {
                            Text(
                                text = "Забытый пароль восстановить невозможно. Без него защищённую копию не открыть.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.warningAccent,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                        if (isCompactSettingsLayout()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(
                                        onClick = onBack,
                                        modifier = Modifier.testTag("btn_backup_password_back"),
                                    ) {
                                        Text("Назад", color = palette.textPrimary)
                                    }
                                    TextButton(
                                        onClick = onDismiss,
                                        modifier = Modifier.testTag("btn_backup_password_cancel"),
                                    ) {
                                        Text("Отмена", color = palette.textPrimary)
                                    }
                                }
                                Button(
                                    onClick = onConfirm,
                                    enabled = canConfirm,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_backup_password_confirm"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryAccent,
                                        contentColor = palette.onPrimaryAccent,
                                    ),
                                ) {
                                    Text("Сохранить копию", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    onClick = onBack,
                                    modifier = Modifier.testTag("btn_backup_password_back"),
                                ) {
                                    Text("Назад", color = palette.textPrimary)
                                }
                                TextButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.testTag("btn_backup_password_cancel"),
                                ) {
                                    Text("Отмена", color = palette.textPrimary)
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = onConfirm,
                                    enabled = canConfirm,
                                    modifier = Modifier.testTag("btn_backup_password_confirm"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryAccent,
                                        contentColor = palette.onPrimaryAccent,
                                    ),
                                ) {
                                    Text("Сохранить копию", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlainCreationDialog(
    includeNotes: Boolean,
    onIncludeNotesChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVelarisPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("backup_plain_create_dialog"),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Обычная копия без пароля", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.warningAccent.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, palette.warningAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("backup_plain_warning"),
                ) {
                    Text(
                        text = "Файл не шифруется. Любой человек с доступом к нему сможет прочитать историю, книгу и настройки. Для переноса на другое устройство лучше выбрать защищённую копию.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAccent,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onIncludeNotesChange(!includeNotes) }
                        .testTag("backup_plain_notes_row"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = includeNotes,
                        onCheckedChange = onIncludeNotesChange,
                        modifier = Modifier.testTag("backup_plain_include_notes"),
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.primaryAccent,
                            uncheckedColor = palette.textSecondary,
                        ),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Включить личные заметки «Опоры»",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Заметки чувствительны. Без вашего согласия они не попадут в обычную копию, а текущие заметки на устройстве сохранятся при восстановлении такой копии.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("btn_backup_plain_confirm"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryAccent,
                    contentColor = palette.onPrimaryAccent,
                ),
            ) {
                Text("Сохранить копию", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("btn_backup_plain_back"),
                ) {
                    Text("Назад", color = palette.textPrimary)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("btn_backup_plain_cancel"),
                ) {
                    Text("Отмена", color = palette.textPrimary)
                }
            }
        },
    )
}

@Composable
private fun RestorePasswordDialog(
    password: String,
    visible: Boolean,
    busy: Boolean,
    onPasswordChange: (String) -> Unit,
    onToggleVisible: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVelarisPalette.current
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = palette.backgroundTop.copy(alpha = 0.94f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_restore_password_dialog"),
                    shape = RoundedCornerShape(24.dp),
                    color = palette.surface,
                    border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.3f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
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
                            text = "Файл защищён паролем. Введите пароль, чтобы проверить копию и показать её состав. Пароль не сохраняется.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                        )
                        PasswordInput(
                            label = "Пароль",
                            value = password,
                            visible = visible,
                            onValueChange = onPasswordChange,
                            onToggleVisible = onToggleVisible,
                            testTag = "backup_restore_password_input",
                            toggleTestTag = "backup_restore_password_visibility",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = onDismiss,
                                enabled = !busy,
                                modifier = Modifier.testTag("btn_backup_restore_password_cancel"),
                            ) {
                                Text("Отмена", color = palette.textPrimary)
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = onConfirm,
                                enabled = password.isNotEmpty() && !busy,
                                modifier = Modifier.testTag("btn_backup_restore_password_confirm"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = palette.onPrimaryAccent,
                                ),
                            ) {
                                Text("Проверить", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PasswordInput(
    label: String,
    value: String,
    visible: Boolean,
    onValueChange: (String) -> Unit,
    onToggleVisible: () -> Unit,
    testTag: String,
    toggleTestTag: String,
) {
    val palette = LocalVelarisPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(
                onClick = onToggleVisible,
                modifier = Modifier.testTag(toggleTestTag),
            ) {
                Icon(
                    imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "Скрыть пароль" else "Показать пароль",
                    tint = palette.textSecondary,
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    )
}

@Composable
private fun RestorePreviewDialog(
    preview: BackupPreviewInfo,
    busy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = LocalVelarisPalette.current
    val categoryTitles = mapOf(
        BackupManifest.CATEGORY_TRAINING to "история тренировок, дневные планы и программы",
        BackupManifest.CATEGORY_PREFERENCES to "настройки приложения",
        BackupManifest.CATEGORY_BOOK to "книга и позиция чтения",
        BackupManifest.CATEGORY_OPORA_PROGRESS to "прогресс «Опоры»",
        BackupManifest.CATEGORY_OPORA_NOTES to "личные заметки «Опоры»",
        BackupManifest.CATEGORY_REMINDERS to "настройки и расписания напоминаний",
    )
    val categoriesText = preview.categories.joinToString(", ") { categoryTitles[it] ?: it }
    val hasNewCategories = BackupManifest.CATEGORY_OPORA_PROGRESS in preview.categories &&
        BackupManifest.CATEGORY_OPORA_NOTES in preview.categories &&
        BackupManifest.CATEGORY_REMINDERS in preview.categories
    val previewText = buildString {
        append("Текущие данные приложения будут заменены данными из резервной копии. ")
        append("Если восстановление не удастся, приложение вернёт прежние данные.")
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        modifier = Modifier.testTag("restore_confirm_dialog"),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = { Text("Восстановление данных", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("restore_preview_content"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(previewText, style = MaterialTheme.typography.bodyMedium)
                if (preview.isEmergency || preview.emergencyIncomplete) {
                    Text(
                        text = "Это аварийная копия: она может быть неполной (создана после прерванного восстановления). " +
                            preview.emergencyWarnings
                                .filterNot { it.contains("создана после прерванного восстановления", ignoreCase = true) }
                                .joinToString(" "),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("restore_preview_emergency_warning"),
                    )
                }
                HorizontalDivider(color = palette.outline.copy(alpha = 0.22f))
                Text(
                    text = "О копии",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Дата копии: ${preview.createdAtRu}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("restore_preview_date"),
                    )
                    Text(
                        text = "Версия приложения: ${preview.appVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("restore_preview_app_version"),
                    )
                    Text(
                        text = "Формат: ${if (preview.isEncrypted) "защищённая копия с паролем" else "обычная копия без пароля"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.testTag("restore_preview_format"),
                    )
                }
                HorizontalDivider(color = palette.outline.copy(alpha = 0.22f))
                Text(
                    text = "Что в копии",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Тренировок: ${preview.workoutCount}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.primaryAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("restore_preview_workouts"),
                    )
                    Text(
                        text = "Пользовательских программ: ${preview.customProgramCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("restore_preview_programs"),
                    )
                    Text(
                        text = "Прогресс «Опоры»: ${if (preview.hasOporaProgress) "есть" else "нет — текущий сохранится"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("restore_preview_opora_progress"),
                    )
                    Text(
                        text = "Личные заметки «Опоры»: ${if (preview.hasOporaNotes) "включены" else "нет — текущие останутся"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("restore_preview_opora_notes"),
                    )
                    Text(
                        text = "Книга: ${if (preview.hasBook) "есть" else "нет"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("restore_preview_book"),
                    )
                    if (preview.hasBook && !preview.bookTitle.isNullOrBlank()) {
                        Text(
                            text = "Название книги: ${preview.bookTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                        )
                    }
                    Text(
                        text = "Настройки напоминаний: ${if (preview.hasReminderSettings) "есть" else "нет — текущие сохранятся"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("restore_preview_reminders"),
                    )
                }
                if (preview.categories.isNotEmpty() || !hasNewCategories || !preview.hasOporaProgress || !preview.hasReminderSettings) {
                    HorizontalDivider(color = palette.outline.copy(alpha = 0.22f))
                    Text(
                        text = "Что будет заменено",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary,
                        fontWeight = FontWeight.Bold,
                    )
                    if (preview.categories.isNotEmpty()) {
                        Text(
                            text = categoriesText.replaceFirstChar { it.uppercaseChar() } + ".",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("restore_preview_categories"),
                        )
                    }
                    if (!hasNewCategories || !preview.hasOporaProgress || !preview.hasReminderSettings) {
                        Text(
                            text = "Недостающие в копии разделы останутся текущими.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            modifier = Modifier.testTag("restore_preview_legacy_note"),
                        )
                    }
                }
                Text(
                    text = "Защита входа и видимость данных этого устройства не изменятся.",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !busy,
                modifier = Modifier.testTag("btn_confirm_restore"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorAccent,
                    contentColor = palette.onPrimaryAccent,
                ),
            ) {
                Text("Восстановить", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.testTag("btn_cancel_restore"),
            ) {
                Text("Отмена", color = palette.textPrimary)
            }
        },
    )
}

@Composable
private fun BackupBanner(
    text: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onDismiss: () -> Unit,
    testTag: String,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.14f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = color,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Закрыть",
                    tint = color,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
