package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.WeaponType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Low-latency procedural PCM audio synthesizer for Revenge City:
 * - Dynamic urban/synthwave music (menu ambient & gameplay groove)
 * - Live modular car engine RPM/gear growl, nitro jet, tire drift screech, horn & crash impacts
 * - Surface-aware footstep SFX (asphalt, park grass, desert sand, harbor wood piers)
 * - Weapon fire, barrel explosions, pickups & mission fanfare
 */
class AudioEngine {

    private val sampleRate = 22050
    private val blockSize = 512

    @Volatile var musicEnabled: Boolean = true
    @Volatile var sfxEnabled: Boolean = true
    @Volatile var isPaused: Boolean = false
    @Volatile var isLoadingMusicActive: Boolean = false
    @Volatile var isInCityGameplay: Boolean = false
    @Volatile var isDriving: Boolean = false
    @Volatile var engineRpmNorm: Float = 0f
    @Volatile var engineThrottle: Float = 0f
    @Volatile var isDrifting: Boolean = false
    @Volatile var isNitro: Boolean = false
    @Volatile var wantedLevel: Int = 0

    @Volatile private var running = true
    private var audioTrack: AudioTrack? = null
    private var workerThread: Thread? = null

    private data class OneShot(
        var kind: Int, // 1=step, 2=gun, 3=explosion, 4=crash, 5=horn, 6=pickup, 7=mission
        var elapsed: Float,
        var duration: Float,
        var param1: Float, // surface / weaponId / intensity
        var param2: Float
    )

    private val shotLock = Any()
    private val activeShots = mutableListOf<OneShot>()

    // Synth phases
    private var musicTimeSec = 0.0
    private var engPhase1 = 0.0
    private var engPhase2 = 0.0
    private var engPhaseSub = 0.0
    private var driftPhase = 0.0
    private var rngState = 0x5A17C93B

    init {
        startEngineThread()
    }

    private fun nextNoise(): Float {
        rngState = rngState xor (rngState shl 13)
        rngState = rngState xor (rngState ushr 17)
        rngState = rngState xor (rngState shl 5)
        return ((rngState and 0xFFFF) / 32768f) - 1f
    }

