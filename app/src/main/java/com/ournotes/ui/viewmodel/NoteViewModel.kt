package com.ournotes.ui.viewmodel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ournotes.data.api.SyncService
import com.ournotes.data.database.AppDatabase
import com.ournotes.data.model.Note
import com.ournotes.data.repository.NoteRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NoteViewModel(private val repository: NoteRepository) : ViewModel() {

    val notes: StateFlow<List<Note>> = repository.allNotes
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _selectedNote = MutableStateFlow<Note?>(null)
    val selectedNote: StateFlow<Note?> = _selectedNote

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private val _syncSuccess = MutableStateFlow<String?>(null)
    val syncSuccess: StateFlow<String?> = _syncSuccess.asStateFlow()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun selectNote(id: Long?) {
        if (id == null) {
            _selectedNote.value = null
        } else {
            viewModelScope.launch {
                _selectedNote.value = repository.getNoteById(id)
            }
        }
    }

    fun saveNote(id: Long, title: String, content: String, colorHex: String, isPinned: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val existing = if (id != 0L) repository.getNoteById(id) else null
            val note = Note(
                id = id,
                uuid = existing?.uuid ?: java.util.UUID.randomUUID().toString(),
                title = title,
                content = content,
                colorHex = colorHex,
                isPinned = isPinned,
                timestamp = System.currentTimeMillis()
            )
            repository.insertNote(note)
            onDone()
        }
    }

    fun deleteNoteById(id: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteNoteById(id)
            onDone()
        }
    }

    fun togglePin(note: Note) {
        viewModelScope.launch {
            repository.insertNote(note.copy(isPinned = !note.isPinned, timestamp = System.currentTimeMillis()))
        }
    }

    fun clearSyncMessages() {
        _syncError.value = null
        _syncSuccess.value = null
    }

    fun syncWithServer(context: Context) {
        viewModelScope.launch {
            _isSyncing.value = true
            _syncError.value = null
            _syncSuccess.value = null
            
            try {
                val result = SyncService.performSync(context)
                _isSyncing.value = false
                
                if (result.isSuccess) {
                    _syncSuccess.value = result.getOrNull()
                } else {
                    _syncError.value = result.exceptionOrNull()?.localizedMessage ?: "Sync error occurred"
                }
            } catch (t: Throwable) {
                t.printStackTrace()
                _isSyncing.value = false
                _syncError.value = t.localizedMessage ?: "Sync failed with error"
            }
        }
    }

    fun exportNotesToClipboard(context: Context): String? {
        return try {
            val listType = Types.newParameterizedType(List::class.java, Note::class.java)
            val adapter = moshi.adapter<List<Note>>(listType)
            val activeNotes = notes.value
            val jsonString = adapter.toJson(activeNotes)

            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("WidgetNotes Backup", jsonString)
            clipboard.setPrimaryClip(clip)
            jsonString
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun importNotesFromBackup(context: Context, jsonText: String): Boolean {
        return try {
            val listType = Types.newParameterizedType(List::class.java, Note::class.java)
            val adapter = moshi.adapter<List<Note>>(listType)
            val importedList = adapter.fromJson(jsonText) ?: return false

            viewModelScope.launch {
                for (note in importedList) {
                    // Check if note already exists by UUID
                    val existing = repository.getNoteByUuid(note.uuid)
                    if (existing != null) {
                        if (note.timestamp > existing.timestamp) {
                            repository.insertNote(note.copy(id = existing.id))
                        }
                    } else {
                        // Fresh note
                        repository.insertNote(note.copy(id = 0))
                    }
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(NoteViewModel::class.java)) {
                val db = AppDatabase.getDatabase(context)
                val repository = NoteRepository(context.applicationContext, db.noteDao())
                @Suppress("UNCHECKED_CAST")
                return NoteViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
