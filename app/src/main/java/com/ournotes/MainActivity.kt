package com.ournotes

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ournotes.data.api.QrPairingParser
import com.ournotes.data.model.Note
import com.ournotes.ui.screens.NoteDetailScreen
import com.ournotes.ui.screens.NoteListScreen
import com.ournotes.ui.theme.MyApplicationTheme
import com.ournotes.ui.viewmodel.NoteViewModel

sealed interface Screen {
    object List : Screen
    data class Detail(val noteId: Long?) : Screen
}

class MainActivity : ComponentActivity() {

    private val viewModel: NoteViewModel by viewModels {
        NoteViewModel.Factory(this)
    }

    // Handles initial deep links / widget triggers dynamically
    private var initialScreenState by mutableStateOf<Screen>(Screen.List)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleIntent(intent)

        setContent {
            MyApplicationTheme {
                var currentScreen by remember(initialScreenState) {
                    mutableStateOf(initialScreenState)
                }

                // Expose selected note reactively when entering details Screen
                val selectedNote by viewModel.selectedNote.collectAsStateWithLifecycle()
                val notesList by viewModel.notes.collectAsStateWithLifecycle()
                val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
                val syncError by viewModel.syncError.collectAsStateWithLifecycle()
                val syncSuccess by viewModel.syncSuccess.collectAsStateWithLifecycle()

                // Register back handler to elegantly return from Detail back to List Screen
                BackHandler(enabled = currentScreen is Screen.Detail) {
                    currentScreen = Screen.List
                }

                // Each screen draws its own bars and insets; a soft crossfade moves between them
                Crossfade(
                    targetState = currentScreen,
                    animationSpec = tween(durationMillis = 280),
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    label = "screenCrossfade"
                ) { screen ->
                    when (screen) {
                        is Screen.List -> {
                            NoteListScreen(
                                notes = notesList,
                                isSyncing = isSyncing,
                                syncError = syncError,
                                syncSuccess = syncSuccess,
                                onSyncClick = { viewModel.syncWithServer(this@MainActivity) },
                                onClearSyncMessages = { viewModel.clearSyncMessages() },
                                onExportClick = { viewModel.exportNotesToClipboard(this@MainActivity) },
                                onImportClick = { json -> viewModel.importNotesFromBackup(this@MainActivity, json) },
                                onNoteClick = { noteId ->
                                    viewModel.selectNote(noteId)
                                    currentScreen = Screen.Detail(noteId)
                                },
                                onAddNoteClick = {
                                    viewModel.selectNote(null)
                                    currentScreen = Screen.Detail(null)
                                },
                                onTogglePin = { note ->
                                    viewModel.togglePin(note)
                                },
                                onDeleteNote = { note ->
                                    viewModel.deleteNoteById(note.id)
                                }
                            )
                        }
                        is Screen.Detail -> {
                            NoteDetailScreen(
                                note = if (screen.noteId == null) null else selectedNote,
                                onBackClick = {
                                    currentScreen = Screen.List
                                },
                                onSaveClick = { id, title, content, colorHex, isPinned ->
                                    viewModel.saveNote(id, title, content, colorHex, isPinned) {
                                        currentScreen = Screen.List
                                    }
                                },
                                onDeleteClick = if (screen.noteId != null) {
                                    {
                                        viewModel.deleteNoteById(screen.noteId) {
                                            currentScreen = Screen.List
                                        }
                                    }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        val dataUri = intent.data
        if (intent.action == Intent.ACTION_VIEW && dataUri != null &&
            "ournotes".equals(dataUri.scheme, ignoreCase = true) &&
            "pair".equals(dataUri.host, ignoreCase = true)
        ) {
            initialScreenState = Screen.List
            val result = QrPairingParser.parse(dataUri.toString())
            if (result.isSuccess) {
                QrPairingParser.saveToPrefs(this, result.getOrThrow())
                android.widget.Toast.makeText(
                    this,
                    "Paired! Syncing notes…",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                viewModel.syncWithServer(this)
            } else {
                android.widget.Toast.makeText(
                    this,
                    result.exceptionOrNull()?.message ?: "Invalid pairing link",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
            return
        }

        val createNote = intent.getBooleanExtra("extra_create_note", false)
        val editNoteId = intent.getLongExtra("extra_note_id", -1L)

        if (createNote) {
            viewModel.selectNote(null)
            initialScreenState = Screen.Detail(null)
        } else if (editNoteId != -1L) {
            viewModel.selectNote(editNoteId)
            initialScreenState = Screen.Detail(editNoteId)
        } else {
            initialScreenState = Screen.List
        }
    }
}
