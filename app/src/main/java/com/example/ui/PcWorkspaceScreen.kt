package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.NoteImageHelper
import com.example.ui.components.ArchiveUndoToast
import com.example.ui.components.VeilIcons
import com.example.ui.components.formatVersionTimestamp
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.VeilViewModel
import com.example.workspace.PcWorkspaceServer
import com.example.workspace.WorkspaceStreamMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale

@Composable
fun PcWorkspaceScreen(
  viewModel: VeilViewModel,
  onBack: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val wsState by viewModel.pcWorkspaceState.collectAsState()
  val listState = rememberLazyListState()

  var draftText by remember { mutableStateOf("") }
  var toastMsg by remember { mutableStateOf<String?>(null) }
  var toastKey by remember { mutableStateOf(0L) }

  fun showToast(msg: String) {
    toastMsg = msg
    toastKey += 1L
    val current = toastKey
    scope.launch {
      delay(2200L)
      if (toastKey == current) toastMsg = null
    }
  }

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      viewModel.sendPcWorkspaceImage(uri) { result ->
        result.onSuccess { showToast("Image sent to PC") }
          .onFailure { err -> showToast(err.message ?: "Image exceeds 8 MB limit") }
      }
    }
  }

  LaunchedEffect(wsState.messages.size) {
    if (wsState.messages.isNotEmpty()) {
      listState.animateScrollToItem(wsState.messages.lastIndex)
    }
  }

  BackHandler { onBack() }

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val effectiveTopPadding = if (statusBarTop > 44.dp) statusBarTop + 8.dp else 52.dp
  val cardBorder = if (colors.isDark) colors.hiddenBorder.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(colors.bg)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .navigationBarsPadding()
        .imePadding()
    ) {
      // Top Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = effectiveTopPadding, start = 10.dp, end = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button, onClick = onBack)
            .semantics { contentDescription = "Back" }
            .testTag("pc_ws_back"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.ArrowBack(tint = colors.text, size = 22.dp)
        }

        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
          ) {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (wsState.isRunning) colors.accent else colors.muted)
            )
            Text(
              text = "PC Workspace",
              style = VeilTextStyles.cardTitle.copy(fontSize = 16.5.sp, fontWeight = FontWeight.Bold),
              color = colors.text
            )
          }
          Text(
            text = if (wsState.isRunning) "Connected" else "Off",
            style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
            color = if (wsState.isRunning) colors.accent else colors.muted
          )
        }

        if (wsState.messages.isNotEmpty()) {
          Box(
            modifier = Modifier
              .height(38.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(colors.surface)
              .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                PcWorkspaceServer.clearActiveStream()
                showToast("Messages cleared")
              }
              .padding(horizontal = 11.dp)
              .semantics { contentDescription = "Clear all workspace messages" }
              .testTag("pc_ws_clear_all"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Clear",
              style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
              color = Color(0xFFEF4444)
            )
          }
        }

        if (wsState.isRunning) {
          Box(
            modifier = Modifier
              .height(36.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0xFFEF4444).copy(alpha = 0.14f))
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                viewModel.stopPcWorkspace()
                showToast("PC Workspace stopped")
              }
              .padding(horizontal = 14.dp)
              .testTag("pc_ws_stop_button"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Stop",
              style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
              color = Color(0xFFEF4444)
            )
          }
        } else {
          Box(
            modifier = Modifier
              .height(36.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(colors.accent)
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                viewModel.startPcWorkspace()
              }
              .padding(horizontal = 14.dp)
              .testTag("pc_ws_start_button"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Start",
              style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
              color = colors.onAccent
            )
          }
        }
      }

      // Simple Connection Card: Address + Copy, Passcode + Copy, and one plain instruction line
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(colors.surface)
          .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (wsState.isRunning) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = "Address",
                style = VeilTextStyles.meta.copy(fontSize = 11.sp),
                color = colors.muted
              )
              Text(
                text = wsState.serverUrl,
                style = VeilTextStyles.cardTitle.copy(
                  fontSize = 14.sp,
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.SemiBold
                ),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Box(
              modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.accentContainer)
                .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  cm?.setPrimaryClip(ClipData.newPlainText("Address", wsState.serverUrl))
                  showToast("Address copied")
                }
                .padding(horizontal = 12.dp)
                .testTag("pc_ws_copy_address"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "Copy",
                style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onAccentContainer
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
              Text(
                text = "Passcode",
                style = VeilTextStyles.meta.copy(fontSize = 11.sp),
                color = colors.muted
              )
              Text(
                text = wsState.sessionPassword,
                style = VeilTextStyles.cardTitle.copy(
                  fontSize = 15.sp,
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold
                ),
                color = colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Box(
              modifier = Modifier
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.accentContainer)
                .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  cm?.setPrimaryClip(ClipData.newPlainText("Passcode", wsState.sessionPassword))
                  showToast("Passcode copied")
                }
                .padding(horizontal = 12.dp)
                .testTag("pc_ws_copy_passcode"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "Copy",
                style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onAccentContainer
              )
            }
          }
        }

        Text(
          text = "Open this address in your PC browser & enter the passcode.",
          style = VeilTextStyles.meta.copy(fontSize = 12.sp),
          color = colors.muted
        )
      }

      Spacer(modifier = Modifier.height(6.dp))

      // Messages Stream
      if (wsState.messages.isEmpty()) {
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(horizontal = 28.dp),
          contentAlignment = Alignment.Center
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text(
              text = if (wsState.isRunning) "Ready to send" else "PC Workspace is off",
              style = VeilTextStyles.cardTitle.copy(fontSize = 16.sp),
              color = colors.text
            )
            if (!wsState.isRunning) {
              Box(
                modifier = Modifier
                  .height(44.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(colors.accent)
                  .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button) {
                    viewModel.startPcWorkspace()
                  }
                  .padding(horizontal = 22.dp)
                  .testTag("pc_ws_start_center_button"),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = "Start",
                  style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.onAccent
                )
              }
            }
          }
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          items(wsState.messages, key = { it.id }) { msg ->
            WorkspaceBubbleCard(
              message = msg,
              cardBorder = cardBorder,
              onCopy = {
                if (msg.imageFilePath != null) {
                  val ok = NoteImageHelper.copyImageToClipboard(context, msg.imageFilePath)
                  showToast(if (ok) "Image copied" else "Could not copy image")
                } else {
                  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  cm?.setPrimaryClip(ClipData.newPlainText("Workspace Message", msg.text))
                  showToast("Copied")
                }
              },
              onSaveImage = {
                val path = msg.imageFilePath
                if (path != null) {
                  scope.launch {
                    val savedLabel = withContext(Dispatchers.IO) {
                      saveWorkspaceImageToGallery(context, path, msg.imageMime)
                    }
                    savedLabel.onSuccess { dest -> showToast("Saved to $dest") }
                      .onFailure { showToast("Could not save image") }
                  }
                }
              },
              onAddToNote = {
                viewModel.savePcWorkspaceMessageAsNote(msg.id)
                showToast("Added to Veil Notes")
              },
              onDelete = {
                viewModel.deletePcWorkspaceMessage(msg.id)
                showToast("Removed from stream")
              }
            )
          }
        }
      }

      // Composer Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(colors.surface)
          .border(1.dp, cardBorder)
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .tactilePress(scaleDown = 0.92f, hapticOnClick = true, role = Role.Button) {
              if (!wsState.isRunning) {
                showToast("Start PC Workspace first")
              } else {
                photoPicker.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              }
            }
            .semantics { contentDescription = "Send image up to 8 MB" }
            .testTag("pc_ws_pick_image"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.ImageOutline(tint = if (wsState.isRunning) colors.accent else colors.muted, size = 20.dp)
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 44.dp, max = 120.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 11.dp),
          contentAlignment = Alignment.CenterStart
        ) {
          if (draftText.isEmpty()) {
            Text(
              text = "Send prompt or text to PC...",
              style = VeilTextStyles.cardBody.copy(fontSize = 14.sp),
              color = colors.muted
            )
          }
          BasicTextField(
            value = draftText,
            onValueChange = { draftText = it },
            textStyle = VeilTextStyles.cardBody.copy(fontSize = 14.sp, color = colors.text),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("pc_ws_text_input")
          )
        }

        val canSend = wsState.isRunning && draftText.isNotBlank()
        Box(
          modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (canSend) colors.accent else colors.bg)
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
              if (canSend) {
                viewModel.sendPcWorkspaceText(draftText)
                draftText = ""
              }
            }
            .padding(horizontal = 16.dp)
            .testTag("pc_ws_send_button"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Send",
            style = VeilTextStyles.cardTitle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
            color = if (canSend) colors.onAccent else colors.muted
          )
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
        .padding(bottom = 80.dp)
    )
  }
}

