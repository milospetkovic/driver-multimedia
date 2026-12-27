package com.elitasoft.drivermultimedia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.widget.Toast

class BluetoothService : Service() {

    companion object {
        private const val TAG = "DriverBluetooth"
        private const val CHANNEL_ID = "driver_bluetooth"
        private const val NOTIFICATION_ID = 1001

        private const val CAR_NAME = "Misko Milfer"
    }

    private var driverRecording = false

    private val bluetoothReceiver = object : BroadcastReceiver() {

        override fun onReceive(context: Context, intent: Intent) {

            val device =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(
                        BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice::class.java
                    )
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(
                        BluetoothDevice.EXTRA_DEVICE
                    )
                }

            if (device == null) {
                return
            }

            val deviceName = try {
                device.name
            } catch (e: SecurityException) {
                null
            }

            if (deviceName != CAR_NAME) {
                return
            }

            when (intent.action) {

                BluetoothDevice.ACTION_ACL_CONNECTED -> {

                    Toast.makeText(
                        context,
                        "BLUETOOTH CONNECTED: $CAR_NAME",
                        Toast.LENGTH_LONG
                    ).show()

                    startDriverRecording()
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {

                    Toast.makeText(
                        context,
                        "BLUETOOTH DISCONNECTED: $CAR_NAME",
                        Toast.LENGTH_LONG
                    ).show()

                    stopDriverRecording()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()

        Log.d(TAG, "BluetoothService started")

        createNotificationChannel()

        startForeground(
            NOTIFICATION_ID,
            createNotification()
        )

        registerBluetoothReceiver()

        checkBluetooth()
    }

    private fun registerBluetoothReceiver() {

        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {

            registerReceiver(
                bluetoothReceiver,
                filter,
                RECEIVER_EXPORTED
            )

        } else {

            @Suppress("DEPRECATION")
            registerReceiver(
                bluetoothReceiver,
                filter
            )
        }

        Log.d(TAG, "Bluetooth receiver registered")
    }

    private fun checkBluetooth() {

        val bluetoothAdapter =
            android.bluetooth.BluetoothAdapter.getDefaultAdapter()

        if (bluetoothAdapter == null) {
            Log.d(TAG, "Bluetooth not available")
            return
        }

        if (!bluetoothAdapter.isEnabled) {
            Log.d(TAG, "Bluetooth is disabled")
            return
        }

        try {

            val bondedDevices = bluetoothAdapter.bondedDevices

            for (device in bondedDevices) {

                val name = device.name

                Log.d(
                    TAG,
                    "Paired Bluetooth device: $name"
                )

                if (name == CAR_NAME) {

                    Log.d(
                        TAG,
                        "CAR FOUND: $CAR_NAME"
                    )
                }
            }

        } catch (e: SecurityException) {

            Log.e(
                TAG,
                "Bluetooth permission missing",
                e
            )
        }
    }

    private fun startDriverRecording() {

        if (driverRecording) {
            Log.d(TAG, "START ignored - already recording")
            return
        }

        showToast("Šaljem START Driver...")

        val uri = Uri.parse(
            "com.trydriver.driver://actions?intent=start_recording"
        )

        val intent = Intent(
            Intent.ACTION_VIEW,
            uri
        ).apply {
            setPackage("com.trydriver.driver")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {

            startActivity(intent)

            driverRecording = true

            Log.d(
                TAG,
                "START Driver sent"
            )

        } catch (e: Exception) {

            Log.e(
                TAG,
                "START Driver failed",
                e
            )
        }
    }

    private fun stopDriverRecording() {

        if (!driverRecording) {
            Log.d(TAG, "STOP ignored - not recording")
            return
        }

        val uri = Uri.parse(
            "com.trydriver.driver://actions?intent=stop_recording"
        )

        showToast("Šaljem STOP Driver...")

        val intent = Intent(
            Intent.ACTION_VIEW,
            uri
        ).apply {
            setPackage("com.trydriver.driver")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        try {

            startActivity(intent)

            driverRecording = false

            Log.d(
                TAG,
                "STOP Driver sent"
            )

        } catch (e: Exception) {

            Log.e(
                TAG,
                "STOP Driver failed",
                e
            )
        }
    }

    private fun createNotificationChannel() {

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Driver Bluetooth",
            NotificationManager.IMPORTANCE_LOW
        )

        val manager =
            getSystemService(NotificationManager::class.java)

        manager.createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {

        return Notification.Builder(
            this,
            CHANNEL_ID
        )
            .setContentTitle("Driver Multimedia")
            .setContentText("Bluetooth monitoring active")
            .setSmallIcon(
                android.R.drawable.stat_sys_data_bluetooth
            )
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {

        try {
            unregisterReceiver(bluetoothReceiver)
        } catch (_: Exception) {
        }

        Log.d(TAG, "BluetoothService stopped")

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    private fun showToast(message: String) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }
}