package com.ournotes.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ournotes.data.model.Note
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Data class to represent our beautiful Material 3 options
data class M3ColorOption(
    val key: String,
    val name: String,
    val getBgColor: @Composable () -> Color,
    val getTextColor: @Composable () -> Color
)

@Composable
fun getM3ColorOptions(): List<M3ColorOption> {
    val scheme = MaterialTheme.colorScheme
    return listOf(
        M3ColorOption("theme_surface", "Paper", { scheme.surface }, { scheme.onSurface }),
        M3ColorOption("theme_primary", "Rose", { scheme.primaryContainer }, { scheme.onPrimaryContainer }),
        M3ColorOption("theme_secondary", "Peach", { scheme.secondaryContainer }, { scheme.onSecondaryContainer }),
        M3ColorOption("theme_tertiary", "Lilac", { scheme.tertiaryContainer }, { scheme.onTertiaryContainer }),
        M3ColorOption("theme_variant", "Linen", { scheme.surfaceVariant }, { scheme.onSurfaceVariant }),
        M3ColorOption("theme_error", "Cherry Blossom", { scheme.errorContainer }, { scheme.onErrorContainer })
    )
}

@Composable
fun resolveNoteColors(colorHex: String): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return when (colorHex) {
        "theme_surface" -> Pair(scheme.surface, scheme.onSurface)
        "theme_primary" -> Pair(scheme.primaryContainer, scheme.onPrimaryContainer)
        "theme_secondary" -> Pair(scheme.secondaryContainer, scheme.onSecondaryContainer)
        "theme_tertiary" -> Pair(scheme.tertiaryContainer, scheme.onTertiaryContainer)
        "theme_variant" -> Pair(scheme.surfaceVariant, scheme.onSurfaceVariant)
        "theme_error" -> Pair(scheme.errorContainer, scheme.onErrorContainer)
        else -> {
            try {
                val parsedColor = Color(android.graphics.Color.parseColor(colorHex))
                val red = parsedColor.red
                val green = parsedColor.green
                val blue = parsedColor.blue
                val luminance = 0.299f * red + 0.587f * green + 0.114f * blue
                val textColor = if (luminance <= 0.6f) Color.White else Color(0xFF2B1F21)
                Pair(parsedColor, textColor)
            } catch (e: Exception) {
                Pair(scheme.surface, scheme.onSurface)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteDetailScreen(
    note: Note?,
    onBackClick: () -> Unit,
    onSaveClick: (id: Long, title: String, content: String, colorHex: String, isPinned: Boolean) -> Unit,
    onDeleteClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var isPinned by remember { mutableStateOf(false) }
    var selectedColorHex by remember { mutableStateOf("theme_surface") }

    // Populate initial state when note is updated
    LaunchedEffect(note) {
        if (note != null) {
            title = note.title
            content = note.content
            isPinned = note.isPinned
            selectedColorHex = note.colorHex
        } else {
            title = ""
            content = ""
            isPinned = false
            selectedColorHex = "theme_surface"
        }
    }

    val themeColors = resolveNoteColors(selectedColorHex)
    val targetBgColor = themeColors.first
    val targetTextColor = themeColors.second

    // Dynamic color fade transition
    val scaffoldBgColor by animateColorAsState(
        targetValue = targetBgColor,
        animationSpec = spring(),
        label = "bgColorAnim"
    )

    val editTextColor by animateColorAsState(
        targetValue = targetTextColor,
        animationSpec = spring(),
        label = "textColorAnim"
    )

    val editPlaceholderColor = remember(editTextColor) {
        editTextColor.copy(alpha = 0.4f)
    }

    // Live metadata metrics
    val wordCount = remember(content) {
        if (content.isBlank()) 0 else content.split("\\s+".toRegex()).filter { it.isNotEmpty() }.size
    }

    // Reads like the date line at the top of a letter
    val formattedDate = remember(note) {
        if (note == null) {
            SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(Date())
        } else {
            SimpleDateFormat("MMMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(note.timestamp))
        }
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this note?") },
            text = { Text("It will be gone for good.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteClick?.invoke()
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                actions = {
                    // Heart toggle keeps a note among the favorites
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            imageVector = if (isPinned) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isPinned) "Unstar note" else "Star note",
                            tint = if (isPinned) MaterialTheme.colorScheme.primary else editTextColor.copy(alpha = 0.45f)
                        )
                    }

                    // Delete button if editing an existing note
                    if (note != null && onDeleteClick != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete note",
                                tint = editTextColor.copy(alpha = 0.45f)
                            )
                        }
                    }

                    // Save Checkmark button
                    FilledIconButton(
                        onClick = {
                            onSaveClick(note?.id ?: 0L, title, content, selectedColorHex, isPinned)
                        },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .padding(start = 4.dp, end = 8.dp)
                            .testTag("save_note_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = "Save Note", modifier = Modifier.size(20.dp))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = scaffoldBgColor,
                    titleContentColor = editTextColor,
                    navigationIconContentColor = editTextColor,
                    actionIconContentColor = editTextColor
                )
            )
        },
        containerColor = scaffoldBgColor,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .padding(horizontal = 4.dp)
        ) {
            Text(
                text = formattedDate,
                style = MaterialTheme.typography.labelMedium,
                color = editTextColor.copy(alpha = 0.55f),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // Title input area
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(
                        text = "Title",
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp, lineHeight = 36.sp),
                        color = editPlaceholderColor
                    )
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 28.sp,
                    lineHeight = 36.sp,
                    color = editTextColor
                ),
                colors = transparentFieldColors(cursorColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("note_title_input")
            )

            // Small rose accent instead of a full-width rule
            Box(
                modifier = Modifier
                    .padding(start = 16.dp, top = 2.dp, bottom = 4.dp)
                    .size(width = 28.dp, height = 2.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            )

            // Content body typing zone
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                TextField(
                    value = content,
                    onValueChange = { content = it },
                    placeholder = {
                        Text(
                            "Write something from the heart…",
                            style = MaterialTheme.typography.bodyLarge,
                            color = editPlaceholderColor
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = editTextColor),
                    colors = transparentFieldColors(cursorColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("note_content_input")
                )
            }

            // Footer: color swatches and a quiet word count
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    getM3ColorOptions().forEach { option ->
                        ColorSwatch(
                            color = option.getBgColor(),
                            name = option.name,
                            selected = selectedColorHex == option.key,
                            ringColor = MaterialTheme.colorScheme.primary,
                            edgeColor = editTextColor.copy(alpha = 0.15f),
                            onClick = { selectedColorHex = option.key }
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Text(
                    text = "$wordCount ${if (wordCount == 1) "word" else "words"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = editTextColor.copy(alpha = 0.5f)
                )
            }
        }
    }
}

@Composable
private fun transparentFieldColors(cursorColor: Color) = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    cursorColor = cursorColor
)

@Composable
private fun ColorSwatch(
    color: Color,
    name: String,
    selected: Boolean,
    ringColor: Color,
    edgeColor: Color,
    onClick: () -> Unit
) {
    // Outer ring marks the selection; the inner dot is the note color itself
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .border(1.5.dp, if (selected) ringColor else Color.Transparent, CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = name
                this.selected = selected
            }
            .padding(5.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, edgeColor, CircleShape)
    )
}
