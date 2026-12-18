package com.seupacote.dynamicisland.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat

/**
 * Lê a agenda do celular (CalendarContract). A conta Google sincronizada no aparelho
 * aparece aqui automaticamente, então os eventos do Google Agenda chegam sem login extra.
 */
object CalendarRepository {

    data class CalendarInfo(val id: Long, val name: String, val account: String, val color: Int)

    private val meetRegex = Regex(
        """https?://(meet\.google\.com/[a-z\-]+|[\w.-]*zoom\.us/j/\S+|teams\.microsoft\.com/l/meetup-join/\S+)""",
        RegexOption.IGNORE_CASE
    )

    fun hasPermission(context: Context) =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Agendas visíveis no aparelho. */
    fun calendars(context: Context): List<CalendarInfo> {
        if (!hasPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
        )
        val out = mutableListOf<CalendarInfo>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI, projection,
                "${CalendarContract.Calendars.VISIBLE} = 1", null, null
            )?.use { c ->
                while (c.moveToNext()) {
                    out += CalendarInfo(c.getLong(0), c.getString(1) ?: "Agenda", c.getString(2) ?: "", c.getInt(3))
                }
            }
        }
        return out
    }

    /** Eventos entre [from] e [to] (ms), ordenados pelo início. [ids] vazio = todas as agendas. */
    fun events(context: Context, from: Long, to: Long, ids: Set<Long> = emptySet()): List<CalEvent> {
        if (!hasPermission(context)) return emptyList()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.CALENDAR_ID,
            CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            CalendarContract.Instances.DISPLAY_COLOR,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.SELF_ATTENDEE_STATUS,
        )
        val out = mutableListOf<CalEvent>()
        runCatching {
            context.contentResolver.query(
                uri, projection, "${CalendarContract.Instances.VISIBLE} = 1", null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val calId = c.getLong(5)
                    if (ids.isNotEmpty() && calId !in ids) continue
                    // Ignora convites recusados
                    if (c.getInt(10) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED) continue
                    val location = c.getString(8) ?: ""
                    val description = c.getString(9) ?: ""
                    val url = meetRegex.find(location)?.value ?: meetRegex.find(description)?.value
                    out += CalEvent(
                        id = c.getLong(0),
                        title = c.getString(1)?.takeIf { it.isNotBlank() } ?: "(Sem título)",
                        begin = c.getLong(2),
                        end = c.getLong(3),
                        allDay = c.getInt(4) == 1,
                        calendarId = calId,
                        calendarName = c.getString(6) ?: "",
                        color = c.getInt(7),
                        location = location,
                        meetingUrl = url,
                    )
                }
            }
        }
        return out
    }

    /** Abre o evento no app de agenda. */
    fun openEvent(context: Context, eventId: Long, begin: Long?) {
        val intent = Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (begin != null) intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin)
        runCatching { context.startActivity(intent) }
    }

    /** Abre a tela de novo evento do app de agenda. */
    fun newEvent(context: Context) {
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }
}
