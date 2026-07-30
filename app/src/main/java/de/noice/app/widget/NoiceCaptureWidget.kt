package de.noice.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import de.noice.app.MainActivity
import de.noice.app.R
import de.noice.app.data.EntryKind

class NoiceCaptureWidget : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { appWidgetId ->
            val views = RemoteViews(context.packageName, R.layout.widget_noice_capture).apply {
                setOnClickPendingIntent(
                    R.id.widget_normal_capture,
                    captureIntent(context, EntryKind.INBOX, NORMAL_REQUEST_CODE),
                )
                setOnClickPendingIntent(
                    R.id.widget_dream_capture,
                    captureIntent(context, EntryKind.DREAM, DREAM_REQUEST_CODE),
                )
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun captureIntent(
        context: Context,
        kind: EntryKind,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_CAPTURE_KIND, kind.name)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        const val NORMAL_REQUEST_CODE = 10
        const val DREAM_REQUEST_CODE = 11
    }
}
