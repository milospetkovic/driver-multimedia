package com.elitasoft.drivermultimedia

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import android.widget.LinearLayout
import android.widget.TextView
import android.graphics.Color
import android.view.Gravity

/*
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val text = TextView(this).apply {
            text = "TEST RADI\n\nDriver Multimedia"
            textSize = 30f
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.WHITE)
            gravity = android.view.Gravity.CENTER
        }

        setContentView(text)
    }
}
*/


class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(40, 40, 40, 40)
            setBackgroundColor(Color.WHITE)
        }

        val startButton = Button(this).apply {
            text = "START DRIVER"
            textSize = 20f
        }

        val stopButton = Button(this).apply {
            text = "STOP DRIVER"
            textSize = 20f
        }

        val buttonParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            180
        )

        buttonParams.bottomMargin = 40

        layout.addView(startButton, buttonParams)

        layout.addView(
            stopButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                180
            )
        )

        setContentView(layout)

        startButton.setOnClickListener {
            startDriverRecording()
        }

        stopButton.setOnClickListener {
            stopDriverRecording()
        }
    }

    private fun startDriverRecording() {

        val uri = Uri.parse(
            "com.trydriver.driver://actions?intent=start_recording"
        )

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.trydriver.driver")
        }

        try {
            startActivity(intent)

            Toast.makeText(
                this,
                "START Intent sent to Driver App",
                Toast.LENGTH_LONG
            ).show()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "Start Error: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun stopDriverRecording() {

        val uri = Uri.parse(
            "com.trydriver.driver://actions?intent=stop_recording"
        )

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.trydriver.driver")
        }

        try {
            startActivity(intent)

            Toast.makeText(
                this,
                "STOP Intent sent to Driver App",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "STOP Error: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}