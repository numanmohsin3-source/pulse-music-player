package com.pulsemusic.player.dsp

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import androidx.annotation.RequiresApi
import kotlin.math.abs

/**
 * Clean, Distortion-Free Audio DSP + Overdrive Volume Booster engine:
 * - On Android 9+ (API 28+): keeps ALL loudness inside DynamicsProcessing's
 *   Multi-Band Compressor + strict Brickwall Peak Limiter (-1.2 dBFS) and turns OFF
 *   duplicate LoudnessEnhancer gain stacking so 125%–200% boost is loud with ZERO crackling.
 * - On Android 8.x (or fallback HALs): safely caps LoudnessEnhancer to avoid harsh clipping.
 */
object AudioDspEngine {

    private var currentSessionId: Int = 0
    private var currentSettings: EqSettings = EqSettings()

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    var isUsingProDynamicsEngine: Boolean = false
        private set

    @Synchronized
    fun attachToSession(audioSessionId: Int, settings: EqSettings) {
        currentSettings = settings
        if (audioSessionId <= 0) return

        if (currentSessionId != audioSessionId) {
            release()
            currentSessionId = audioSessionId
            initEffects(audioSessionId)
        }
        applySettings(settings)
    }

    @Synchronized
    fun applySettings(settings: EqSettings) {
        currentSettings = settings
        if (currentSessionId <= 0) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isUsingProDynamicsEngine) {
            applyProDynamics(settings)
            // Never stack LoudnessEnhancer on top of Pro DynamicsProcessing (prevents crackling at 125%-200%)
            runCatching { loudnessEnhancer?.setEnabled(false) }
        } else {
            applyLegacyEffects(settings)
            applyLegacyLoudnessBooster(settings)
        }

