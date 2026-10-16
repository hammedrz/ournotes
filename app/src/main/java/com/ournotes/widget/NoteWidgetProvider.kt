package com.ournotes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.ournotes.MainActivity
import com.ournotes.R
import com.ournotes.data.database.AppDatabase
import com.ournotes.data.model.Note
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NoteWidgetProvider : AppWidgetProvider() {

    companion object {
        const val ACTION_PREV_NOTE = "com.ournotes.widget.ACTION_PREV"
        const val ACTION_NEXT_NOTE = "com.ournotes.widget.ACTION_NEXT"
        const val ACTION_REFRESH_NOTE = "com.ournotes.widget.ACTION_REFRESH"

        private const val PREFS_NAME = "WidgetPrefs"
        private const val KEY_INDEX = "widget_note_index"

        fun getSelectedNoteIndex(context: Context): Int {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return prefs.getInt(KEY_INDEX, 0)
        }

        fun setSelectedNoteIndex(context: Context, index: Int) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putInt(KEY_INDEX, index).apply()
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateAllWidgetsSync(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action
        if (action == ACTION_PREV_NOTE || action == ACTION_NEXT_NOTE || action == ACTION_REFRESH_NOTE) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    if (action == ACTION_REFRESH_NOTE) {
                        try {
                            com.ournotes.data.api.SyncService.performSync(context)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    val db = AppDatabase.getDatabase(context)
                    val notes = db.noteDao().getAllNotesSync()
                    if (notes.isNotEmpty()) {
                        var currentIndex = getSelectedNoteIndex(context)
                        if (action == ACTION_PREV_NOTE) {
                            currentIndex = (currentIndex - 1 + notes.size) % notes.size
                        } else if (action == ACTION_NEXT_NOTE) {
                            currentIndex = (currentIndex + 1) % notes.size
                        }
                        setSelectedNoteIndex(context, currentIndex)
                    }

                    val appWidgetManager = AppWidgetManager.getInstance(context)
                    val appWidgetIds = appWidgetManager.getAppWidgetIds(
                        android.content.ComponentName(context, NoteWidgetProvider::class.java)
                    )
                    updateAllWidgetsSync(context, appWidgetManager, appWidgetIds)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private suspend fun updateAllWidgetsSync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val db = AppDatabase.getDatabase(context)
        val notes = db.noteDao().getAllNotesSync()
        val currentIndex = getSelectedNoteIndex(context)

        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.note_widget)

            if (notes.isEmpty()) {
                views.setTextViewText(R.id.widget_index_text, "No Notes")
                views.setViewVisibility(R.id.widget_pin_indicator, View.GONE)
                views.setTextViewText(R.id.widget_title_text, "A note for us")
                views.setViewVisibility(R.id.widget_content_list, View.GONE)
                views.setViewVisibility(R.id.widget_content_text, View.VISIBLE)
                views.setTextViewText(
                    R.id.widget_content_text,
                    "Tap + to write your first note."
                )
                views.setInt(R.id.widget_bg, "setColorFilter", Color.parseColor("#FFFCFB"))

                val addIntent = Intent(context, MainActivity::class.java).apply {
                    putExtra("extra_create_note", true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val addPendingIntent = PendingIntent.getActivity(
                    context,
                    100,
                    addIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_widget_add, addPendingIntent)

                views.setViewVisibility(R.id.btn_widget_prev, View.INVISIBLE)
                views.setViewVisibility(R.id.btn_widget_next, View.INVISIBLE)

            } else {
                views.setViewVisibility(R.id.btn_widget_prev, View.VISIBLE)
                views.setViewVisibility(R.id.btn_widget_next, View.VISIBLE)

                val idx = if (currentIndex < 0 || currentIndex >= notes.size) 0 else currentIndex
                if (idx != currentIndex) {
                    setSelectedNoteIndex(context, idx)
                }

                val note = notes[idx]

                views.setTextViewText(R.id.widget_index_text, "${idx + 1} of ${notes.size}")
                views.setViewVisibility(
                    R.id.widget_pin_indicator,
                    if (note.isPinned) View.VISIBLE else View.GONE
                )
                views.setTextViewText(R.id.widget_title_text, note.title.ifBlank { "Untitled Note" })
                views.setViewVisibility(R.id.widget_content_text, View.GONE)
                views.setViewVisibility(R.id.widget_content_list, View.VISIBLE)

                val serviceIntent = Intent(context, NoteWidgetService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    data = android.net.Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
                }
                views.setRemoteAdapter(R.id.widget_content_list, serviceIntent)

                // Mirrors the light color scheme containers in ui/theme/Color.kt
                val resolvedColorStr = when (note.colorHex) {
                    "theme_surface" -> "#FFFCFB"
                    "theme_primary" -> "#F8DDE1"
                    "theme_secondary" -> "#F9E3D6"
                    "theme_tertiary" -> "#EEDFF2"
                    "theme_variant" -> "#F3E9E7"
                    "theme_error" -> "#FADBD8"
                    else -> note.colorHex
                }

                try {
                    val colorVal = Color.parseColor(resolvedColorStr)
                    views.setInt(R.id.widget_bg, "setColorFilter", colorVal)
                } catch (e: Exception) {
                    views.setInt(R.id.widget_bg, "setColorFilter", Color.parseColor("#FFFCFB"))
                }

                val prevIntent = Intent(context, NoteWidgetProvider::class.java).apply {
                    action = ACTION_PREV_NOTE
                }
                val prevPendingIntent = PendingIntent.getBroadcast(
                    context,
                    201,
                    prevIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_widget_prev, prevPendingIntent)

                val nextIntent = Intent(context, NoteWidgetProvider::class.java).apply {
                    action = ACTION_NEXT_NOTE
                }
                val nextPendingIntent = PendingIntent.getBroadcast(
                    context,
                    202,
                    nextIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_widget_next, nextPendingIntent)

                val refreshIntent = Intent(context, NoteWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH_NOTE
                }
                val refreshPendingIntent = PendingIntent.getBroadcast(
                    context,
                    203,
                    refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_widget_refresh, refreshPendingIntent)

                val addIntent = Intent(context, MainActivity::class.java).apply {
                    putExtra("extra_create_note", true)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val addPendingIntent = PendingIntent.getActivity(
                    context,
                    101,
                    addIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.btn_widget_add, addPendingIntent)

                // Set up edit fill-in intent template (must be FLAG_MUTABLE to allow RemoteViews index fills)
                val editIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val editPendingIntent = PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    editIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                views.setPendingIntentTemplate(R.id.widget_content_list, editPendingIntent)
                views.setOnClickPendingIntent(R.id.widget_click_container, editPendingIntent)
                views.setOnClickPendingIntent(R.id.widget_title_text, editPendingIntent)

                appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_content_list)
            }

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
