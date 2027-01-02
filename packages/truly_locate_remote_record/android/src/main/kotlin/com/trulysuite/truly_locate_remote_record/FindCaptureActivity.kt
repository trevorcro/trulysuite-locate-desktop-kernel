package com.trulysuite.truly_locate_remote_record

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import androidx.core.app.NotificationCompat

/**
 * A photo or listen find push (serverws FcmPush.Find, "find": "photo" or
 * "listen") wakes the app (moved here from truly_find_device's
 * FindPushReceiver, 2026-11-16: only an app with
 * truly_locate_remote_record answers photos and listening). The capture
 * itself is Dart's, once the app is up. "stop_listen" is Dart's alone (the
 * app is open while it records).
 */
class RemoteRecordPushReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        try {
            val extras = intent.extras ?: return
            if (extras.getString("type") != "find") return
            val command = extras.getString("command") ?: return
            when (extras.getString("find")) {
                "photo", "listen" -> FindCaptureActivity.wake(context, command)
            }
        } catch (e: Exception) {
            // Never in the way of firebase_messaging's own receiver.
            Log.w("TrulyFind", "remote record push: $e")
        }
    }
}

/**
 * Brings the app to the front so a lost phone can take a photo or record its
 * microphone when its owner asks while the app is CLOSED (the user asked,
 * 2026-11-11: "camera not working" — the camera and the microphone cannot run
 * from a push's background isolate, so the Dart capture needs a running
 * activity). A PHOTO or LISTEN find push, with the app not already in front,
 * raises this over the lock screen (USE_FULL_SCREEN_INTENT, showWhenLocked,
 * turnScreenOn), which starts the app's own Flutter activity. When Flutter
 * resumes, truly_find_device's pending-finds path hands the find to
 * LocateRemoteRecord, which captures and uploads; then this finishes.
 *
 * REAL limits (nothing here is covert; a notice always shows while recording,
 * and a photo leaves one too):
 *  - App closed, screen off or on the lock screen: the screen turns on and
 *    this shows, bringing the app up; on an insecure (swipe) lock it resumes
 *    and captures, on a secure lock the app waits behind the keyguard and
 *    captures when the phone is next unlocked (the pending find is kept).
 *  - App closed but the phone unlocked and in use: Android may show only a
 *    heads-up and not foreground the app; then it is taken on next open, as
 *    before. This never claims to always work.
 */
class FindCaptureActivity : Activity() {
    companion object {
        const val CHANNEL = "find_capture"
        const val NOTIFICATION_ID = 7604

        /**
         * Raise the capture activity over the lock screen for [command], unless
         * the app is already in front (a push then reaches Dart directly, which
         * captures with the app open). Uses a full-screen-intent notification,
         * the way Android allows a background app to come up over the lock
         * screen.
         */
        fun wake(context: Context, command: String) {
            try {
                if (foreground(context)) return
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    manager.getNotificationChannel(CHANNEL) == null
                ) {
                    manager.createNotificationChannel(
                        NotificationChannel(CHANNEL, "Find Your Device", NotificationManager.IMPORTANCE_HIGH).apply {
                            description = "Brings the app up so this phone can answer its owner when it is being found"
                            setSound(null, null)
                            enableVibration(false)
                            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                        },
                    )
                }
                val open = PendingIntent.getActivity(
                    context,
                    3,
                    Intent(context, FindCaptureActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                        .putExtra("command", command),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                val notification = NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                    .setContentTitle("Finding this phone")
                    .setContentText("Its owner is looking for this phone.")
                    .setCategory(NotificationCompat.CATEGORY_EVENT)
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .setAutoCancel(true)
                    // Clears itself if the activity never launched (unlocked &
                    // in use → only a heads-up), so it does not linger (the
                    // user, 2026-11-11).
                    .setTimeoutAfter(60000L)
                    .setContentIntent(open)
                    .setFullScreenIntent(open, true)
                    .build()
                manager.notify(NOTIFICATION_ID, notification)
            } catch (e: Exception) {
                Log.w("TrulyFind", "capture wake: $e")
            }
        }

        /** Whether this app's own process is in the foreground right now. */
        private fun foreground(context: Context): Boolean {
            return try {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager ?: return false
                val mine = context.packageName
                am.runningAppProcesses?.any {
                    (it.processName == mine || it.processName.startsWith("$mine:")) &&
                        it.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
                } ?: false
            } catch (e: Exception) {
                false
            }
        }
    }

    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        // Bring the app's own Flutter activity up: once it resumes, Dart's
        // pending-finds path captures and uploads (the app open).
        try {
            val launch = packageManager.getLaunchIntentForPackage(packageName)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                startActivity(launch)
            }
        } catch (e: Exception) {
            Log.w("TrulyFind", "capture launch: $e")
        }
        // Let the app take over, then step aside; the capture runs in the app.
        main.postDelayed({ finish() }, 1500L)
    }
}
