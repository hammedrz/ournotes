package com.ournotes.ui.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ournotes.R
import com.ournotes.data.api.QrPairingParser
import com.ournotes.data.model.Note
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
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
    var showQrScanner by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("SyncPrefs", Context.MODE_PRIVATE) }

    // Pref states for live dialog edits
    // Sync stays off until both a server and a shared key are set
    var workspaceKey by remember { mutableStateOf(prefs.getString("sync_workspace_key", "") ?: "") }
    var syncBaseUrl by remember { mutableStateOf(prefs.getString("sync_base_url", "") ?: "") }
    val isSyncConfigured = syncBaseUrl.isNotBlank() && workspaceKey.isNotBlank()
    var syncUsername by remember { mutableStateOf(prefs.getString("sync_username", "") ?: "") }
    var syncPassword by remember { mutableStateOf(prefs.getString("sync_password", "") ?: "") }

    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, _ ->
            workspaceKey = sharedPrefs.getString("sync_workspace_key", "") ?: ""
            syncBaseUrl = sharedPrefs.getString("sync_base_url", "") ?: ""
            syncUsername = sharedPrefs.getString("sync_username", "") ?: ""
            syncPassword = sharedPrefs.getString("sync_password", "") ?: ""
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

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

    if (showQrScanner) {
        QrScannerDialog(
            onDismiss = { showQrScanner = false },
            onPairingSuccess = { config ->
                QrPairingParser.saveToPrefs(context, config)
                workspaceKey = config.workspaceKey
                syncBaseUrl = config.baseUrl
                syncUsername = config.username
                syncPassword = config.password
                showQrScanner = false
                showCollabDialog = false
                android.widget.Toast.makeText(
                    context,
                    "Paired! Syncing notes…",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                onSyncClick()
            }
        )
    }

    if (showCollabDialog) {
        val fieldShape = RoundedCornerShape(14.dp)
        AlertDialog(
            onDismissRequest = { showCollabDialog = false },
            title = {
                Text("Write together", style = MaterialTheme.typography.headlineSmall)
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Share the same key with your person to keep one set of notes between you. Sync stays off until you add your own server.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FilledTonalButton(
                        onClick = { showQrScanner = true },
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_qr_code_scanner),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Scan QR code to pair")
                    }

                    // Collaboration key / Bin ID Input
                    OutlinedTextField(
                        value = workspaceKey,
                        onValueChange = { workspaceKey = it },
                        label = { Text("Shared key") },
                        placeholder = { Text("A phrase only you two know") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = syncBaseUrl,
                        onValueChange = { syncBaseUrl = it },
                        label = { Text("Sync server URL") },
                        placeholder = { Text("https://your-server.example/api/") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = syncUsername,
                        onValueChange = { syncUsername = it },
                        label = { Text("Username") },
                        placeholder = { Text("your_username") },
                        singleLine = true,
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = syncPassword,
                        onValueChange = { syncPassword = it },
                        label = { Text("Password") },
                        placeholder = { Text("your_password") },
                        singleLine = true,
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        shape = fieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    Text("Backup", style = MaterialTheme.typography.titleMedium)

                    OutlinedButton(
                        onClick = {
                            val json = onExportClick()
                            if (json != null) {
                                android.widget.Toast.makeText(context, "Exported JSON saved to Clipboard!", android.widget.Toast.LENGTH_SHORT).show()
                            } else {
                                android.widget.Toast.makeText(context, "Failed to export notes to format", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Copy notes as JSON")
                    }

                    var importText by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        label = { Text("Paste a backup to restore") },
                        placeholder = { Text("[{\"title\":\"Hello\",...}]") },
                        maxLines = 3,
                        shape = fieldShape,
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
                        Text("Restore backup")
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

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        topBar = {
            LargeTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "ournotes",
                            fontStyle = FontStyle.Italic
                        )
                        Icon(
                            imageVector = Icons.Filled.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(14.dp)
                        )
                    }
                },
                actions = {
                    // Sync Status Indicator & Trigger Button
                    if (isSyncing) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 1.5.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        IconButton(onClick = { if (isSyncConfigured) onSyncClick() else showCollabDialog = true }) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Sync notes with server"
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
                            imageVector = if (isGridView) Icons.AutoMirrored.Filled.List else Icons.Filled.Menu,
                            contentDescription = if (isGridView) "Switch to List View" else "Switch to Grid View"
                        )
                    }
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddNoteClick,
                modifier = Modifier.testTag("add_note_fab"),
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp, pressedElevation = 1.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add Note")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Search Bar
            TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("search_input"),
                placeholder = { Text("Search our notes") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search Icon") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
                    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            )

            // Sync status feedback banner
            if (syncSuccess != null) {
                SyncNotice(
                    text = syncSuccess,
                    icon = Icons.Filled.Check,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            } else if (syncError != null) {
                SyncNotice(
                    text = syncError,
                    icon = Icons.Filled.Warning,
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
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
                        modifier = Modifier.padding(horizontal = 48.dp, vertical = 32.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (searchQuery.isEmpty()) Icons.Filled.Favorite else Icons.Outlined.Search,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = if (searchQuery.isEmpty()) "Nothing written yet" else "No notes found",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (searchQuery.isEmpty()) {
                                "Tap + to leave a little note. It will bloom on your home screen too."
                            } else {
                                "Try a different word."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Section labels only matter when there is something to separate
                val showSections = pinnedNotes.isNotEmpty() && otherNotes.isNotEmpty()
                val listPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 96.dp)

                // Notes List or Grid view
                if (isGridView) {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        contentPadding = listPadding,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalItemSpacing = 12.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (showSections) {
                            item(key = "header_pinned", span = StaggeredGridItemSpan.FullLine) {
                                SectionLabel("favorites")
                            }
                        }
                        items(pinnedNotes, key = { it.id }) { note ->
                            NoteItemCard(
                                note = note,
                                onClick = { onNoteClick(note.id) },
                                onPinClick = { onTogglePin(note) },
                                onDeleteClick = { onDeleteNote(note) },
                                modifier = Modifier.animateItem()
                            )
                        }
                        if (showSections) {
                            item(key = "header_other", span = StaggeredGridItemSpan.FullLine) {
                                SectionLabel("everything else", Modifier.padding(top = 8.dp))
                            }
                        }
                        items(otherNotes, key = { it.id }) { note ->
                            NoteItemCard(
                                note = note,
                                onClick = { onNoteClick(note.id) },
                                onPinClick = { onTogglePin(note) },
                                onDeleteClick = { onDeleteNote(note) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = listPadding,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (showSections) {
                            item(key = "header_pinned") {
                                SectionLabel("favorites")
                            }
                        }
                        items(pinnedNotes, key = { it.id }) { note ->
                            NoteItemCard(
                                note = note,
                                onClick = { onNoteClick(note.id) },
                                onPinClick = { onTogglePin(note) },
                                onDeleteClick = { onDeleteNote(note) },
                                modifier = Modifier.animateItem()
                            )
                        }
                        if (showSections) {
                            item(key = "header_other") {
                                SectionLabel("everything else", Modifier.padding(top = 8.dp))
                            }
                        }
                        items(otherNotes, key = { it.id }) { note ->
                            NoteItemCard(
                                note = note,
                                onClick = { onNoteClick(note.id) },
                                onPinClick = { onTogglePin(note) },
                                onDeleteClick = { onDeleteNote(note) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontStyle = FontStyle.Italic,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 4.dp, bottom = 2.dp)
    )
}

@Composable
private fun SyncNotice(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(text = text, style = MaterialTheme.typography.bodyMedium)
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

    val (noteColor, textColor) = resolveNoteColors(note.colorHex)

    val subtitleColor = remember(textColor) {
        textColor.copy(alpha = 0.72f)
    }

    val formattedDate = remember(note.timestamp) {
        val sdf = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        sdf.format(Date(note.timestamp))
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this note?") },
            text = { Text("\"${note.title.ifBlank { "Untitled" }}\" will be gone for good.") },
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
                    Text("Keep it")
                }
            }
        )
    }

    val shape = RoundedCornerShape(20.dp)
    Surface(
        shape = shape,
        color = noteColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = { showDeleteConfirm = true }
            )
            .testTag("note_item_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .padding(start = 16.dp, top = 14.dp, end = 8.dp, bottom = 14.dp)
                .fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = note.title.ifBlank { "Untitled" },
                    style = MaterialTheme.typography.titleMedium,
                    fontStyle = if (note.title.isBlank()) FontStyle.Italic else FontStyle.Normal,
                    color = if (note.title.isBlank()) subtitleColor else textColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 2.dp)
                )

                IconButton(
                    onClick = onPinClick,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = if (note.isPinned) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (note.isPinned) "Unstar Note" else "Star Note",
                        tint = if (note.isPinned) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.3f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (note.content.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = note.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = formattedDate,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.5f)
            )
        }
    }
}
