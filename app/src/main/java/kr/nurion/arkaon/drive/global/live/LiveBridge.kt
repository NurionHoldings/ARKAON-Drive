package kr.nurion.arkaon.drive.global.live

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech

/** App-owned interpreter. It never marks a navigation feed as verified. */
class LiveBridge(context: Context) : TextToSpeech.OnInitListener {
    private val prefs = LivePreferences(context.applicationContext)
    private val main = Handler(Looper.getMainLooper())
    private var closed = false
    private val tts = TextToSpeech(context.applicationContext, this)
    private val speech = ReadySpeech(AndroidLiveSpeech(tts))
    private val session = LiveSession(speech)

    init {
        val settings = runCatching { prefs.load(prefs.country()) }.getOrElse { LiveSettings(mode = LiveMode.LOCAL_ONLY) }
        session.configure(settings)
        session.connect(
            Provider.GOOGLE_SDK,
            authorized = false,
            feedVerified = false,
            originalCompletionVerified = false
        )
    }

    override fun onInit(status: Int) {
        main.post { if (!closed) speech.ready = status == TextToSpeech.SUCCESS }
    }

    fun apply(value: LiveSettings) = onMain { if (!closed) session.configure(value) }

    fun command(text: String): String? {
        val country = prefs.country()
        val current = prefs.load(country)
        val next = LiveCommands.apply(text, current) ?: return null
        prefs.save(country, next)
        apply(next)
        return LiveNotices.afterCommand(current, next)
    }

    fun shutdown() {
        onMain {
            if (!closed) {
                closed = true
                session.disconnect()
                speech.ready = false
                tts.shutdown()
            }
        }
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }
}

private class ReadySpeech(private val output: LiveSpeechOutput) : LiveSpeechOutput {
    @Volatile var ready: Boolean = false
    override fun stop() { if (ready) output.stop() }
    override fun speak(plan: SpeechPlan): Boolean = ready && output.speak(plan)
}

object LiveNotices {
    fun afterCommand(previous: LiveSettings, next: LiveSettings): String = when {
        next.mode == LiveMode.LOCAL_ONLY && previous.mode != LiveMode.LOCAL_ONLY ->
            "추가 안내를 껐습니다. 대기 문장과 아르카온 음성만 취소했습니다. 현지 안내는 그대로입니다."
        next.mode == LiveMode.DUAL && previous.mode == LiveMode.LOCAL_ONLY ->
            "추가 안내를 켰습니다. 공식 안내 데이터가 오기 전에는 말하지 않습니다."
        else -> "통역 설정을 저장했습니다. 안내 데이터는 아직 수신하지 않습니다."
    }
}
