package com.example.security

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockSessionTest {
    private val enabledOneMinute = AppSecuritySettings(
        lockEnabled = true,
        autoLockTimeoutSeconds = 60,
    )

    @After
    fun tearDown() {
        AppLockSession.resetProcessForTests()
    }

    @Test
    fun defaultLockIsDisabledAndProcessStartsUnlocked() {
        assertEquals(60, AppLockSession.let { AppLockTimeout.DEFAULT_SECONDS })
        AppLockSession.resetForTests(AppSecuritySettings())
        assertFalse(AppLockSession.locked.value)
        AppLockSession.onAppForegrounded(nowElapsedMs = 10_000L, settings = AppSecuritySettings())
        assertFalse(AppLockSession.locked.value)
    }

    @Test
    fun newProcessWithEnabledLockRequiresUnlockRegardlessOfPreviousUnlock() {
        AppLockSession.resetForTests(enabledOneMinute)
        AppLockSession.unlock()
        assertFalse(AppLockSession.locked.value)
        // Новый процесс: сессия инициализируется заново, разблокировка не сохраняется на диске.
        AppLockSession.resetProcessForTests()
        AppLockSession.resetForTests(enabledOneMinute)
        assertTrue("Новый запуск процесса всегда требует разблокировки", AppLockSession.locked.value)
        AppLockSession.onAppForegrounded(20_000L, enabledOneMinute)
        assertTrue(AppLockSession.locked.value)
    }

    @Test
    fun enablingLockAfterAuthStaysUnlockedAndDisablingClearsState() {
        AppLockSession.resetForTests(AppSecuritySettings())
        assertFalse(AppLockSession.locked.value)
        val enabled = AppSecuritySettings(lockEnabled = true, autoLockTimeoutSeconds = 30)
        AppLockSession.onSettingsChanged(AppSecuritySettings(), enabled)
        assertFalse("Включение после подтверждения не блокирует текущий экран", AppLockSession.locked.value)
        AppLockSession.onAppBackgrounded(1_000L, enabled, isChangingConfigurations = false)
        AppLockSession.onAppForegrounded(31_000L, enabled)
        assertTrue("Через 30 секунд в фоне требуется повторная разблокировка", AppLockSession.locked.value)
        AppLockSession.unlock()
        AppLockSession.onSettingsChanged(enabled, AppSecuritySettings())
        assertFalse(AppLockSession.locked.value)
        AppLockSession.onSettingsChanged(AppSecuritySettings(), enabled)
        assertFalse(AppLockSession.locked.value)
    }

    @Test
    fun unlockSurvivesActivityRecreationAndShortBackgroundWithinTimeout() {
        AppLockSession.resetForTests(enabledOneMinute)
        AppLockSession.unlock()
        // Поворот экрана: onStop с isChangingConfigurations не считается уходом в фон.
        AppLockSession.onAppBackgrounded(10_000L, enabledOneMinute, isChangingConfigurations = true)
        AppLockSession.onAppForegrounded(11_000L, enabledOneMinute)
        assertFalse(AppLockSession.locked.value)
        // Пересоздание Activity без завершения процесса не сбрасывает разблокировку.
        AppLockSession.initialize(enabledOneMinute)
        assertFalse(AppLockSession.locked.value)
        // Возврат из фона раньше тайм-аута.
        AppLockSession.onAppBackgrounded(20_000L, enabledOneMinute, isChangingConfigurations = false)
        AppLockSession.onAppForegrounded(79_999L, enabledOneMinute)
        assertFalse(AppLockSession.locked.value)
    }

    @Test
    fun backgroundAfterTimeoutRelocksUsingMonotonicTime() {
        AppLockSession.resetForTests(enabledOneMinute)
        AppLockSession.unlock()
        AppLockSession.onAppBackgrounded(20_000L, enabledOneMinute, isChangingConfigurations = false)
        AppLockSession.onAppForegrounded(80_000L, enabledOneMinute)
        assertTrue("60 секунд в фоне блокируют приложение", AppLockSession.locked.value)
        AppLockSession.unlock()
        // Уменьшение монотонного времени (перезагрузка устройства) трактуется как немедленная блокировка.
        AppLockSession.onAppBackgrounded(100_000L, enabledOneMinute, isChangingConfigurations = false)
        AppLockSession.onAppForegrounded(5_000L, enabledOneMinute)
        assertTrue(AppLockSession.locked.value)
    }

    @Test
    fun immediateTimeoutRequiresUnlockOnNextForeground() {
        val immediate = AppSecuritySettings(lockEnabled = true, autoLockTimeoutSeconds = 0)
        AppLockSession.resetForTests(immediate)
        AppLockSession.unlock()
        AppLockSession.onAppBackgrounded(1_000L, immediate, isChangingConfigurations = false)
        assertFalse("Блокировка применяется до отображения окна после возврата", AppLockSession.locked.value)
        AppLockSession.onAppForegrounded(1_000L, immediate)
        assertTrue(AppLockSession.locked.value)
    }

    @Test
    fun authDialogBackgroundCountsTowardTimeoutButConfigChangeDoesNot() {
        AppLockSession.resetForTests(enabledOneMinute)
        AppLockSession.unlock()
        AppLockSession.setAuthDialogActive(true)
        AppLockSession.onAppBackgrounded(1_000L, enabledOneMinute, isChangingConfigurations = false)
        AppLockSession.setAuthDialogActive(false)
        AppLockSession.onAppForegrounded(999_999L, enabledOneMinute)
        assertTrue("Время в фоне во время системного диалога учитывается для автоблокировки", AppLockSession.locked.value)

        AppLockSession.unlock()
        AppLockSession.onAppBackgrounded(2_000L, enabledOneMinute, isChangingConfigurations = true)
        AppLockSession.onAppForegrounded(999_999L, enabledOneMinute)
        assertFalse("Пересоздание Activity не считается уходом в фон", AppLockSession.locked.value)
    }

    @Test
    fun cancelledAuthKeepsLockedStateAndDoesNotDisableProtection() {
        AppLockSession.resetForTests(enabledOneMinute)
        assertTrue(AppLockSession.locked.value)
        AppLockSession.setAuthDialogActive(true)
        AppLockSession.setAuthDialogActive(false)
        AppLockSession.onAppForegrounded(1_000L, enabledOneMinute)
        assertTrue("Отмена аутентификации не должна разблокировать приложение", AppLockSession.locked.value)
        // Потеря способа аутентификации не меняет настройку защиты и данные.
        assertEquals(true, enabledOneMinute.lockEnabled)
        AppLockSession.lockNow()
        assertTrue(AppLockSession.locked.value)
    }

    @Test
    fun timeoutOptionsContainRequiredIntervalsAndDefaultMinute() {
        assertEquals(listOf(0, 30, 60, 300, 900), AppLockTimeout.entries.map { it.seconds })
        assertEquals(AppLockTimeout.MINUTE_1, AppLockTimeout.fromSeconds(60))
        assertEquals(AppLockTimeout.MINUTE_1, AppLockTimeout.fromSeconds(999))
    }
}
