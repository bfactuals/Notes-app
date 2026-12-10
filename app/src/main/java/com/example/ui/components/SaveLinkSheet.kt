package com.example.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LinkPlatform
import com.example.data.SmartLinkUtils
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Clean "Save Link" bottom sheet opened directly by the Home "+" FAB when viewing Links.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaveLinkSheet(
  hasStealthVaultPassword: Boolean,
  intentTags: List<String>,
  onDismiss: () -> Unit,
  onSaveLink: (rawUrl: String, reason: String, intentTag: String, saveToVault: Boolean) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val urlFocusRequester = remember { FocusRequester() }

  var urlInput by remember { mutableStateOf("") }
  var reasonInput by remember { mutableStateOf("") }
  var selectedIntent by remember { mutableStateOf("") }
  var saveToVault by remember { mutableStateOf(false) }
  var urlError by remember { mutableStateOf<String?>(null) }

  val clipboardPreview = remember {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
    SmartLinkUtils.extractFirstUrl(clipText)
  }

  val detectedPreview = remember(urlInput) {
    SmartLinkUtils.buildSavedLink(urlInput)
  }
  val previewPlatform = remember(detectedPreview) {
    detectedPreview?.first?.platformId?.let { LinkPlatform.fromId(it) } ?: LinkPlatform.WEB
  }
  val previewAccent = LinkPlatformIcons.accentColor(previewPlatform, colors.isDark, colors.accent)

  LaunchedEffect(Unit) {
    runCatching { urlFocusRequester.requestFocus() }
  }

  fun attemptSave() {
    val candidate = urlInput.trim()
    val extracted = SmartLinkUtils.extractFirstUrl(candidate)
    if (extracted == null) {
      urlError = "Enter a valid link (e.g., https://example.com)"
      return
    }
    onSaveLink(extracted, reasonInput.trim(), selectedIntent.trim(), saveToVault)
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.42f))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onDismiss
      ),
    contentAlignment = Alignment.BottomCenter
  ) {
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.08f)

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 560.dp)
        .shadow(20.dp, sheetShape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
        .clip(sheetShape)
        .background(colors.surface)
        .border(1.dp, borderColor, sheetShape)
        .pointerInput(Unit) {}
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 14.dp)
        .testTag("save_link_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Box(
        modifier = Modifier
          .align(Alignment.CenterHorizontally)
          .width(38.dp)
          .height(4.dp)
          .clip(CircleShape)
          .background(colors.muted.copy(alpha = 0.3f))
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(previewAccent.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center
        ) {
          LinkPlatformIcons.PlatformIcon(
            platform = previewPlatform,
            tint = previewAccent,
            size = 20.dp
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Save Link",
            style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = colors.text
          )
          Text(
            text = if (detectedPreview != null) {
              val suffix = if (detectedPreview.second) " · Tracking stripped" else ""
              "${previewPlatform.label} · ${detectedPreview.first.domain}$suffix"
            } else {
              "Clean URL & organize with one tap"
            },
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button, onClick = onDismiss)
            .testTag("save_link_close_button"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Close(tint = colors.muted, size = 18.dp)
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(
              width = 1.dp,
              color = if (urlError != null) colors.doodlePink else colors.accent.copy(alpha = 0.28f),
              shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(modifier = Modifier.weight(1f)) {
            if (urlInput.isEmpty()) {
              Text(
                text = "https://...",
                style = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp, fontFamily = FontFamily.Monospace),
                color = colors.muted
              )
            }
            BasicTextField(
              value = urlInput,
              onValueChange = {
                urlInput = it
                urlError = null
              },
              singleLine = true,
              textStyle = VeilTextStyles.cardBody.copy(
                fontSize = 13.5.sp,
                fontFamily = FontFamily.Monospace,
                color = colors.text
              ),
              cursorBrush = SolidColor(colors.accent),
              keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Next
              ),
              modifier = Modifier
                .fillMaxWidth()
                .focusRequester(urlFocusRequester)
                .testTag("save_link_url_input")
            )
          }

          if (clipboardPreview != null && urlInput.isBlank()) {
            Box(
              modifier = Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(colors.accentContainer)
                .tactilePress(scaleDown = 0.92f, hapticOnClick = true, role = Role.Button) {
                  urlInput = clipboardPreview
                  urlError = null
                }
                .padding(horizontal = 10.dp)
                .testTag("save_link_paste_chip"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "Paste",
                style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onAccentContainer
              )
            }
          }
        }
        if (urlError != null) {
          Text(
            text = urlError.orEmpty(),
            style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
            color = colors.doodlePink,
            modifier = Modifier.padding(start = 4.dp)
          )
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.bg)
          .border(1.dp, colors.hiddenBorder.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
          .padding(horizontal = 14.dp, vertical = 11.dp)
      ) {
        if (reasonInput.isEmpty()) {
          Text(
            text = "Why I saved this (optional)...",
            style = VeilTextStyles.cardBody,
            color = colors.muted
          )
        }
        BasicTextField(
          value = reasonInput,
          onValueChange = { if (it.length <= 160) reasonInput = it.replace("\n", " ") },
          singleLine = true,
          textStyle = VeilTextStyles.cardBody.copy(color = colors.text),
          cursorBrush = SolidColor(colors.accent),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { attemptSave() }),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("save_link_reason_input")
        )
      }

      if (intentTags.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
          Text(
            text = "QUICK INTENT",
            style = VeilTextStyles.sectionLabel.copy(fontSize = 10.5.sp),
            color = colors.muted
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            intentTags.forEach { tag ->
              val selected = selectedIntent == tag
              val chipShape = RoundedCornerShape(14.dp)
              Box(
                modifier = Modifier
                  .height(34.dp)
                  .clip(chipShape)
                  .background(if (selected) colors.accentContainer else colors.bg)
                  .border(
                    width = 1.dp,
                    color = if (selected) colors.accent else colors.hiddenBorder.copy(alpha = 0.3f),
                    shape = chipShape
                  )
                  .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                    selectedIntent = if (selected) "" else tag
                  }
                  .padding(horizontal = 13.dp)
                  .testTag("save_link_intent_${tag.lowercase()}"),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = tag,
                  style = VeilTextStyles.labelChip.copy(
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                  ),
                  color = if (selected) colors.onAccentContainer else colors.text
                )
              }
            }
          }
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.bg)
          .clickable(role = Role.Switch) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            saveToVault = !saveToVault
          }
          .padding(horizontal = 12.dp, vertical = 8.dp)
          .testTag("save_link_vault_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (saveToVault) colors.accentContainer else colors.surface),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.LockOutline(
            tint = if (saveToVault) colors.onAccentContainer else colors.muted,
            size = 18.dp
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Direct to Stealth Vault",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp),
            color = colors.text
          )
          Text(
            text = if (hasStealthVaultPassword) {
              "Hidden from Home feed immediately"
            } else {
              "Set your secret code in Settings to reveal"
            },
            style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
            color = colors.muted
          )
        }
        Switch(
          checked = saveToVault,
          onCheckedChange = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            saveToVault = it
          },
          colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onAccent,
            checkedTrackColor = colors.accent,
            uncheckedThumbColor = colors.muted,
            uncheckedTrackColor = colors.surface
          ),
          modifier = Modifier.testTag("save_link_vault_switch")
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(colors.accent)
          .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
            attemptSave()
          }
          .testTag("save_link_confirm_button"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = if (saveToVault) "Save to Stealth Vault" else "Save Link",
          style = VeilTextStyles.cardTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
          color = colors.onAccent
        )
      }
    }
  }
}
