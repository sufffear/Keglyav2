package com.example.ui

import android.app.KeyguardManager
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.security.AppLockSession
import com.example.security.AppSecuritySettings
import com.example.security.SystemAuthInfo
import com.example.security.computeVisibilityProtection
import com.example.ui.theme.VelarisTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h800dp")
class AppLockScreenUiTest {
    @get:Rule val compose = createComposeRule()
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun setup() {
        AppLockSession.resetProcessForTests()
    }

    @After fun tearDown() {
        AppLockSession.resetProcessForTests()
    }

    @Test fun lockScreenIsNeutralAndCallsUnlockCallbacks() {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        shadowOf(keyguard).setIsDeviceSecure(true)
        var unlockCalls = 0
        var credentialCalls = 0
        compose.setContent {
            VelarisTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AppLockScreen(
                        authBusy = false,
                        authMessage = null,
                        canUseDeviceCredential = true,
                        onUnlock = { unlockCalls++ },
                        onUseDeviceCredential = { credentialCalls++ },
                        authInfoOverride = SystemAuthInfo(true, true, true, "Системное подтверждение"),
                    )
                }
            }
        }
        compose.onNodeWithTag("app_lock_title").assertIsDisplayed()
        compose.onNodeWithText("Velaris защищено").assertIsDisplayed()
        // На экране нет личных данных, истории или заметок.
        compose.onNodeWithTag("nav_home").assertDoesNotExist()
        compose.onNodeWithTag("nav_opora").assertDoesNotExist()
        compose.onNodeWithTag("btn_unlock_app").performClick()
        compose.onNodeWithTag("btn_unlock_device_credential").performClick()
        compose.waitForIdle()
        assertEquals(1, unlockCalls)
        assertEquals(1, credentialCalls)
    }

    @Test fun lockScreenShowsBusyStateWithoutButtons() {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        shadowOf(keyguard).setIsDeviceSecure(true)
        compose.setContent {
            VelarisTheme {
                AppLockScreen(
                    authBusy = true,
                    authMessage = "Ожидание",
                    canUseDeviceCredential = true,
                    onUnlock = {},
                    onUseDeviceCredential = {},
                    authInfoOverride = SystemAuthInfo(true, true, true, "Системное подтверждение"),
                )
            }
        }
        compose.onNodeWithTag("app_lock_progress").assertIsDisplayed()
        compose.onNodeWithTag("btn_unlock_app").assertDoesNotExist()
        compose.onNodeWithTag("app_lock_message").assertExists()
    }

    @Test fun lockScreenOffersSecuritySettingsWhenNoAuthAvailable() {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        shadowOf(keyguard).setIsDeviceSecure(false)
        compose.setContent {
            VelarisTheme {
                AppLockScreen(
                    authBusy = false,
                    authMessage = null,
                    canUseDeviceCredential = false,
                    onUnlock = {},
                    onUseDeviceCredential = {},
                    authInfoOverride = SystemAuthInfo(false, false, false, "Настройте защиту устройства"),
                )
            }
        }
        compose.onNodeWithTag("app_lock_unavailable_message").assertExists()
        compose.onNodeWithTag("btn_open_security_settings").assertExists()
        compose.onNodeWithTag("btn_unlock_app").assertDoesNotExist()
    }

    @Test fun visibilityPolicyLinksOldAndroidAndForcesHiddenRecentsUnderLock() {
        val defaults = computeVisibilityProtection(AppSecuritySettings(), sdkInt = 33)
        assertFalse(defaults.secureWindow)
        assertFalse(defaults.hideRecents)

        val oldRecents = computeVisibilityProtection(
            AppSecuritySettings(hideRecentApps = true), sdkInt = 28
        )
        assertTrue("Android до 13 использует FLAG_SECURE для скрытия недавних", oldRecents.secureWindow)
        assertTrue(oldRecents.hideRecents)

        val newRecents = computeVisibilityProtection(
            AppSecuritySettings(hideRecentApps = true), sdkInt = 33
        )
        assertFalse("На Android 13+ снимки экрана не блокируются только из-за скрытия недавних", newRecents.secureWindow)
        assertTrue(newRecents.hideRecents)

        val newScreenshots = computeVisibilityProtection(
            AppSecuritySettings(blockScreenshots = true), sdkInt = 33
        )
        assertTrue(newScreenshots.secureWindow)
        assertFalse(newScreenshots.hideRecents)

        val lockForcesRecents = computeVisibilityProtection(
            AppSecuritySettings(lockEnabled = true), sdkInt = 36
        )
        assertTrue("Блокировка приложения скрывает содержимое в списке недавних", lockForcesRecents.hideRecents)
        assertFalse(lockForcesRecents.secureWindow)

        val lockOld = computeVisibilityProtection(
            AppSecuritySettings(lockEnabled = true), sdkInt = 28
        )
        assertTrue(lockOld.hideRecents)
        assertTrue(lockOld.secureWindow)
    }
}
