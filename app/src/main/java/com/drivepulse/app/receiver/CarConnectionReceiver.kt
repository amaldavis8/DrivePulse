package com.drivepulse.app.receiver

import android.Manifest
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.car.app.connection.CarConnection
import androidx.core.content.ContextCompat
import com.drivepulse.app.data.local.DiagnosticsLog
import com.drivepulse.app.data.local.DrivePreferences
import com.drivepulse.app.service.DriveTrackerService

class CarConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = DrivePreferences(context)
        val config = prefs.getPairedCarConfig()

        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val device = extractBluetoothDevice(intent) ?: return
                val (matched, detail) = evaluateTargetCar(context, device, config.deviceAddress)
                DiagnosticsLog.record(context, "BT_CONNECTED", detail)
                if (matched) {
                    if (config.requireAndroidAuto) {
                        DriveTrackerService.startAwaitingAndroidAuto(context)
                    } else {
                        DriveTrackerService.start(context)
                    }
                }
            }

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val device = extractBluetoothDevice(intent) ?: return
                val (matched, detail) = evaluateTargetCar(context, device, config.deviceAddress)
                DiagnosticsLog.record(context, "BT_DISCONNECTED", detail)
                if (matched) {
                    DriveTrackerService.stop(context)
                }
            }

            // ACTION_CAR_CONNECTION_UPDATED carries NO state extras; wake the service so
            // CarConnection(context).type queries the real wired/wireless Android Auto state.
            CarConnection.ACTION_CAR_CONNECTION_UPDATED -> {
                DiagnosticsLog.record(context, "AA_SYNC", "CAR_CONNECTION_UPDATED received")
                DriveTrackerService.syncAndroidAutoState(context)
            }
        }
    }

    private fun extractBluetoothDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    private fun evaluateTargetCar(
        context: Context,
        device: BluetoothDevice,
        selectedAddress: String?
    ): Pair<Boolean, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                return false to "BLUETOOTH_CONNECT denied"
            }
        }

        val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Unknown"
        val deviceClass = runCatching { device.bluetoothClass?.deviceClass }.getOrNull()
        val classHex = deviceClass?.let { "0x${it.toString(16)}" } ?: "null"

        if (!selectedAddress.isNullOrBlank()) {
            val matched = device.address.equals(selectedAddress, ignoreCase = true)
            return matched to "\"$name\" class=$classHex mode=pinned match=$matched"
        }

        val isHandsFreeOrCarAudio =
            deviceClass == BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO ||
                deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE

        val nameMatchesCar = name.lowercase().let { lower ->
            listOf("car", "auto", "sync", "uconnect", "handsfree", "bluetooth audio", "mycar")
                .any { lower.contains(it) }
        }

        val matched = isHandsFreeOrCarAudio || nameMatchesCar
        return matched to "\"$name\" class=$classHex mode=Auto match=$matched"
    }
}