    private fun startEngineThread() {
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) return

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, blockSize * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                track.release()
                return
            }

            track.play()
            audioTrack = track

            val pcm = ShortArray(blockSize)
            workerThread = Thread({
                val invSr = 1.0 / sampleRate.toDouble()
                // E Phrygian aggressive dark bass progression (E1, E1, F1, G1, E1, F1, D1, C1)
                val bassNotes = floatArrayOf(41.20f, 41.20f, 43.65f, 49.00f, 41.20f, 43.65f, 36.71f, 32.70f)
                val stabNotes = floatArrayOf(164.81f, 174.61f, 164.81f, 246.94f, 196.00f, 174.61f, 220.00f, 261.63f)

                while (running) {
                    val musicNow = musicEnabled && isLoadingMusicActive
                    if (isPaused || (!musicNow && !sfxEnabled)) {
                        try {
                            Thread.sleep(28L)
                        } catch (_: InterruptedException) {
                            break
                        }
                        continue
                    }

                    val driveNow = isInCityGameplay && isDriving && sfxEnabled
                    val rpm = engineRpmNorm.coerceIn(0f, 1f)
                    val throt = engineThrottle.coerceIn(0f, 1f)
                    val drifting = driveNow && isDrifting
                    val nitro = driveNow && isNitro

                    val shotsSnapshot: Array<OneShot>
                    synchronized(shotLock) {
                        val it = activeShots.iterator()
                        while (it.hasNext()) {
                            val s = it.next()
                            if (s.elapsed >= s.duration) it.remove()
                        }
                        shotsSnapshot = activeShots.toTypedArray()
                    }

                    for (i in 0 until blockSize) {
                        var mix = 0f

                        // 1. Aggressive Loading-Only Industrial / Trap-Synthwave Soundtrack (142 BPM)
                        // Completely silent during gameplay and non-loading screens.
                        if (musicNow) {
                            val t = musicTimeSec
                            val stepDur = 60.0 / 142.0 / 4.0 // 16th notes @ 142 BPM
                            val stepIdx = (t / stepDur).toInt()
                            val stepFrac = ((t % stepDur) / stepDur).toFloat()
                            val barIdx = (stepIdx / 16) % bassNotes.size
                            val beatInBar = stepIdx % 16

                            // Overdriven waveshaped sub-bass & mid growl
                            val bassFreq = bassNotes[barIdx]
                            val pSub = ((t * bassFreq) % 1.0).toFloat()
                            val pMid = ((t * bassFreq * 2.0) % 1.0).toFloat()
                            val rawSaw = (pMid * 2f - 1f) * 0.7f + (if (pSub < 0.5f) 1f else -1f) * 0.45f
                            val drivenBass = (rawSaw * 2.4f).coerceIn(-0.95f, 0.95f)
                            val subSine = sin(2.0 * PI * pSub).toFloat()
                            val pumpDuck = if (beatInBar == 0 || beatInBar == 3 || beatInBar == 6 || beatInBar == 10 || beatInBar == 12) {
                                0.35f + 0.65f * stepFrac
                            } else 1.0f
                            mix += (subSine * 0.65f + drivenBass * 0.55f) * pumpDuck * 0.24f

                            // Hard punching 808/Industrial Kick
                            val isKick = beatInBar == 0 || beatInBar == 3 || beatInBar == 6 || beatInBar == 10 || beatInBar == 12
                            if (isKick && stepFrac < 0.85f) {
                                val kEnv = 1f - stepFrac / 0.85f
                                val kFreq = 40f + 135f * kEnv * kEnv * kEnv
                                val kRaw = sin(2.0 * PI * stepFrac * stepDur * kFreq).toFloat() * 1.5f
                                mix += kRaw.coerceIn(-0.95f, 0.95f) * kEnv * 0.32f
                            }

                            // Metallic Snare + Grit Snap on beats 4 & 12
                            if ((beatInBar == 4 || beatInBar == 12) && stepFrac < 0.72f) {
                                val sEnv = 1f - stepFrac / 0.72f
                                val body = sin(2.0 * PI * t * 185.0).toFloat() * sEnv * sEnv
                                mix += (nextNoise() * sEnv * 0.85f + body * 0.45f) * 0.22f
                            }

                            // Rapid trap-style 16th & 32nd Hi-Hat rolls on turnarounds
                            val rollStep = beatInBar >= 13
                            val hatGate = if (rollStep) ((stepFrac * 2f) % 1f) else stepFrac
                            if ((rollStep || beatInBar % 2 == 1) && hatGate < 0.42f) {
                                val hEnv = 1f - hatGate / 0.42f
                                mix += nextNoise() * hEnv * hEnv * 0.08f
                            }

                            // Aggressive Phrygian screeching synth stab lead
                            val stabOn = beatInBar == 0 || beatInBar == 2 || beatInBar == 6 || beatInBar == 8 || beatInBar == 11 || beatInBar == 14
                            if (stabOn) {
                                val leadFreq = stabNotes[(stepIdx / 2 + barIdx) % stabNotes.size]
                                val lp1 = ((t * leadFreq) % 1.0).toFloat() * 2f - 1f
                                val lp2 = ((t * leadFreq * 1.007) % 1.0).toFloat() * 2f - 1f // detuned supersaw bite
                                val lpOct = ((t * leadFreq * 2.0) % 1.0).toFloat() * 2f - 1f
                                val stabEnv = (1f - stepFrac * 0.75f).coerceIn(0f, 1f)
                                mix += (lp1 * 0.45f + lp2 * 0.45f + lpOct * 0.25f) * stabEnv * 0.105f
                            }

                            musicTimeSec += invSr
                        }

                        // 2. Real-time Car Engine Voice, Drift Screech & Nitro
                        if (driveNow) {
                            val engFreq = 42.0 + rpm * 142.0 + (if (nitro) 28.0 else 0.0)
                            engPhase1 = (engPhase1 + engFreq * invSr) % 1.0
                            engPhase2 = (engPhase2 + engFreq * 2.01 * invSr) % 1.0
                            engPhaseSub = (engPhaseSub + engFreq * 0.5 * invSr) % 1.0

                            val cyl1 = (engPhase1.toFloat() * 2f - 1f) * 0.55f + sin(2.0 * PI * engPhase1).toFloat() * 0.45f
                            val cyl2 = sin(2.0 * PI * engPhase2).toFloat() * 0.45f
                            val sub = sin(2.0 * PI * engPhaseSub).toFloat() * 0.55f
                            val engGain = 0.09f + rpm * 0.09f + throt * 0.06f
                            mix += (cyl1 + cyl2 * (0.4f + throt * 0.5f) + sub) * 0.42f * engGain

                            if (drifting) {
                                driftPhase = (driftPhase + (1080.0 + rpm * 240.0) * invSr) % 1.0
                                val screech = sin(2.0 * PI * driftPhase).toFloat() * 0.65f + nextNoise() * 0.35f
                                mix += screech * 0.085f
                            }
                            if (nitro) {
                                mix += nextNoise() * 0.08f
                            }
                        }

                        // 3. Active One-Shot SFX (Footsteps, Gunshots, Explosions, Crashes, Horn, Pickups)
                        if (sfxEnabled && shotsSnapshot.isNotEmpty()) {
                            for (s in shotsSnapshot) {
                                if (s.elapsed >= s.duration) continue
                                val p = (s.elapsed / s.duration).coerceIn(0f, 1f)
                                val inv = 1f - p
                                mix += when (s.kind) {
                                    1 -> { // Footsteps by ground surface
                                        val surf = s.param1.toInt()
                                        val amp = if (s.param2 > 0.5f) 0.24f else 0.16f
                                        when (surf) {
                                            1 -> nextNoise() * inv * inv * amp * 0.72f // Soft grass brush
                                            2 -> (nextNoise() * 0.7f + sin(p * 32.0).toFloat() * 0.3f) * inv * amp * 0.85f // Desert sand crunch
                                            3 -> (sin(p * 42.0 * PI).toFloat() * 0.75f + nextNoise() * 0.25f) * inv * inv * amp // Wood pier knock
                                            else -> (sin(p * 65.0 * PI).toFloat() * 0.6f + nextNoise() * 0.4f) * inv * inv * amp // Asphalt/sidewalk tap
                                        }
                                    }
                                    2 -> { // Weapons
                                        val wIdx = s.param1.toInt()
                                        when (wIdx) {
                                            0 -> nextNoise() * inv * inv * 0.16f // Fists whoosh
                                            3 -> (nextNoise() * 0.65f + sin(p * 26.0 * PI).toFloat() * 0.35f) * inv * 0.36f // Shotgun boom
                                            4 -> (sin(p * 95.0 * PI * (1.2 - p)).toFloat() * 0.7f + nextNoise() * 0.3f) * inv * 0.26f // Plasma carbine
                                            else -> (nextNoise() * 0.75f + sin(p * 55.0 * PI).toFloat() * 0.25f) * inv * inv * 0.30f // Pistol/SMG
                                        }
                                    }
                                    3 -> { // Barrel explosion
                                        (sin(p * 18.0 * PI).toFloat() * 0.55f + nextNoise() * 0.55f) * inv * 0.44f
                                    }
                                    4 -> { // Car crash impact
                                        (sin(p * 28.0 * PI).toFloat() * 0.5f + nextNoise() * 0.5f) * inv * inv * (0.18f + s.param1 * 0.24f)
                                    }
                                    5 -> { // Dual-tone Car Horn
                                        val env = if (p < 0.1f) p / 0.1f else if (p > 0.82f) (1f - p) / 0.18f else 1f
                                        val h = sin(2.0 * PI * s.elapsed * 415.0) + sin(2.0 * PI * s.elapsed * 523.25)
                                        h.toFloat() * 0.5f * env * 0.18f
                                    }
                                    6 -> { // Loot pickup chime
                                        val freq = if (p < 0.45f) 660.0 else 990.0
                                        sin(2.0 * PI * s.elapsed * freq).toFloat() * inv * 0.18f
                                    }
                                    else -> { // Mission fanfare triad
                                        val note = when {
                                            p < 0.33f -> 523.25
                                            p < 0.66f -> 659.25
                                            else -> 783.99
                                        }
                                        sin(2.0 * PI * s.elapsed * note).toFloat() * inv * 0.20f
                                    }
                                }
                                s.elapsed += invSr.toFloat()
                            }
                        }

                        // Soft clipper to prevent harsh digital distortion
                        val soft = (mix / (1f + abs(mix) * 0.6f)).coerceIn(-0.95f, 0.95f)
                        pcm[i] = (soft * 32767f).toInt().toShort()
                    }

                    try {
                        track.write(pcm, 0, blockSize)
                    } catch (_: Throwable) {
                        break
                    }
                }
            }, "RevengeCityAudio").apply {
                isDaemon = true
                start()
            }
        } catch (_: Throwable) {
            // Safe no-op in headless/JVM test environments without audio hardware
        }
    }

    private fun pushShot(kind: Int, duration: Float, param1: Float = 0f, param2: Float = 0f) {
        if (!sfxEnabled) return
        synchronized(shotLock) {
            if (activeShots.size >= 14) activeShots.removeAt(0)
            activeShots.add(OneShot(kind, 0f, duration, param1, param2))
        }
    }

    fun triggerFootstep(surfaceType: Int, isSprint: Boolean) {
        pushShot(kind = 1, duration = 0.085f, param1 = surfaceType.toFloat(), param2 = if (isSprint) 1f else 0f)
    }

    fun triggerWeaponSound(weapon: WeaponType) {
        val dur = when (weapon) {
            WeaponType.SHOTGUN -> 0.24f
            WeaponType.CARBINE -> 0.15f
            WeaponType.FISTS -> 0.10f
            else -> 0.13f
        }
        pushShot(kind = 2, duration = dur, param1 = weapon.ordinal.toFloat())
    }

    fun triggerExplosion() = pushShot(kind = 3, duration = 0.55f)

    fun triggerCrash(intensity: Float) = pushShot(kind = 4, duration = 0.26f, param1 = intensity.coerceIn(0.2f, 1.0f))

    fun triggerHorn() = pushShot(kind = 5, duration = 0.34f)

    fun triggerPickup() = pushShot(kind = 6, duration = 0.22f)

    fun triggerMissionComplete() = pushShot(kind = 7, duration = 0.55f)

    fun setPausedState(paused: Boolean) {
        isPaused = paused
    }

    fun release() {
        running = false
        try {
            workerThread?.interrupt()
        } catch (_: Throwable) {}
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Throwable) {}
        audioTrack = null
    }
}
