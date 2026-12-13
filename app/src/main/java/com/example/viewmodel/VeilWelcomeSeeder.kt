package com.example.viewmodel

import com.example.data.NoteEntity
import com.example.data.NoteRepository
import com.example.data.VeilPreferences
import kotlinx.coroutines.flow.first

object VeilWelcomeSeeder {
  suspend fun seedWelcomeNoteIfFirstLaunch(
    repository: NoteRepository,
    preferences: VeilPreferences
  ) {
    val alreadySeeded = preferences.hasSeededWelcome.first()
    if (alreadySeeded) return

    val existing = repository.getAllNotesSnapshot()
    if (existing.isEmpty()) {
      val now = System.currentTimeMillis()
      repository.insertNote(
        NoteEntity(
          title = "Welcome to Veil",
          content = "Fast, private, 100% offline notes.\n\n• Tap + to write, draw, dictate, or create checklists\n• Long-press any note for quick actions or drag to reorder\n• Swipe across a card to archive it anytime\n• Quick gestures: Double-tap Image for Camera, Double-tap Draw for Draw box (hold to Draw on note), Double-tap Voice for dictation, and Double-tap any photo for Full Screen",
          color = "plain",
          isPinned = true,
          labels = "Welcome",
          sortOrder = 0,
          createdAt = now,
          updatedAt = now
        )
      )
    }
    preferences.markWelcomeSeeded()
  }
}
