package nafa.nekolabs.saku.notes

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import nafa.nekolabs.saku.MainActivity
import nafa.nekolabs.saku.R
import nafa.nekolabs.saku.SakuApp
import nafa.nekolabs.saku.ffi.SakuCore

private const val CHANNEL = "tasks"
private const val EXTRA_ID = "task"

/**
 * One inexact alarm per upcoming task, so no background service is needed. Alarms for finished or
 * deleted tasks are left in place; the receiver checks the database before notifying.
 */
fun scheduleReminders(context: Context, core: SakuCore) {
    val alarms = context.getSystemService(AlarmManager::class.java)
    core.taskUpcoming(System.currentTimeMillis(), 100u).forEach { task ->
        val due = task.dueAt ?: return@forEach
        val intent = Intent(context, ReminderReceiver::class.java)
            .setData(Uri.parse("saku://task/${task.id}"))
            .putExtra(EXTRA_ID, task.id)
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, due, pending)
    }
}

/** Also handles reboot, which clears all alarms. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID)
        if (id == null && intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as SakuApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            app.core { core ->
                if (id != null) core.taskList(1000u).firstOrNull { it.id == id && !it.done }?.let { notify(context, id, it.title) }
                scheduleReminders(context, core)
            }
            pending.finish()
        }
    }

    private fun notify(context: Context, id: String, title: String) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Pengingat tugas", NotificationManager.IMPORTANCE_DEFAULT))
            android.app.Notification.Builder(context, CHANNEL)
        } else {
            return
        }
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        // Lock screens show only that a reminder exists, not its text.
        val notification = builder.setSmallIcon(R.drawable.ic_launcher).setContentTitle(title)
            .setContentIntent(open).setAutoCancel(true)
            .setVisibility(android.app.Notification.VISIBILITY_PRIVATE).build()
        // Without the permission the system silently drops the notification.
        manager.notify(id.hashCode(), notification)
    }
}
