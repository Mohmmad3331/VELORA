package com.velora.musicplayer.core.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** What the current device/output actually supports (band count varies by device, typically 5). */
data class EffectCapabilities(
    val equalizer: Boolean = false,
    val bandCentersHz: List<Int> = emptyList(),
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val presets: List<String> = emptyList(),
    val bassBoost: Boolean = false,
    val virtualizer: Boolean = false,
)

data class EffectSettings(
    val enabled: Boolean = false,
    /** Index into [EffectCapabilities.presets], or -1 for custom band levels. */
    val preset: Int = -1,
    val bandLevelsMb: List<Int> = emptyList(),
    val bassStrength: Int = 0,
    val virtualizerStrength: Int = 0,
) {
    fun serialize(): String = listOf(enabled, preset, bassStrength, virtualizerStrength, bandLevelsMb.joinToString(",")).joinToString(";")

    companion object {
        fun parse(s: String?): EffectSettings? = try {
            val p = s?.split(";") ?: return null
            EffectSettings(
                p[0].toBoolean(), p[1].toInt(), p[4].split(',').filter { it.isNotBlank() }.map { it.toInt() },
                p[2].toInt(), p[3].toInt(),
            ).let { it.copy(bassStrength = it.bassStrength.coerceIn(0, 1000), virtualizerStrength = it.virtualizerStrength.coerceIn(0, 1000)) }
        } catch (e: Exception) { null }
    }
}

/** A user-saved equalizer setup (band levels in millibels + bass / virtualizer strength). */
data class CustomPreset(val name: String, val bandLevelsMb: List<Int>, val bass: Int, val virtualizer: Int) {
    companion object {
        fun serializeAll(list: List<CustomPreset>): String =
            list.joinToString("\n") { listOf(it.name.replace('|', ' ').replace('\n', ' '), it.bandLevelsMb.joinToString(","), it.bass, it.virtualizer).joinToString("|") }

        fun parseAll(s: String?): List<CustomPreset> = s.orEmpty().lines().mapNotNull { line ->
            try {
                val p = line.split('|')
                if (p.size != 4 || p[0].isBlank()) null
                else CustomPreset(p[0], p[1].split(',').filter { it.isNotBlank() }.map { it.toInt() }, p[2].toInt(), p[3].toInt())
            } catch (e: Exception) { null }
        }
    }
}

/**
 * Bridges the UI and the playback service (same process). The service calls [attach] with the
 * player's audio session id; the UI reads [capabilities] and edits [settings]. Uses only the
 * platform android.media.audiofx effects, so availability depends on the device — a parametric EQ
 * and a fixed 10-band EQ are NOT available through these APIs.
 */
object AudioEffectsHub {
    private val _capabilities = MutableStateFlow(EffectCapabilities())
    val capabilities: StateFlow<EffectCapabilities> = _capabilities.asStateFlow()
    private val _settings = MutableStateFlow(EffectSettings())
    val settings: StateFlow<EffectSettings> = _settings.asStateFlow()

    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    /** Restores saved settings before/after the service starts. */
    fun load(saved: EffectSettings) {
        _settings.value = saved
        applyAll()
    }

    fun attach(audioSessionId: Int) {
        releaseEffects()
        if (audioSessionId == 0) return
        var caps = EffectCapabilities()
        try {
            equalizer = Equalizer(0, audioSessionId).also { eq ->
                val range = eq.bandLevelRange
                caps = caps.copy(
                    equalizer = true,
                    bandCentersHz = (0 until eq.numberOfBands).map { eq.getCenterFreq(it.toShort()) / 1000 },
                    minLevelMb = range[0].toInt(), maxLevelMb = range[1].toInt(),
                    presets = (0 until eq.numberOfPresets).map { eq.getPresetName(it.toShort()) },
                )
            }
        } catch (e: Exception) { equalizer = null }
        try {
            bass = BassBoost(0, audioSessionId).takeIf { it.strengthSupported }
            caps = caps.copy(bassBoost = bass != null)
        } catch (e: Exception) { bass = null }
        try {
            virtualizer = Virtualizer(0, audioSessionId).takeIf { it.strengthSupported }
            caps = caps.copy(virtualizer = virtualizer != null)
        } catch (e: Exception) { virtualizer = null }
        _capabilities.value = caps
        if (_settings.value.bandLevelsMb.size != caps.bandCentersHz.size) {
            _settings.update { it.copy(bandLevelsMb = List(caps.bandCentersHz.size) { 0 }, preset = -1) }
        }
        applyAll()
    }

    fun release() {
        releaseEffects()
        _capabilities.value = EffectCapabilities()
    }

    fun setEnabled(enabled: Boolean) = change { it.copy(enabled = enabled) }
    fun setBass(strength: Int) = change { it.copy(bassStrength = strength.coerceIn(0, 1000)) }
    fun setVirtualizer(strength: Int) = change { it.copy(virtualizerStrength = strength.coerceIn(0, 1000)) }

    fun setBand(index: Int, levelMb: Int) = change { s ->
        val levels = s.bandLevelsMb.toMutableList()
        if (index in levels.indices) levels[index] = levelMb.coerceIn(_capabilities.value.minLevelMb, _capabilities.value.maxLevelMb)
        s.copy(bandLevelsMb = levels, preset = -1)
    }

    fun usePreset(index: Int) {
        try {
            equalizer?.let { eq ->
                eq.usePreset(index.toShort())
                val levels = (0 until eq.numberOfBands).map { eq.getBandLevel(it.toShort()).toInt() }
                _settings.update { it.copy(preset = index, bandLevelsMb = levels, enabled = true) }
            }
        } catch (e: Exception) { /* preset unavailable on this device */ }
        applyAll()
    }

    /** Current settings as a savable preset. */
    fun snapshot(name: String) = _settings.value.let { CustomPreset(name.trim(), it.bandLevelsMb, it.bassStrength, it.virtualizerStrength) }

    fun applyCustom(preset: CustomPreset) = change { s ->
        val caps = _capabilities.value
        val levels = List(s.bandLevelsMb.size) { i -> preset.bandLevelsMb.getOrElse(i) { 0 }.coerceIn(caps.minLevelMb, caps.maxLevelMb) }
        s.copy(enabled = true, preset = -1, bandLevelsMb = levels, bassStrength = preset.bass.coerceIn(0, 1000), virtualizerStrength = preset.virtualizer.coerceIn(0, 1000))
    }

    fun reset() = change { EffectSettings(enabled = it.enabled, bandLevelsMb = List(it.bandLevelsMb.size) { 0 }) }

    private fun change(block: (EffectSettings) -> EffectSettings) {
        _settings.update(block)
        applyAll()
    }

    private fun applyAll() {
        val s = _settings.value
        try {
            equalizer?.let { eq ->
                eq.enabled = s.enabled
                if (s.enabled) s.bandLevelsMb.forEachIndexed { i, level ->
                    if (i < eq.numberOfBands) eq.setBandLevel(i.toShort(), level.toShort())
                }
            }
            bass?.let { it.enabled = s.enabled && s.bassStrength > 0; if (it.enabled) it.setStrength(s.bassStrength.toShort()) }
            virtualizer?.let { it.enabled = s.enabled && s.virtualizerStrength > 0; if (it.enabled) it.setStrength(s.virtualizerStrength.toShort()) }
        } catch (e: Exception) {
            // Effects must never interrupt playback.
        }
    }

    private fun releaseEffects() {
        runCatching { equalizer?.release() }
        runCatching { bass?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null; bass = null; virtualizer = null
    }
}
