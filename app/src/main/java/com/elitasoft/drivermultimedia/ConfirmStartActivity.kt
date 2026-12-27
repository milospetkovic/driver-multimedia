package com.elitasoft.drivermultimedia

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle

class ConfirmStartActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        AlertDialog.Builder(this)
            .setTitle("Pokretanje vožnje")
            .setMessage("Povezan je Misko Milfer. Želiš li da započneš snimanje vožnje?")
            .setCancelable(false)
            .setPositiveButton("Pokreni") { _, _ ->
                sendServiceCommand(BluetoothService.CMD_CONFIRM_START)
                finish()
            }
            .setNegativeButton("Preskoči") { _, _ ->
                sendServiceCommand(BluetoothService.CMD_DISMISS_START)
                finish()
            }
            .show()
    }

    private fun sendServiceCommand(action: String) {
        val intent = Intent(this, BluetoothService::class.java).apply {
            this.action = action
        }
        startForegroundService(intent)
    }
}