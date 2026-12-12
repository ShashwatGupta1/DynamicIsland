package com.shashwat.island.services

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import com.shashwat.island.core.EventKind
import com.shashwat.island.core.EventKind.*
import com.shashwat.island.core.IslandActivity
import com.shashwat.island.core.IslandBus
import com.shashwat.island.core.Priority

/**
 * Runs only while IslandService (foreground) is alive. Every detector uses a public callback or
 * broadcast and is registered once; nothing polls. See HANDOFF.md for features Android blocks.
 */
class SystemEventMonitor(private val c: Context) {
    private val h = Handler(Looper.getMainLooper())
    private val am = c.getSystemService(AudioManager::class.java)
    private val cm = c.getSystemService(ConnectivityManager::class.java)
    private val pm = c.getSystemService(PowerManager::class.java)
    private val cam = c.getSystemService(CameraManager::class.java)
    private val clip = c.getSystemService(ClipboardManager::class.java)
    private var lastBattery = -1
    private var lastCharging: Boolean? = null
    private var lastVol = -1
    private var lastHasNet: Boolean? = null
    private var torchOn = false
    private var cameraBusy = 0

    private fun post(kind: EventKind, title: String, sub: String = "", on: Boolean? = null,
                     prio: Priority = Priority.NORMAL, level: Float? = null, ttl: Long = 2400, key: String = kind.name) {
        IslandBus.post(IslandActivity(key, kind, title, sub, on = on, priority = prio, level = level, ttlMs = ttl))
    }

