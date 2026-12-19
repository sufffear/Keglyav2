package com.example.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.fragment.app.FragmentActivity
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SystemAuthLifecycleTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun setUp() {
        AppLockSession.resetProcessForTests()
        AppSecurityStore.resetInMemoryForTests()
        shadowOf(context.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(true)
    }

    @After fun tearDown() {
        AppLockSession.resetProcessForTests()
    }

    @Test fun destroyingActivityCancelsPendingAuthAndAllowsSafeRetry() {
        val first = Robolectric.buildActivity(FragmentActivity::class.java).create()
        val activity = first.get()
        val controller = SystemAuthController(activity)
        controller.credentialIntentFactoryForTests = { android.content.Intent("com.example.test.CONFIRM_CREDENTIAL") }
        controller.credentialLaunchOverrideForTests = {}
        first.start().resume()
        var successes = 0
        val failures = mutableListOf<String>()
        controller.request(
            forceDeviceCredential = true,
            onSuccess = { successes++ },
            onFailure = { failures += it },
        )
        assertTrue("Запрос должен ожидать системный Keyguard: $failures", controller.hasPendingRequest())
        assertTrue(AppLockSession.isAuthDialogActive())

        // Уничтожение Activity (пересоздание/уход) отменяет ожидание и очищает флаг диалога.
        first.pause().stop().destroy()
        assertFalse("authDialogActive не должен зависать после уничтожения Activity",
            AppLockSession.isAuthDialogActive())
        assertFalse(controller.hasPendingRequest())

        // Запоздавший результат старого запроса не должен считаться успехом.
        controller.handleKeyguardResultForTests(Activity.RESULT_OK)
        assertEquals(0, successes)
        assertFalse(AppLockSession.isAuthDialogActive())

        // Новое окно может безопасно повторить подтверждение.
        val second = Robolectric.buildActivity(FragmentActivity::class.java).create()
        val retry = SystemAuthController(second.get())
        retry.credentialIntentFactoryForTests = { android.content.Intent("com.example.test.CONFIRM_CREDENTIAL") }
        retry.credentialLaunchOverrideForTests = {}
        second.start().resume()
        val retryFailures = mutableListOf<String>()
        retry.request(
            forceDeviceCredential = true,
            onSuccess = { successes++ },
            onFailure = { retryFailures += it },
        )
        assertTrue(retry.hasPendingRequest())
        assertTrue(AppLockSession.isAuthDialogActive())
        retry.handleKeyguardResultForTests(Activity.RESULT_CANCELED)
        assertEquals(0, successes)
        assertEquals(1, retryFailures.size)
        assertFalse(AppLockSession.isAuthDialogActive())
        assertFalse(retry.hasPendingRequest())
        second.pause().stop().destroy()
    }

    @Test fun recreatedActivityWithoutNewRequestIgnoresLateSuccessResult() {
        val first = Robolectric.buildActivity(FragmentActivity::class.java).create()
        val oldController = SystemAuthController(first.get())
        oldController.credentialIntentFactoryForTests = { android.content.Intent("com.example.test.CONFIRM_CREDENTIAL") }
        oldController.credentialLaunchOverrideForTests = {}
        first.start().resume()
        var successes = 0
        oldController.request(true, { successes++ }, {})
        first.pause().stop().destroy()

        val second = Robolectric.buildActivity(FragmentActivity::class.java).create()
        val newController = SystemAuthController(second.get())
        second.start().resume()
        // Без нового запроса у нового экземпляра результат старой системной операции игнорируется.
        newController.handleKeyguardResultForTests(Activity.RESULT_OK)
        assertEquals(0, successes)
        assertFalse(AppLockSession.isAuthDialogActive())
        assertFalse(newController.hasPendingRequest())
        second.pause().stop().destroy()
    }

    @Test fun destroyingActivityCancelsActiveBiometricPromptWithoutSuccess() {
        shadowOf(context.getSystemService(KeyguardManager::class.java)).setIsDeviceSecure(false)
        val first = Robolectric.buildActivity(FragmentActivity::class.java).create()
        val controller = SystemAuthController(first.get())
        first.start().resume()
        var successes = 0
        controller.request(false, { successes++ }, {})
        assertTrue(controller.hasPendingRequest())
        assertTrue(controller.isBiometricPromptActiveForTests())
        assertTrue(AppLockSession.isAuthDialogActive())

        first.pause().stop().destroy()
        assertFalse(controller.isBiometricPromptActiveForTests())
        assertFalse(controller.hasPendingRequest())
        assertFalse(AppLockSession.isAuthDialogActive())
        controller.handleKeyguardResultForTests(Activity.RESULT_OK)
        assertEquals(0, successes)
    }
}
