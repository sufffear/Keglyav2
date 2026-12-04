import com.example.domain.MetronomeTickStyle
import com.example.domain.SignalType
import com.example.domain.SoundPack
import com.example.domain.SoundSynthesisSpec
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.nio.file.Path

// Render Velaris mobile's Soft Velvet cues as PCM WAV for SoundPool on the watch.
fun main(args: Array<String>) {
    val directory = Path.of(args.single())
    val samples = mapOf(
        "cue_contraction" to SignalType.CONTRACTION,
        "cue_relaxation" to SignalType.RELAXATION,
        "cue_completed" to SignalType.SET_COMPLETED,
        "cue_metronome" to SignalType.METRONOME_TICK
    )
    val rate = SoundSynthesisSpec.SAMPLE_RATE_HZ
    for ((name, signal) in samples) {
        val pattern = SoundSynthesisSpec.resolveSignalPattern(SoundPack.SOFT, signal, MetronomeTickStyle.SOFT)
        val pcm = SoundSynthesisSpec.synthesizePcm16(pattern, 1f)
        val bytes = pcm.size * 2
        val wav = ByteBuffer.allocate(44 + bytes).order(ByteOrder.LITTLE_ENDIAN)
        wav.put("RIFF".toByteArray()).putInt(36 + bytes).put("WAVEfmt ".toByteArray())
        wav.putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        wav.put("data".toByteArray()).putInt(bytes)
        pcm.forEach { wav.putShort(it) }
        Files.write(directory.resolve("$name.wav"), wav.array())
        println("$name ${pattern.totalDurationMs} ms")
    }
}
