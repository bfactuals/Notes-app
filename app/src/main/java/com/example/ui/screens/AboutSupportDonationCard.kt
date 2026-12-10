package com.example.ui.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.NoteImageHelper
import com.example.data.RemoteConfig
import com.example.data.RemoteConfigValidator
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
fun AboutSupportCreatorDonationCard(
  remoteConfig: RemoteConfig,
  qrReachableMap: Map<String, Boolean>,
  context: Context,
  haptic: HapticFeedback,
  scope: CoroutineScope,
  snackbarHostState: SnackbarHostState,
  onOpenUrl: (String) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val support = remoteConfig.support
  val qrUrl = support.qrImageUrl
  var qrImageLoadFailed by remember(qrUrl) { mutableStateOf(false) }
  val supportShape = RoundedCornerShape(20.dp)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(3.dp, supportShape, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(supportShape)
      .background(colors.surface)
      .border(1.dp, colors.accent.copy(alpha = 0.25f), supportShape)
      .padding(18.dp)
      .testTag("support_me_section"),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.accentContainer),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.HeartOutline(tint = colors.onAccentContainer, size = 21.dp)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = support.title,
          style = VeilTextStyles.cardTitle.copy(fontSize = 16.5.sp, fontWeight = FontWeight.SemiBold),
          color = colors.text
        )
        if (support.description.isNotBlank()) {
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = support.description,
            style = VeilTextStyles.meta.copy(fontSize = 13.sp, lineHeight = 18.sp),
            color = colors.muted
          )
        }
      }
    }

    val isQrReachable = qrUrl.isNotEmpty() && qrReachableMap[qrUrl] == true
    if (support.upiEnabled && isQrReachable && !qrImageLoadFailed) {
      Box(
        modifier = Modifier
          .align(Alignment.CenterHorizontally)
          .size(200.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(Color.White)
          .border(1.dp, colors.accentSoft, RoundedCornerShape(16.dp))
          .padding(10.dp)
          .testTag("support_upi_qr_image"),
        contentAlignment = Alignment.Center
      ) {
        AsyncImage(
          model = ImageRequest.Builder(context)
            .data(qrUrl)
            .diskCachePolicy(CachePolicy.ENABLED)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build(),
          contentDescription = "UPI QR code",
          contentScale = ContentScale.Fit,
          onError = { qrImageLoadFailed = true },
          modifier = Modifier.fillMaxSize()
        )
      }
    }

    if (support.upiEnabled && RemoteConfigValidator.isValidUpiId(support.upiId)) {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg.copy(alpha = 0.85f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "UPI ID",
              style = VeilTextStyles.labelChip,
              color = colors.muted
            )
            Text(
              text = support.upiId,
              style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp),
              color = colors.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          IconButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              NoteImageHelper.copyTextToClipboard(context, "UPI ID", support.upiId)
              scope.launch { snackbarHostState.showSnackbar("UPI ID copied") }
            },
            modifier = Modifier
              .size(44.dp)
              .semantics { contentDescription = "Copy UPI ID" }
              .testTag("copy_upi_id_button")
          ) {
            VeilIcons.CopyOutline(tint = colors.accent, size = 19.dp)
          }
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.accent)
            .tactilePress(scaleDown = 0.97f, hapticOnClick = true, role = Role.Button) {
              val upiUri = RemoteConfigValidator.buildUpiPaymentUri(
                upiId = support.upiId,
                payeeName = remoteConfig.about.creatorName
              )
              val launched = upiUri != null && runCatching {
                val upiIntent = Intent(Intent.ACTION_VIEW, upiUri)
                context.startActivity(Intent.createChooser(upiIntent, "Pay with UPI"))
                true
              }.getOrDefault(false)
              if (!launched) {
                NoteImageHelper.copyTextToClipboard(context, "UPI ID", support.upiId)
                scope.launch { snackbarHostState.showSnackbar("No UPI app found — UPI ID copied") }
              }
            }
            .padding(vertical = 13.dp)
            .testTag("pay_via_upi_button"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Pay via UPI App",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccent
          )
        }
      }
    }

    if (support.paymentLinkEnabled && RemoteConfigValidator.isValidHttpsUrl(support.paymentUrl)) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(colors.accentContainer)
          .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
          .tactilePress(scaleDown = 0.97f, hapticOnClick = true, role = Role.Button) {
            onOpenUrl(support.paymentUrl)
          }
          .padding(vertical = 12.dp, horizontal = 16.dp)
          .testTag("support_payment_link_button"),
        contentAlignment = Alignment.Center
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = "Support via Payment Link",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccentContainer
          )
          VeilIcons.ExternalLinkOutline(tint = colors.onAccentContainer, size = 15.dp)
        }
      }
    }

    if (support.showCustomMessage && support.customMessage.isNotBlank()) {
      Text(
        text = support.customMessage,
        style = VeilTextStyles.meta.copy(fontSize = 13.sp, lineHeight = 18.sp),
        color = colors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(12.dp))
          .background(colors.bg.copy(alpha = 0.7f))
          .padding(horizontal = 12.dp, vertical = 10.dp)
      )
    }
  }
}

@Composable
fun AboutActionRow(
  title: String,
  subtitle: String,
  icon: @Composable () -> Unit,
  onClick: () -> Unit,
  tag: String
) {
  val colors = VeilThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 14.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    icon()
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = VeilTextStyles.cardTitle, color = colors.text)
      Spacer(modifier = Modifier.height(2.dp))
      Text(subtitle, style = VeilTextStyles.meta, color = colors.muted)
    }
    VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp)
  }
}
