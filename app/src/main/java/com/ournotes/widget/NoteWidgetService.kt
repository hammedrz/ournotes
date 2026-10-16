package com.ournotes.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.ournotes.R
import com.ournotes.data.database.AppDatabase
import com.ournotes.data.model.Note

class NoteWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        return NoteViewsFactory(applicationContext)
    }
}

class NoteViewsFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {
    private var paragraphs: List<String> = emptyList()
    private var currentNoteId: Long = -1

    override fun onCreate() {
        // No initialization needed
    }

    override fun onDataSetChanged() {
        try {
            val db = AppDatabase.getDatabase(context)
            val notes = kotlinx.coroutines.runBlocking { db.noteDao().getAllNotesSync() }
            val currentIndex = NoteWidgetProvider.getSelectedNoteIndex(context)
            if (notes.isNotEmpty()) {
                val idx = if (currentIndex < 0 || currentIndex >= notes.size) 0 else currentIndex
                val note = notes[idx]
                currentNoteId = note.id
                val content = note.content.ifBlank { "No content" }
                // Splitting note content by paragraph newlines to populate scrollable textview rows
                paragraphs = content.split("\n")
            } else {
                paragraphs = emptyList()
                currentNoteId = -1
            }
        } catch (e: Exception) {
            e.printStackTrace()
            paragraphs = emptyList()
            currentNoteId = -1
        }
    }

    override fun onDestroy() {
        paragraphs = emptyList()
    }

    override fun getCount(): Int {
        return paragraphs.size
    }

    override fun getViewAt(position: Int): RemoteViews {
        if (position < 0 || position >= paragraphs.size) {
            return RemoteViews(context.packageName, R.layout.widget_note_item)
        }

        val paragraphText = paragraphs[position]
        val rv = RemoteViews(context.packageName, R.layout.widget_note_item)
        rv.setTextViewText(R.id.item_text, paragraphText)

        // Setup fill-in intent so clicking on the note's text body directs to edit screen
        val fillInIntent = Intent().apply {
            putExtra("extra_note_id", currentNoteId)
        }
        rv.setOnClickFillInIntent(R.id.item_text, fillInIntent)

        return rv
    }

    override fun getLoadingView(): RemoteViews? {
        return null
    }

    override fun getViewTypeCount(): Int {
        return 1
    }

    override fun getItemId(position: Int): Long {
        return position.toLong()
    }

    override fun hasStableIds(): Boolean {
        return true
    }
}
