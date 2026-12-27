package com.elitasoft.drivermultimedia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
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
        private const val PREFS_NAME = "driver_prefs"
        private const val KEY_RECORDING = "driver_recording"
        private const val KEY_CAR_MAC = "car_mac"

        private const val CONNECT_COOLDOWN_MS = 15_000L
        private const val STOP_DEBOUNCE_MS = 6_000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pendingStopRunnable: Runnable? = null
    private var lastConnectTriggerMs = 0L
    private var isReceiverRegistered = false

    private val prefs by lazy {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private var driverRecording: Boolean
        get() = prefs.getBoolean(KEY_RECORDING, false)
        set(value) = prefs.edit().putBoolean(KEY_RECORDING, value).apply()

    private var savedCarMac: String?
        get() = prefs.getString(KEY_CAR_MAC, null)
        set(value) = prefs.edit().putString(KEY_CAR_MAC, value).apply()

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            }
            if (device == null) return

            val deviceName = try {
                device.name
            } catch (_: SecurityException) {
                null
            }

            val isTargetCar = (savedCarMac != null && device.address == savedCarMac) || (deviceName == CAR_NAME)
            if (!isTargetCar) return

            if (deviceName == CAR_NAME && savedCarMac != device.address) {
                savedCarMac = device.address
            }

            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    cancelPendingStop()
                    val now = System.currentTimeMillis()
                    if (now - lastConnectTriggerMs < CONNECT_COOLDOWN_MS) {
                        Log.d(TAG, "ACL_CONNECTED ignorisan (cooldown)")
                        return
                    }
                    lastConnectTriggerMs = now
                    showToast("BLUETOOTH CONNECTED: $CAR_NAME")
                    startDriverRecording()
                }

                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    showToast("BLUETOOTH DISCONNECTED: $CAR_NAME (čekam 6s)")
                    scheduleStopRecording()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        registerBluetoothReceiver()
        syncBondedCar()
        Log.d(TAG, "BluetoothService started")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    private fun registerBluetoothReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(bluetoothReceiver, filter, RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(bluetoothReceiver, filter)
        }
        isReceiverRegistered = true
    }

    private fun syncBondedCar() {
        val manager = getSystemService(BluetoothManager::class.java)
        val adapter: BluetoothAdapter? = manager?.adapter
        if (adapter == null || !adapter.isEnabled) return

        try {
            adapter.bondedDevices?.firstOrNull { it.name == CAR_NAME }?.let { car ->
                savedCarMac = car.address
                Log.d(TAG, "CAR FOUND: $CAR_NAME (${car.address})")
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Bluetooth permission missing", e)
        }
    }

    private fun scheduleStopRecording() {
        cancelPendingStop()
        val runnable = Runnable { stopDriverRecording() }
        pendingStopRunnable = runnable
        handler.postDelayed(runnable, STOP_DEBOUNCE_MS)
    }

    private fun cancelPendingStop() {
        pendingStopRunnable?.let { handler.removeCallbacks(it) }
        pendingStopRunnable = null
    }

    private fun startDriverRecording() {
        if (driverRecording) {
            Log.d(TAG, "START ignored - already recording")
            return
        }
        showToast("Šaljem START Driver...")
        if (sendDriverIntent("start_recording")) {
            driverRecording = true
        }
    }

    private fun stopDriverRecording() {
        if (!driverRecording) {
            Log.d(TAG, "STOP ignored - not recording")
            return
        }
        showToast("Šaljem STOP Driver...")
        if (sendDriverIntent("stop_recording")) {
            driverRecording = false
        }
    }

    private fun sendDriverIntent(actionParam: String): Boolean {
        val uri = Uri.parse("com.trydriver.driver://actions?intent=$actionParam")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.trydriver.driver")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            startActivity(intent)
            Log.d(TAG, "$actionParam sent")
            true
        } catch (e: Exception) {
            showToast("GREŠKA ($actionParam): ${e.javaClass.simpleName}")
            Log.e(TAG, "Failed to send Driver intent: $actionParam", e)
            false
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Driver Bluetooth",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun createNotification(): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Driver Multimedia")
            .setContentText("Bluetooth monitoring active ($CAR_NAME)")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        cancelPendingStop()
        if (isReceiverRegistered) {
            try {
                unregisterReceiver(bluetoothReceiver)
            } catch (_: Exception) {
            }
            isReceiverRegistered = false
        }
        Log.d(TAG, "BluetoothService stopped")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun showToast(message: String) {
        handler.post {
            Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
        }
    }
}