@Composable
private fun WorkspaceBubbleCard(
  message: WorkspaceStreamMessage,
  cardBorder: Color,
  onCopy: () -> Unit,
  onSaveImage: () -> Unit,
  onAddToNote: () -> Unit,
  onDelete: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  var menuExpanded by remember { mutableStateOf(false) }
  val isFromPc = message.sender.equals("PC", ignoreCase = true)
  val shape = RoundedCornerShape(18.dp)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .widthIn(max = 600.dp)
      .clip(shape)
      .background(colors.surface)
      .border(
        width = 1.dp,
        color = if (isFromPc) colors.accent.copy(alpha = 0.42f) else cardBorder,
        shape = shape
      )
      .padding(14.dp)
      .testTag("pc_ws_msg_${message.id}"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isFromPc) colors.accentContainer else colors.bg)
            .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
          Text(
            text = message.sender,
            style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = if (isFromPc) colors.onAccentContainer else colors.text
          )
        }
        Text(
          text = formatVersionTimestamp(message.timestamp),
          style = VeilTextStyles.meta.copy(fontSize = 11.sp),
          color = colors.muted
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Row(
          modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(colors.accentContainer)
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button, onClick = onCopy)
            .padding(horizontal = 9.dp)
            .testTag("pc_ws_copy_${message.id}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          VeilIcons.CopyOutline(tint = colors.onAccentContainer, size = 13.dp)
          Text(
            text = "Copy",
            style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccentContainer
          )
        }

        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button, onClick = onDelete)
            .semantics { contentDescription = "Delete message" }
            .testTag("pc_ws_delete_${message.id}"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Trash(tint = Color(0xFFEF4444).copy(alpha = 0.85f), size = 18.dp)
        }

        Box {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button) {
                menuExpanded = true
              }
              .semantics { contentDescription = "Message options" }
              .testTag("pc_ws_more_${message.id}"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.MoreVert(tint = colors.muted, size = 18.dp)
          }

          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = colors.surface
          ) {
            DropdownMenuItem(
              text = { Text("Add to Note", color = colors.text) },
              onClick = {
                menuExpanded = false
                onAddToNote()
              }
            )
            DropdownMenuItem(
              text = { Text("Delete", color = Color(0xFFEF4444)) },
              onClick = {
                menuExpanded = false
                onDelete()
              }
            )
          }
        }
      }
    }

    if (message.imageFilePath != null) {
      AsyncImage(
        model = ImageRequest.Builder(context)
          .data(File(message.imageFilePath))
          .crossfade(true)
          .build(),
        contentDescription = "Shared workspace image",
        contentScale = ContentScale.FillWidth,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 280.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.bg)
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        val kb = (message.imageSizeBytes / 1024L).coerceAtLeast(1L)
        Text(
          text = if (kb >= 1024L) {
            String.format(Locale.US, "%.1f MB", kb / 1024f)
          } else {
            "$kb KB"
          },
          style = VeilTextStyles.meta.copy(fontSize = 11.sp),
          color = colors.muted
        )
        Row(
          modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.bg)
            .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button, onClick = onSaveImage)
            .padding(horizontal = 11.dp)
            .semantics { contentDescription = "Save image to gallery or downloads" }
            .testTag("pc_ws_save_${message.id}"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          VeilIcons.DownloadOutline(tint = colors.accent, size = 14.dp)
          Text(
            text = "Save / Download",
            style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text
          )
        }
      }
    } else {
      Text(
        text = message.text,
        style = VeilTextStyles.cardBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
        color = colors.text
      )
    }
  }
}