    // ---------- broadcasts ----------
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, i: Intent) {
            when (i.action) {
                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    val on = i.getIntExtra(WifiManager.EXTRA_WIFI_STATE, 0) == WifiManager.WIFI_STATE_ENABLED
                    val off = i.getIntExtra(WifiManager.EXTRA_WIFI_STATE, 0) == WifiManager.WIFI_STATE_DISABLED
                    if (on || off) { SystemState.update { it.copy(wifi = on) }; post(WIFI, if (on) "Wi-Fi on" else "Wi-Fi off", on = on) }
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val st = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0)
                    if (st == BluetoothAdapter.STATE_ON || st == BluetoothAdapter.STATE_OFF) {
                        val on = st == BluetoothAdapter.STATE_ON
                        SystemState.update { it.copy(bluetooth = on) }; post(BLUETOOTH, if (on) "Bluetooth on" else "Bluetooth off", on = on)
                    }
                }
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                    val on = i.getBooleanExtra("state", false)
                    SystemState.update { it.copy(airplane = on) }
                    post(AIRPLANE, if (on) "Airplane mode on" else "Airplane mode off", on = on, prio = Priority.HIGH)
                }
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                    val on = pm.isPowerSaveMode
                    SystemState.update { it.copy(batterySaver = on) }
                    post(BATTERY_SAVER, if (on) "Battery saver on" else "Battery saver off", on = on)
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val (t, sub) = when (am.ringerMode) {
                        AudioManager.RINGER_MODE_SILENT -> "Silent" to "Sound off"
                        AudioManager.RINGER_MODE_VIBRATE -> "Vibrate" to "Vibration on"
                        else -> "Ring" to "Sound on"
                    }
                    post(RINGER, t, sub, on = am.ringerMode == AudioManager.RINGER_MODE_NORMAL)
                }
                "android.media.VOLUME_CHANGED_ACTION" -> {
                    if (i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1) == AudioManager.STREAM_MUSIC) {
                        val v = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", -1)
                        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        if (v >= 0 && v != lastVol) {
                            val up = v > lastVol; lastVol = v
                            post(VOLUME, if (v == 0) "Muted" else if (up) "Volume up" else "Volume down", level = v.toFloat() / max, on = v > 0, ttl = 2200)
                        }
                    }
                }
                Intent.ACTION_BATTERY_CHANGED -> onBattery(i)
                Intent.ACTION_BATTERY_LOW -> post(BATTERY_LOW, "Low battery", "${lastBattery}% remaining", prio = Priority.URGENT, level = lastBattery / 100f, ttl = 4000)
                "android.hardware.usb.action.USB_STATE" -> {
                    val on = i.getBooleanExtra("connected", false)
                    post(USB, if (on) "USB connected" else "USB disconnected", on = on)
                }
                NfcAdapter.ACTION_ADAPTER_STATE_CHANGED -> {
                    val st = i.getIntExtra(NfcAdapter.EXTRA_ADAPTER_STATE, 0)
                    if (st == NfcAdapter.STATE_ON || st == NfcAdapter.STATE_OFF) post(NFC, if (st == NfcAdapter.STATE_ON) "NFC on" else "NFC off", on = st == NfcAdapter.STATE_ON)
                }
                "android.net.wifi.WIFI_AP_STATE_CHANGED" -> {
                    val st = i.getIntExtra("wifi_state", 0)
                    if (st == 13 || st == 11) {
                        val on = st == 13
                        SystemState.update { it.copy(hotspot = on) }; post(HOTSPOT, if (on) "Hotspot on" else "Hotspot off", on = on)
                    }
                }
                LocationManager.MODE_CHANGED_ACTION, LocationManager.PROVIDERS_CHANGED_ACTION -> {
                    val on = c.getSystemService(LocationManager::class.java).isLocationEnabled
                    post(LOCATION, if (on) "Location on" else "Location off", on = on)
                }
                // Android gives apps no way to tell fingerprint from face; report the unlock itself.
                Intent.ACTION_USER_PRESENT -> post(FINGERPRINT, "Unlocked", on = true, ttl = 1600)
            }
        }
    }

    private fun onBattery(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0) level * 100 / scale else return
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val first = lastCharging == null
        if (!first && charging != lastCharging) {
            post(CHARGING, if (charging) "Charging" else "Unplugged", "$pct%", on = charging, level = pct / 100f, prio = Priority.HIGH)
        } else if (!first && pct != lastBattery && charging && pct % 5 == 0) {
            post(BATTERY_LEVEL, "Battery", "Charging", level = pct / 100f, on = true, ttl = 1800)
        }
        if (!first && status == BatteryManager.BATTERY_STATUS_FULL && lastBattery != 100) {
            post(BATTERY_FULL, "Fully charged", "100%", level = 1f, on = true, prio = Priority.HIGH, ttl = 4000)
        }
        lastCharging = charging; lastBattery = pct
    }

    // ---------- other observers ----------
    private val brightnessObs = object : ContentObserver(h) {
        private var last = -1f
        override fun onChange(selfChange: Boolean) {
            val b = IslandActions.brightness(c)
            if (last >= 0 && kotlin.math.abs(b - last) < 0.004f) return
            val up = b > last; last = b
            post(BRIGHTNESS, if (IslandActions.autoBrightness(c)) "Brightness · Auto" else if (up) "Brightness up" else "Brightness down", level = b, ttl = 2200)
        }
    }

    private val torchCb = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            torchOn = enabled
            SystemState.update { it.copy(torch = enabled) }
            post(FLASHLIGHT, if (enabled) "Flashlight on" else "Flashlight off", on = enabled)
        }
    }

    private val camCb = object : CameraManager.AvailabilityCallback() {
        override fun onCameraUnavailable(cameraId: String) {
            if (torchOn) return
            cameraBusy++
            IslandBus.post(IslandActivity("camera", CAMERA, "Camera in use", "", persistent = true, on = true, priority = Priority.HIGH))
        }
        override fun onCameraAvailable(cameraId: String) {
            cameraBusy = (cameraBusy - 1).coerceAtLeast(0)
            if (cameraBusy == 0) IslandBus.remove("camera")
        }
    }

    private val recCb = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) {
            val others = configs.isNotEmpty()
            if (others) IslandBus.post(IslandActivity("mic", MICROPHONE, "Microphone in use", "", persistent = true, on = true, priority = Priority.HIGH))
            else IslandBus.remove("mic")
        }
    }

    private val audioDevCb = object : AudioDeviceCallback() {
        private fun isHeadset(d: AudioDeviceInfo) = d.type in setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET)
        private var ready = false
        override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
            val d = added.firstOrNull { isHeadset(it) } ?: return
            if (ready) post(HEADPHONES, "Connected", d.productName?.toString().orEmpty(), on = true, prio = Priority.HIGH)
        }
        override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
            if (removed.any { isHeadset(it) }) post(HEADPHONES, "Disconnected", "", on = false)
        }
        init { h.postDelayed({ ready = true }, 1500) }   // ignore the initial replay of already-connected devices
    }

    private val netCb = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) {
            if (lastHasNet == false) post(INTERNET, "Back online", on = true)
            lastHasNet = true
        }
        override fun onLost(n: Network) {
            h.postDelayed({
                if (cm.activeNetwork == null) { lastHasNet = false; post(INTERNET, "No internet", "Disconnected", on = false, prio = Priority.HIGH) }
            }, 800)
        }
        override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
            // Only "cellular is the active network" is readable without privileged permissions.
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) SystemState.update { it.copy(mobile = true) }
        }
    }

    private val vpnCb = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: Network) { post(VPN, "VPN connected", on = true) }
        override fun onLost(n: Network) { post(VPN, "VPN disconnected", on = false) }
    }

    private val clipCb = ClipboardManager.OnPrimaryClipChangedListener { post(CLIPBOARD, "Copied", on = true, ttl = 1600) }

    fun start() {
        val f = IntentFilter().apply {
            listOf(
                WifiManager.WIFI_STATE_CHANGED_ACTION, BluetoothAdapter.ACTION_STATE_CHANGED,
                Intent.ACTION_AIRPLANE_MODE_CHANGED, PowerManager.ACTION_POWER_SAVE_MODE_CHANGED,
                AudioManager.RINGER_MODE_CHANGED_ACTION, "android.media.VOLUME_CHANGED_ACTION",
                Intent.ACTION_BATTERY_CHANGED, Intent.ACTION_BATTERY_LOW,
                "android.hardware.usb.action.USB_STATE", NfcAdapter.ACTION_ADAPTER_STATE_CHANGED,
                "android.net.wifi.WIFI_AP_STATE_CHANGED", LocationManager.MODE_CHANGED_ACTION,
                LocationManager.PROVIDERS_CHANGED_ACTION, Intent.ACTION_USER_PRESENT
            ).forEach(::addAction)
        }
        // System broadcasts: RECEIVER_EXPORTED is required to receive them on Android 13+
        c.registerReceiver(receiver, f, Context.RECEIVER_EXPORTED)
        c.contentResolver.registerContentObserver(Settings.System.getUriFor(Settings.System.SCREEN_BRIGHTNESS), false, brightnessObs)
        cam.registerTorchCallback(torchCb, h)
        cam.registerAvailabilityCallback(camCb, h)
        am.registerAudioRecordingCallback(recCb, h)
        am.registerAudioDeviceCallback(audioDevCb, h)
        cm.registerDefaultNetworkCallback(netCb)
        cm.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_VPN)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), vpnCb)
        clip.addPrimaryClipChangedListener(clipCb)
        lastVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        lastHasNet = cm.activeNetwork != null
        // seed real state for the control centre
        val bt = c.getSystemService(BluetoothManager::class.java)?.adapter
        SystemState.update {
            it.copy(
                wifi = runCatching { c.getSystemService(WifiManager::class.java).isWifiEnabled }.getOrNull(),
                bluetooth = runCatching { bt?.isEnabled }.getOrNull(),
                airplane = Settings.Global.getInt(c.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1,
                batterySaver = pm.isPowerSaveMode
            )
        }
    }

    fun stop() {
        runCatching { c.unregisterReceiver(receiver) }
        c.contentResolver.unregisterContentObserver(brightnessObs)
        runCatching { cam.unregisterTorchCallback(torchCb) }
        runCatching { cam.unregisterAvailabilityCallback(camCb) }
        runCatching { am.unregisterAudioRecordingCallback(recCb) }
        runCatching { am.unregisterAudioDeviceCallback(audioDevCb) }
        runCatching { cm.unregisterNetworkCallback(netCb) }
        runCatching { cm.unregisterNetworkCallback(vpnCb) }
        runCatching { clip.removePrimaryClipChangedListener(clipCb) }
        h.removeCallbacksAndMessages(null)
    }
}
