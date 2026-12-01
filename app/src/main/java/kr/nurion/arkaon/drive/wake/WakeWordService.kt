package kr.nurion.arkaon.drive.wake

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import kr.nurion.arkaon.drive.AppLinks
import kr.nurion.arkaon.drive.MainActivity
import kr.nurion.arkaon.drive.R
import kr.nurion.arkaon.drive.bluetooth.CarBluetoothMonitor
import kr.nurion.arkaon.drive.data.AppSettings
import kr.nurion.arkaon.drive.data.TrialLog
import kr.nurion.arkaon.drive.logic.DestinationMatch
import kr.nurion.arkaon.drive.logic.NavPhraseFilter

class WakeWordService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var paused = false
    private var heard = false
    private var callPaused = false
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var monitor: CarBluetoothMonitor

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val event = if (intent?.action == Intent.ACTION_SCREEN_OFF) "SCREEN_OFF" else "SCREEN_ON"
            TrialLog.write(
                this@WakeWordService,
                event,
                "화면이 꺼진 상태의 호출어 인식은 기기마다 다르며 아직 검증 전입니다."
            )
        }
    }

    private val retry = Runnable { arm() }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startInForeground("호출어를 준비하고 있습니다.")
        monitor = CarBluetoothMonitor(this)
        monitor.start()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(screen, filter, RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(screen, filter)
        }
        val power = getSystemService(PowerManager::class.java)
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "arkaon:standby").apply {
            setReferenceCounted(false)
            acquire(4 * 60 * 60 * 1000L)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            AppLinks.ACTION_RELEASE -> {
                AppSettings(this).wakeEnabled = false
                releaseHardware()
                TrialLog.write(this, "MIC_RELEASE", "service")
                stopSelf()
                return START_NOT_STICKY
            }
            AppLinks.ACTION_PAUSE -> {
                paused = true
                main.removeCallbacks(retry)
                stopRecognizer()
                notify("아르카온 음성 대화 중에는 호출어를 잠시 멈춥니다.")
            }
            AppLinks.ACTION_RESUME -> {
                paused = false
                arm()
            }
            else -> arm()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        main.removeCallbacks(retry)
        releaseHardware()
        runCatching { unregisterReceiver(screen) }
        if (::monitor.isInitialized) monitor.stop()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun arm() {
        val settings = AppSettings(this)
        if (!settings.wakeEnabled) {
            stopSelf()
            return
        }
        if (paused) return
        val mode = getSystemService(AudioManager::class.java)?.mode
        if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_RINGTONE) {
            if (!callPaused) TrialLog.write(this, "CALL_PAUSE", "mode=$mode")
            callPaused = true
            stopRecognizer()
            notify("통화 중에는 음성 대기를 멈춥니다.")
            main.removeCallbacks(retry)
            main.postDelayed(retry, 2000)
            return
        }
        if (callPaused) {
            callPaused = false
            TrialLog.write(this, "CALL_RESUME", "mode=$mode")
        }
        val link = monitor.link.value
        if (settings.wakeOnlyInCar && link.devices.isEmpty()) {
            stopRecognizer()
            notify(
                if (!link.permissionGranted) "블루투스 권한이 필요합니다."
                else "차량 블루투스를 기다리는 중입니다."
            )
            main.removeCallbacks(retry)
            main.postDelayed(retry, 4000)
            return
        }
        listen(settings.wakePhrase)
    }

    private fun listen(phrase: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            notify("이 기기에서 음성 인식을 사용할 수 없습니다.")
            return
        }
        stopRecognizer()
        heard = false
        val car = monitor.link.value.devices
        TrialLog.write(this, "MIC_PATH", if (car.isEmpty()) "standby-phone" else "standby-car-available ${car.joinToString(",")}")
        notify("“$phrase”이라고 부르면 안내를 시작합니다.")
        val next = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = next
        next.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                // Wait for the final transcript so a destination is not truncated.
            }

            override fun onResults(results: Bundle?) {
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (recognizer !== next || paused) return
                consume(text, phrase)
                if (!heard) restart()
            }

            override fun onError(error: Int) {
                if (recognizer === next && !paused) restart()
            }
        })
        next.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
        )
    }

    private fun consume(text: String, phrase: String) {
        if (heard || text.isBlank()) return
        if (NavPhraseFilter.isGuidanceEcho(text, phrase)) {
            TrialLog.write(this, "GUIDANCE_ECHO", text.take(80))
            return
        }
        val wake = DestinationMatch.normalize(phrase)
        if (wake.length < 2 || !DestinationMatch.normalize(text).contains(wake)) return
        heard = true
        val rest = text.replace(phrase, "", ignoreCase = true).trim()
        val launch = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AppLinks.EXTRA_NONCE, System.currentTimeMillis())
            if (rest.length >= 2) putExtra(AppLinks.EXTRA_QUERY, rest)
        }
        val pending = PendingIntent.getActivity(
            this,
            7,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        notify("호출어를 들었습니다. 알림을 눌러 안내를 시작하세요.", pending)
        runCatching { startActivity(launch) }
        stopRecognizer()
        // Recover standby if Android blocks background activity launch.
        main.removeCallbacks(retry)
        main.postDelayed(retry, 12000)
    }

    private fun restart() {
        stopRecognizer()
        if (paused) return
        main.removeCallbacks(retry)
        main.postDelayed(retry, 800)
    }

    private fun stopRecognizer() {
        val old = recognizer
        recognizer = null
        old?.cancel()
        old?.destroy()
    }

    private fun startInForeground(text: String) {
        val notification = notification(text, contentIntent())
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTICE_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTICE_ID, notification)
        }
    }

    private fun notify(text: String, pending: PendingIntent = contentIntent()) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTICE_ID, notification(text, pending))
    }

    private fun contentIntent(): PendingIntent {
        val open = Intent(this, MainActivity::class.java)
        return PendingIntent.getActivity(
            this,
            1,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notification(text: String, pending: PendingIntent): Notification {
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notice)
            .setContentTitle("ARKAON DRIVE 호출어")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(R.drawable.ic_notice, "마이크 해제", releaseIntent())
            .build()
    }

    private fun releaseIntent(): PendingIntent {
        val intent = Intent(this, WakeWordService::class.java).setAction(AppLinks.ACTION_RELEASE)
        return PendingIntent.getService(
            this,
            9,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun releaseHardware() {
        stopRecognizer()
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL,
            getString(R.string.wake_channel),
            NotificationManager.IMPORTANCE_LOW
        )
        channel.description = getString(R.string.wake_channel_desc)
        manager.createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL = "wake"
        const val NOTICE_ID = 21
    }
}
