package kr.nurion.arkaon.drive.voice

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kr.nurion.arkaon.drive.bluetooth.CarBluetoothMonitor
import kr.nurion.arkaon.drive.data.TrialLog
import java.util.Locale
import java.util.UUID

class VoiceIO(private val context: Context) : TextToSpeech.OnInitListener {
    private val main = Handler(Looper.getMainLooper())
    private val tts = TextToSpeech(context.applicationContext, this)
    private var ready = false
    private var session = 0
    private var recognizer: SpeechRecognizer? = null
    private var focusRequest: AudioFocusRequest? = null
    private val pending = ArrayDeque<Pair<String, () -> Unit>>()
    private val _recognizing = MutableStateFlow(false)
    val recognizing: StateFlow<Boolean> = _recognizing

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) tts.language = Locale.KOREAN
        val queued = pending.toList()
        pending.clear()
        if (!ready) queued.forEach { it.second.invoke() }
        else queued.forEach { (text, done) -> speak(text, done) }
    }

    fun speakThenListen(
        text: String,
        useCarAudio: Boolean,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val token = ++session
        speak(text) {
            if (token != session) return@speak
            if (useCarAudio) {
                CarBluetoothMonitor.routeToCar(context)
                TrialLog.write(context, "MIC_PATH", "command-sco")
                main.postDelayed({
                    if (token == session) listen(token, onResult, onError)
                }, 700)
            } else {
                TrialLog.write(context, "MIC_PATH", "command-phone")
                listen(token, onResult, onError)
            }
        }
    }

    fun speak(text: String, onDone: () -> Unit = {}) {
        if (!ready) {
            pending.add(text to onDone)
            return
        }
        val utterance = UUID.randomUUID().toString()
        holdFocus()
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) {
                if (utteranceId == utterance) main.post {
                    dropFocus()
                    onDone()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == utterance) main.post {
                    dropFocus()
                    onDone()
                }
            }
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utterance)
    }

    private fun holdFocus() {
        val audio = context.applicationContext.getSystemService(AudioManager::class.java) ?: return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setOnAudioFocusChangeListener({ change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                    main.post {
                        tts.stop()
                        TrialLog.write(context, "AUDIO_FOCUS_LOSS", "tts-stopped")
                    }
                }
            }, main)
            .build()
        focusRequest = request
        audio.requestAudioFocus(request)
    }

    private fun dropFocus() {
        val audio = context.applicationContext.getSystemService(AudioManager::class.java) ?: return
        focusRequest?.let { audio.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    fun stop() {
        session += 1
        markRecognizing(false)
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        tts.stop()
        dropFocus()
        CarBluetoothMonitor.releaseCar(context)
    }

    fun shutdown() {
        stop()
        tts.shutdown()
    }

    private fun listen(token: Int, onResult: (String) -> Unit, onError: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("이 기기에서 음성 인식을 사용할 수 없습니다.")
            return
        }
        recognizer?.destroy()
        val next = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
        recognizer = next
        next.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (token == session) markRecognizing(true)
            }

            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                if (token == session) markRecognizing(false)
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
            override fun onResults(results: Bundle?) {
                if (token != session) return
                markRecognizing(false)
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isBlank()) onError("음성을 알아듣지 못했습니다.") else onResult(text)
            }

            override fun onError(error: Int) {
                if (token != session) return
                markRecognizing(false)
                onError(errorText(error))
            }
        })
        next.startListening(recognizerIntent())
    }

    private fun recognizerIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ko-KR")
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
    }

    private fun markRecognizing(active: Boolean) {
        if (Looper.myLooper() == Looper.getMainLooper()) _recognizing.value = active
        else main.post { _recognizing.value = active }
    }

    private fun errorText(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "마이크 오디오를 열지 못했습니다."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "마이크 권한이 필요합니다."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "음성 인식 네트워크에 연결하지 못했습니다."
        SpeechRecognizer.ERROR_NO_MATCH -> "음성을 알아듣지 못했습니다."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "음성 인식기가 사용 중입니다."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "음성이 들리지 않았습니다."
        else -> "음성 인식에 실패했습니다."
    }
}
