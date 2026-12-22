package com.jarvis.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class HandsFreeService : Service(), TextToSpeech.OnInitListener {
    private val running = AtomicBoolean(false)
    private val main = Handler(Looper.getMainLooper())
    private var clapThread: Thread? = null
    private var recorder: AudioRecord? = null
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var awake = false
    private var lastListenStart = 0L
    private var lastClapAt = 0L
    private var clapCount = 0
    private val channelId = "jarvis_hands_free"

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        tts = TextToSpeech(this, this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        if (running.compareAndSet(false, true)) startClapDetector()
        return START_STICKY
    }

    private fun startClapDetector() {
        running.set(true)
        clapThread = Thread({
            val sampleRate = 16000
            val minBytes = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBytes <= 0) {
                main.post { speak("Sir, microphone initialization failed. Please restart hands-free mode.") }
                stopSelf()
                return@Thread
            }
            val audio = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBytes, 4096)
            )
            recorder = audio
            try {
                if (audio.state != AudioRecord.STATE_INITIALIZED) {
                    main.post { speak("Sir, microphone is unavailable.") }
                    stopSelf()
                    return@Thread
                }
                audio.startRecording()
                val buffer = ShortArray(320)
                while (running.get() && !awake) {
                    val count = audio.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        var peak = 0
                        var sum = 0.0
                        for (i in 0 until count) {
                            val value = kotlin.math.abs(buffer[i].toInt())
                            if (value > peak) peak = value
                            sum += value.toDouble() * value.toDouble()
                        }
                        val rms = kotlin.math.sqrt(sum / count)
                        val now = System.currentTimeMillis()
                        val clapLike = peak > 22000 && rms > 2500
                        if (clapLike && now - lastClapAt > 160) {
                            if (clapCount == 0 || now - lastClapAt > 1000) {
                                clapCount = 1
                            } else {
                                clapCount++
                            }
                            lastClapAt = now
                            if (clapCount >= 2) {
                                clapCount = 0
                                running.set(false)
                                main.post { onDoubleClap() }
                                break
                            }
                        }
                        if (clapCount > 0 && now - lastClapAt > 1000) clapCount = 0
                    }
                }
            } catch (_: SecurityException) {
                main.post { speak("Sir, microphone permission was removed.") }
                stopSelf()
            } catch (_: Exception) {
                main.post { speak("Sir, clap detection stopped unexpectedly.") }
                stopSelf()
            } finally {
                try { audio.stop() } catch (_: Exception) {}
                audio.release()
                if (recorder === audio) recorder = null
            }
        }, "JarvisClapDetector").apply { isDaemon = true; start() }
    }

    private fun onDoubleClap() {
        updateNotification("Two claps detected — say Hey Jarvis, wake up")
        speak("Sir, I heard two claps. Please say, Hey Jarvis, wake up.")
        main.postDelayed({ startPhraseRecognition() }, 2200)
    }

    private fun createRecognizer() {
        if (recognizer != null) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            speak("Sir, speech recognition is not available on this phone.")
            return
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) { updateNotification(if (awake) "JARVIS active — listening" else "Waiting for wake phrase") }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { updateNotification("Processing speech") }
            override fun onError(error: Int) {
                if (running.get()) main.postDelayed({ listenAgain() }, 1200)
            }
            override fun onResults(results: android.os.Bundle?) {
                val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val phrase = words?.firstOrNull().orEmpty()
                if (!awake) {
                    val normalized = phrase.lowercase(Locale.ROOT).replace(Regex("[^a-z ]"), " ").replace(Regex("\\s+"), " ").trim()
                    if (normalized.contains("hey jarvis") && normalized.contains("wake up")) {
                        awake = true
                        speak(greeting() + " Sir. JARVIS is online. You can speak now.")
                        updateNotification("JARVIS active — conversation mode")
                    } else {
                        speak("Sir, wake phrase not recognized. Say Hey Jarvis, wake up.")
                    }
                } else {
                    handleConversation(phrase)
                }
                if (running.get()) main.postDelayed({ listenAgain() }, if (ttsReady) 1800 else 500)
            }
            override fun onPartialResults(partialResults: android.os.Bundle?) {}
            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        })
    }

    private fun startPhraseRecognition() {
        if (!running.get()) running.set(true)
        createRecognizer()
        listenAgain()
    }

    private fun listenAgain() {
        if (!running.get() || System.currentTimeMillis() - lastListenStart < 500) return
        val r = recognizer ?: return
        lastListenStart = System.currentTimeMillis()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try { r.startListening(intent) } catch (_: Exception) { main.postDelayed({ listenAgain() }, 1500) }
    }

    private fun handleConversation(raw: String) {
        val command = raw.lowercase(Locale.ROOT)
        when {
            command.contains("stop listening") || command.contains("sleep jarvis") -> {
                speak("Going back to standby, Sir.")
                awake = false
                updateNotification("Waiting for wake phrase after clap")
                main.postDelayed({
                    try { recognizer?.cancel() } catch (_: Exception) {}
                    recognizer?.destroy()
                    recognizer = null
                    running.set(false)
                    startClapDetector()
                }, 1200)
            }
            command.contains("time") || command.contains("samay") ->
                speak("Sir, the time is " + SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()))
            command.contains("status") || command.contains("report") ->
                speak("Sir, JARVIS hands-free activation is running. The full AI brain, book learning and task automation are still under development.")
            command.isNotBlank() ->
                speak("Sir, I heard you say: $raw. The conversational AI brain is the next development module.")
        }
    }

    private fun greeting(): String {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..20 -> "Good evening"
            else -> "Good night"
        }
    }

    private fun speak(text: String) {
        updateNotification(text.take(65))
        if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "JARVIS_SPEECH")
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts?.language = Locale("en", "IN")
            tts?.setSpeechRate(0.88f)
            tts?.setPitch(0.72f)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "JARVIS hands-free microphone", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Visible notification while JARVIS listens for the clap activation signal"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, HandsFreeService::class.java).setAction(ACTION_STOP)
        val pending = PendingIntent.getService(this, 1, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, channelId) else Notification.Builder(this)
        return builder.setContentTitle("JARVIS hands-free is on")
            .setContentText("Listening for two claps")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Stop", pending).build())
            .build()
    }

    private fun updateNotification(message: String) {
        val manager = getSystemService(NotificationManager::class.java)
        val notification = buildNotification().let { n ->
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, channelId) else Notification.Builder(this)
            builder.setContentTitle("JARVIS hands-free is on").setContentText(message)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now).setOngoing(true)
                .addAction(Notification.Action.Builder(null, "Stop", PendingIntent.getService(this, 1, Intent(this, HandsFreeService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)).build())
                .build()
        }
        manager.notify(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        running.set(false)
        try { recorder?.stop() } catch (_: Exception) {}
        recorder?.release()
        recorder = null
        try { recognizer?.cancel(); recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val ACTION_STOP = "com.jarvis.assistant.STOP"
        private const val NOTIFICATION_ID = 701
    }
}
