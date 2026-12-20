package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LinkPlatform
import com.example.data.PinnedLinkConfig
import com.example.data.SmartLinkUtils
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
fun RemotePinnedLinkCard(
  link: PinnedLinkConfig,
  onOpenUrl: (String) -> Unit,
  onCardClick: (PinnedLinkConfig) -> Unit,
  onDismiss: ((String) -> Unit)? = null,
  compact: Boolean = false,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val platform = remember(link.url) { SmartLinkUtils.detectPlatform(link.url) }
  val platformTint = remember(platform, colors.isDark, colors.accent) {
    LinkPlatformIcons.accentColor(platform, colors.isDark, colors.accent)
  }
  val cardShape = RoundedCornerShape(if (compact) 16.dp else 18.dp)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(cardShape)
      .background(colors.surface)
      .border(1.dp, colors.accent.copy(alpha = 0.35f), cardShape)
      .clickable(role = Role.Button) { onCardClick(link) }
      .padding(horizontal = if (compact) 12.dp else 14.dp, vertical = if (compact) 11.dp else 13.dp)
      .testTag("remote_pinned_link_${link.resolvedId}"),
    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier
          .size(if (compact) 32.dp else 36.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(platformTint.copy(alpha = if (colors.isDark) 0.22f else 0.14f)),
        contentAlignment = Alignment.Center
      ) {
        LinkPlatformIcons.PlatformIcon(
          platform = platform,
          tint = platformTint,
          size = if (compact) 17.dp else 19.dp
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          if (link.badge.isNotBlank()) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(colors.accentContainer)
                .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
              Text(
                text = link.badge.uppercase(),
                style = VeilTextStyles.labelChip.copy(
                  fontSize = 9.5.sp,
                  lineHeight = 12.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.5.sp
                ),
                color = colors.onAccentContainer,
                maxLines = 1,
                softWrap = false
              )
            }
          }
          val domain = remember(link.url) {
            SmartLinkUtils.extractCleanDomain(link.url).ifBlank { platform.label }
          }
          Text(
            text = domain,
            style = VeilTextStyles.meta.copy(
              fontSize = 11.5.sp,
              lineHeight = 14.sp,
              fontWeight = FontWeight.Medium
            ),
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Text(
          text = link.title,
          style = VeilTextStyles.cardTitle.copy(
            fontSize = if (compact) 13.5.sp else 14.5.sp,
            fontWeight = FontWeight.SemiBold
          ),
          color = colors.text,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }

      if (link.allowDelete && onDismiss != null) {
        Box(
          modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(colors.bg.copy(alpha = 0.7f))
            .tactilePress(
              scaleDown = 0.9f,
              hapticOnClick = true,
              role = Role.Button
            ) {
              onDismiss(link.resolvedId)
            }
            .semantics { contentDescription = "Dismiss pinned link" }
            .testTag("dismiss_pinned_link_${link.resolvedId}"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Close(tint = colors.muted, size = 14.dp)
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      if (link.subtitle.isNotBlank()) {
        Text(
          text = link.subtitle,
          style = VeilTextStyles.meta.copy(
            fontSize = if (compact) 12.sp else 12.5.sp,
            lineHeight = 17.sp
          ),
          color = colors.muted,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
      } else {
        Spacer(modifier = Modifier.weight(1f))
      }

      Row(
        modifier = Modifier
          .height(if (compact) 34.dp else 36.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(colors.accent)
          .tactilePress(
            scaleDown = 0.95f,
            hapticOnClick = true,
            role = Role.Button
          ) {
            onOpenUrl(link.url)
          }
          .padding(horizontal = if (compact) 15.dp else 17.dp)
          .semantics { contentDescription = "Open ${link.title}" }
          .testTag("open_pinned_link_${link.resolvedId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
      ) {
        Text(
          text = "Open",
          style = VeilTextStyles.labelChip.copy(
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold
          ),
          color = colors.onAccent,
          maxLines = 1,
          softWrap = false
        )
        Spacer(modifier = Modifier.width(5.dp))
        VeilIcons.ExternalLinkOutline(tint = colors.onAccent, size = 13.5.dp)
      }
    }
  }
}
