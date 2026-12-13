package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.workspace.PcWorkspaceState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferHubSheet(
  workspaceState: PcWorkspaceState,
  pcWorkspaceEnabled: Boolean = true,
  qrScannerEnabled: Boolean = true,
  onToggleWorkspace: (Boolean) -> Unit,
  onOpenWorkspaceStream: () -> Unit,
  onOpenCameraScanner: () -> Unit = {},
  onPickQrFromGallery: () -> Unit = {},
  onImportVeilFile: () -> Unit,
  onShowToast: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val cardBorder = if (colors.isDark) colors.hiddenBorder.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(start = 20.dp, end = 20.dp, bottom = 22.dp)
        .testTag("transfer_hub_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.accentContainer),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.TransferArrows(tint = colors.onAccentContainer, size = 19.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (pcWorkspaceEnabled) "Transfer & PC Workspace" else "Transfer & Import",
            style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = colors.text
          )
          Text(
            text = if (pcWorkspaceEnabled) "Share with your PC or import .veil files" else "Import shared .veil note files",
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = colors.muted
          )
        }
      }

      // 1. PC Workspace Toggle Card
      if (pcWorkspaceEnabled) {
      val cardShape = RoundedCornerShape(20.dp)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(cardShape)
          .background(colors.bg)
          .border(
            width = 1.dp,
            color = if (workspaceState.isRunning) colors.accent.copy(alpha = 0.5f) else cardBorder,
            shape = cardShape
          )
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(
                if (workspaceState.isRunning) colors.accentContainer else colors.surface
              ),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.LaptopOutline(
              tint = if (workspaceState.isRunning) colors.onAccentContainer else colors.muted,
              size = 20.dp
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = "PC Workspace",
                style = VeilTextStyles.cardTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = colors.text
              )
              if (workspaceState.isRunning) {
                Box(
                  modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
                )
              }
            }
            Text(
              text = if (workspaceState.isRunning) {
                "Live · Hidden & locked notes stay private"
              } else {
                "Send text and photos between phone and PC"
              },
              style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
              color = colors.muted
            )
          }
          Switch(
            checked = workspaceState.isRunning,
            onCheckedChange = onToggleWorkspace,
            colors = SwitchDefaults.colors(
              checkedThumbColor = colors.onAccent,
              checkedTrackColor = colors.accent,
              uncheckedThumbColor = colors.muted,
              uncheckedTrackColor = colors.surface
            ),
            modifier = Modifier.testTag("transfer_pc_ws_switch")
          )
        }

        if (workspaceState.errorMessage != null) {
          Text(
            text = workspaceState.errorMessage,
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = Color(0xFFEF4444)
          )
        }

        AnimatedVisibility(visible = workspaceState.isRunning) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surface)
                .border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                  text = workspaceState.serverUrl,
                  style = VeilTextStyles.cardBody.copy(
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium
                  ),
                  color = colors.text,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.testTag("transfer_pc_ws_url")
                )
                Text(
                  text = "Password: ${workspaceState.sessionPassword}",
                  style = VeilTextStyles.cardTitle.copy(
                    fontSize = 13.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                  ),
                  color = colors.accent,
                  modifier = Modifier.testTag("transfer_pc_ws_password")
                )
              }
              Row(
                modifier = Modifier
                  .height(34.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(colors.accentContainer)
                  .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Session Password", workspaceState.sessionPassword))
                    onShowToast("Password copied")
                  }
                  .padding(horizontal = 10.dp)
                  .testTag("transfer_copy_password_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                VeilIcons.CopyOutline(tint = colors.onAccentContainer, size = 14.dp)
                Text(
                  text = "Copy",
                  style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.onAccentContainer
                )
              }
            }

            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.accent)
                .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                  onDismiss()
                  onOpenWorkspaceStream()
                }
                .testTag("transfer_open_stream_button"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "Open Workspace Stream →",
                style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onAccent
              )
            }
          }
        }
      }
      }

      // 2. Offline QR Scanner (Camera or Gallery)
      if (qrScannerEnabled) {
        val scannerShape = RoundedCornerShape(18.dp)
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(scannerShape)
            .background(colors.bg)
            .border(1.dp, cardBorder, scannerShape)
            .padding(14.dp)
            .testTag("transfer_qr_scanner_card"),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(colors.accentContainer),
              contentAlignment = Alignment.Center
            ) {
              VeilIcons.QrCodeOutline(tint = colors.onAccentContainer, size = 20.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Scanner",
                style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.text
              )
              Text(
                text = "Scan a Veil QR note via Camera or Gallery",
                style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
                color = colors.muted
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            ScannerModePill(
              label = "Camera",
              isPrimary = true,
              testTag = "transfer_scanner_camera_button",
              icon = { tint -> VeilIcons.CameraOutline(tint = tint, size = 16.dp) },
              modifier = Modifier.weight(1f),
              onClick = {
                onDismiss()
                onOpenCameraScanner()
              }
            )
            ScannerModePill(
              label = "Gallery",
              isPrimary = false,
              testTag = "transfer_scanner_gallery_button",
              icon = { tint -> VeilIcons.ImageOutline(tint = tint, size = 16.dp) },
              modifier = Modifier.weight(1f),
              onClick = {
                onDismiss()
                onPickQrFromGallery()
              }
            )
          }
        }
      }

      // 3. Import .veil File Row
      TransferActionRow(
        title = "Import .veil File",
        subtitle = "Open a shared .veil note file",
        cardBorder = cardBorder,
        testTag = "transfer_import_veil_row",
        icon = { tint -> VeilIcons.ImportOutline(tint = tint, size = 20.dp) },
        onClick = {
          onDismiss()
          onImportVeilFile()
        }
      )

      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}

@Composable
private fun ScannerModePill(
  label: String,
  isPrimary: Boolean,
  testTag: String,
  icon: @Composable (Color) -> Unit,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val tint = if (isPrimary) colors.onAccent else colors.text
  val bg = if (isPrimary) colors.accent else colors.surface
  val borderColor = if (isPrimary) colors.accent else colors.hiddenBorder.copy(alpha = if (colors.isDark) 0.3f else 0.16f)
  Row(
    modifier = modifier
      .height(44.dp)
      .clip(RoundedCornerShape(13.dp))
      .background(bg)
      .border(1.dp, borderColor, RoundedCornerShape(13.dp))
      .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button, onClick = onClick)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)
  ) {
    icon(tint)
    Text(
      text = label,
      style = VeilTextStyles.cardTitle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
      color = tint
    )
  }
}

@Composable
private fun TransferActionRow(
  title: String,
  subtitle: String,
  cardBorder: Color,
  testTag: String,
  icon: @Composable (Color) -> Unit,
  onClick: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(18.dp)
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(colors.bg)
      .border(1.dp, cardBorder, shape)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 13.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Box(
      modifier = Modifier
        .size(38.dp)
        .clip(RoundedCornerShape(11.dp))
        .background(colors.accentContainer),
      contentAlignment = Alignment.Center
    ) {
      icon(colors.onAccentContainer)
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )
      Text(
        text = subtitle,
        style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
        color = colors.muted
      )
    }
    VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp)
  }
}
