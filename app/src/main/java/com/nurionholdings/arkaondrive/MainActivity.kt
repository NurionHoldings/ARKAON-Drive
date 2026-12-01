package com.nurionholdings.arkaondrive

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var status: TextView
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var pendingDestination: Destination? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        status = TextView(this).apply { textSize = 20f; text = "음성 목적지를 말씀해 주세요." }
        val listen = Button(this).apply { text = "음성 검색 시작"; setOnClickListener { startSpeech() } }
        val confirm = Button(this).apply {
            text = "확인 / T맵 열기"
            setOnClickListener {
                val destination = pendingDestination
                if (destination == null) {
                    say("확인된 목적지가 없습니다.")
                } else {
                    // The external navigation protocol needs separate real-device verification.
                    say("저장된 ${destination.label} 목적지를 확인했습니다. 티맵을 엽니다. 길안내 시작은 티맵에서 직접 진행해 주세요.")
                    if (!TmapLauncher(this@MainActivity).openApp()) {
                        say("티맵 앱을 찾을 수 없습니다.")
                    }
                    pendingDestination = null
                }
            }
        }
        val cancel = Button(this).apply {
            text = "취소"; setOnClickListener { pendingDestination = null; status.text = "취소했습니다." }
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(32, 40, 32, 40)
            addView(status); addView(listen); addView(confirm); addView(cancel)
        }
        setContentView(panel)
        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) tts?.language = Locale.KOREAN
        }
    }

    private fun startSpeech() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC_PERMISSION)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            say("음성인식 서비스를 사용할 수 없습니다.")
            return
        }
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { status.text = "말씀해 주세요." }
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { status.text = "인식 오류: $error. 다시 시도해 주세요." }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        .orEmpty()
                    pendingDestination = SavedDestinations.findSpoken(spoken)
                    val found = pendingDestination
                    if (found == null) {
                        say("인식: $spoken. 등록된 목적지를 찾지 못했습니다. 목적지 데이터 설정이 필요합니다.")
                    } else {
                        say("${found.label} 목적지가 맞으면 확인 버튼을 누르세요.")
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            })
        }
    }

    private fun say(message: String) {
        status.text = message
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "arkaon-status")
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == MIC_PERMISSION) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startSpeech()
            else status.text = "마이크 권한이 필요합니다."
        }
    }

    override fun onDestroy() {
        recognizer?.destroy()
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    companion object { const val MIC_PERMISSION = 1001 }
}
