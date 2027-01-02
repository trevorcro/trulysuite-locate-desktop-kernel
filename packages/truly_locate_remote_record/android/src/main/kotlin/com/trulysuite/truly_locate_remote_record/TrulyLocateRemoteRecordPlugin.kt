package com.trulysuite.truly_locate_remote_record

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import io.flutter.embedding.engine.plugins.FlutterPlugin
import io.flutter.plugin.common.MethodChannel

/**
 * LocateRemoteRecord's Dart side talks to Android here (moved out of
 * truly_find_device's plugin, 2026-11-16):
 *
 *   trulysuite/locate_remote_record
 *     recordingNotice({on, app})  -> the ongoing "<app> is recording audio"
 *                                    notice while a LISTEN records (the user
 *                                    asked, 2026-11-11: never covert; Google
 *                                    Play forbids covert recording)
 */
class TrulyLocateRemoteRecordPlugin : FlutterPlugin {
    companion object {
        const val CHANNEL = "trulysuite/locate_remote_record"
        private const val RECORDING_ID = 7603
        // v2: the first channel was IMPORTANCE_LOW and got minimised/hidden by
        // some OEMs (the user saw no notice, 2026-11-11); a channel's
        // importance can't be raised after it is made, so a new id is needed.
        private const val RECORDING_CHANNEL = "find_recording2"
    }

    private var channel: MethodChannel? = null

    override fun onAttachedToEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        val context = binding.applicationContext
        channel = MethodChannel(binding.binaryMessenger, CHANNEL).apply {
            setMethodCallHandler { call, result ->
                when (call.method) {
                    "recordingNotice" -> {
                        recordingNotice(
                            context,
                            call.argument<Boolean>("on") == true,
                            call.argument<String>("app") ?: "Phone Finder by Truly Suite",
                        )
                        result.success(null)
                    }
                    else -> result.notImplemented()
                }
            }
        }
        // Clear a capture notice left over from a previous run (the user,
        // 2026-11-11: the recording notice lingered after the app was
        // closed). No capture runs at a fresh attach, so this never clears an
        // active one.
        try {
            context.getSystemService(NotificationManager::class.java)?.apply {
                cancel(RECORDING_ID)
                cancel(FindCaptureActivity.NOTIFICATION_ID)
            }
        } catch (e: Exception) {
        }
    }

    override fun onDetachedFromEngine(binding: FlutterPlugin.FlutterPluginBinding) {
        channel?.setMethodCallHandler(null)
        channel = null
    }

    /** Shows or clears the ongoing "recording audio" notice. */
    private fun recordingNotice(context: Context, on: Boolean, app: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (!on) {
            manager.cancel(RECORDING_ID)
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Default importance so it is clearly shown in the shade the
                // whole time (but silent: no sound, no vibration, no heads-up).
                manager.createNotificationChannel(
                    NotificationChannel(RECORDING_CHANNEL, "Microphone", NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = "Shown while this phone records audio because its owner is looking for it"
                        setSound(null, null)
                        enableVibration(false)
                        lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                    },
                )
            }
            val notification = NotificationCompat.Builder(context, RECORDING_CHANNEL)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("$app is recording audio")
                .setContentText("$app is recording audio so you can find this phone.")
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .build()
            manager.notify(RECORDING_ID, notification)
        } catch (e: Exception) {
            // Notifications are off: recording still shows in Android's own
            // microphone indicator; nothing more to do here.
        }
    }
}