        // Virtualizer for 3D stereo width
        try {
            virtualizer?.let { virt ->
                virt.setEnabled(settings.enabled && settings.virtualizerStrength > 0)
                if (virt.strengthSupported) {
                    virt.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun initEffects(sessionId: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val cfg = buildDynamicsConfig(currentSettings)
                val dp = DynamicsProcessing(0, sessionId, cfg)
                dynamicsProcessing = dp
                isUsingProDynamicsEngine = true
            } catch (_: Throwable) {
                dynamicsProcessing = null
                isUsingProDynamicsEngine = false
            }
        } else {
            isUsingProDynamicsEngine = false
        }

        if (!isUsingProDynamicsEngine) {
            try {
                legacyEqualizer = Equalizer(0, sessionId)
            } catch (_: Throwable) {
            }
            try {
                bassBoost = BassBoost(0, sessionId)
            } catch (_: Throwable) {
            }
            try {
                loudnessEnhancer = LoudnessEnhancer(sessionId)
            } catch (_: Throwable) {
            }
        }

        try {
            virtualizer = Virtualizer(0, sessionId)
        } catch (_: Throwable) {
        }
    }

    private fun applyLegacyLoudnessBooster(settings: EqSettings) {
        try {
            loudnessEnhancer?.let { le ->
                val boostPct = settings.volumeBoostPercent.coerceIn(0, 100)
                val eqGain = if (settings.enabled) (settings.loudnessGainMb * 0.45f).toInt() else 0
                // Cap safely at 1150 mB (+11.5 dB) to keep legacy speaker audio clean without crackling
                val targetGainMb = (eqGain + boostPct * 8).coerceIn(0, 1150)
                val shouldEnable = targetGainMb > 0 && (settings.enabled || boostPct > 0)
                le.setEnabled(shouldEnable)
                if (shouldEnable) {
                    le.setTargetGain(targetGainMb)
                }
            }
        } catch (_: Throwable) {
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun buildDynamicsConfig(settings: EqSettings): DynamicsProcessing.Config {
        val builder = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            false, 0,
            true, 3,
            true, 10,
            true
        )

        val eq = build10BandEq(settings)
        val mbc = build3BandCompressor(settings)
        val limiter = buildMasterLimiter(settings)

        builder.setMbcAllChannelsTo(mbc)
        builder.setPostEqAllChannelsTo(eq)
        builder.setLimiterAllChannelsTo(limiter)
        builder.setInputGainAllChannelsTo(computeInputGainDb(settings))

        return builder.build()
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyProDynamics(settings: EqSettings) {
        val dp = dynamicsProcessing ?: return
        val shouldEnable = settings.enabled || settings.volumeBoostPercent > 0
        try {
            dp.setEnabled(shouldEnable)
            if (!shouldEnable) return

            dp.setInputGainAllChannelsTo(computeInputGainDb(settings))
            dp.setPostEqAllChannelsTo(build10BandEq(settings))
            dp.setMbcAllChannelsTo(build3BandCompressor(settings))
            dp.setLimiterAllChannelsTo(buildMasterLimiter(settings))
        } catch (_: Throwable) {
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun build10BandEq(settings: EqSettings): DynamicsProcessing.Eq {
        val eq = DynamicsProcessing.Eq(true, settings.enabled, 10)
        val freqs = EqSettings.BAND_FREQUENCIES_HZ
        // Gentle sub-bass lift; dynamically soften extreme sub-bass when Volume Booster is cranked high to avoid speaker buzz
        val boostAtten = if (settings.volumeBoostPercent > 50) 0.7f else 1.0f
        val extraSubDb = if (settings.enabled) (settings.bassBoostStrength / 1000f) * 3.0f * boostAtten else 0f
        for (i in 0 until 10) {
            val band = eq.getBand(i)
            band.isEnabled = settings.enabled
            band.cutoffFrequency = freqs[i]
            val bassWeight = when (i) {
                0 -> 1.0f
                1 -> 0.85f
                2 -> 0.45f
                else -> 0f
            }
            val rawGain = if (settings.enabled) {
                (settings.bandsDb.getOrElse(i) { 0f } * boostAtten) + extraSubDb * bassWeight
            } else {
                0f
            }
            band.gain = rawGain.coerceIn(-12f, 12f)
        }
        return eq
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun build3BandCompressor(settings: EqSettings): DynamicsProcessing.Mbc {
        val boostPct = settings.volumeBoostPercent.coerceIn(0, 100)
        val active = (settings.enabled && settings.compressorEnabled) || boostPct > 0
        val mbc = DynamicsProcessing.Mbc(true, active, 3)
        val cutoffs = floatArrayOf(180f, 2200f, 18000f)
        // Tighter compression ratio when Volume Boost > 0 keeps loud peaks smooth before the limiter!
        val boostFactor = boostPct / 100f
        val ratios = floatArrayOf(3.0f + boostFactor * 1.8f, 2.4f + boostFactor * 1.4f, 2.5f + boostFactor * 1.4f)
        val thresholds = floatArrayOf(-21f - boostFactor * 4f, -19f - boostFactor * 3f, -18f - boostFactor * 3f)
        val baseGains = floatArrayOf(1.5f, 1.4f, 1.5f)
        // Smooth loudness lift inside MBC (+0 to +5.5 dB) where peaks are controlled cleanly
        val mbcBoostDb = boostFactor * 5.5f

        for (i in 0 until 3) {
            val b = mbc.getBand(i)
            b.isEnabled = active
            b.cutoffFrequency = cutoffs[i]
            b.attackTime = 2f
            b.releaseTime = 75f
            b.ratio = ratios[i]
            b.threshold = thresholds[i]
            b.kneeWidth = 8f
            b.noiseGateThreshold = -75f
            b.expanderRatio = 1f
            b.preGain = boostFactor * 2.5f
            b.postGain = if (active) {
                ((if (settings.enabled) baseGains[i] else 0.5f) + mbcBoostDb).coerceIn(0f, 7.5f)
            } else {
                0f
            }
        }
        return mbc
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun buildMasterLimiter(settings: EqSettings): DynamicsProcessing.Limiter {
        val boostPct = settings.volumeBoostPercent.coerceIn(0, 100)
        // Always enforce peak limiter whenever Volume Boost is active to stop any clipping/crackling!
        val active = (settings.enabled && settings.limiterEnabled) || boostPct > 0
        val eqBoostDb = if (settings.enabled) (settings.loudnessGainMb / 100f).coerceIn(0f, 10f) * 0.25f else 0f
        val volBoostDb = (boostPct / 100f) * 3.5f
        val safePostGain = (eqBoostDb + volBoostDb).coerceIn(0f, 5.5f)
        return DynamicsProcessing.Limiter(
            true,
            active,
            0,
            0.5f,
            60f,
            10f,
            -1.2f,
            if (active) safePostGain else 0f
        )
    }

    private fun computeInputGainDb(settings: EqSettings): Float {
        // Keep input headroom clean (-1.5dB to +1.5dB max) so peaks don't clip prior to MBC & Limiter
        val eqInput = if (settings.enabled) ((settings.loudnessGainMb / 100f) * 0.15f).coerceIn(0f, 1.5f) else 0f
        val boostTrim = if (settings.volumeBoostPercent > 0) -0.8f else 0f
        return (eqInput + boostTrim).coerceIn(-2.0f, 1.5f)
    }

    private fun applyLegacyEffects(settings: EqSettings) {
        try {
            legacyEqualizer?.let { eq ->
                eq.setEnabled(settings.enabled)
                if (settings.enabled) {
                    val range = eq.bandLevelRange
                    val minMb = range[0].toInt()
                    val maxMb = range[1].toInt()
                    val numBands = eq.numberOfBands.toInt()
                    for (b in 0 until numBands) {
                        val centerHz = eq.getCenterFreq(b.toShort()) / 1000f
                        val nearestDb = findNearest10BandGainDb(centerHz, settings.bandsDb)
                        val levelMb = (nearestDb * 80f).toInt().coerceIn(minMb, maxMb).toShort()
                        eq.setBandLevel(b.toShort(), levelMb)
                    }
                }
            }
        } catch (_: Throwable) {
        }

        try {
            bassBoost?.let { bb ->
                bb.setEnabled(settings.enabled && settings.bassBoostStrength > 0)
                if (bb.strengthSupported) {
                    bb.setStrength(settings.bassBoostStrength.coerceIn(0, 850).toShort())
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun findNearest10BandGainDb(targetHz: Float, bandsDb: List<Float>): Float {
        var bestIdx = 0
        var bestDiff = Float.MAX_VALUE
        val freqs = EqSettings.BAND_FREQUENCIES_HZ
        for (i in freqs.indices) {
            val diff = abs(freqs[i] - targetHz)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = i
            }
        }
        return bandsDb.getOrElse(bestIdx) { 0f }
    }

    @Synchronized
    fun release() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { legacyEqualizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        dynamicsProcessing = null
        legacyEqualizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        currentSessionId = 0
        isUsingProDynamicsEngine = false
    }
}
