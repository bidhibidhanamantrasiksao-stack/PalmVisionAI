package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.*
import kotlin.math.cos
import kotlin.math.sin

object CosmicAmbientPlayer {
    private const val TAG = "CosmicAmbientPlayer"
    private const val SAMPLE_RATE = 22050

    private var audioTrack: AudioTrack? = null
    private var playJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    @Volatile
    private var isPlaying = false
    
    @Volatile
    private var targetVolume = 0f
    
    private var currentVolume = 0f

    @Synchronized
    fun start() {
        if (isPlaying) {
            targetVolume = 1f // Ensure target is active
            return
        }
        isPlaying = true
        targetVolume = 1f

        playJob = scope.launch {
            try {
                val minBufferSize = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                val bufferSize = (minBufferSize * 2).coerceAtLeast(2048)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack = track
                track.play()

                val buffer = ShortArray(1024)
                
                // Audio synthesis variables
                var phaseBase = 0.0
                var phaseFifth = 0.0
                var phaseBeating = 0.0
                
                var chimePhase = 0.0
                var chimeEnv = 0f
                var chimeFreq = 440.0
                
                var sampleCounter = 0L

                // Scale of beautiful celestial chimes (E4, G4, A4, C5, D5, E5)
                val pentatonicScale = doubleArrayOf(329.63, 392.00, 440.00, 523.25, 587.33, 659.25)

                while (isActive && isPlaying) {
                    // Smooth volume crossfade (Fading in/out over 2-3 seconds)
                    // Fades at ~0.01 per buffer loop (~46ms per loop)
                    if (currentVolume < targetVolume) {
                        currentVolume += 0.015f
                        if (currentVolume > targetVolume) currentVolume = targetVolume
                    } else if (currentVolume > targetVolume) {
                        currentVolume -= 0.015f
                        if (currentVolume < targetVolume) currentVolume = targetVolume
                    }

                    // Stop early if fully faded out
                    if (currentVolume <= 0f && targetVolume == 0f) {
                        break
                    }

                    for (i in buffer.indices) {
                        val t = sampleCounter / SAMPLE_RATE.toDouble()

                        // 1. Core Grounding Drone (75.0 Hz - deep space resonance)
                        val waveBase = sin(phaseBase) * 0.25
                        phaseBase += 2.0 * Math.PI * 75.0 / SAMPLE_RATE
                        if (phaseBase > 2.0 * Math.PI) phaseBase -= 2.0 * Math.PI

                        // 2. Harmonic Fifth (112.5 Hz - representing cosmic alignment)
                        val waveFifth = sin(phaseFifth) * 0.15
                        phaseFifth += 2.0 * Math.PI * 112.5 / SAMPLE_RATE
                        if (phaseFifth > 2.0 * Math.PI) phaseFifth -= 2.0 * Math.PI

                        // 3. Gentle Binaural Beating (75.3 Hz - slowly pulsating "space wind" effect at 0.3Hz)
                        val waveBeating = sin(phaseBeating) * 0.18
                        phaseBeating += 2.0 * Math.PI * 75.3 / SAMPLE_RATE
                        if (phaseBeating > 2.0 * Math.PI) phaseBeating -= 2.0 * Math.PI

                        // 4. Low-Frequency Oscillators (LFOs) to swell the drone volume gently (Deep space breathing)
                        val lfoSwell = sin(2.0 * Math.PI * 0.05 * t) * 0.25 + 0.75 // 0.05 Hz cycle
                        val droneMix = (waveBase + waveFifth + waveBeating) * lfoSwell

                        // 5. Light Celestial Chimes with exponential decay
                        var chimeMix = 0.0
                        if (chimeEnv > 0.001f) {
                            chimeMix = sin(chimePhase) * chimeEnv * 0.12
                            chimePhase += 2.0 * Math.PI * chimeFreq / SAMPLE_RATE
                            if (chimePhase > 2.0 * Math.PI) chimePhase -= 2.0 * Math.PI
                            
                            // Smooth chime decay
                            chimeEnv *= 0.9996f 
                        }

                        // Trigger chime randomly every 6 to 10 seconds (avg ~150,000 samples)
                        if (sampleCounter > 0 && sampleCounter % (SAMPLE_RATE * 8) == 0L) {
                            chimeFreq = pentatonicScale.random()
                            chimeEnv = 0.8f
                            chimePhase = 0.0
                        }

                        // Combine everything at a peaceful, non-distracting low volume by default (0.15 master scaling)
                        val finalWave = (droneMix + chimeMix) * 0.15 * currentVolume
                        
                        // Convert double wave (-1.0 to 1.0) to 16-bit PCM short
                        val sampleShort = (finalWave * 32767.0).toInt().coerceIn(-32768, 32767)
                        buffer[i] = sampleShort.toShort()
                        
                        sampleCounter++
                    }

                    // Write buffer synchronously to AudioTrack
                    val result = track.write(buffer, 0, buffer.size)
                    if (result < 0) {
                        Log.w(TAG, "AudioTrack write error: $result")
                        break
                    }
                }

                try {
                    track.stop()
                    track.release()
                } catch (e: Exception) {
                    Log.e(TAG, "Exception while stopping AudioTrack: ${e.message}")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Exception in AudioTrack generation loop: ${e.message}", e)
            } finally {
                isPlaying = false
            }
        }
    }

    @Synchronized
    fun stop() {
        targetVolume = 0f
        // Let it run to fade out currentVolume smoothly. The loop itself will terminate once currentVolume reaches 0f.
        scope.launch {
            delay(1500) // Delay to complete the smooth volume fade out
            if (targetVolume == 0f) {
                isPlaying = false
                playJob?.cancel()
                playJob = null
                try {
                    audioTrack?.stop()
                    audioTrack?.release()
                } catch (e: Exception) {
                    // Ignore already stopped/released
                }
                audioTrack = null
                currentVolume = 0f
            }
        }
    }
}
