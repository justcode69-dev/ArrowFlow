package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.sin

class GameAudioManager private constructor(private val context: Context) {

    companion object {
        @Volatile
        private var INSTANCE: GameAudioManager? = null

        fun getInstance(context: Context): GameAudioManager {
            return INSTANCE ?: synchronized(this) {
                val appCtx = context.applicationContext
                val instance = GameAudioManager(appCtx)
                INSTANCE = instance
                instance
            }
        }
    }

    private val audioScope = CoroutineScope(Dispatchers.Default)
    
    var isSfxEnabled: Boolean = true
    var isMusicEnabled: Boolean = true
    var masterVolume: Float = 0.8f

    private fun shouldPlayAudio(): Boolean {
        val hardware = android.os.Build.HARDWARE.lowercase()
        val product = android.os.Build.PRODUCT.lowercase()
        val model = android.os.Build.MODEL.lowercase()
        val fingerprint = android.os.Build.FINGERPRINT.lowercase()
        val brand = android.os.Build.BRAND.lowercase()
        val device = android.os.Build.DEVICE.lowercase()

        return !(hardware.contains("goldfish") ||
                hardware.contains("ranchu") ||
                product.contains("sdk") ||
                product.contains("emulator") ||
                product.contains("simulator") ||
                model.contains("emulator") ||
                model.contains("android sdk") ||
                brand.startsWith("generic") ||
                device.startsWith("generic") ||
                fingerprint.startsWith("generic") ||
                fingerprint.startsWith("unknown"))
    }

    // --- PROCEDURAL AUDIO SYNTHESIZER ENGINE (SINE WAVE DYNAMICS) ---

