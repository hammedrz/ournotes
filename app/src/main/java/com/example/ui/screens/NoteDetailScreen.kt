package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Note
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
        M3ColorOption("theme_surface", "Cream Rose", { scheme.surface }, { scheme.onSurface }),
        M3ColorOption("theme_primary", "Dusty Rose", { scheme.primaryContainer }, { scheme.onPrimaryContainer }),
        M3ColorOption("theme_secondary", "Blush Pink", { scheme.secondaryContainer }, { scheme.onSecondaryContainer }),
        M3ColorOption("theme_tertiary", "Burgundy Wine", { scheme.tertiaryContainer }, { scheme.onTertiaryContainer }),
        M3ColorOption("theme_variant", "Soft Slate", { scheme.surfaceVariant }, { scheme.onSurfaceVariant }),
        M3ColorOption("theme_error", "Rosebud Red", { scheme.errorContainer }, { scheme.onErrorContainer })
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
                val textColor = if (luminance <= 0.6f) Color.White else Color(0xFF1C1B1F)
                Pair(parsedColor, textColor)
            } catch (e: Exception) {
                Pair(scheme.surface, scheme.onSurface)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
        editTextColor.copy(alpha = 0.5f)
    }

    // Live metadata metrics
    val wordCount = remember(content) {
        if (content.isBlank()) 0 else content.split("\\s+".toRegex()).filter { it.isNotEmpty() }.size
    }
    val charCount = remember(content) { content.length }

    val formattedDate = remember(note) {
        val timestamp = note?.timestamp ?: System.currentTimeMillis()
        val sdf = SimpleDateFormat("MMMM dd, yyyy 'at' h:mm a", Locale.getDefault())
        sdf.format(Date(timestamp))
    }

    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Note") },
            text = { Text("Are you sure you want to permanently delete this note?") },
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
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = if (note == null) "New Note" else "Edit Note", 
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = (-0.5).sp
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                actions = {
                    // Styled Star Pinned Icon button
                    IconButton(onClick = { isPinned = !isPinned }) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = if (isPinned) "Unstar note" else "Star note",
                            tint = if (isPinned) Color(0xFFFBBF24) else editTextColor.copy(alpha = 0.3f)
                        )
                    }

                    // Delete button if editing an existing note
                    if (note != null && onDeleteClick != null) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error)
                        }
                    }

                    // Save Checkmark button
                    IconButton(
                        onClick = {
                            onSaveClick(note?.id ?: 0L, title, content, selectedColorHex, isPinned)
                        },
                        modifier = Modifier.testTag("save_note_button")
                    ) {
                        Icon(Icons.Filled.Done, contentDescription = "Save Note", tint = MaterialTheme.colorScheme.primary)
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
                .padding(horizontal = 20.dp)
        ) {
            // Meta updates row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Last saved: $formattedDate",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = editTextColor.copy(alpha = 0.6f)
                )
            }

            // High-fidelity backgrounds swatches capsule
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (editTextColor == Color.White) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.05f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "MATERIAL PALETTE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = editTextColor.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val colorOptions = getM3ColorOptions()
                        colorOptions.forEach { option ->
                            val color = option.getBgColor()
                            val isSelected = selectedColorHex == option.key

                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) {
                                            if (editTextColor == Color.White) Color.White else MaterialTheme.colorScheme.primary
                                        } else {
                                            editTextColor.copy(alpha = 0.15f)
                                        },
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColorHex = option.key },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Done,
                                        contentDescription = option.name,
                                        tint = option.getTextColor(),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Title input area
            TextField(
                value = title,
                onValueChange = { title = it },
                placeholder = { 
                    Text(
                        text = "Give your note a title...", 
                        color = editPlaceholderColor, 
                        fontSize = 24.sp, 
                        fontWeight = FontWeight.Bold
                    ) 
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = editTextColor
                ),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = editTextColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .testTag("note_title_input")
            )

            // Dynamic fine separator
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(editTextColor.copy(alpha = 0.12f))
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
                    placeholder = { Text("Start typing down your brilliant thoughts here...", color = editPlaceholderColor, fontSize = 16.sp) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 16.sp,
                        color = editTextColor,
                        lineHeight = 24.sp
                    ),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = editTextColor
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("note_content_input")
                )
            }

            // Stats Footer Tray
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp, top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (editTextColor == Color.White) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.05f)
                    ),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "$wordCount ${if (wordCount == 1) "word" else "words"}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = editTextColor.copy(alpha = 0.7f)
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 1.dp, height = 12.dp)
                                .background(editTextColor.copy(alpha = 0.2f))
                                .align(Alignment.CenterVertically)
                        )
                        Text(
                            text = "$charCount ${if (charCount == 1) "char" else "chars"}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = editTextColor.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
}
