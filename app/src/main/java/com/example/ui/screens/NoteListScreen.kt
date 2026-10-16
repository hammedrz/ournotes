package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Note
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteListScreen(
    notes: List<Note>,
    isSyncing: Boolean = false,
    syncError: String? = null,
    syncSuccess: String? = null,
    onSyncClick: () -> Unit = {},
    onClearSyncMessages: () -> Unit = {},
    onExportClick: () -> String? = { null },
    onImportClick: (String) -> Boolean = { false },
    onNoteClick: (Long) -> Unit,
    onAddNoteClick: () -> Unit,
    onTogglePin: (Note) -> Unit,
    onDeleteNote: (Note) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var isGridView by remember { mutableStateOf(true) }

    // Settings & Collaboration Dialog State
    var showCollabDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("SyncPrefs", Context.MODE_PRIVATE) }

    // Pref states for live dialog edits
    var workspaceKey by remember { mutableStateOf(prefs.getString("sync_workspace_key", "default_workspace") ?: "default_workspace") }
    var syncBaseUrl by remember { mutableStateOf(prefs.getString("sync_base_url", "https://notes-collab-server.free.beeceptor.com/api/") ?: "https://notes-collab-server.free.beeceptor.com/api/") }
    var syncUsername by remember { mutableStateOf(prefs.getString("sync_username", "") ?: "") }
    var syncPassword by remember { mutableStateOf(prefs.getString("sync_password", "") ?: "") }

    // Filter notes based on search query
    val filteredNotes = remember(notes, searchQuery) {
        if (searchQuery.isBlank()) {
            notes
        } else {
            notes.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                        it.content.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    // Split into Pinned & Other
    val pinnedNotes = remember(filteredNotes) { filteredNotes.filter { it.isPinned } }
    val otherNotes = remember(filteredNotes) { filteredNotes.filter { !it.isPinned } }

    // Auto-update preferences whenever state changes inside the UI
    LaunchedEffect(workspaceKey, syncBaseUrl, syncUsername, syncPassword) {
        prefs.edit()
            .putString("sync_workspace_key", workspaceKey)
            .putString("sync_base_url", syncBaseUrl)
            .putString("sync_username", syncUsername)
            .putString("sync_password", syncPassword)
            .apply()
    }

    // Clear alert notices automatically after 4 seconds
    LaunchedEffect(syncSuccess, syncError) {
        if (syncSuccess != null || syncError != null) {
            kotlinx.coroutines.delay(4000)
            onClearSyncMessages()
        }
    }

    if (showCollabDialog) {
        AlertDialog(
            onDismissRequest = { showCollabDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = "Collab Settings Icon",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text("Sync & Collaboration", fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Connect with partners using a shared code or custom server endpoint to edit notes together.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Collaboration key / Bin ID Input
                    OutlinedTextField(
                        value = workspaceKey,
                        onValueChange = { workspaceKey = it },
                        label = { Text("Workspace Share Key") },
                        placeholder = { Text("e.g. shared_collab_notes") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = syncBaseUrl,
                        onValueChange = { syncBaseUrl = it },
                        label = { Text("Custom Sync URL Endpoint") },
                        placeholder = { Text("https://example.com/api/") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = syncUsername,
                        onValueChange = { syncUsername = it },
                        label = { Text("Sync Username (Basic Auth)") },
                        placeholder = { Text("your_username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = syncPassword,
                        onValueChange = { syncPassword = it },
                        label = { Text("Sync Password (Basic Auth)") },
                        placeholder = { Text("your_password") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Divider()

                    Text("Local Data Backup", fontWeight = FontWeight.Bold, fontSize = 14.sp)

                    Button(
                        onClick = {
                            val json = onExportClick()
                            if (json != null) {
                                android.widget.Toast.makeText(context, "Exported JSON saved to Clipboard!", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                android.widget.Toast.makeText(context, "Failed to export notes to format", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = "Export Format", modifier = Modifier.padding(end = 8.dp))
                        Text("Export Notes to JSON format")
                    }

                    var importText by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        label = { Text("Paste Notes JSON block to Import") },
                        placeholder = { Text("[{\"title\":\"Hello\",...}]") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            if (importText.isBlank()) {
                                android.widget.Toast.makeText(context, "Please paste valid JSON block", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                val success = onImportClick(importText)
                                if (success) {
                                    android.widget.Toast.makeText(context, "Import completed successfully!", android.widget.Toast.LENGTH_LONG).show()
                                    importText = ""
                                } else {
                                    android.widget.Toast.makeText(context, "Invalid JSON formatting or structure!", android.widget.Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = importText.isNotBlank()
                    ) {
                        Icon(Icons.Filled.Done, contentDescription = "Import Icons", modifier = Modifier.padding(end = 8.dp))
                        Text("Import Backup JSON")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCollabDialog = false }) {
                    Text("Done")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = "ournotes",
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                },
                actions = {
                    // Sync Status Indicator & Trigger Button
                    if (isSyncing) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        IconButton(onClick = onSyncClick) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Sync notes with server",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    // Collaboration Dialog Trigger Button
                    IconButton(onClick = { showCollabDialog = true }) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Collaboration & Backup settings"
                        )
                    }

                    IconButton(onClick = { isGridView = !isGridView }) {
                        Icon(
                            imageVector = if (isGridView) Icons.Filled.List else Icons.Filled.Menu,
                            contentDescription = if (isGridView) "Switch to List View" else "Switch to Grid View"
                        )
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddNoteClick,
                modifier = Modifier.testTag("add_note_fab"),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Note")
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_input"),
                placeholder = { Text("Search title or content...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search Icon") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            // Sync status feedback banner
            if (syncSuccess != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFC8E6C9),
                        contentColor = Color(0xFF1B5E20)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = "Sync success", modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = syncSuccess, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            } else if (syncError != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFFCDD2),
                        contentColor = Color(0xFFB71C1C)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = "Sync warning", modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = syncError, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            if (filteredNotes.isEmpty()) {
                // Empty State View
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "No Notes Icon",
                            modifier = Modifier.size(96.dp),
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (searchQuery.isEmpty()) "No Notes Yet" else "No matching results",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (searchQuery.isEmpty()) {
                                "Tap '+' to add a note. Your notes can also be displayed on your phone's Home Screen widget!"
                            } else {
                                "Try modifying your search text to locate other saved notes."
                            },
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            } else {
                // Notes List or Grid view
                if (isGridView) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (pinnedNotes.isNotEmpty()) {
                            items(pinnedNotes, key = { "pinned_${it.id}" }) { note ->
                                NoteItemCard(
                                    note = note,
                                    onClick = { onNoteClick(note.id) },
                                    onPinClick = { onTogglePin(note) },
                                    onDeleteClick = { onDeleteNote(note) }
                                )
                            }
                        }
                        if (otherNotes.isNotEmpty()) {
                            items(otherNotes, key = { "other_${it.id}" }) { note ->
                                NoteItemCard(
                                    note = note,
                                    onClick = { onNoteClick(note.id) },
                                    onPinClick = { onTogglePin(note) },
                                    onDeleteClick = { onDeleteNote(note) }
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (pinnedNotes.isNotEmpty()) {
                            items(pinnedNotes, key = { "pinned_${it.id}" }) { note ->
                                NoteItemCard(
                                    note = note,
                                    onClick = { onNoteClick(note.id) },
                                    onPinClick = { onTogglePin(note) },
                                    onDeleteClick = { onDeleteNote(note) }
                                )
                            }
                        }
                        if (otherNotes.isNotEmpty()) {
                            items(otherNotes, key = { "other_${it.id}" }) { note ->
                                NoteItemCard(
                                    note = note,
                                    onClick = { onNoteClick(note.id) },
                                    onPinClick = { onTogglePin(note) },
                                    onDeleteClick = { onDeleteNote(note) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteItemCard(
    note: Note,
    onClick: () -> Unit,
    onPinClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val scheme = MaterialTheme.colorScheme
    val (noteColor, textColor) = remember(note.colorHex, scheme) {
        when (note.colorHex) {
            "theme_surface" -> Pair(scheme.surface, scheme.onSurface)
            "theme_primary" -> Pair(scheme.primaryContainer, scheme.onPrimaryContainer)
            "theme_secondary" -> Pair(scheme.secondaryContainer, scheme.onSecondaryContainer)
            "theme_tertiary" -> Pair(scheme.tertiaryContainer, scheme.onTertiaryContainer)
            "theme_variant" -> Pair(scheme.surfaceVariant, scheme.onSurfaceVariant)
            "theme_error" -> Pair(scheme.errorContainer, scheme.onErrorContainer)
            else -> {
                val bg = try {
                    Color(android.graphics.Color.parseColor(note.colorHex))
                } catch (e: Exception) {
                    scheme.surface
                }
                val red = bg.red
                val green = bg.green
                val blue = bg.blue
                val luminance = 0.299f * red + 0.587f * green + 0.114f * blue
                val fg = if (luminance > 0.6f) Color(0xFF212121) else Color(0xFFFFFFFF)
                Pair(bg, fg)
            }
        }
    }

    val subtitleColor = remember(textColor) {
        textColor.copy(alpha = 0.7f)
    }

    val formattedDate = remember(note.timestamp) {
        val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
        sdf.format(Date(note.timestamp))
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Note") },
            text = { Text("Are you sure you want to permanently delete \"${note.title.ifBlank { "Untitled Note" }}\"?") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteClick()
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = noteColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { showDeleteConfirm = true }
            )
            .testTag("note_item_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = note.title.ifBlank { "Untitled" },
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPinClick,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = if (note.isPinned) "Unstar Note" else "Star Note",
                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.3f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete Note",
                            tint = textColor.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = note.content.ifBlank { "No content" },
                fontSize = 14.sp,
                color = subtitleColor,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.heightIn(min = 40.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = formattedDate,
                fontSize = 11.sp,
                color = subtitleColor,
                fontWeight = FontWeight.Light,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}
