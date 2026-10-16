package com.ournotes.data.database

import androidx.room.*
import com.ournotes.data.model.Note
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE isDeleted = 0 ORDER BY isPinned DESC, timestamp DESC")
    fun getAllNotes(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE isDeleted = 0 ORDER BY isPinned DESC, timestamp DESC")
    suspend fun getAllNotesSync(): List<Note>

    @Query("SELECT * FROM notes ORDER BY timestamp DESC")
    suspend fun getAllNotesIncludingDeletedSync(): List<Note>

    @Query("SELECT * FROM notes WHERE id = :id AND isDeleted = 0")
    suspend fun getNoteById(id: Long): Note?

    @Query("SELECT * FROM notes WHERE uuid = :uuid")
    suspend fun getNoteByUuid(uuid: String): Note?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: Note): Long

    @Delete
    suspend fun deleteNote(note: Note)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deletePermanently(id: Long)

    @Query("UPDATE notes SET isDeleted = 1, timestamp = :timestamp WHERE id = :id")
    suspend fun softDeleteNoteById(id: Long, timestamp: Long)
}
