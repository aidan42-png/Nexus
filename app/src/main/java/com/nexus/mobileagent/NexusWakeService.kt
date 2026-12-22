package com.nexus.mobileagent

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
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class OptimusWakeService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var stopping = false
    private var awaitingCommand = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF) {
                stopListening()
                stopSelf()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenReceiver, filter, RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(screenReceiver, filter)
        createChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_OPTIMUS_WAKE") {
            stopListening()
            stopSelf()
            return START_NOT_STICKY
        }
        stopping = false
        val notification = makeListeningNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(801, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(801, notification)
        }
        listen()
        return START_STICKY
    }

    private fun listen() {
        if (stopping) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return
        }
        try {
            recognizer?.destroy()
            recognizer = if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            } else {
                SpeechRecognizer.createSpeechRecognizer(this)
            }
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: android.os.Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: android.os.Bundle?) {}
                override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
                override fun onResults(results: android.os.Bundle?) {
                    val phrases = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val wakeCommand = phrases.firstNotNullOfOrNull { phrase ->
                        val cleaned = phrase.lowercase(Locale.ROOT)
                            .replace(Regex("[^a-z0-9 ]"), " ").trim()
                        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
                        val wakeIndex = words.indexOf("optimus")
                        if (wakeIndex >= 0 && wakeIndex <= 1) words.drop(wakeIndex + 1).joinToString(" ")
                            .takeIf { wakeIndex == 0 || words.size > 1 }
                        else null
                    }
                    val heard = phrases.firstOrNull()?.trim().orEmpty()
                    val heardWakeWordAlone = phrases.any { phrase ->
                        phrase.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9 ]"), " ")
                            .trim().split(Regex("\\s+")).firstOrNull() == "optimus"
                    }
                    when {
                        !wakeCommand.isNullOrBlank() -> {
                            awaitingCommand = false
                            notifyWake(wakeCommand)
                            retry()
                        }
                        awaitingCommand && heard.isNotBlank() -> {
                            awaitingCommand = false
                            notifyWake(heard)
                            retry()
                        }
                        heardWakeWordAlone -> {
                            awaitingCommand = true
                            retry()
                        }
                        else -> retry()
                    }
                }
                override fun onError(error: Int) { retry() }
            })
            val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 4)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            recognizer?.startListening(request)
        } catch (_: Exception) {
            retry()
        }
    }

    private fun retry() {
        if (!stopping) {
            handler.removeCallbacksAndMessages(null)
            handler.postDelayed({ listen() }, 800)
        }
    }

    private fun notifyWake(command: String) {
        // Try to bring OPTIMUS directly to the foreground and execute the words
        // captured after the wake phrase. Android may block background launches;
        // in that case retain a notification as a system-approved fallback.
        val open = Intent(this, MainActivity::class.java)
            .putExtra("nexus_wake_detected", true)
            .putExtra("nexus_voice_command", command)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        try {
            startActivity(open)
        } catch (_: Exception) {
            val pending = PendingIntent.getActivity(this, 802, open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "nexus_wake_alerts")
                else @Suppress("DEPRECATION") Notification.Builder(this)
            val notification = builder.setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("OPTIMUS heard you")
                .setContentText("Tap to run: $command")
                .setContentIntent(pending).setAutoCancel(true)
                .setPriority(Notification.PRIORITY_HIGH).build()
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).notify(802, notification)
        }
    }

    private fun makeListeningNotification(): Notification {
        val stop = PendingIntent.getService(this, 803,
            Intent(this, OptimusWakeService::class.java).setAction("STOP_OPTIMUS_WAKE"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "nexus_wake_listener")
            else @Suppress("DEPRECATION") Notification.Builder(this)
        return builder.setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("OPTIMUS is listening")
            .setContentText("Wake-word listening while the screen is on.")
            .addAction(android.R.drawable.ic_media_pause, "Stop", stop)
            .setOngoing(true).build()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(NotificationChannel("nexus_wake_listener", "OPTIMUS listening", NotificationManager.IMPORTANCE_LOW))
            manager.createNotificationChannel(NotificationChannel("nexus_wake_alerts", "OPTIMUS wake alerts", NotificationManager.IMPORTANCE_HIGH))
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Keep the foreground wake listener alive when Android removes the app's
        // task from Recents. The service is explicitly configured stopWithTask=false.
        val enabled = getSharedPreferences("nexus", MODE_PRIVATE)
            .getBoolean("wake_enabled", false)
        if (enabled && !stopping && recognizer == null) {
            try {
                startForeground(801, makeListeningNotification())
                handler.postDelayed({ if (!stopping) listen() }, 900)
            } catch (_: Exception) {
                // Android may still stop background microphone services under
                // system policy; the user can re-enable listening from OPTIMUS.
            }
        }
    }

    private fun stopListening() {
        stopping = true
        handler.removeCallbacksAndMessages(null)
        try { recognizer?.cancel() } catch (_: Exception) {}
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
    }

    override fun onDestroy() {
        stopListening()
        try { unregisterReceiver(screenReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
