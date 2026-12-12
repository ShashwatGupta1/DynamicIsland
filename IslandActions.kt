package com.shashwat.island.services

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Real system state. null means Android does not let a normal app read it. */
data class SysState(
    val wifi: Boolean? = null, val bluetooth: Boolean? = null, val mobile: Boolean? = null,
    val hotspot: Boolean? = null, val torch: Boolean? = false, val airplane: Boolean? = null,
    val batterySaver: Boolean? = null
)

object SystemState {
    private val _s = MutableStateFlow(SysState())
    val state: StateFlow<SysState> = _s.asStateFlow()
    fun update(f: (SysState) -> SysState) { _s.value = f(_s.value) }
}

object IslandActions {
    private var torchId: String? = null

    fun volume(c: Context): Float {
        val am = c.getSystemService(AudioManager::class.java)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    }

    fun setVolume(c: Context, f: Float) {
        val am = c.getSystemService(AudioManager::class.java)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, (f * max).toInt().coerceIn(0, max), 0)
    }

    fun canWriteSettings(c: Context) = Settings.System.canWrite(c)

    fun brightness(c: Context): Float = runCatching {
        Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
    }.getOrDefault(0.5f)

    fun autoBrightness(c: Context): Boolean = runCatching {
        Settings.System.getInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE) ==
            Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
    }.getOrDefault(false)

    fun setBrightness(c: Context, f: Float): Boolean {
        if (!canWriteSettings(c)) return false
        Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
        Settings.System.putInt(c.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (f * 255).toInt().coerceIn(1, 255))
        return true
    }

    fun openWriteSettings(c: Context) = launch(c, Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${c.packageName}")))

    fun toggleFlashlight(c: Context) {
        val cm = c.getSystemService(CameraManager::class.java)
        val id = torchId ?: cm.cameraIdList.firstOrNull { id ->
            cm.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return
        torchId = id
        val now = SystemState.state.value.torch == true
        runCatching { cm.setTorchMode(id, !now) }
    }

    /** Android 10+ forbids apps from toggling these; open the matching panel or settings page. */
    fun openPanel(c: Context, which: String) {
        val i = when (which) {
            "wifi" -> Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            "volume" -> Intent(Settings.Panel.ACTION_VOLUME)
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "airplane" -> Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            "battery_saver" -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
            "mobile" -> Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
            else -> Intent(Settings.ACTION_WIRELESS_SETTINGS)   // hotspot lives under here
        }
        launch(c, i)
    }

    fun launch(c: Context, i: Intent) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { c.startActivity(i) }
    }
}
