package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.VeilIcons
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

private data class FaqItem(
  val id: String,
  val category: String,
  val question: String,
  val answer: String
)

private val VEIL_FAQ_ITEMS = listOf(
  FaqItem(
    id = "google_drive_backup",
    category = "BACKUP",
    question = "How does Google Drive Backup work?",
    answer = "Open Settings → Encrypted Backup & Restore → Google Drive Backup and pick a folder in your Google Drive once. Veil saves all your notes, checklists, drawings, links, and Stealth Vault items into a single encrypted .veilbackup file that only Veil can open—Google Drive never sees your readable notes. When Auto-Backup is turned on, Veil saves updates quietly in the background using battery-friendly sync, and it never overwrites your Drive backup from an empty new install."
  ),
  FaqItem(
    id = "recovery_key_lockout",
    category = "SECURITY",
    question = "How do the 24-character Recovery Key & 5-attempt lockout protect backups?",
    answer = "When you set your Backup Password, Veil creates a one-time 24-character Recovery Key. Write it down or store it safely offline—it lets you unlock your backup if you ever forget your password. When restoring, 5 wrong guesses in a row start a short cooldown timer (1 minute, then longer on repeated failures) to block guessing attacks, while keeping your backup file completely safe and untouched."
  ),
  FaqItem(
    id = "pc_workspace",
    category = "TRANSFER",
    question = "How does PC Workspace work?",
    answer = "Tap the Transfer icon (⇄) on the Home bar or open PC Workspace from the drawer and switch it ON. Open the shown local address on your laptop browser over the same Wi-Fi or phone hotspot and enter the fresh session password—nothing goes through the internet or cloud servers. You can exchange text and temporary images up to 8 MB without cluttering your phone's Gallery (temp files auto-wipe when you turn PC Workspace off), and your Stealth Vault and biometric-locked notes stay completely hidden."
  ),
  FaqItem(
    id = "offline_qr_veil_share",
    category = "SHARING",
    question = "How do offline QR Codes & .veil files work?",
    answer = "Inside any note's Share menu, you can generate an offline QR code for quick phone-to-phone transfer or export a .veil file to send via WhatsApp, Telegram, Nearby Share, or email. On another phone with Veil installed, open Transfer (⇄) → Scan QR Note or Import .veil File—no internet, cloud account, or login required."
  ),
  FaqItem(
    id = "insert_quick_gestures",
    category = "EDITOR",
    question = "What quick gestures work in the + Insert sheet?",
    answer = "• Double-tap Image for Camera\n• Double-tap Draw for Draw box, or Hold Draw for Draw on note\n• Double-tap Voice for direct recording"
  ),
  FaqItem(
    id = "stealth_vault_search",
    category = "PRIVACY",
    question = "How do Stealth Vault & Search Unlock work?",
    answer = "Notes marked with the Hide / Stealth Vault option vanish completely from Home, Archive, Trash, PC Workspace, and normal searches. To reveal them, type your secret Vault password into the top Search bar on the Home screen and tap Search or press Enter. Leaving or minimizing Veil immediately locks the Vault again."
  ),
  FaqItem(
    id = "version_tap_trigger",
    category = "STEALTH TRIGGER",
    question = "How do I set or change my Vault password (5-tap / 7-tap)?",
    answer = "Open Settings and scroll down to the Version row at the bottom. Tap the Version row 5 times quickly to create your Vault password for the first time. Once a password is set, tap the Version row 7 times quickly whenever you want to change it."
  ),
  FaqItem(
    id = "smart_link_saver",
    category = "PRO FEATURE",
    question = "How does Smart Link Saver work?",
    answer = "Tap Share → Veil from Instagram, YouTube, Google Drive, Telegram, Amazon, GitHub, or any browser to save links in a quick popup without opening the full app. Veil automatically detects the platform, removes tracking parameters, lets you add a 'Why I saved this' note and custom intent tag, schedule a Watch Later notification, or save straight to your Stealth Vault."
  ),
  FaqItem(
    id = "inline_calculator",
    category = "PRO FEATURE",
    question = "How do I use the Inline Calculator (=)?",
    answer = "While typing inside a note body, write a math expression ending with '=' (such as 240 * 1.15 = or (50 + 30) / 4 =). Veil computes the answer locally so you can insert or keep the result right inline with a single tap."
  ),
  FaqItem(
    id = "gestures_reorder_multiselect",
    category = "GESTURES",
    question = "What is the difference between Multi-Select and Drag-to-Reorder?",
    answer = "Hold your finger still on any note card for ~400ms without dragging to enter Multi-Select mode—once active, single-tap any other card to select multiple notes for pinning, coloring, archiving, or deleting. To reorder notes instead, press and hold a card and immediately drag your finger past the movement threshold to lift and move it."
  )
)

