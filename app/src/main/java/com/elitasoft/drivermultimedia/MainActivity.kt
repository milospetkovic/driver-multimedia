package com.elitasoft.drivermultimedia

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val PERMISSIONS_REQUEST_CODE = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createLayout()
        requestRequiredPermissions()
    }

    private fun createLayout() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(40, 40, 40, 40)
            fitsSystemWindows = true
        }

        val startButton = Button(this).apply {
            text = "START DRIVER"
            textSize = 22f
        }

        val stopButton = Button(this).apply {
            text = "STOP DRIVER"
            textSize = 22f
        }

        val monitorButton = Button(this).apply {
            text = "START BLUETOOTH MONITOR"
            textSize = 20f
        }

        val buttonParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = 30
        }

        layout.addView(startButton, buttonParams)
        layout.addView(stopButton, buttonParams)
        layout.addView(
            monitorButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        setContentView(layout)

        startButton.setOnClickListener { sendDriverAction("start_recording") }
        stopButton.setOnClickListener { sendDriverAction("stop_recording") }
        monitorButton.setOnClickListener { startBluetoothService() }
    }

    private fun requestRequiredPermissions() {
        val permissions = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions += Manifest.permission.BLUETOOTH_CONNECT
            permissions += Manifest.permission.BLUETOOTH_SCAN
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }

        val missing = permissions.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), PERMISSIONS_REQUEST_CODE)
        } else {
            startBluetoothService()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            startBluetoothService()
        }
    }

    private fun startBluetoothService() {
        try {
            val intent = Intent(this, BluetoothService::class.java)
            startForegroundService(intent)
            Toast.makeText(this, "Bluetooth monitor started", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Service error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun sendDriverAction(actionParam: String) {
        val uri = Uri.parse("com.trydriver.driver://actions?intent=$actionParam")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.trydriver.driver")
        }

        try {
            startActivity(intent)
            Toast.makeText(this, "Poslato: $actionParam", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Greška ($actionParam): ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}