package com.audiostream.receiver

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private lateinit var statusText: TextView
    private lateinit var ipInput: EditText
    private lateinit var connectButton: Button
    private var isRunning = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusText = findViewById(R.id.statusText)
        ipInput = findViewById(R.id.ipInput)
        connectButton = findViewById(R.id.connectButton)
        ipInput.setText("192.168.43.1")
        connectButton.setOnClickListener {
            if (!isRunning) startReceiving() else stopReceiving()
        }
    }

    private fun startReceiving() {
        val ip = ipInput.text.toString().trim()
        if (ip.isEmpty()) {
            statusText.text = "Enter the IP address first!"
            return
        }
        val intent = Intent(this, AudioReceiverService::class.java)
        intent.putExtra("HOST_IP", ip)
        intent.putExtra("PORT", 9999)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        isRunning = true
        connectButton.text = "Disconnect"
        statusText.text = "Connecting to $ip:9999...\nMake sure Sender app is running on Poco X7 Pro"
    }

    private fun stopReceiving() {
        stopService(Intent(this, AudioReceiverService::class.java))
        isRunning = false
        connectButton.text = "Connect"
        statusText.text = "Disconnected"
    }
}
