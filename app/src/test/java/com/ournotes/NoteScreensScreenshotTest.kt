package com.ournotes

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.ournotes.data.model.Note
import com.ournotes.ui.screens.NoteDetailScreen
import com.ournotes.ui.screens.NoteListScreen
import com.ournotes.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class NoteScreensScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  // A fixed local date and time, so the dates on screen match the reference images on any machine,
  // in any time zone, on any day.
  private val timestamp = LocalDateTime.of(2026, 2, 14, 19, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

  private val sampleNotes =
    listOf(
      Note(id = 1, title = "Our first date", content = "The little café on the corner, rain on the windows, and you laughing at my terrible joke.", timestamp = timestamp, colorHex = "theme_primary", isPinned = true),
      Note(id = 2, title = "Things you love", content = "Peonies\nEarl grey with honey\nSunday mornings", timestamp = timestamp, colorHex = "theme_surface", isPinned = true),
      Note(id = 3, title = "Weekend plans", content = "Farmers market, then a long walk by the river.", timestamp = timestamp, colorHex = "theme_secondary"),
      Note(id = 4, title = "Anniversary ideas", content = "Picnic under the stars? Handwritten letters, one for every month.", timestamp = timestamp, colorHex = "theme_tertiary"),
      Note(id = 5, title = "", content = "Remember to call your mom back ♥", timestamp = timestamp, colorHex = "theme_variant"),
    )

  private fun captureList(darkTheme: Boolean, notes: List<Note>, name: String) {
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = darkTheme) {
        NoteListScreen(notes = notes, onNoteClick = {}, onAddNoteClick = {}, onTogglePin = {}, onDeleteNote = {})
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/$name.png")
  }

  private fun captureDetail(darkTheme: Boolean, name: String) {
    composeTestRule.setContent {
      MyApplicationTheme(darkTheme = darkTheme) {
        NoteDetailScreen(note = sampleNotes[0], onBackClick = {}, onSaveClick = { _, _, _, _, _ -> }, onDeleteClick = {})
      }
    }
    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/$name.png")
  }

  @Test fun noteList_light() = captureList(darkTheme = false, notes = sampleNotes, name = "note_list_light")

  @Test fun noteList_dark() = captureList(darkTheme = true, notes = sampleNotes, name = "note_list_dark")

  @Test fun noteList_empty() = captureList(darkTheme = false, notes = emptyList(), name = "note_list_empty")

  @Test fun noteDetail_light() = captureDetail(darkTheme = false, name = "note_detail_light")

  @Test fun noteDetail_dark() = captureDetail(darkTheme = true, name = "note_detail_dark")
}