private fun saveWorkspaceImageToGallery(
  context: Context,
  filePath: String,
  imageMime: String?
): Result<String> = runCatching {
  val srcFile = File(filePath)
  require(srcFile.exists()) { "Image file no longer available" }
  val mime = when (imageMime?.lowercase(Locale.ROOT)) {
    "image/png" -> "image/png"
    "image/webp" -> "image/webp"
    "image/gif" -> "image/gif"
    else -> "image/jpeg"
  }
  val ext = when (mime) {
    "image/png" -> "png"
    "image/webp" -> "webp"
    "image/gif" -> "gif"
    else -> "jpg"
  }
  val displayName = "Veil_WS_${System.currentTimeMillis()}.$ext"

  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
      put(MediaStore.Images.Media.MIME_TYPE, mime)
      put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Veil")
      put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
      ?: error("Could not create MediaStore entry")
    try {
      resolver.openOutputStream(uri)?.use { out ->
        FileInputStream(srcFile).use { input ->
          input.copyTo(out)
        }
      } ?: error("Could not open MediaStore stream")
      val doneValues = ContentValues().apply {
        put(MediaStore.Images.Media.IS_PENDING, 0)
      }
      resolver.update(uri, doneValues, null, null)
    } catch (t: Throwable) {
      runCatching { resolver.delete(uri, null, null) }
      throw t
    }
    "Gallery (Pictures/Veil)"
  } else {
    val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    dir.mkdirs()
    val destFile = File(dir, displayName)
    srcFile.copyTo(destFile, overwrite = true)
    "Downloads"
  }
}
