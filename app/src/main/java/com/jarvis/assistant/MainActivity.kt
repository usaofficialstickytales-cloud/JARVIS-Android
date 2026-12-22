package com.jarvis.assistant

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private var speech: SpeechRecognizer? = null
    private lateinit var prefs: SharedPreferences
    private lateinit var status: TextView
    private lateinit var transcript: TextView
    private var ready = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("jarvis_memory", MODE_PRIVATE)
        tts = TextToSpeech(this, this)
        buildUi()
        requestMicPermission()
    }

    private fun buildUi() {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 48, 28, 28)
            setBackgroundColor(0xFF101820.toInt())
        }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 30f
            setTextColor(0xFFE8F1F8.toInt())
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "SYSTEM STANDBY"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFF71D6C5.toInt())
            setPadding(0, 18, 0, 18)
        }
        transcript = TextView(this).apply {
            text = "Sir, JARVIS V1 is ready for setup."
            textSize = 17f
            setTextColor(0xFFE8F1F8.toInt())
            setPadding(12, 20, 12, 20)
        }
        val greet = makeButton("WAKE JARVIS") { wakeJarvis() }
        val listen = makeButton("GIVE VOICE COMMAND") { startListening() }
        val report = makeButton("DAILY STATUS REPORT") { speak(buildReport()) }
        val save = makeButton("SAVE A NOTE") {
            val note = "Note saved at " + now()
            prefs.edit().putString("last_note", note).apply()
            speak("Sir, note saved.")
            transcript.text = note
        }
        val scroll = ScrollView(this).apply { addView(transcript) }
        outer.addView(title)
        outer.addView(status)
        outer.addView(greet)
        outer.addView(listen)
        outer.addView(report)
        outer.addView(save)
        outer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(outer)
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply { text = label; isAllCaps = false; setOnClickListener { action() } }

    private fun requestMicPermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 10)
        } else initSpeech()
    }

    private fun initSpeech() {
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            speech = SpeechRecognizer.createSpeechRecognizer(this)
            speech?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { status.text = "LISTENING..." }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { status.text = "PROCESSING..." }
                override fun onError(error: Int) { status.text = "VOICE INPUT ERROR: $error" }
                override fun onResults(results: Bundle?) {
                    val command = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    transcript.text = "You: $command"
                    handleCommand(command)
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        } else status.text = "Speech recognition unavailable on this device"
    }

    private fun startListening() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { requestMicPermission(); return }
        if (speech == null) initSpeech()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        try { speech?.startListening(intent) } catch (_: Exception) { status.text = "Could not start microphone" }
    }

    private fun wakeJarvis() {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val greeting = when (hour) { in 5..11 -> "Good morning"; in 12..16 -> "Good afternoon"; in 17..20 -> "Good evening"; else -> "Good night" }
        status.text = "JARVIS ONLINE"
        speak("$greeting Sir. Main JARVIS hoon. Aapka status report taiyar hai. " + buildReport())
    }

    private fun buildReport(): String {
        val completed = prefs.getInt("completed_count", 0)
        val pending = prefs.getInt("pending_count", 0)
        val note = prefs.getString("last_note", "No saved notes yet")
        return "Sir, abhi $completed tasks complete hue hain aur $pending pending hain. Latest note: $note. V1 mein voice command aur greeting available hain. Next improvement: local AI brain, book photo reading aur clap wake up."
    }

    private fun handleCommand(raw: String) {
        val command = raw.lowercase(Locale.ROOT)
        when {
            command.contains("time") || command.contains("samay") -> speak("Sir, abhi " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()) + " ho rahe hain.")
            command.contains("report") || command.contains("status") -> speak(buildReport())
            command.contains("hello") || command.contains("jarvis") || command.contains("wake up") -> wakeJarvis()
            else -> speak("Sir, maine aapka command suna: $raw. Is feature ko next development stage mein connect karenge.")
        }
    }

    private fun speak(text: String) {
        transcript.text = text
        if (ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "JARVIS_REPLY")
    }

    override fun onInit(result: Int) {
        ready = result == TextToSpeech.SUCCESS
        if (ready) { tts.language = Locale("en", "IN"); tts.setSpeechRate(0.88f); tts.setPitch(0.72f) }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 10 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) initSpeech()
        else status.text = "Microphone permission required for voice commands"
    }

    private fun now(): String = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())

    override fun onDestroy() {
        speech?.destroy(); tts.stop(); tts.shutdown(); super.onDestroy()
    }
}
