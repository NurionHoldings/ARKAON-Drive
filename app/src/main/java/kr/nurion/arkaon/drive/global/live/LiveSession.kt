package kr.nurion.arkaon.drive.global.live

interface LiveSpeechOutput {
    fun stop()
    fun speak(plan: SpeechPlan): Boolean
}

// All methods must run on the same serialized owner thread.
class LiveSession(private val output: LiveSpeechOutput) {
    private val engine = LiveInterpreter()
    private var active = false
    private var route: String? = null
    private var pending: SpeechPlan? = null
    private var playingUntil: Long? = null
    private var settings = LiveSettings()
    fun connect(provider: Provider, authorized: Boolean, feedVerified: Boolean, originalCompletionVerified: Boolean) {
        disconnect()
        active = ProviderCapabilities.liveReady(provider, authorized, feedVerified, originalCompletionVerified)
    }
    fun disconnect() {
        active = false
        route = null
        engine.changeRoute(null)
        cancel()
    }
    fun configure(value: LiveSettings) {
        cancel()
        settings = value
        engine.configure(value)
    }
    fun routeChanged(id: String?) {
        if (route == id) return
        cancel()
        route = id
        engine.changeRoute(id)
    }
    fun cancel() { pending = null; playingUntil = null; output.stop() }
    fun receive(event: GuidanceEvent, now: Long, originalFinished: Boolean, callActive: Boolean) {
        if (!active || callActive || !originalFinished || settings.mode == LiveMode.LOCAL_ONLY) { cancel(); return }
        val next = engine.plan(event, now, originalFinished, callActive) ?: return
        cancel()
        pending = next
    }
    fun tick(now: Long, originalFinished: Boolean, callActive: Boolean, audioAllowed: Boolean) {
        if (!active || !originalFinished || callActive || !audioAllowed || settings.mode == LiveMode.LOCAL_ONLY) { cancel(); return }
        if (playingUntil?.let { now >= it } == true) cancel()
        val p = pending ?: return
        if (now >= p.expiresAtMs) { cancel(); return }
        if (now < p.notBeforeMs) return
        pending = null
        if (output.speak(p)) playingUntil = p.expiresAtMs
        else cancel()
    }
}
