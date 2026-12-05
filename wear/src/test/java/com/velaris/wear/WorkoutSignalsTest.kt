package com.velaris.wear

import android.content.Intent
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibratorManager
import androidx.test.core.app.ApplicationProvider
import com.example.domain.RunStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class WorkoutSignalsTest {
    private val app = ApplicationProvider.getApplicationContext<VelarisApplication>()

    @Test
    fun settingsPersistIndependentSwitchesAndEachSelectedPattern() {
        val settings = SignalSettings(app)
        assertEquals(SignalOptions(), settings.options.value)
        val chosen = SignalOptions(
            custom = mapOf(WorkoutCue.CONTRACTION to PulsePattern(3, 170, 95)),
            vibration = false,
            sound = true,
            mode = VibrationMode.NOTIFICATION,
            extended = setOf(WorkoutCue.RELAXATION, WorkoutCue.INTERRUPTED),
            metronome = true,
            cueVolume = 90,
            metronomeVolume = 20,
            tactileRhythm = false
        )
        settings.update(chosen)
        assertEquals(chosen, SignalSettings(app).options.value)
    }

    @Test
    fun profilesChangeChannelsAndPreserveIndividualVolumeLevels() {
        val options = SignalOptions(vibration = false, cueVolume = 95, metronomeVolume = 22)
        val rhythm = options.withProfile(SignalProfile.RHYTHM)
        assertEquals(options.copy(sound = true, metronome = true, tactileRhythm = false), rhythm)
        val quiet = rhythm.withProfile(SignalProfile.QUIET)
        assertEquals(options.copy(vibration = true), quiet)
    }

    @Test
    fun patternsAreDistinctAndPhaseCuesFitEvenWithSchedulerDelay() {
        val patterns = WorkoutCue.entries.flatMap { listOf(it.standard, it.extended) }
        assertEquals(12, patterns.distinct().size)
        assertTrue(patterns.all { it.sum() < 1_000 && it.first() == 0L })
        for (cue in listOf(WorkoutCue.CONTRACTION, WorkoutCue.CONTRACTION_RHYTHM)) {
            assertTrue(listOf(cue.standard, cue.extended).all { it.size == (if (cue == WorkoutCue.CONTRACTION) 6 else 4) })
        }
        for (cue in listOf(WorkoutCue.RELAXATION, WorkoutCue.RELAXATION_RHYTHM)) {
            assertTrue(listOf(cue.standard, cue.extended).all { it.size == 2 })
        }
        val phasePatterns = listOf(WorkoutCue.CONTRACTION, WorkoutCue.RELAXATION)
            .flatMap { listOf(it.standard, it.extended) }
        assertTrue(phasePatterns.all { it.sum() + 300 < 1_000 })
        assertTrue(WorkoutCue.CONTRACTION.amplitude > WorkoutCue.CONTRACTION_RHYTHM.amplitude)
        assertTrue(WorkoutCue.RELAXATION.amplitude > WorkoutCue.RELAXATION_RHYTHM.amplitude)
        assertTrue(WorkoutCue.CONTRACTION.standard.sum() > WorkoutCue.CONTRACTION_RHYTHM.extended.sum())
        assertTrue(WorkoutCue.RELAXATION.standard.sum() > WorkoutCue.RELAXATION_RHYTHM.extended.sum())
    }

    @Test
    fun customCountsFitShortPhasesIncludingGaps() {
        for (gap in listOf(80, 100)) {
            for (count in 1..4) {
                val max = (690 - (count - 1) * gap) / count
                val pattern = PulsePattern(count, max, 75)
                assertTrue(pattern.fits(gap))
                assertFalse(pattern.copy(duration = max + 1).fits(gap))
                assertEquals(count * 2, pattern.timings(gap).size)
                assertTrue(pattern.timings(gap).sum() <= 690)
            }
        }
    }

    @Test
    fun delayedTestUsesServiceAndStopsAfterPlaybackWithoutStartingAWorkout() {
        val vibrator = shadowOf(app.getSystemService(VibratorManager::class.java).defaultVibrator)
        vibrator.setHasVibrator(true)
        val intent = Intent(app, WorkoutService::class.java)
            .putExtra(WorkoutService.EXTRA_TEST_CUE, WorkoutCue.CONTRACTION.name)
        val controller = Robolectric.buildService(WorkoutService::class.java, intent)
            .create().startCommand(0, 1)
        val service = shadowOf(controller.get())
        val looper = shadowOf(Looper.getMainLooper())

        looper.idleFor(Duration.ofMillis(4_999))
        assertFalse(vibrator.isVibrating)
        assertFalse(service.isStoppedBySelf)
        looper.idleFor(Duration.ofMillis(1))
        assertTrue(vibrator.isVibrating)
        assertEquals(VibrationAttributes.USAGE_ALARM, (vibrator.vibrationAttributesFromLastVibration as VibrationAttributes).usage)
        assertFalse(service.isStoppedBySelf)
        looper.idleFor(Duration.ofMillis(WorkoutCue.CONTRACTION.standard.sum() + 40))
        assertTrue(service.isStoppedBySelf)
        assertEquals(RunStatus.IDLE, app.session.state.value.status)
        assertTrue(app.history.list().isEmpty())
        controller.destroy()
    }

    @Test
    fun vibrationSwitchControlsActualAndroidRequest() {
        val vibrator = shadowOf(app.getSystemService(VibratorManager::class.java).defaultVibrator)
        vibrator.setHasVibrator(true)
        app.signals.play(WorkoutCue.RELAXATION, SignalOptions(vibration = false))
        assertFalse(vibrator.isVibrating)
        app.signals.play(WorkoutCue.RELAXATION, SignalOptions(mode = VibrationMode.NOTIFICATION))
        assertTrue(vibrator.isVibrating)
        assertEquals(VibrationAttributes.USAGE_NOTIFICATION, (vibrator.vibrationAttributesFromLastVibration as VibrationAttributes).usage)
        app.signals.cancel()
        assertFalse(vibrator.isVibrating)
    }

    @Test
    fun tactileRhythmHonorsBothVibrationSwitches() {
        val vibrator = shadowOf(app.getSystemService(VibratorManager::class.java).defaultVibrator)
        vibrator.setHasVibrator(true)
        val cue = WorkoutCue.CONTRACTION_RHYTHM
        app.signals.playTactileRhythm(cue, SignalOptions(vibration = false))
        assertFalse(vibrator.isVibrating)
        app.signals.playTactileRhythm(cue, SignalOptions(tactileRhythm = false))
        assertFalse(vibrator.isVibrating)
        app.signals.playTactileRhythm(cue, SignalOptions())
        assertTrue(vibrator.isVibrating)
    }
}
