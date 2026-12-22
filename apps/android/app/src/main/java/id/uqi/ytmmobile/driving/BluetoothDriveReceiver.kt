package id.uqi.ytmmobile.driving

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import id.uqi.ytmmobile.data.BluetoothDeviceRule
import id.uqi.ytmmobile.data.YtmCoreNative
import id.uqi.ytmmobile.playback.PlaybackService
import org.json.JSONObject

class BluetoothDriveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val connected = when (action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> true
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> false
            else -> return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        } ?: return

        DriveModeStore.ensureLoaded(context)
        if (!DriveModeStore.autoDriveEnabled.value) return

        val name = device.name.orEmpty()
        val address = device.address.orEmpty()
        val rulesJson = BluetoothDeviceRule.listToJson(DriveModeStore.rules)
        val decisionRaw = YtmCoreNative.evaluateBluetoothJson(rulesJson, connected, address, name)
        if (decisionRaw.contains("Ignore")) return

        val decision = runCatching { JSONObject(decisionRaw) }.getOrNull() ?: return
        if (decision.has("Enter")) {
            DriveModeStore.setDriving(true, name.ifBlank { address })
            if (decision.getJSONObject("Enter").optBoolean("auto_play", false)) {
                PlaybackService.sendAction(context, PlaybackService.ACTION_PLAY)
            }
        } else if (decision.has("Exit")) {
            DriveModeStore.setDriving(false)
            if (decision.getJSONObject("Exit").optBoolean("auto_pause", false)) {
                PlaybackService.sendAction(context, PlaybackService.ACTION_PAUSE)
            }
        }
    }
}
