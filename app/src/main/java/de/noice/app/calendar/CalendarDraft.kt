package de.noice.app.calendar

import android.content.Intent
import android.provider.CalendarContract

data class CalendarDraft(
    val title: String,
    val description: String,
    val beginMillis: Long? = null,
    val endMillis: Long? = null,
)

object CalendarIntentFactory {
    fun create(draft: CalendarDraft): Intent =
        Intent(Intent.ACTION_INSERT)
            .setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, draft.title)
            .putExtra(CalendarContract.Events.DESCRIPTION, draft.description)
            .apply {
                draft.beginMillis?.let { putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it) }
                draft.endMillis?.let { putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it) }
            }
}
