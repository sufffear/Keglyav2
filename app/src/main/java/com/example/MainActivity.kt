package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppBuildInfoRepository
import com.example.data.RestoreRecoveryGate
import com.example.reminders.OPEN_PLAN
import com.example.reminders.ReminderScheduler
import com.example.security.AppLockSession
import com.example.security.AppSecuritySettings
import com.example.security.AppSecurityStore
import com.example.security.SystemAuthController
import com.example.security.computeVisibilityProtection
import com.example.service.BenchSessionCoordinator
import com.example.service.RestoreRecoveryState
import com.example.ui.AppLockScreen
import com.example.ui.OPEN_OPORA
import com.example.ui.RestoreRecoveryScreen
import com.example.ui.TechCheckScreen
import com.example.ui.TechCheckViewModel
import com.example.ui.theme.VelarisTheme
import com.example.ui.theme.VelarisThemeId

class MainActivity : FragmentActivity() {
    private val oporaRequests = mutableIntStateOf(0)
    private val planRequests = mutableIntStateOf(0)
    private lateinit var authController: SystemAuthController
    private var authInterruptedOnRecreate = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == OPEN_OPORA) oporaRequests.intValue += 1
        if (intent.action == OPEN_PLAN) planRequests.intValue += 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSecurityStore.init(applicationContext)
        val initialSecurity = AppSecurityStore.current()
        AppLockSession.initialize(initialSecurity)
        authInterruptedOnRecreate = savedInstanceState?.getBoolean(KEY_AUTH_PENDING_ON_SAVE, false) == true
        authController = SystemAuthController(this)
        BenchSessionCoordinator.ensureInitialized(applicationContext)
        applyVisibilityProtection(initialSecurity)

        if (!RestoreRecoveryGate.hasPendingRecoveryOrCleanup(applicationContext)) {
            ReminderScheduler.rescheduleAll(applicationContext)
        }
        if (authInterruptedOnRecreate) {
            android.widget.Toast.makeText(
                this,
                "Системное подтверждение было прервано при пересоздании экрана. Повторите действие.",
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
        if (savedInstanceState == null && intent.action == OPEN_OPORA) oporaRequests.intValue += 1
        if (savedInstanceState == null && intent.action == OPEN_PLAN) planRequests.intValue += 1
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT
            )
        )

        val repository = AppBuildInfoRepository(applicationContext)

        setContent {
            val securitySettings by AppSecurityStore.settings.collectAsStateWithLifecycle()
            val locked by AppLockSession.locked.collectAsStateWithLifecycle()
            val recoveryState by BenchSessionCoordinator.restoreRecoveryState.collectAsStateWithLifecycle()
            val recoveryMessage by BenchSessionCoordinator.restoreRecoveryMessage.collectAsStateWithLifecycle()
            val recoveryIssue by BenchSessionCoordinator.restoreRecoveryIssue.collectAsStateWithLifecycle()
            SideEffect {
                applyVisibilityProtection(securitySettings)
            }

            if (securitySettings.lockEnabled && locked) {
                var authBusy by remember { mutableStateOf(false) }
                var authMessage by remember {
                    mutableStateOf<String?>(
                        if (authInterruptedOnRecreate) {
                            "Системное подтверждение было прервано. Повторите попытку."
                        } else null
                    )
                }
                var canUseDeviceCredential by remember { mutableStateOf(false) }

                fun requestUnlock(forceDeviceCredential: Boolean) {
                    if (authBusy) return
                    authBusy = true
                    authMessage = null
                    authController.request(
                        forceDeviceCredential = forceDeviceCredential,
                        onSuccess = {
                            authBusy = false
                            authMessage = null
                            AppLockSession.unlock()
                        },
                        onFailure = { message ->
                            authBusy = false
                            authMessage = message
                        },
                    )
                }

                VelarisTheme(themeId = VelarisThemeId.DAWN) {
                    AppLockScreen(
                        authBusy = authBusy,
                        authMessage = authMessage,
                        canUseDeviceCredential = canUseDeviceCredential,
                        onUnlock = { requestUnlock(forceDeviceCredential = false) },
                        onUseDeviceCredential = { requestUnlock(forceDeviceCredential = true) },
                        onAuthInfoChanged = { info ->
                            canUseDeviceCredential = info.available && info.hasDeviceCredential
                        },
                    )
                }
            } else if (recoveryState != RestoreRecoveryState.COMPLETED) {
                VelarisTheme(themeId = VelarisThemeId.DAWN) {
                    RestoreRecoveryScreen(
                        state = recoveryState,
                        message = recoveryMessage,
                        onRetry = { BenchSessionCoordinator.retryRestoreRecovery() },
                        issue = recoveryIssue,
                        lockEnabled = securitySettings.lockEnabled,
                        onRequestAuth = { onSuccess, onFailure ->
                            authController.request(
                                forceDeviceCredential = false,
                                onSuccess = onSuccess,
                                onFailure = onFailure,
                            )
                        },
                        onInspectBackup = { uri, password ->
                            BenchSessionCoordinator.inspectRecoveryBackup(
                                applicationContext,
                                uri,
                                password,
                            )
                        },
                        onRestoreBackup = { uri, password ->
                            BenchSessionCoordinator.restoreRecoveryBackup(
                                applicationContext,
                                uri,
                                password,
                            )
                        },
                        onCreateBackup = { uri, options ->
                            BenchSessionCoordinator.createRecoveryBackup(
                                applicationContext,
                                uri,
                                options,
                            )
                        },
                        onResetAll = { authorized ->
                            BenchSessionCoordinator.deleteAllDataAfterRecovery(authorized)
                        },
                    )
                }
            } else {
                val viewModel: TechCheckViewModel = viewModel(
                    factory = TechCheckViewModel.Factory(applicationContext, repository)
                )
                LaunchedEffect(oporaRequests.intValue) {
                    if (oporaRequests.intValue > 0) {
                        viewModel.navigateTo(com.example.ui.VelarisNavDestination.OPORA)
                        oporaRequests.intValue = 0
                    }
                }
                LaunchedEffect(planRequests.intValue) {
                    if (planRequests.intValue > 0) {
                        viewModel.navigateTo(com.example.ui.VelarisNavDestination.PLAN)
                        planRequests.intValue = 0
                    }
                }
                val settings by viewModel.settings.collectAsStateWithLifecycle()

                VelarisTheme(themeId = settings.themeId) {
                    TechCheckScreen(
                        viewModel = viewModel,
                        onRequestAuth = { onSuccess, onFailure ->
                            authController.request(
                                forceDeviceCredential = false,
                                onSuccess = onSuccess,
                                onFailure = onFailure,
                            )
                        },
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val settings = AppSecurityStore.current()
        applyVisibilityProtection(settings)
        AppLockSession.onAppForegrounded(SystemClock.elapsedRealtime(), settings)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::authController.isInitialized) {
            outState.putBoolean(KEY_AUTH_PENDING_ON_SAVE, authController.hasPendingRequest())
        }
    }

    override fun onStop() {
        val settings = AppSecurityStore.current()
        AppLockSession.onAppBackgrounded(
            nowElapsedMs = SystemClock.elapsedRealtime(),
            settings = settings,
            isChangingConfigurations = isChangingConfigurations,
        )
        super.onStop()
    }

    private fun applyVisibilityProtection(settings: AppSecuritySettings) {
        val protection = computeVisibilityProtection(settings, Build.VERSION.SDK_INT)
        if (protection.secureWindow) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            @Suppress("NewApi")
            setRecentsScreenshotEnabled(!protection.hideRecents)
        }
    }

    companion object {
        const val KEY_AUTH_PENDING_ON_SAVE = "velaris_auth_pending_on_save"
    }
}
