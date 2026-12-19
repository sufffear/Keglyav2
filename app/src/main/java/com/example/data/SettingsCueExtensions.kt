package com.example.data

import com.example.domain.SoundCueEvent
import com.example.domain.VibrationEvent

fun BenchSignalSettings.isSoundCueEnabled(event: SoundCueEvent): Boolean = when (event) {
    SoundCueEvent.PREPARATION -> soundPreparationEnabled
    SoundCueEvent.CONTRACTION_START -> soundContractionEnabled
    SoundCueEvent.RELAXATION_START -> soundRelaxationEnabled
    SoundCueEvent.MIDPOINT -> soundMidpointEnabled
    SoundCueEvent.LAST_REPETITION -> soundLastRepetitionEnabled
    SoundCueEvent.COMPLETION -> soundCompletionEnabled
}

fun BenchSignalSettings.withSoundCue(event: SoundCueEvent, enabled: Boolean): BenchSignalSettings = when (event) {
    SoundCueEvent.PREPARATION -> copy(soundPreparationEnabled = enabled)
    SoundCueEvent.CONTRACTION_START -> copy(soundContractionEnabled = enabled)
    SoundCueEvent.RELAXATION_START -> copy(soundRelaxationEnabled = enabled)
    SoundCueEvent.MIDPOINT -> copy(soundMidpointEnabled = enabled)
    SoundCueEvent.LAST_REPETITION -> copy(soundLastRepetitionEnabled = enabled)
    SoundCueEvent.COMPLETION -> copy(soundCompletionEnabled = enabled)
}

fun BenchSignalSettings.isVibrationEventEnabled(event: VibrationEvent): Boolean =
    vibrationMasterEnabled && when (event) {
        VibrationEvent.PREPARATION -> vibrationPreparationEnabled
        VibrationEvent.CONTRACTION -> vibrationContractionEnabled
        VibrationEvent.RELAXATION -> vibrationRelaxationEnabled
        VibrationEvent.TRANSITION -> vibrationTransitionEnabled
        VibrationEvent.COMPLETION -> vibrationCompletionEnabled
    }

fun BenchSignalSettings.withVibrationEvent(event: VibrationEvent, enabled: Boolean): BenchSignalSettings {
    val updated = when (event) {
        VibrationEvent.PREPARATION -> copy(vibrationPreparationEnabled = enabled)
        VibrationEvent.CONTRACTION -> copy(vibrationContractionEnabled = enabled)
        VibrationEvent.RELAXATION -> copy(vibrationRelaxationEnabled = enabled)
        VibrationEvent.TRANSITION -> copy(vibrationTransitionEnabled = enabled)
        VibrationEvent.COMPLETION -> copy(vibrationCompletionEnabled = enabled)
    }
    // Совместимость со старыми ключами и прежними потребителями.
    return updated.copy(
        vibrationEnabled = updated.vibrationContractionEnabled,
        transitionVibrationEnabled = updated.vibrationTransitionEnabled,
    )
}

fun BenchSignalSettings.anyVibrationEnabled(): Boolean =
    vibrationMasterEnabled && (
        vibrationPreparationEnabled || vibrationContractionEnabled || vibrationRelaxationEnabled ||
            vibrationTransitionEnabled || vibrationCompletionEnabled
        )
