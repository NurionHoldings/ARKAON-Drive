package kr.nurion.arkaon.drive.global.live

import android.speech.tts.TextToSpeech
import android.os.Bundle
import android.os.SystemClock
import java.util.Locale
import java.util.UUID

// Owner supplies initialized, dedicated TTS; never pass the shared app speech engine.
// Owner must obtain audio focus and serialize calls before invoking this adapter.
class AndroidLiveSpeech(private val tts: TextToSpeech) : LiveSpeechOutput {
    override fun stop() { tts.stop() }
    override fun speak(plan: SpeechPlan): Boolean {
        if (SystemClock.elapsedRealtime() >= plan.expiresAtMs || plan.volume <= 0f) return false
        if (plan.language !in GuidanceLanguage.supported()) return false
        if (tts.setLanguage(Locale.forLanguageTag(plan.language)) < TextToSpeech.LANG_AVAILABLE) return false
        if (tts.setSpeechRate(plan.speed) != TextToSpeech.SUCCESS) return false
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, plan.volume) }
        return tts.speak(plan.text, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString()) == TextToSpeech.SUCCESS
    }
}
