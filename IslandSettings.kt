package com.shashwat.island.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore(name = "island_settings")

data class IslandSettings(
    val enabled: Boolean = true,
    val compactW: Int = 130, val compactH: Int = 34,
    val expandedW: Int = 340, val expandedH: Int = 170,
    val xOffset: Int = 0, val yOffset: Int = 8, val topMargin: Int = 0,
    val landscapeYOffset: Int = 4,
    val cornerRadius: Int = 28,
    val animSpeed: Float = 1f,            // 0.5 slow .. 2 fast
    val animStyle: String = "spring",     // spring | smooth | snappy
    val bgColor: Int = 0xFF000000.toInt(),
    val bgAlpha: Float = 1f,
    val glass: Boolean = false,
    val borderOn: Boolean = true,
    val glowOn: Boolean = true,
    val accent: Int = 0xFF3D7BFF.toInt(),
    val accent2: Int = 0xFF8A5CFF.toInt(),
    val iconSize: Int = 18,
    val textSize: Int = 13,
    val hideSensitive: Boolean = false,
    val showNotifPreview: Boolean = true,
    val disabledKinds: Set<String> = emptySet(),
    val blockedPackages: Set<String> = emptySet()
)

object SettingsRepo {
    private val ENABLED = booleanPreferencesKey("enabled")
    private val CW = intPreferencesKey("cw"); private val CH = intPreferencesKey("ch")
    private val EW = intPreferencesKey("ew"); private val EH = intPreferencesKey("eh")
    private val X = intPreferencesKey("x"); private val Y = intPreferencesKey("y")
    private val TOP = intPreferencesKey("top"); private val LY = intPreferencesKey("ly")
    private val RAD = intPreferencesKey("rad")
    private val SPEED = floatPreferencesKey("speed"); private val STYLE = stringPreferencesKey("style")
    private val BG = intPreferencesKey("bg"); private val ALPHA = floatPreferencesKey("alpha")
    private val GLASS = booleanPreferencesKey("glass"); private val BORDER = booleanPreferencesKey("border")
    private val GLOW = booleanPreferencesKey("glow")
    private val ACC = intPreferencesKey("acc"); private val ACC2 = intPreferencesKey("acc2")
    private val ICON = intPreferencesKey("icon"); private val TEXT = intPreferencesKey("text")
    private val SENS = booleanPreferencesKey("sens"); private val PREV = booleanPreferencesKey("prev")
    private val OFFK = stringSetPreferencesKey("offk"); private val BLOCK = stringSetPreferencesKey("block")

    fun flow(c: Context): Flow<IslandSettings> = c.applicationContext.store.data.map { it.toSettings() }

    private fun Preferences.toSettings(): IslandSettings {
        val d = IslandSettings()
        return IslandSettings(
            enabled = this[ENABLED] ?: d.enabled,
            compactW = this[CW] ?: d.compactW, compactH = this[CH] ?: d.compactH,
            expandedW = this[EW] ?: d.expandedW, expandedH = this[EH] ?: d.expandedH,
            xOffset = this[X] ?: d.xOffset, yOffset = this[Y] ?: d.yOffset,
            topMargin = this[TOP] ?: d.topMargin, landscapeYOffset = this[LY] ?: d.landscapeYOffset,
            cornerRadius = this[RAD] ?: d.cornerRadius,
            animSpeed = this[SPEED] ?: d.animSpeed, animStyle = this[STYLE] ?: d.animStyle,
            bgColor = this[BG] ?: d.bgColor, bgAlpha = this[ALPHA] ?: d.bgAlpha,
            glass = this[GLASS] ?: d.glass, borderOn = this[BORDER] ?: d.borderOn,
            glowOn = this[GLOW] ?: d.glowOn,
            accent = this[ACC] ?: d.accent, accent2 = this[ACC2] ?: d.accent2,
            iconSize = this[ICON] ?: d.iconSize, textSize = this[TEXT] ?: d.textSize,
            hideSensitive = this[SENS] ?: d.hideSensitive,
            showNotifPreview = this[PREV] ?: d.showNotifPreview,
            disabledKinds = this[OFFK] ?: d.disabledKinds,
            blockedPackages = this[BLOCK] ?: d.blockedPackages
        )
    }

    suspend fun save(c: Context, s: IslandSettings) {
        c.applicationContext.store.edit {
            it[ENABLED] = s.enabled
            it[CW] = s.compactW; it[CH] = s.compactH; it[EW] = s.expandedW; it[EH] = s.expandedH
            it[X] = s.xOffset; it[Y] = s.yOffset; it[TOP] = s.topMargin; it[LY] = s.landscapeYOffset
            it[RAD] = s.cornerRadius; it[SPEED] = s.animSpeed; it[STYLE] = s.animStyle
            it[BG] = s.bgColor; it[ALPHA] = s.bgAlpha; it[GLASS] = s.glass
            it[BORDER] = s.borderOn; it[GLOW] = s.glowOn
            it[ACC] = s.accent; it[ACC2] = s.accent2
            it[ICON] = s.iconSize; it[TEXT] = s.textSize
            it[SENS] = s.hideSensitive; it[PREV] = s.showNotifPreview
            it[OFFK] = s.disabledKinds; it[BLOCK] = s.blockedPackages
        }
    }

    suspend fun reset(c: Context) = save(c, IslandSettings())
}
