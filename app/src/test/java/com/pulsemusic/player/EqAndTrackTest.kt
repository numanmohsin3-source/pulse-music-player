package com.pulsemusic.player

import com.pulsemusic.player.data.AudioTrack
import com.pulsemusic.player.dsp.EqPreset
import com.pulsemusic.player.dsp.EqSettings
import com.pulsemusic.player.security.SecurityGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EqAndTrackTest {

    @Test
    fun volumeBoosterScalesUpTo200Percent() {
        assertEquals(100, EqSettings(volumeBoostPercent = 0).effectiveVolumePercent)
        assertEquals(150, EqSettings(volumeBoostPercent = 50).effectiveVolumePercent)
        assertEquals(200, EqSettings(volumeBoostPercent = 100).effectiveVolumePercent)
        assertEquals(200, EqSettings(volumeBoostPercent = 999).effectiveVolumePercent)
    }

    @Test
    fun tiktokPresetHas10BandsAndMasteringEnabled() {
        val cfg = EqPreset.TIKTOK_PUNCH.defaultSettings()
        assertEquals(10, cfg.bandsDb.size)
        assertTrue(cfg.enabled)
        assertTrue(cfg.compressorEnabled)
        assertTrue(cfg.limiterEnabled)
        assertTrue(cfg.loudnessGainMb > 0)
    }

    @Test
    fun trackDurationFormatsCorrectly() {
        assertEquals("03:45", AudioTrack.formatMillis(225_000L))
        assertEquals("1:01:05", AudioTrack.formatMillis(3_665_000L))
    }

    @Test
    fun securityGuardBlocksPathTraversalAndUnsafeChars() {
        val sanitizedName = SecurityGuard.sanitizeFileName("../../etc/passwd:evil*.mp3", "mp3")
        assertFalse(sanitizedName.contains(".."))
        assertFalse(sanitizedName.contains("/"))
        assertFalse(sanitizedName.contains("*"))

        val safeRelPath = SecurityGuard.sanitizeRelativeAudioPath("../../../system/bin")
        assertTrue(safeRelPath.startsWith("Music/"))
        assertFalse(safeRelPath.contains(".."))
    }
}
