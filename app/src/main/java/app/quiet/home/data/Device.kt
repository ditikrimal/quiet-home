package app.quiet.home.data

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import android.provider.ContactsContract
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class BatteryInfo(val level: Int, val charging: Boolean)

object Battery {
    private val _state = MutableStateFlow(BatteryInfo(0, false))
    val state: StateFlow<BatteryInfo> = _state
    private var started = false

    fun start(c: Context) {
        if (started) return
        started = true
        val rx = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, i: Intent) = read(i)
        }
        c.applicationContext.registerReceiver(rx, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { read(it) }
    }

    private fun read(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0)
        _state.value = BatteryInfo(level, st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL)
    }
}

data class EventInfo(val title: String, val start: Long, val allDay: Boolean, val id: Long)

/** Next calendar event in the coming 48 hours. Null when none or when calendar access is missing. */
object Calendar {
    private val _next = MutableStateFlow<EventInfo?>(null)
    val next: StateFlow<EventInfo?> = _next
    private var observing = false

    fun granted(c: Context) = c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun refresh(c: Context) { Thread { refreshNow(c) }.start() }

    private fun refreshNow(c: Context) {
        if (!granted(c)) { _next.value = null; return }
        if (!observing) {
            observing = true
            c.contentResolver.registerContentObserver(CalendarContract.Events.CONTENT_URI, true,
                object : ContentObserver(Handler(Looper.getMainLooper())) { override fun onChange(self: Boolean) = refresh(c) })
        }
        val now = System.currentTimeMillis()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now); ContentUris.appendId(it, now + 48 * 3600_000L)
        }.build()
        _next.value = runCatching {
            c.contentResolver.query(uri, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.END),
                null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { cur ->
                var found: EventInfo? = null
                while (cur.moveToNext() && found == null) {
                    if (cur.getLong(4) < now) continue   // already over
                    found = EventInfo(cur.getString(0) ?: "Event", cur.getLong(1), cur.getInt(2) == 1, cur.getLong(3))
                }
                found
            }
        }.getOrNull()
    }
}

data class ContactInfo(val name: String, val lookup: String, val photo: Uri?)

object Contacts {
    fun granted(c: Context) = c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** favourite (starred) contacts, most contacted first */
    fun starred(c: Context): List<ContactInfo> {
        if (!granted(c)) return emptyList()
        return runCatching {
            c.contentResolver.query(ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY, ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.PHOTO_THUMBNAIL_URI),
                ContactsContract.Contacts.STARRED + "=1", null, ContactsContract.Contacts.TIMES_CONTACTED + " DESC")?.use { cur ->
                buildList { while (cur.moveToNext()) add(ContactInfo(cur.getString(0) ?: "", cur.getString(1), cur.getString(2)?.let(Uri::parse))) }
            } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    fun byLookup(c: Context, key: String): ContactInfo? = starred(c).firstOrNull { it.lookup == key }

    /** first phone number of a contact, or null */
    fun number(c: Context, lookup: String): String? = if (!granted(c)) null else runCatching {
        c.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            ContactsContract.Data.LOOKUP_KEY + "=?", arrayOf(lookup), ContactsContract.CommonDataKinds.Phone.IS_PRIMARY + " DESC")?.use { cur ->
            if (cur.moveToFirst()) cur.getString(0) else null
        }
    }.getOrNull()
}
