package kr.nurion.arkaon.drive.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHeadset
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class CarLink(
    val permissionGranted: Boolean,
    val radioOn: Boolean,
    val devices: List<String>
)

class CarBluetoothMonitor(private val context: Context) {
    private val appContext = context.applicationContext
    private val state = MutableStateFlow(read())
    val link: StateFlow<CarLink> = state

    private var headset: BluetoothHeadset? = null
    private var a2dp: BluetoothA2dp? = null
    private var started = false

    private val listener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            when (profile) {
                BluetoothProfile.HEADSET -> headset = proxy as BluetoothHeadset
                BluetoothProfile.A2DP -> a2dp = proxy as BluetoothA2dp
            }
            publish()
        }

        override fun onServiceDisconnected(profile: Int) {
            when (profile) {
                BluetoothProfile.HEADSET -> headset = null
                BluetoothProfile.A2DP -> a2dp = null
            }
            publish()
        }
    }

    private val acl = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            publish()
        }
    }

    fun start() {
        if (started) return
        started = true
        val adapter = manager()?.adapter
        if (adapter != null && hasPermission()) {
            adapter.getProfileProxy(appContext, listener, BluetoothProfile.HEADSET)
            adapter.getProfileProxy(appContext, listener, BluetoothProfile.A2DP)
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            appContext.registerReceiver(acl, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appContext.registerReceiver(acl, filter)
        }
        publish()
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { appContext.unregisterReceiver(acl) }
        val adapter = manager()?.adapter
        headset?.let { adapter?.closeProfileProxy(BluetoothProfile.HEADSET, it) }
        a2dp?.let { adapter?.closeProfileProxy(BluetoothProfile.A2DP, it) }
        headset = null
        a2dp = null
    }

    fun refresh() = publish()

    @SuppressLint("MissingPermission")
    private fun publish() {
        state.value = read()
    }

    @SuppressLint("MissingPermission")
    private fun read(): CarLink {
        val granted = hasPermission()
        val adapter = manager()?.adapter
        val radioOn = adapter?.isEnabled == true
        if (!granted || adapter == null || !radioOn) {
            return CarLink(granted, radioOn, emptyList())
        }
        val names = linkedSetOf<String>()
        headset?.connectedDevices?.forEach { device -> names.add(device.name ?: "헤드셋") }
        a2dp?.connectedDevices?.forEach { device -> names.add(device.name ?: "차량 오디오") }
        return CarLink(true, true, names.toList())
    }

    private fun hasPermission(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return ContextCompat.checkSelfPermission(appContext, android.Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    }

    private fun manager(): BluetoothManager? = appContext.getSystemService(BluetoothManager::class.java)

    companion object {
        fun routeToCar(context: Context) {
            val audio = context.applicationContext.getSystemService(AudioManager::class.java) ?: return
            audio.mode = AudioManager.MODE_IN_COMMUNICATION
            audio.startBluetoothSco()
            audio.isBluetoothScoOn = true
        }

        fun releaseCar(context: Context) {
            val audio = context.applicationContext.getSystemService(AudioManager::class.java) ?: return
            runCatching {
                audio.stopBluetoothSco()
                audio.isBluetoothScoOn = false
                audio.mode = AudioManager.MODE_NORMAL
            }
        }
    }
}
