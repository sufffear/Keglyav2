package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.service.RestoreRecoveryState
import com.example.ui.theme.LocalVelarisPalette

/** Экран проверки/восстановления данных после аварийного завершения процесса. Не показывает личные данные. */
@Composable
internal fun RestoreRecoveryScreen(
    state: RestoreRecoveryState,
    message: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalVelarisPalette.current
    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("restore_recovery_screen"),
        color = palette.backgroundTop,
        contentColor = palette.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = palette.surface,
                border = BorderStroke(1.dp, palette.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state == RestoreRecoveryState.REQUIRES_ATTENTION) {
                        Icon(
                            imageVector = Icons.Default.Restore,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = "Восстановление требует внимания",
                            style = MaterialTheme.typography.headlineSmall,
                            color = palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("restore_recovery_title"),
                        )
                        Text(
                            text = message ?: "Прерванное восстановление данных не завершено. Текущие данные и файл книги сохранены без изменений.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("restore_recovery_message"),
                        )
                        Button(
                            onClick = onRetry,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryAccent,
                                contentColor = palette.onPrimaryAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("btn_retry_restore_recovery"),
                        ) {
                            Text("Повторить восстановление", fontWeight = FontWeight.Bold)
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
                            text = if (state == RestoreRecoveryState.CHECKING) {
                                "Проверка данных после прошлого запуска…"
                            } else {
                                "Восстановление данных…"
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
