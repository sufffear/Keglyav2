package com.example.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.security.SystemAuthInfo
import com.example.security.describeSystemAuth
import com.example.ui.theme.LocalVelarisPalette

/**
 * Нейтральный экран блокировки. Не содержит личных данных и не показывает содержимое приложения
 * до успешного системного подтверждения.
 */
@Composable
internal fun AppLockScreen(
    authBusy: Boolean,
    authMessage: String?,
    canUseDeviceCredential: Boolean,
    onUnlock: () -> Unit,
    onUseDeviceCredential: () -> Unit,
    modifier: Modifier = Modifier,
    authInfoOverride: SystemAuthInfo? = null,
    onAuthInfoChanged: (SystemAuthInfo) -> Unit = {},
) {
    val context = LocalContext.current
    val palette = LocalVelarisPalette.current
    var authInfo by remember { mutableStateOf(authInfoOverride ?: describeSystemAuth(context)) }
    val onInfoChanged by rememberUpdatedState(onAuthInfoChanged)

    LifecycleResumeEffect(context) {
        val refreshed = authInfoOverride ?: describeSystemAuth(context)
        authInfo = refreshed
        onInfoChanged(refreshed)
        onPauseOrDispose { }
    }
    BackHandler(enabled = true) {
        // Намеренно поглощаем «Назад», чтобы не раскрыть личный экран из-под блокировки.
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("app_lock_screen"),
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
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = palette.primaryAccent,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("app_lock_icon"),
                    )
                    Text(
                        text = "Velaris защищено",
                        style = MaterialTheme.typography.headlineSmall,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("app_lock_title"),
                    )
                    Text(
                        text = "Личные данные откроются после системного подтверждения.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("app_lock_subtitle"),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (authBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = palette.primaryAccent,
                            strokeWidth = 3.dp,
                        )
                        Text(
                            text = "Ожидание подтверждения…",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            modifier = Modifier.testTag("app_lock_progress"),
                        )
                    } else if (authInfo.available) {
                        Button(
                            onClick = onUnlock,
                            enabled = !authBusy,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryAccent,
                                contentColor = palette.onPrimaryAccent,
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("btn_unlock_app"),
                        ) {
                            Text("Разблокировать", fontWeight = FontWeight.Bold)
                        }
                        if (canUseDeviceCredential) {
                            OutlinedButton(
                                onClick = onUseDeviceCredential,
                                enabled = !authBusy,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_unlock_device_credential"),
                            ) {
                                Text("Ввести пароль устройства", color = palette.textPrimary)
                            }
                        }
                    } else {
                        Text(
                            text = authInfo.descriptionRu,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warningAccent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("app_lock_unavailable_message"),
                        )
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_SECURITY_SETTINGS)
                                runCatching { context.startActivity(intent) }
                            },
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_security_settings"),
                        ) {
                            Text("Открыть настройки безопасности", color = palette.textPrimary)
                        }
                    }
                    if (authMessage != null) {
                        Text(
                            text = authMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.errorAccent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("app_lock_message"),
                        )
                    }
                    if (authInfo.available) {
                        Text(
                            text = "Защита действует и без интернета. Пароли и биометрия хранятся только системой Android.",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
