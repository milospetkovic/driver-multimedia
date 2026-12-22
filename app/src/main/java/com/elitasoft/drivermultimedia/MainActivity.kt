package com.elitasoft.drivermultimedia

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val BLUETOOTH_PERMISSION_REQUEST = 100
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createLayout()

        requestBluetoothPermissions()
    }

    private fun createLayout() {

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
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

        startButton.setOnClickListener {
            startDriverRecording()
        }

        stopButton.setOnClickListener {
            stopDriverRecording()
        }

        monitorButton.setOnClickListener {
            startBluetoothService()
        }
    }

    private fun requestBluetoothPermissions() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            val permissions = arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )

            val missingPermissions = permissions.filter {
                checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
            }

            if (missingPermissions.isNotEmpty()) {

                requestPermissions(
                    missingPermissions.toTypedArray(),
                    BLUETOOTH_PERMISSION_REQUEST
                )

            } else {

                startBluetoothService()
            }

        } else {

            startBluetoothService()
        }
    }

    private fun startBluetoothService() {

        try {

            val intent = Intent(
                this,
                BluetoothService::class.java
            )

            startForegroundService(intent)

            Toast.makeText(
                this,
                "Bluetooth monitor started",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "Service error: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun startDriverRecording() {

        val uri = android.net.Uri.parse(
            "com.trydriver.driver://actions?intent=start_recording"
        )

        val intent = Intent(
            Intent.ACTION_VIEW,
            uri
        ).apply {
            setPackage("com.trydriver.driver")
        }

        try {

            startActivity(intent)

            Toast.makeText(
                this,
                "START poslati",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "START greška: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun stopDriverRecording() {

        val uri = android.net.Uri.parse(
            "com.trydriver.driver://actions?intent=stop_recording"
        )

        val intent = Intent(
            Intent.ACTION_VIEW,
            uri
        ).apply {
            setPackage("com.trydriver.driver")
        }

        try {

            startActivity(intent)

            Toast.makeText(
                this,
                "STOP poslati",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "STOP greška: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}