@Composable
fun HelpFaqScreen(
  onBack: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val haptic = LocalHapticFeedback.current
  var expandedIds by remember { mutableStateOf(setOf(VEIL_FAQ_ITEMS.first().id)) }

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val effectiveTopPadding = if (statusBarTop > 44.dp) statusBarTop + 12.dp else 56.dp

  Scaffold(containerColor = colors.bg) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = innerPadding.calculateBottomPadding())
        .background(colors.bg)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 16.dp, top = effectiveTopPadding, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = "Navigate back" }
            .testTag("help_faq_back_button")
        ) {
          VeilIcons.ArrowBack(tint = colors.text, size = 24.dp)
        }
        Text(
          text = "Help & FAQ",
          style = VeilTextStyles.editorTitle,
          color = colors.text,
          modifier = Modifier.weight(1f)
        )
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.accentSoft)
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            VeilIcons.SparklesOutline(tint = colors.accent, size = 20.dp)
            Text(
              text = "Tap any topic below to expand quick guides for Stealth Vault, backups, Pro tools, and gestures.",
              style = VeilTextStyles.meta.copy(fontSize = 13.sp, lineHeight = 18.sp),
              color = colors.text,
              modifier = Modifier.weight(1f)
            )
          }
        }

        itemsIndexed(VEIL_FAQ_ITEMS, key = { _, item -> item.id }) { _, item ->
          val isExpanded = expandedIds.contains(item.id)
          FaqAccordionCard(
            item = item,
            expanded = isExpanded,
            reduceMotion = reduceMotion,
            onToggle = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              expandedIds = if (isExpanded) expandedIds - item.id else expandedIds + item.id
            }
          )
        }
      }
    }
  }
}

@Composable
private fun FaqAccordionCard(
  item: FaqItem,
  expanded: Boolean,
  reduceMotion: Boolean,
  onToggle: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val cardShape = RoundedCornerShape(18.dp)
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = tween(durationMillis = if (reduceMotion) 0 else 200),
    label = "faq_chevron"
  )

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(if (expanded) 3.dp else 1.dp, cardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(cardShape)
      .background(colors.surface)
      .border(
        width = 1.dp,
        color = if (expanded) colors.accent.copy(alpha = 0.45f) else colors.accentSoft,
        shape = cardShape
      )
      .clickable(role = Role.Button, onClick = onToggle)
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag("faq_item_${item.id}")
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
          text = item.category,
          style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
          color = colors.accent
        )
        Text(
          text = item.question,
          style = VeilTextStyles.cardTitle.copy(fontSize = 15.sp, lineHeight = 20.sp),
          color = colors.text
        )
      }
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(if (expanded) colors.accentSoft else colors.bg),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.ChevronDown(
          tint = if (expanded) colors.accent else colors.muted,
          size = 18.dp,
          modifier = Modifier.rotate(chevronRotation)
        )
      }
    }

    AnimatedVisibility(
      visible = expanded,
      enter = fadeIn(tween(if (reduceMotion) 0 else 180)) + expandVertically(tween(if (reduceMotion) 0 else 200)),
      exit = fadeOut(tween(if (reduceMotion) 0 else 140)) + shrinkVertically(tween(if (reduceMotion) 0 else 160))
    ) {
      Column {
        Spacer(modifier = Modifier.height(10.dp))
        Text(
          text = item.answer,
          style = VeilTextStyles.cardBody.copy(fontSize = 14.sp, lineHeight = 20.5.sp),
          color = colors.muted
        )
      }
    }
  }
}
