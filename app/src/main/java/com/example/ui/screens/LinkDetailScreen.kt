package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LinkPlatform
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteImageHelper
import com.example.data.PinnedLinkConfig
import com.example.data.SmartLinkUtils
import com.example.data.hasNoteScreenshotProtection
import com.example.data.isReceivedProtectedNote
import com.example.data.toSavedLinkData
import com.example.ui.components.ArchiveUndoToast
import com.example.ui.components.LinkPlatformIcons
import com.example.ui.components.VeilIcons
import com.example.ui.components.applyAntiOverlayProtection
import com.example.ui.components.formatReminderChip
import com.example.ui.components.formatVersionTimestamp
import com.example.ui.components.isReminderPast
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.VeilViewModel
import com.example.viewmodel.archiveNote
import com.example.viewmodel.dismissPinnedLink
import com.example.viewmodel.getNoteById
import com.example.viewmodel.saveLinkCardDetail
import com.example.viewmodel.trashNote
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LinkDetailScreen(
  viewModel: VeilViewModel,
  noteId: Long,
  pinnedLink: PinnedLinkConfig? = null,
  onBack: () -> Unit
) {
  val isRemotePinned = pinnedLink != null
  val canDeletePinned = pinnedLink?.allowDelete == true
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var loadedNote by remember { mutableStateOf<NoteEntity?>(null) }
  var cleanUrl by remember { mutableStateOf("") }
  var domain by remember { mutableStateOf("") }
  var platform by remember { mutableStateOf(LinkPlatform.WEB) }
  var reasonText by remember { mutableStateOf("") }
  var intentTag by remember { mutableStateOf("") }
  var personalNote by remember { mutableStateOf("") }
  var isPinned by remember { mutableStateOf(false) }
  var isHidden by remember { mutableStateOf(false) }
  var isReceivedNote by remember { mutableStateOf(false) }
  var receivedAtMs by remember { mutableStateOf(0L) }
  var isReceivedProtected by remember { mutableStateOf(false) }
  var hasScreenshotProtection by remember { mutableStateOf(false) }
  var reminderTime by remember { mutableStateOf(0L) }
  var updatedAt by remember { mutableStateOf(0L) }
  val allowScreenshotsInVault by viewModel.allowScreenshotsInVault.collectAsState()

  var isLoaded by remember { mutableStateOf(false) }
  var skipAutoSave by remember { mutableStateOf(false) }
  var hasDirtyChanges by remember { mutableStateOf(false) }

  var isEditMode by remember { mutableStateOf(false) }
  var isUrlExpanded by remember { mutableStateOf(false) }
  var editUrlDraft by remember { mutableStateOf("") }
  var editTitleDraft by remember { mutableStateOf("") }
  var editPlatformDraft by remember { mutableStateOf(LinkPlatform.WEB) }

  val quickIntentTags by viewModel.quickIntentTags.collectAsState()
  var showIntentPicker by remember { mutableStateOf(false) }
  var customIntentDraft by remember { mutableStateOf("") }
  var toastMsg by remember { mutableStateOf<String?>(null) }
  var toastKey by remember { mutableStateOf(0L) }

  fun showBriefToast(msg: String) {
    toastMsg = msg
    toastKey += 1L
    val currentKey = toastKey
    scope.launch {
      delay(2200L)
      if (toastKey == currentKey) toastMsg = null
    }
  }

  LaunchedEffect(noteId, pinnedLink) {
    if (pinnedLink != null) {
      val resolvedPlatform = SmartLinkUtils.detectPlatform(pinnedLink.url)
      val resolvedDomain = SmartLinkUtils.extractCleanDomain(pinnedLink.url).ifBlank { resolvedPlatform.label }
      loadedNote = null
      cleanUrl = pinnedLink.url
      domain = resolvedDomain
      platform = resolvedPlatform
      reasonText = pinnedLink.title
      intentTag = pinnedLink.badge
      personalNote = pinnedLink.subtitle
      isPinned = true
      isHidden = false
      isReceivedNote = false
      receivedAtMs = 0L
      isReceivedProtected = false
      hasScreenshotProtection = false
      reminderTime = 0L
      updatedAt = 0L
      editUrlDraft = pinnedLink.url
      editTitleDraft = pinnedLink.title
      editPlatformDraft = resolvedPlatform
      skipAutoSave = true
      hasDirtyChanges = false
      isLoaded = true
      return@LaunchedEffect
    }
    val entity = viewModel.getNoteById(noteId)
    if (entity == null) {
      onBack()
      return@LaunchedEffect
    }
    val extras = NoteExtrasCodec.decode(entity.checklistJson)
    val saved = entity.toSavedLinkData(extras)
    val resolvedUrl = saved?.cleanUrl
      ?: entity.cleanUrl.ifBlank { SmartLinkUtils.extractFirstUrl(entity.content).orEmpty() }
    val resolvedPlatform = LinkPlatform.fromId(
      saved?.platformId?.takeIf { it.isNotBlank() }
        ?: entity.sourcePlatform.takeIf { it.isNotBlank() }
        ?: SmartLinkUtils.detectPlatform(resolvedUrl).id
    )
    val resolvedDomain = saved?.domain?.takeIf { it.isNotBlank() }
      ?: SmartLinkUtils.extractCleanDomain(resolvedUrl).ifBlank { resolvedPlatform.label }
    val resolvedReason = entity.reasonNote.ifBlank {
      saved?.reason?.ifBlank {
        entity.title.trim().takeUnless {
          it.equals(resolvedDomain, ignoreCase = true) || it.startsWith("http", ignoreCase = true)
        }.orEmpty()
      }.orEmpty()
    }
    val resolvedIntent = entity.intentTag.ifBlank { saved?.intentTag.orEmpty() }
    val initialPersonal = entity.content.trim().let { body ->
      if (body.equals(resolvedUrl.trim(), ignoreCase = true)) "" else entity.content
    }

    val receivedFlag = extras.isReceivedNote
    val resolvedReceivedAt = if (extras.receivedAtMs > 0L) extras.receivedAtMs else entity.createdAt
    val receivedProtectedFlag = isReceivedProtectedNote(entity, extras)
    val screenshotProtFlag = hasNoteScreenshotProtection(extras)

    loadedNote = entity
    cleanUrl = resolvedUrl
    domain = resolvedDomain
    platform = resolvedPlatform
    reasonText = resolvedReason
    intentTag = resolvedIntent
    personalNote = initialPersonal
    isPinned = entity.isPinned
    isHidden = entity.isHidden
    isReceivedNote = receivedFlag
    receivedAtMs = resolvedReceivedAt
    isReceivedProtected = receivedProtectedFlag
    hasScreenshotProtection = screenshotProtFlag
    if (receivedProtectedFlag) isEditMode = false
    reminderTime = entity.reminderTime
    updatedAt = entity.updatedAt
    editUrlDraft = resolvedUrl
    editTitleDraft = resolvedReason
    editPlatformDraft = resolvedPlatform
    hasDirtyChanges = false
    isLoaded = true
  }

  LaunchedEffect(isLoaded, isReceivedNote, isReceivedProtected, isHidden, hasScreenshotProtection, allowScreenshotsInVault) {
    if (isLoaded) {
      val secured = when {
        isRemotePinned -> false
        isReceivedNote -> isReceivedProtected
        else -> (isHidden && !allowScreenshotsInVault) || hasScreenshotProtection
      }
      viewModel.setEditorFlagSecureOverride(secured)
    }
  }

  fun persistChanges(force: Boolean = false) {
    if (isRemotePinned || !isLoaded || skipAutoSave || isReceivedProtected) return
    if (!force && !hasDirtyChanges) return
    hasDirtyChanges = false
    viewModel.saveLinkCardDetail(
      noteId = noteId,
      reasonNote = reasonText,
      intentTag = intentTag,
      personalNote = personalNote,
      isPinned = isPinned,
      cleanUrl = cleanUrl,
      sourcePlatform = platform.id
    )
  }

  fun commitInlineMetadataEdit() {
    if (isReceivedProtected) return
    val trimmedUrl = editUrlDraft.trim()
    if (trimmedUrl.isNotEmpty()) {
      val cleaned = SmartLinkUtils.cleanTrackingUrl(trimmedUrl)
      cleanUrl = cleaned
      domain = SmartLinkUtils.extractCleanDomain(cleaned).ifBlank { editPlatformDraft.label }
    }
    reasonText = editTitleDraft.trim().take(200)
    platform = editPlatformDraft
    updatedAt = System.currentTimeMillis()
    hasDirtyChanges = true
    isEditMode = false
    persistChanges(force = true)
    showBriefToast("Link updated")
  }

  DisposableEffect(Unit) {
    onDispose {
      viewModel.setEditorFlagSecureOverride(null)
      persistChanges()
    }
  }

  BackHandler {
    persistChanges()
    onBack()
  }

  val protectedAutoLockTick by viewModel.protectedAutoLockTick.collectAsState()
  LaunchedEffect(protectedAutoLockTick) {
    if (protectedAutoLockTick > 0L && isLoaded && !isRemotePinned && (isHidden || hasScreenshotProtection || isReceivedProtected)) {
      persistChanges()
      onBack()
    }
  }

  val platformAccent = remember(platform, colors.isDark, colors.accent) {
    LinkPlatformIcons.accentColor(platform, colors.isDark, colors.accent)
  }
  val cardBorderColor = if (colors.isDark) {
    colors.hiddenBorder.copy(alpha = 0.28f)
  } else {
    Color(0xFF000000).copy(alpha = 0.08f)
  }
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(colors.bg)
      .applyAntiOverlayProtection(!isRemotePinned && (isHidden || hasScreenshotProtection || isReceivedProtected))
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding()
        .imePadding()
    ) {
      // Clean Top Action Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(top = 8.dp, start = 10.dp, end = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button) {
              persistChanges()
              onBack()
            }
            .semantics { contentDescription = "Back" }
            .testTag("link_detail_back"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.ArrowBack(tint = colors.text, size = 22.dp)
        }

        Spacer(modifier = Modifier.weight(1f))

        if (!isRemotePinned && !isReceivedProtected) {
          LinkTopActionIcon(
            contentDesc = if (isPinned) "Unpin link" else "Pin link",
            testTag = "link_detail_pin",
            onClick = {
              isPinned = !isPinned
              hasDirtyChanges = true
              showBriefToast(if (isPinned) "Pinned" else "Unpinned")
            }
          ) {
            VeilIcons.Pin(tint = if (isPinned) colors.accent else colors.muted, size = 20.dp)
          }
        }

        if (!isReceivedProtected) {
          LinkTopActionIcon(
            contentDesc = "Share clean link",
            testTag = "link_detail_share",
            onClick = {
              if (cleanUrl.isNotBlank()) {
                val shareText = buildString {
                  if (reasonText.isNotBlank()) append(reasonText.trim()).append("\n")
                  append(cleanUrl)
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, shareText)
                }
                runCatching { context.startActivity(Intent.createChooser(intent, "Share link")) }
              }
            }
          ) {
            VeilIcons.ShareOutline(tint = colors.muted, size = 20.dp)
          }
        }

        if (!isRemotePinned && !isReceivedProtected) {
          LinkTopActionIcon(
            contentDesc = "Archive link",
            testTag = "link_detail_archive",
            onClick = {
              loadedNote?.let {
                skipAutoSave = true
                viewModel.archiveNote(it)
                onBack()
              }
            }
          ) {
            VeilIcons.Archive(tint = colors.muted, size = 20.dp)
          }
        }

        if (!isRemotePinned || canDeletePinned) {
          LinkTopActionIcon(
            contentDesc = if (isRemotePinned) "Remove pinned link" else "Move link to Trash",
            testTag = "link_detail_delete",
            onClick = {
              if (pinnedLink != null) {
                viewModel.dismissPinnedLink(pinnedLink.resolvedId)
                onBack()
              } else {
                loadedNote?.let {
                  skipAutoSave = true
                  viewModel.trashNote(it)
                  onBack()
                }
              }
            }
          ) {
            VeilIcons.Trash(tint = colors.muted, size = 20.dp)
          }
        }
      }

      val contentReveal by animateFloatAsState(
        targetValue = if (isLoaded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f),
        label = "link_detail_spring_reveal"
      )
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .graphicsLayer {
            val p = contentReveal.coerceIn(0f, 1f)
            alpha = p
            val s = 0.94f + (0.06f * p)
            scaleX = s
            scaleY = s
          }
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          // 1. Platform Header Card + Saved Intent Chip
          val cardShape = RoundedCornerShape(22.dp)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(cardShape)
              .background(colors.surface)
              .border(1.dp, cardBorderColor, cardShape)
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(platformAccent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
              ) {
                LinkPlatformIcons.PlatformIcon(
                  platform = platform,
                  tint = platformAccent,
                  size = 24.dp
                )
              }

              Column(modifier = Modifier.weight(1f)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(platformAccent.copy(alpha = 0.14f))
                      .padding(horizontal = 8.dp, vertical = 3.dp)
                      .testTag("link_detail_platform_badge")
                  ) {
                    Text(
                      text = platform.label,
                      style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                      color = platformAccent
                    )
                  }
                  if (isHidden) {
                    Box(
                      modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.accentContainer)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                      ) {
                        VeilIcons.LockOutline(tint = colors.onAccentContainer, size = 11.dp)
                        Text(
                          text = "Vault",
                          style = VeilTextStyles.labelChip.copy(fontSize = 10.5.sp),
                          color = colors.onAccentContainer
                        )
                      }
                    }
                  }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = domain.ifBlank { platform.label },
                  style = VeilTextStyles.cardTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.text,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                if (isReceivedNote && receivedAtMs > 0L) {
                  val formattedReceived = remember(receivedAtMs) {
                    java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.getDefault())
                      .format(java.util.Date(receivedAtMs))
                  }
                  Text(
                    text = "Received · $formattedReceived",
                    style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
                    color = colors.muted,
                    modifier = Modifier.testTag("received_timestamp_subtitle")
                  )
                } else if (updatedAt > 0L) {
                  Text(
                    text = "Saved ${formatVersionTimestamp(updatedAt)}",
                    style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
                    color = colors.muted
                  )
                }
              }
            }

            // Intent Chip Row + Reminder badge
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              if (!isReceivedProtected || intentTag.isNotBlank()) {
                val intentChipShape = RoundedCornerShape(12.dp)
                Row(
                  modifier = Modifier
                    .height(32.dp)
                    .clip(intentChipShape)
                    .background(if (intentTag.isNotBlank()) colors.accentContainer else colors.bg)
                    .border(
                      1.dp,
                      if (intentTag.isNotBlank()) colors.accent.copy(alpha = 0.45f) else cardBorderColor,
                      intentChipShape
                    )
                    .then(
                      if (!isReceivedProtected) {
                        Modifier.tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                          showIntentPicker = !showIntentPicker
                        }
                      } else {
                        Modifier
                      }
                    )
                    .padding(horizontal = 11.dp)
                    .testTag("link_detail_intent_chip"),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                  Text(
                    text = if (intentTag.isNotBlank()) intentTag else "Add Intent",
                    style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = if (intentTag.isNotBlank()) colors.onAccentContainer else colors.muted
                  )
                }
              }

              val reminderLabel = formatReminderChip(reminderTime)
              if (reminderLabel.isNotEmpty()) {
                val past = isReminderPast(reminderTime)
                Row(
                  modifier = Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (past) colors.bg else colors.accentContainer)
                    .padding(horizontal = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  VeilIcons.Bell(tint = if (past) colors.muted else colors.onAccentContainer, size = 12.dp)
                  Text(
                    text = if (past) "Past · $reminderLabel" else reminderLabel,
                    style = VeilTextStyles.labelChip.copy(
                      fontSize = 11.5.sp,
                      textDecoration = if (past) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (past) colors.muted else colors.onAccentContainer
                  )
                }
              }
            }

            AnimatedVisibility(visible = isEditMode && !isReceivedProtected) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .background(colors.bg)
                  .border(1.dp, colors.accent.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                  .padding(12.dp)
                  .testTag("link_detail_edit_panel"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Text(
                  text = "EDIT LINK DETAILS",
                  style = VeilTextStyles.sectionLabel.copy(fontSize = 10.sp),
                  color = colors.accent
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("Title / Reason", style = VeilTextStyles.meta.copy(fontSize = 11.sp), color = colors.muted)
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(11.dp))
                      .background(colors.surface)
                      .border(1.dp, cardBorderColor, RoundedCornerShape(11.dp))
                      .padding(horizontal = 10.dp, vertical = 9.dp)
                  ) {
                    if (editTitleDraft.isEmpty()) {
                      Text(
                        text = "Title or why you saved this...",
                        style = VeilTextStyles.cardBody.copy(fontSize = 13.sp),
                        color = colors.muted
                      )
                    }
                    BasicTextField(
                      value = editTitleDraft,
                      onValueChange = { if (it.length <= 200) editTitleDraft = it.replace("\n", " ") },
                      singleLine = true,
                      textStyle = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp, color = colors.text),
                      cursorBrush = SolidColor(colors.accent),
                      modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_detail_edit_title")
                    )
                  }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text("URL", style = VeilTextStyles.meta.copy(fontSize = 11.sp), color = colors.muted)
                  Box(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(11.dp))
                      .background(colors.surface)
                      .border(1.dp, cardBorderColor, RoundedCornerShape(11.dp))
                      .padding(horizontal = 10.dp, vertical = 9.dp)
                  ) {
                    if (editUrlDraft.isEmpty()) {
                      Text(
                        text = "https://...",
                        style = VeilTextStyles.cardBody.copy(fontSize = 12.5.sp, fontFamily = FontFamily.Monospace),
                        color = colors.muted
                      )
                    }
                    BasicTextField(
                      value = editUrlDraft,
                      onValueChange = { editUrlDraft = it.replace("\n", "").trim() },
                      singleLine = true,
                      textStyle = VeilTextStyles.cardBody.copy(
                        fontSize = 12.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colors.text
                      ),
                      cursorBrush = SolidColor(colors.accent),
                      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                      keyboardActions = KeyboardActions(onDone = { commitInlineMetadataEdit() }),
                      modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_detail_edit_url")
                    )
                  }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("Platform Tag", style = VeilTextStyles.meta.copy(fontSize = 11.sp), color = colors.muted)
                  FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    LinkPlatform.entries.forEach { candidate ->
                      val selected = editPlatformDraft == candidate
                      val pTint = LinkPlatformIcons.accentColor(candidate, colors.isDark, colors.accent)
                      Row(
                        modifier = Modifier
                          .height(30.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .background(if (selected) pTint.copy(alpha = 0.16f) else colors.surface)
                          .border(
                            1.dp,
                            if (selected) pTint else cardBorderColor,
                            RoundedCornerShape(10.dp)
                          )
                          .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                            editPlatformDraft = candidate
                          }
                          .padding(horizontal = 9.dp)
                          .testTag("link_detail_platform_${candidate.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                      ) {
                        LinkPlatformIcons.PlatformIcon(
                          platform = candidate,
                          tint = if (selected) pTint else colors.muted,
                          size = 13.dp
                        )
                        Text(
                          text = candidate.label,
                          style = VeilTextStyles.labelChip.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                          ),
                          color = if (selected) pTint else colors.text
                        )
                      }
                    }
                  }
                }
              }
            }

            AnimatedVisibility(visible = showIntentPicker && !isReceivedProtected) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val baseTags = remember(quickIntentTags, intentTag) {
                  val list = quickIntentTags.toMutableList()
                  if (intentTag.isNotBlank() && list.none { it.equals(intentTag, ignoreCase = true) }) {
                    list.add(intentTag)
                  }
                  list
                }
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  baseTags.forEach { tag ->
                    val active = intentTag.equals(tag, ignoreCase = true)
                    Box(
                      modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (active) colors.accentContainer else colors.bg)
                        .border(
                          1.dp,
                          if (active) colors.accent else cardBorderColor,
                          RoundedCornerShape(11.dp)
                        )
                        .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                          intentTag = if (active) "" else tag
                          hasDirtyChanges = true
                          showIntentPicker = false
                        }
                        .padding(horizontal = 10.dp),
                      contentAlignment = Alignment.Center
                    ) {
                      Text(
                        text = tag,
                        style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp),
                        color = if (active) colors.onAccentContainer else colors.text
                      )
                    }
                  }
                }
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.bg)
                    .border(1.dp, cardBorderColor, RoundedCornerShape(11.dp))
                    .padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Box(modifier = Modifier.weight(1f)) {
                    if (customIntentDraft.isEmpty()) {
                      Text(
                        text = "Custom intent...",
                        style = VeilTextStyles.cardBody.copy(fontSize = 12.5.sp),
                        color = colors.muted
                      )
                    }
                    BasicTextField(
                      value = customIntentDraft,
                      onValueChange = { if (it.length <= 24) customIntentDraft = it.replace("\n", "") },
                      singleLine = true,
                      textStyle = VeilTextStyles.cardBody.copy(fontSize = 12.5.sp, color = colors.text),
                      cursorBrush = SolidColor(colors.accent),
                      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                      keyboardActions = KeyboardActions(onDone = {
                        val cleaned = customIntentDraft.trim()
                        if (cleaned.isNotEmpty()) {
                          intentTag = cleaned
                          hasDirtyChanges = true
                          customIntentDraft = ""
                          showIntentPicker = false
                        }
                      }),
                      modifier = Modifier.fillMaxWidth()
                    )
                  }
                  Box(
                    modifier = Modifier
                      .height(28.dp)
                      .clip(RoundedCornerShape(8.dp))
                      .background(if (customIntentDraft.isNotBlank()) colors.accent else colors.surface)
                      .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                        val cleaned = customIntentDraft.trim()
                        if (cleaned.isNotEmpty()) {
                          intentTag = cleaned
                          hasDirtyChanges = true
                          customIntentDraft = ""
                          showIntentPicker = false
                        }
                      }
                      .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = "Set",
                      style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                      color = if (customIntentDraft.isNotBlank()) colors.onAccent else colors.muted
                    )
                  }
                }
              }
            }

            // 2. Clean URL Card with Copy, 1-Tap Trim Tracking & Expandable Full Link Toggle
            val resolvedUrlDisplay = cleanUrl.ifBlank { domain }
            val canTrimUrl = remember(cleanUrl) {
              cleanUrl.isNotBlank() && SmartLinkUtils.cleanTrackingUrl(cleanUrl) != cleanUrl
            }
            val showUrlExpandToggle = resolvedUrlDisplay.length > 68 || resolvedUrlDisplay.contains("?")
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.bg)
                .border(1.dp, cardBorderColor, RoundedCornerShape(16.dp))
                .padding(horizontal = 13.dp, vertical = 11.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                VeilIcons.LinkOutline(tint = colors.accent, size = 14.dp)
                Text(
                  text = "CLEAN URL",
                  style = VeilTextStyles.sectionLabel.copy(fontSize = 10.sp),
                  color = colors.muted,
                  modifier = Modifier.weight(1f)
                )
                if (!isReceivedProtected) {
                  Box(
                    modifier = Modifier
                      .height(28.dp)
                      .clip(RoundedCornerShape(9.dp))
                      .background(if (canTrimUrl) colors.accentContainer else colors.surface)
                      .border(
                        1.dp,
                        if (canTrimUrl) colors.accent.copy(alpha = 0.35f) else cardBorderColor,
                        RoundedCornerShape(9.dp)
                      )
                      .tactilePress(scaleDown = 0.93f, hapticOnClick = true, role = Role.Button) {
                        if (cleanUrl.isNotBlank()) {
                          val trimmed = SmartLinkUtils.cleanTrackingUrl(cleanUrl)
                          if (trimmed != cleanUrl) {
                            cleanUrl = trimmed
                            editUrlDraft = trimmed
                            domain = SmartLinkUtils.extractCleanDomain(trimmed).ifBlank { platform.label }
                            hasDirtyChanges = true
                            persistChanges(force = true)
                            showBriefToast("Tracking stripped")
                          } else {
                            showBriefToast("URL already clean")
                          }
                        }
                      }
                      .padding(horizontal = 9.dp)
                      .testTag("link_detail_trim_tracking_button"),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = "✂ Trim tracking",
                      style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                      color = if (canTrimUrl) colors.onAccentContainer else colors.muted,
                      maxLines = 1
                    )
                  }

                  Box(
                    modifier = Modifier
                      .height(28.dp)
                      .clip(RoundedCornerShape(9.dp))
                      .background(colors.accentContainer)
                      .tactilePress(scaleDown = 0.93f, hapticOnClick = true, role = Role.Button) {
                        if (cleanUrl.isNotBlank()) {
                          NoteImageHelper.copyTextToClipboard(
                            context,
                            "Clean URL",
                            cleanUrl,
                            isSensitive = isHidden || hasScreenshotProtection
                          )
                          showBriefToast("Clean URL copied")
                        }
                      }
                      .padding(horizontal = 9.dp)
                      .testTag("link_detail_copy_button"),
                    contentAlignment = Alignment.Center
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                      VeilIcons.CopyOutline(tint = colors.onAccentContainer, size = 12.dp)
                      Text(
                        text = "Copy",
                        style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = colors.onAccentContainer,
                        maxLines = 1
                      )
                    }
                  }
                }
              }

              Text(
                text = resolvedUrlDisplay,
                style = VeilTextStyles.cardBody.copy(
                  fontSize = 12.5.sp,
                  fontFamily = FontFamily.Monospace,
                  lineHeight = 18.5.sp
                ),
                color = colors.text,
                maxLines = if (isUrlExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("link_detail_clean_url")
              )

              if (showUrlExpandToggle) {
                Text(
                  text = if (isUrlExpanded) "Show less ⌃" else "Show full link ⌄",
                  style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.accent,
                  modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button) {
                      isUrlExpanded = !isUrlExpanded
                    }
                    .padding(vertical = 2.dp)
                    .testTag("link_detail_url_expand_toggle")
                )
              }
            }
          }

          // 3. Saved Reason / Context Card (balanced normal-weight typography)
          Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(
              text = "WHY I SAVED THIS",
              style = VeilTextStyles.sectionLabel.copy(fontSize = 10.5.sp),
              color = colors.muted,
              modifier = Modifier.padding(start = 4.dp)
            )
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .border(1.dp, cardBorderColor, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
              if (reasonText.isEmpty()) {
                Text(
                  text = "Add context or why you saved this link...",
                  style = VeilThemeTokens.cardBodyStyle.copy(fontWeight = FontWeight.Normal),
                  color = colors.muted
                )
              }
              BasicTextField(
                value = reasonText,
                onValueChange = {
                  if (!isReceivedProtected && it.length <= 200) {
                    val cleaned = it.replace("\n", " ")
                    reasonText = cleaned
                    editTitleDraft = cleaned
                    hasDirtyChanges = true
                  }
                },
                readOnly = isReceivedProtected,
                textStyle = VeilThemeTokens.cardBodyStyle.copy(
                  fontWeight = FontWeight.Normal,
                  color = colors.text
                ),
                cursorBrush = SolidColor(colors.accent),
                maxLines = 4,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("link_detail_reason_input")
              )
            }
          }

          // 4. Spacious Dashed-Border Personal Notes Section
          Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(
              text = "PERSONAL NOTES",
              style = VeilTextStyles.sectionLabel.copy(fontSize = 10.5.sp),
              color = colors.muted,
              modifier = Modifier.padding(start = 4.dp)
            )
            val dashStrokeColor = colors.accent.copy(alpha = if (colors.isDark) 0.42f else 0.34f)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 190.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colors.surface)
                .drawBehind {
                  val strokePx = 1.4.dp.toPx()
                  val inset = strokePx / 2f
                  val cornerPx = 18.dp.toPx()
                  drawRoundRect(
                    color = dashStrokeColor,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(
                      width = strokePx,
                      pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                  )
                }
                .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
              if (personalNote.isEmpty()) {
                Text(
                  text = "Write your personal thoughts, timestamps, or key takeaways...",
                  style = VeilThemeTokens.editorBodyStyle.copy(fontWeight = FontWeight.Normal),
                  color = colors.muted
                )
              }
              BasicTextField(
                value = personalNote,
                onValueChange = {
                  if (!isReceivedProtected) {
                    personalNote = it
                    hasDirtyChanges = true
                  }
                },
                readOnly = isReceivedProtected,
                textStyle = VeilThemeTokens.editorBodyStyle.copy(
                  fontWeight = FontWeight.Normal,
                  color = colors.text
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 156.dp)
                  .testTag("link_detail_personal_note_input")
              )
            }
          }

          Spacer(modifier = Modifier.height(18.dp))
        }
      }

      // Bottom Open link + Edit pill buttons
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(colors.bg)
          .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          modifier = Modifier
            .weight(1.25f)
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.accent)
            .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
              if (cleanUrl.isNotBlank()) {
                runCatching {
                  context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)))
                }.onFailure {
                  showBriefToast("Could not open link")
                }
              }
            }
            .testTag("link_detail_open_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
          VeilIcons.ExternalLinkOutline(tint = colors.onAccent, size = 16.dp)
          Text(
            text = "Open link",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccent,
            maxLines = 1
          )
        }

        if (!isRemotePinned && !isReceivedProtected) {
          Row(
            modifier = Modifier
              .weight(0.95f)
              .height(48.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(if (isEditMode) colors.text else colors.accentContainer)
              .border(
                width = 1.dp,
                color = if (isEditMode) colors.text else colors.accent.copy(alpha = 0.28f),
                shape = RoundedCornerShape(24.dp)
              )
              .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                if (isEditMode) {
                  commitInlineMetadataEdit()
                } else {
                  editUrlDraft = cleanUrl
                  editTitleDraft = reasonText
                  editPlatformDraft = platform
                  isEditMode = true
                }
              }
              .testTag("link_detail_edit"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
          ) {
            if (isEditMode) {
              VeilIcons.CheckOutline(tint = colors.bg, size = 16.dp)
              Text(
                text = "Save",
                style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.bg,
                maxLines = 1
              )
            } else {
              VeilIcons.Pen(tint = colors.onAccentContainer, size = 15.dp)
              Text(
                text = "Edit",
                style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onAccentContainer,
                maxLines = 1
              )
            }
          }
        }
      }
    }

    ArchiveUndoToast(
      visible = toastMsg != null,
      toastKey = toastKey,
      message = toastMsg.orEmpty(),
      showUndo = false,
      onUndo = {},
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(bottom = 24.dp)
    )
  }
}

@Composable
private fun LinkTopActionIcon(
  contentDesc: String,
  testTag: String,
  onClick: () -> Unit,
  icon: @Composable () -> Unit
) {
  Box(
    modifier = Modifier
      .size(46.dp)
      .clip(CircleShape)
      .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button, onClick = onClick)
      .semantics { contentDescription = contentDesc }
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    icon()
  }
}