    private fun synthesizeTone(
        frequencyStart: Float,
        frequencyEnd: Float,
        durationMs: Int,
        amplitude: Float = 0.5f,
        type: String = "sine"
    ) {
        if (!isSfxEnabled || !shouldPlayAudio()) return

        audioScope.launch {
            val sampleRate = 22050
            val numSamples = (sampleRate * (durationMs / 1000f)).toInt()
            val generatedSnd = ShortArray(numSamples)

            for (i in 0 until numSamples) {
                val t = i.toFloat() / sampleRate
                val progress = i.toFloat() / numSamples
                val currentFreq = frequencyStart + (frequencyEnd - frequencyStart) * progress
                
                val angle = 2.0 * Math.PI * currentFreq * t
                val sampleValue = when (type) {
                    "square" -> if (sin(angle) >= 0) 1.0 else -1.0
                    "triangle" -> {
                        val pos = (angle % (2.0 * Math.PI)) / (2.0 * Math.PI)
                        if (pos < 0.25) 4.0 * pos
                        else if (pos < 0.75) 2.0 - 4.0 * pos
                        else -4.0 + 4.0 * pos
                    }
                    else -> sin(angle) // default Sine
                }

                // Volume envelope to prevent popping/clicking artifacts
                val envelope = when {
                    progress < 0.1f -> progress / 0.1f // Fade in
                    progress > 0.8f -> (1f - progress) / 0.2f // Fade out
                    else -> 1f
                }

                val finalVal = (sampleValue * 32767.0 * amplitude * masterVolume * envelope).toInt()
                generatedSnd[i] = finalVal.coerceIn(-32768, 32767).toShort()
            }

            try {
                val minBufferSize = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )

                val audioTrackBuilder = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(numSamples * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)

                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    val attributionContext = try {
                        context.createAttributionContext("audio")
                    } catch (e: Exception) {
                        context
                    }
                    audioTrackBuilder.setContext(attributionContext)
                }

                val audioTrack = audioTrackBuilder.build()

                audioTrack.write(generatedSnd, 0, numSamples)
                audioTrack.play()
                
                // Allow the track to play fully before releasing resources
                kotlinx.coroutines.delay(durationMs.toLong() + 50)
                audioTrack.stop()
                audioTrack.release()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    // --- GAMEPLAY TRIGGERS ---

    fun playTap() {
        synthesizeTone(600f, 600f, 40, 0.4f, "sine")
    }

    fun playRotate() {
        synthesizeTone(450f, 550f, 60, 0.5f, "triangle")
    }

    fun playLaserPropagation() {
        // Fast upward frequency slide
        synthesizeTone(300f, 900f, 150, 0.3f, "sine")
    }

    fun playLoopError() {
        // Deep buzzy alarm sound
        synthesizeTone(150f, 100f, 250, 0.6f, "square")
    }

    fun playVictory() {
        // Arpeggiated chime sequence
        audioScope.launch {
            if (!isSfxEnabled) return@launch
            synthesizeTone(261.63f, 261.63f, 100, 0.5f, "sine") // C
            kotlinx.coroutines.delay(110)
            synthesizeTone(329.63f, 329.63f, 100, 0.5f, "sine") // E
            kotlinx.coroutines.delay(110)
            synthesizeTone(392.00f, 392.00f, 100, 0.5f, "sine") // G
            kotlinx.coroutines.delay(110)
            synthesizeTone(523.25f, 523.25f, 300, 0.6f, "sine") // High C
        }
    }

    fun playDefeat() {
        // Falling dejection drop
        audioScope.launch {
            if (!isSfxEnabled) return@launch
            synthesizeTone(392.00f, 311.13f, 150, 0.5f, "triangle") // G to E Flat
            kotlinx.coroutines.delay(160)
            synthesizeTone(311.13f, 220.00f, 250, 0.5f, "triangle") // E Flat to A
        }
    }

    fun playUnlock() {
        synthesizeTone(500f, 1000f, 200, 0.5f, "triangle")
    }

    // --- MUSIC LAYER (MOCKED LOOP GENERATOR USING CONSTANT LOW SINE VIBES) ---

    private var backgroundMusicTrack: AudioTrack? = null
    private var isPlayingAmbientMusic = false

    fun startAmbientBackgroundMusic() {
        if (!isMusicEnabled || isPlayingAmbientMusic || !shouldPlayAudio()) return
        isPlayingAmbientMusic = true

        audioScope.launch {
            val sampleRate = 16000
            // Generate a 4-second looping ambient drone sound
            val durationMs = 4000
            val numSamples = (sampleRate * (durationMs / 1000f)).toInt()
            val generatedSnd = ShortArray(numSamples)

            for (i in 0 until numSamples) {
                val t = i.toFloat() / sampleRate
                // Ambient drone mixing multiple low frequencies (Chord Cmaj7: C=130.81Hz, E=164.81Hz, G=196.00Hz, B=246.94Hz)
                val cVal = sin(2.0 * Math.PI * 130.81 * t)
                val eVal = sin(2.0 * Math.PI * 164.81 * t)
                val gVal = sin(2.0 * Math.PI * 196.00 * t)
                val mixed = (cVal + eVal * 0.5 + gVal * 0.3) / 1.8
                
                // Lowpass filter / fade at loop ends to crossfade
                var fade = 1.0
                val borderSamples = 4000
                if (i < borderSamples) {
                    fade = i.toDouble() / borderSamples
                } else if (i > numSamples - borderSamples) {
                    fade = (numSamples - i).toDouble() / borderSamples
                }

                generatedSnd[i] = (mixed * 32767.0 * 0.15 * masterVolume * fade).toInt().toShort()
            }

            try {
                val backgroundMusicTrackBuilder = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        FormatBuilder()
                    )
                    .setBufferSizeInBytes(numSamples * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)

                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    val attributionContext = try {
                        context.createAttributionContext("audio")
                    } catch (e: Exception) {
                        context
                    }
                    backgroundMusicTrackBuilder.setContext(attributionContext)
                }

                backgroundMusicTrack = backgroundMusicTrackBuilder.build()

                backgroundMusicTrack?.write(generatedSnd, 0, numSamples)
                backgroundMusicTrack?.setLoopPoints(0, numSamples, -1) // loop infinitely
                backgroundMusicTrack?.play()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun FormatBuilder() = AudioFormat.Builder()
        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setSampleRate(16000)
        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
        .build()

    fun stopAmbientBackgroundMusic() {
        isPlayingAmbientMusic = false
        try {
            backgroundMusicTrack?.stop()
            backgroundMusicTrack?.release()
            backgroundMusicTrack = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
