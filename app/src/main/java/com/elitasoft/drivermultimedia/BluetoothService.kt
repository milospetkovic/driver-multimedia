package com.elitasoft.drivermultimedia

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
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
        private const val CHANNEL_MONITOR = "driver_bluetooth"
        private const val CHANNEL_CONFIRM = "driver_confirm_v2"
        private const val PROMPT_COOLDOWN_MS = 30_000L

        private var isPromptShowing = false
        private var lastPromptTimestamp = 0L

        private const val NOTIFICATION_MONITOR_ID = 1001
        private const val NOTIFICATION_CONFIRM_ID = 1002

        const val CMD_CONFIRM_START = "com.elitasoft.drivermultimedia.CMD_CONFIRM_START"
        const val CMD_DISMISS_START = "com.elitasoft.drivermultimedia.CMD_DISMISS_START"

        private const val CAR_NAME = "Misko Milfer"
        private const val PREFS_NAME = "driver_prefs"
        private const val KEY_RECORDING = "driver_recording"
        private const val KEY_CAR_MAC = "car_mac"

        private const val CONNECT_DELAY_MS = 1_500L
        private const val STOP_DEBOUNCE_MS = 8_000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private var pendingStartPromptRunnable: Runnable? = null
    private var pendingStopRunnable: Runnable? = null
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
                    showToast("BT povezan: $CAR_NAME")
                    scheduleStartConfirmation()
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    isPromptShowing = false
                    cancelPendingStartPrompt()
                    dismissConfirmNotification()
                    showToast("BT prekinut, čekam 8s...")
                    scheduleStopRecording()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        startForeground(NOTIFICATION_MONITOR_ID, createMonitorNotification())
        registerBluetoothReceiver()
        syncBondedCar()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            CMD_CONFIRM_START -> {
                isPromptShowing = false
                dismissConfirmNotification()
                startDriverRecording()
            }
            CMD_DISMISS_START -> {
                isPromptShowing = false
                dismissConfirmNotification()
                showToast("Pokretanje vožnje preskočeno")
            }
        }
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
                showToast("Auto pronađen: $CAR_NAME")
                Log.d(TAG, "CAR FOUND: $CAR_NAME (${car.address})")
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Missing BLUETOOTH_CONNECT permission", e)
        }
    }

    private fun scheduleStartConfirmation() {
        val now = System.currentTimeMillis()
        if (driverRecording || isPromptShowing || (now - lastPromptTimestamp) < PROMPT_COOLDOWN_MS) {
            return
        }
        cancelPendingStartPrompt()
        val runnable = Runnable {
            lastPromptTimestamp = System.currentTimeMillis()
            isPromptShowing = true
            promptStartConfirmation()
        }
        pendingStartPromptRunnable = runnable
        handler.postDelayed(runnable, 2_500L)
    }

    private fun cancelPendingStartPrompt() {
        pendingStartPromptRunnable?.let { handler.removeCallbacks(it) }
        pendingStartPromptRunnable = null
    }

    private fun promptStartConfirmation() {
        showConfirmNotification()

        val dialogIntent = Intent(this, ConfirmStartActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        try {
            startActivity(dialogIntent)
        } catch (e: Exception) {
            Log.d(TAG, "Dialog launch deferred to notification: ${e.message}")
        }
    }

    private fun showConfirmNotification() {
        val confirmIntent = Intent(this, BluetoothService::class.java).apply {
            action = CMD_CONFIRM_START
        }
        val confirmPending = PendingIntent.getService(
            this,
            11,
            confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(this, BluetoothService::class.java).apply {
            action = CMD_DISMISS_START
        }
        val dismissPending = PendingIntent.getService(
            this,
            12,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dialogIntent = Intent(this, ConfirmStartActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val contentPending = PendingIntent.getActivity(
            this,
            13,
            dialogIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(this, CHANNEL_CONFIRM)
            .setContentTitle("Pokrenuti vožnju?")
            .setContentText("Povezan je $CAR_NAME — potvrdi pokretanje snimanja.")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentIntent(contentPending)
            .addAction(Notification.Action.Builder(null, "Pokreni", confirmPending).build())
            .addAction(Notification.Action.Builder(null, "Preskoči", dismissPending).build())
            .setAutoCancel(true)
            .build()

        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_CONFIRM_ID, notification)
    }

    private fun dismissConfirmNotification() {
        getSystemService(NotificationManager::class.java)
            .cancel(NOTIFICATION_CONFIRM_ID)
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
            showToast("Vožnja je već aktivna")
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
            true
        } catch (e: Exception) {
            showToast("GREŠKA ($actionParam): ${e.javaClass.simpleName}")
            Log.e(TAG, "Failed to send Driver intent: $actionParam", e)
            false
        }
    }

    private fun showToast(message: String) {
        handler.post {
            Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
        }
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_MONITOR, "Driver Bluetooth", NotificationManager.IMPORTANCE_LOW)
        )
        val confirmChannel = NotificationChannel(
            CHANNEL_CONFIRM,
            "Potvrda vožnje",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            enableVibration(true)
            setShowBadge(true)
        }
        manager.createNotificationChannel(confirmChannel)
    }

    private fun createMonitorNotification(): Notification {
        return Notification.Builder(this, CHANNEL_MONITOR)
            .setContentTitle("Driver Multimedia")
            .setContentText("Bluetooth monitoring active ($CAR_NAME)")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        cancelPendingStartPrompt()
        cancelPendingStop()
        if (isReceiverRegistered) {
            try {
                unregisterReceiver(bluetoothReceiver)
            } catch (_: Exception) {
            }
            isReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}