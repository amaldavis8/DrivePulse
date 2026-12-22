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
import com.drivepulse.app.data.local.DrivePreferences
import com.drivepulse.app.service.DriveTrackerService

class CarConnectionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val prefs = DrivePreferences(context)
        val config = prefs.getPairedCarConfig()

        when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val device = extractBluetoothDevice(intent) ?: return
                if (matchesTargetCar(context, device, config.deviceAddress)) {
                    if (config.requireAndroidAuto) {
                        DriveTrackerService.startAwaitingAndroidAuto(context)
                    } else {
                        DriveTrackerService.start(context)
                    }
                }
            }

            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val device = extractBluetoothDevice(intent) ?: return
                if (matchesTargetCar(context, device, config.deviceAddress)) {
                    DriveTrackerService.stop(context)
                }
            }

            // ACTION_CAR_CONNECTION_UPDATED carries NO state extras; wake the service so
            // CarConnection(context).type queries the real wired/wireless Android Auto state.
            CarConnection.ACTION_CAR_CONNECTION_UPDATED -> {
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

    private fun matchesTargetCar(
        context: Context,
        device: BluetoothDevice,
        selectedAddress: String?
    ): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }

        if (!selectedAddress.isNullOrBlank()) {
            return device.address.equals(selectedAddress, ignoreCase = true)
        }

        val deviceClass = device.bluetoothClass?.deviceClass
        val isHandsFreeOrCarAudio =
            deviceClass == BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO ||
                deviceClass == BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE

        val nameMatchesCar = device.name?.let { name ->
            val lower = name.lowercase()
            listOf("car", "auto", "sync", "uconnect", "handsfree", "bluetooth audio", "mycar")
                .any { lower.contains(it) }
        } ?: false

        return isHandsFreeOrCarAudio || nameMatchesCar
    }
}
