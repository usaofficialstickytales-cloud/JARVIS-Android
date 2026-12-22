package com.jarvis.assistant

import android.Manifest
import androidx.activity.ComponentActivity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private lateinit var status: TextView
    private lateinit var library: BookLibrary
    private lateinit var results: TextView
    private lateinit var searchBox: EditText
    private val worker: ExecutorService = Executors.newSingleThreadExecutor()
    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) readBookPage(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        library = BookLibrary(this)
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 32, 24, 24)
            setBackgroundColor(0xFF101820.toInt())
        }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 28f
            gravity = Gravity.CENTER
            setTextColor(0xFFE8F1F8.toInt())
        }
        status = TextView(this).apply {
            text = "PERSONAL AI ASSISTANT"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(0xFF71D6C5.toInt())
            setPadding(0, 16, 0, 16)
        }
        val start = button("ENABLE HANDS-FREE LISTENING") { requestAudioAndStart() }
        val stop = button("STOP LISTENING") {
            stopService(Intent(this, HandsFreeService::class.java))
            status.text = "LISTENING STOPPED"
        }
        val addPage = button("ADD BOOK PAGE PHOTO") {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        searchBox = EditText(this).apply {
            hint = "Search your saved book knowledge"
            setSingleLine(true)
        }
        val search = button("SEARCH KNOWLEDGE") { showSearch(searchBox.text.toString()) }
        results = TextView(this).apply {
            text = "Knowledge library: ${library.count()} pages saved. Add book photos to build your personal knowledge base."
            textSize = 15f
            setTextColor(0xFFE8F1F8.toInt())
            setPadding(8, 18, 8, 18)
        }
        root.addView(title)
        root.addView(status)
        root.addView(start)
        root.addView(stop)
        root.addView(addPage)
        root.addView(searchBox)
        root.addView(search)
        val scroll = ScrollView(this).apply { addView(results) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun button(label: String, action: () -> Unit) =
        Button(this).apply { text = label; isAllCaps = false; setOnClickListener { action() } }

    private fun readBookPage(uri: Uri) {
        status.text = "READING BOOK PHOTO..."
        try {
            val image = InputImage.fromFilePath(this, uri)
            val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val devanagari = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
            latin.process(image)
                .addOnSuccessListener { latinText ->
                    devanagari.process(image)
                        .addOnSuccessListener { devText ->
                            val latinValue = latinText.text.trim()
                            val devValue = devText.text.trim()
                            val extracted = if (devValue.length > latinValue.length) devValue else latinValue
                            if (extracted.isBlank()) {
                                status.text = "No readable text found. Try a clearer, straight photo."
                            } else {
                                worker.execute {
                                    val id = library.savePage("Book page ${System.currentTimeMillis()}", extracted)
                                    runOnUiThread {
                                        status.text = "Saved page #$id • ${library.count()} pages in knowledge base"
                                        results.text = extracted.take(6000)
                                    }
                                }
                            }
                        }
                        .addOnFailureListener { e -> status.text = "Devanagari OCR issue: ${e.localizedMessage}" }
                        .addOnCompleteListener { latin.close(); devanagari.close() }
                }
                .addOnFailureListener { e ->
                    latin.close()
                    devanagari.close()
                    status.text = "OCR failed: ${e.localizedMessage}"
                }
        } catch (e: Exception) {
            status.text = "Could not open image: ${e.localizedMessage}"
        }
    }

    private fun showSearch(query: String) {
        worker.execute {
            val pages = library.search(query)
            val text = if (pages.isEmpty()) "No matching saved pages yet." else pages.joinToString("\n\n---\n\n") {
                "${it.title}\n${it.body.take(1800)}"
            }
            runOnUiThread { results.text = text }
        }
    }

    private fun requestAudioAndStart() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = permissions.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 41) else startHandsFree()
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
        if (requestCode == 41 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) startHandsFree()
        else status.text = "Microphone permission is required for hands-free activation"
    }

    override fun onDestroy() {
        worker.shutdown()
        library.close()
        super.onDestroy()
    }
}
