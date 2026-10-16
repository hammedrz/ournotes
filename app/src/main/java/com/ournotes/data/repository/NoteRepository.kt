package com.ournotes.data.repository

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.ournotes.data.database.NoteDao
import com.ournotes.data.model.Note
import kotlinx.coroutines.flow.Flow

class NoteRepository(
    private val context: Context,
    private val noteDao: NoteDao
) {
    val allNotes: Flow<List<Note>> = noteDao.getAllNotes()

    suspend fun getNoteById(id: Long): Note? {
        return noteDao.getNoteById(id)
    }

    suspend fun insertNote(note: Note): Long {
        val id = noteDao.insertNote(note)
        triggerWidgetUpdate()
        return id
    }

    suspend fun deleteNoteById(id: Long) {
        noteDao.softDeleteNoteById(id, System.currentTimeMillis())
        triggerWidgetUpdate()
    }

    suspend fun getAllNotesSync(): List<Note> {
        return noteDao.getAllNotesSync()
    }

    suspend fun getAllNotesIncludingDeletedSync(): List<Note> {
        return noteDao.getAllNotesIncludingDeletedSync()
    }

    suspend fun getNoteByUuid(uuid: String): Note? {
        return noteDao.getNoteByUuid(uuid)
    }

    fun triggerWidgetUpdate() {
        try {
            val intent = Intent().apply {
                setClassName(context.packageName, "com.ournotes.widget.NoteWidgetProvider")
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                val appWidgetManager = AppWidgetManager.getInstance(context)
                val appWidgetIds = appWidgetManager.getAppWidgetIds(
                    ComponentName(context, "com.ournotes.widget.NoteWidgetProvider")
                )
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, appWidgetIds)
            }
            context.sendBroadcast(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
