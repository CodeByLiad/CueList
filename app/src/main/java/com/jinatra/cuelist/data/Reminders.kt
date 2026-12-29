package com.jinatra.cuelist.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.jinatra.cuelist.MainActivity
import com.jinatra.cuelist.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Reminders that actually fire.
 *
 * The screen offers "Remind me the day before", so something has to ring. The alarm is
 * deliberately inexact ([AlarmManager.setAndAllowWhileIdle]): a reminder that something airs
 * tomorrow is useful within the hour, and exact alarms need a permission the user has to grant
 * in Settings, which is a lot to ask for a nudge about a television programme.
 *
 * Every write to the library reschedules the lot. There are a handful of dated episodes, not
 * thousands, so cancelling and re-setting them all is cheaper to reason about than working out
 * what changed.
 */
object Reminders {

    const val CHANNEL = "airing"
    private const val HOUR = 20   // 8pm the evening before

    fun channel(context: Context) {
        val m = context.getSystemService<NotificationManager>() ?: return
        m.createNotificationChannel(
            NotificationChannel(CHANNEL, "Airing tomorrow", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "The evening before something on your list airs." }
        )
    }

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    /** Everything that would ring, given the library and the master switch. */
    fun due(library: Library, on: Boolean, today: LocalDate): List<Pair<Title, Due>> =
        if (!on) emptyList() else library.titles
            .filter { it.remind && it.status != Status.Dropped }
            .flatMap { t -> t.dues.mapNotNull { d -> d.day?.let { t to d } } }
            .filter { (_, d) -> LocalDate.ofEpochDay(d.day!!).minusDays(1) >= today }

    fun reschedule(context: Context, library: Library, on: Boolean, today: LocalDate = LocalDate.now()) {
        val alarms = context.getSystemService<AlarmManager>() ?: return
        // Cancel everything we might have set before, then set what is still wanted.
        library.titles.forEach { t ->
            t.dues.forEach { d -> alarms.cancel(intent(context, t, d, PendingIntent.FLAG_NO_CREATE) ?: return@forEach) }
        }
        if (!allowed(context)) return
        due(library, on, today).forEach { (t, d) ->
            val at = LocalDate.ofEpochDay(d.day!!).minusDays(1)
                .atTime(LocalTime.of(HOUR, 0))
                .atZone(ZoneId.systemDefault())
                .toInstant().toEpochMilli()
            if (at <= System.currentTimeMillis()) return@forEach
            alarms.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, at,
                intent(context, t, d, PendingIntent.FLAG_UPDATE_CURRENT)!!,
            )
        }
    }

    private fun intent(context: Context, title: Title, due: Due, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            (title.id + due.id).hashCode(),
            Intent(context, ReminderReceiver::class.java)
                .putExtra("name", title.name)
                .putExtra("what", due.label)
                .putExtra("where", title.where),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!Reminders.allowed(context)) return
        val name = intent.getStringExtra("name") ?: return
        val what = intent.getStringExtra("what").orEmpty()
        val where = intent.getStringExtra("where").orEmpty()
        Reminders.channel(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        NotificationManagerCompat.from(context).notify(
            name.hashCode(),
            NotificationCompat.Builder(context, Reminders.CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_cuelist)
                .setContentTitle("$name tomorrow")
                .setContentText(listOf(what, where).filter { it.isNotBlank() }.joinToString(" \u00b7 "))
                .setAutoCancel(true)
                .setContentIntent(open)
                .build(),
        )
    }
}

/** Alarms do not survive a restart, so they are set again once the phone is up. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        try {
            val store = CueStore(context.applicationContext)
            runBlocking {
                Reminders.reschedule(context, store.library.first(), store.settings.first().reminders)
            }
        } finally {
            pending.finish()
        }
    }
}
