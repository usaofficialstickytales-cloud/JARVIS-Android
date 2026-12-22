package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 40, 28, 40)
            setBackgroundColor(0xFF101820.toInt())
        }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(0xFFE8F1F8.toInt())
        }
        status = TextView(this).apply {
            text = "HANDS-FREE ACTIVATION SETUP"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFF71D6C5.toInt())
            setPadding(0, 24, 0, 24)
        }
        val start = Button(this).apply {
            text = "ENABLE HANDS-FREE LISTENING"
            setOnClickListener { requestAudioAndStart() }
        }
        val stop = Button(this).apply {
            text = "STOP LISTENING"
            setOnClickListener {
                stopService(Intent(this@MainActivity, HandsFreeService::class.java))
                status.text = "LISTENING STOPPED"
            }
        }
        val help = TextView(this).apply {
            text = "Setup: tap Enable once, allow microphone permission, then clap twice. After the clap signal, say: Hey Jarvis, wake up. The microphone runs as a foreground service with a persistent notification. Android may restrict background microphone use; this build needs real-device testing."
            textSize = 15f
            setTextColor(0xFFE8F1F8.toInt())
            setPadding(0, 24, 0, 0)
        }
        root.addView(title)
        root.addView(status)
        root.addView(start)
        root.addView(stop)
        root.addView(help)
        setContentView(root)
    }

    private fun requestAudioAndStart() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = permissions.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 41)
        } else startHandsFree()
    }

    private fun startHandsFree() {
        val intent = Intent(this, HandsFreeService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
            status.text = "LISTENING FOR TWO CLAPS"
        } catch (e: Exception) {
            status.text = "Could not start microphone service: ${e.javaClass.simpleName}"
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startHandsFree()
        } else {
            status.text = "Microphone permission is required for hands-free activation"
        }
    }
}
