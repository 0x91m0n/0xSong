package xyz.x91m0n.oxsong.playback.dsp

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioOutputDevice(
    val key: String,
    val label: String,
    val shortBadge: String
)

class AudioDeviceMonitor(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _activeDevice = MutableStateFlow(detectActiveDevice())
    val activeDevice: StateFlow<AudioOutputDevice> = _activeDevice.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            _activeDevice.value = detectActiveDevice()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            _activeDevice.value = detectActiveDevice()
        }
    }

    fun start() {
        audioManager.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        _activeDevice.value = detectActiveDevice()
    }

    fun stop() {
        runCatching { audioManager.unregisterAudioDeviceCallback(callback) }
    }

    fun detectActiveDevice(): AudioOutputDevice {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val bt = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (bt != null) {
            val name = bt.productName?.toString().orEmpty().ifBlank { "Bluetooth" }
            return AudioOutputDevice(
                key = "bt:${name.lowercase()}",
                label = name,
                shortBadge = "BT"
            )
        }
        val usb = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (usb != null) {
            val name = usb.productName?.toString().orEmpty().ifBlank { "USB-C DAC" }
            return AudioOutputDevice(
                key = "usb_dac",
                label = name,
                shortBadge = "DAC"
            )
        }
        val wired = outputs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
        }
        if (wired != null) {
            return AudioOutputDevice(
                key = "wired_headset",
                label = "Наушники 3.5мм",
                shortBadge = "AUX"
            )
        }
        return AudioOutputDevice(
            key = "speaker",
            label = "Динамик",
            shortBadge = "SPK"
        )
    }

    companion object {
        val DEFAULT_PROFILES = listOf(
            AudioOutputDevice("bt:default", "Bluetooth", "BT"),
            AudioOutputDevice("usb_dac", "USB-C DAC", "DAC"),
            AudioOutputDevice("wired_headset", "Наушники 3.5мм", "AUX"),
            AudioOutputDevice("speaker", "Динамик", "SPK")
        )
    }
}
