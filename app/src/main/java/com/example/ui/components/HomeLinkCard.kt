package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LinkPlatform
import com.example.data.LinkPlatformFilter
import com.example.data.NoteEntity
import com.example.data.SavedLinkData
import com.example.data.SmartLinkUtils
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilThemeTokens

@Composable
fun LinkPlatformFilterRow(
  selectedPlatform: LinkPlatformFilter,
  onSelectPlatform: (LinkPlatformFilter) -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val uniqueFilters = remember {
    LinkPlatformFilter.entries.distinctBy { it.label.trim().lowercase() }
  }
  LazyRow(
    modifier = modifier
      .fillMaxWidth()
      .testTag("link_platform_filter_row"),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    items(uniqueFilters, key = { it.id }) { filter ->
      val active = selectedPlatform == filter
      val chipShape = RoundedCornerShape(14.dp)
      Box(
        modifier = Modifier
          .height(30.dp)
          .clip(chipShape)
          .background(if (active) colors.accentContainer else colors.surface.copy(alpha = 0.72f))
          .border(
            width = 1.dp,
            color = if (active) colors.accent.copy(alpha = 0.5f) else colors.hiddenBorder.copy(alpha = 0.3f),
            shape = chipShape
          )
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true) {
            onSelectPlatform(filter)
          }
          .padding(horizontal = 11.dp)
          .testTag("link_platform_chip_${filter.id}"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = filter.label,
          style = VeilThemeTokens.labelChipStyle.copy(
            fontSize = 11.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
          ),
          color = if (active) colors.onAccentContainer else colors.muted
        )
      }
    }
  }
}

fun resolveSavedLinkForCard(
  note: NoteEntity,
  explicitSavedLink: SavedLinkData?,
  @Suppress("UNUSED_PARAMETER") smartLinkSaverEnabled: Boolean
): SavedLinkData? {
  if (!note.isLinkCard && explicitSavedLink == null) return null
  val resolvedUrl = note.cleanUrl.ifBlank { explicitSavedLink?.cleanUrl.orEmpty() }
  if (resolvedUrl.isBlank()) return explicitSavedLink
  val resolvedPlatform = note.sourcePlatform.ifBlank {
    explicitSavedLink?.platformId?.takeIf { it.isNotBlank() }
      ?: SmartLinkUtils.detectPlatform(resolvedUrl).id
  }
  val resolvedDomain = SmartLinkUtils.extractCleanDomain(resolvedUrl)
    .ifBlank { explicitSavedLink?.domain.orEmpty() }
    .ifBlank { LinkPlatform.fromId(resolvedPlatform).label }
  val resolvedReason = note.reasonNote.ifBlank { explicitSavedLink?.reason.orEmpty() }
  val resolvedIntent = note.intentTag.ifBlank { explicitSavedLink?.intentTag.orEmpty() }
  return SavedLinkData(
    cleanUrl = resolvedUrl,
    domain = resolvedDomain,
    platformId = resolvedPlatform,
    reason = resolvedReason,
    intentTag = resolvedIntent
  )
}

private fun resolveLinkTypeBadge(savedLink: SavedLinkData): String {
  val explicitIntent = savedLink.intentTag.trim()
  if (explicitIntent.isNotEmpty()) return explicitIntent.uppercase()
  val urlLower = savedLink.cleanUrl.lowercase()
  return when {
    urlLower.contains("/reel/") || urlLower.contains("/reels/") -> "REEL"
    urlLower.contains("/p/") && (urlLower.contains("instagram.com") || savedLink.platformId == LinkPlatform.INSTAGRAM.id) -> "POST"
    urlLower.contains("/shorts/") -> "SHORT"
    urlLower.contains("youtube.com/watch") || urlLower.contains("youtu.be/") -> "VIDEO"
    urlLower.contains("drive.google.com") || urlLower.contains("docs.google.com") -> "DOC"
    urlLower.contains("github.com") -> "REPO"
    else -> ""
  }
}

@Composable
fun HomeLinkCardContent(
  note: NoteEntity,
  savedLink: SavedLinkData,
  isHiddenStyle: Boolean,
  isListView: Boolean = false,
  showNotePills: Boolean = true,
  reminderLabel: String,
  reminderPast: Boolean,
  onOpenLink: ((String) -> Unit)?,
  onCopyLink: ((String) -> Unit)?
) {
  val colors = VeilThemeTokens.colors
  val activeFontFamily = LocalVeilFontFamily.current
  val scale = VeilThemeTokens.typographyPrefs.scale
  val haptic = LocalHapticFeedback.current
  val platform = remember(savedLink.platformId) { LinkPlatform.fromId(savedLink.platformId) }
  val platformTint = remember(platform, colors.isDark, colors.accent) {
    LinkPlatformIcons.accentColor(platform, colors.isDark, colors.accent)
  }

  val reasonClean = savedLink.reason.trim()
  val customTitle = note.title.trim().takeIf {
    it.isNotEmpty() &&
      !it.startsWith("http", ignoreCase = true) &&
      !it.equals(reasonClean, ignoreCase = true)
  }
  val cardTitle = customTitle ?: reasonClean.ifBlank { savedLink.domain.ifBlank { platform.label } }
  val cleanDomain = remember(savedLink.cleanUrl, savedLink.domain, platform) {
    savedLink.domain.trim()
      .ifBlank { SmartLinkUtils.extractCleanDomain(savedLink.cleanUrl) }
      .ifBlank { platform.label }
  }
  val domainPreview = remember(savedLink.cleanUrl, cleanDomain) {
    SmartLinkUtils.formatCompactLinkPreview(savedLink.cleanUrl, cleanDomain)
  }
  val badgeLabel = remember(savedLink.intentTag, savedLink.cleanUrl, savedLink.platformId) {
    resolveLinkTypeBadge(savedLink)
  }

  if (isListView) {
    val subtitleLine = remember(domainPreview, reasonClean, cardTitle) {
      if (reasonClean.isNotBlank() && !reasonClean.equals(cardTitle, ignoreCase = true)) {
        "$domainPreview · $reasonClean"
      } else {
        domainPreview
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
      // Left: crisp brand vector icon
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(RoundedCornerShape(11.dp))
          .background(platformTint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
      ) {
        LinkPlatformIcons.PlatformIcon(
          platform = platform,
          tint = platformTint,
          size = 20.dp
        )
      }

      // Middle: bold title + optional badge + single-line domain/reason
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(3.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = cardTitle,
            fontFamily = activeFontFamily,
            style = VeilThemeTokens.cardTitleStyle.copy(
              fontFamily = activeFontFamily,
              lineHeight = (19.5f * scale).sp
            ),
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
          )
          if (showNotePills && badgeLabel.isNotBlank()) {
            LinkTypeBadgeChip(
              label = badgeLabel,
              isHiddenStyle = isHiddenStyle
            )
          }
        }
        Text(
          text = subtitleLine,
          fontFamily = activeFontFamily,
          style = VeilThemeTokens.metaStyle.copy(
            fontFamily = activeFontFamily,
            fontSize = 12.sp,
            lineHeight = (16f * scale).sp,
            fontWeight = FontWeight.Normal
          ),
          color = colors.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (showNotePills && reminderLabel.isNotEmpty()) {
          LinkReminderInlinePill(
            reminderLabel = reminderLabel,
            reminderPast = reminderPast,
            isHiddenStyle = isHiddenStyle
          )
        }
      }

      // Right: filled accent Open pill + Copy icon button side-by-side
      if (onOpenLink != null || onCopyLink != null) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          if (onOpenLink != null) {
            LinkOpenAccentPill(
              isHiddenStyle = isHiddenStyle,
              testTag = "link_open_${note.id}",
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenLink(savedLink.cleanUrl)
              }
            )
          }
          if (onCopyLink != null) {
            LinkCopyIconButton(
              isHiddenStyle = isHiddenStyle,
              testTag = "link_copy_${note.id}",
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCopyLink(savedLink.cleanUrl)
              }
            )
          }
        }
      }
    }
    return
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    // Brand Vector Icon + clean domain + Intent/Type Badge (single clean header row)
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
      Box(
        modifier = Modifier
          .size(28.dp)
          .clip(RoundedCornerShape(8.dp))
          .background(platformTint.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
      ) {
        LinkPlatformIcons.PlatformIcon(
          platform = platform,
          tint = platformTint,
          size = 16.dp
        )
      }
      Text(
        text = cleanDomain,
        fontFamily = activeFontFamily,
        style = VeilThemeTokens.metaStyle.copy(
          fontFamily = activeFontFamily,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.Medium
        ),
        color = colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false)
      )
      if (showNotePills && badgeLabel.isNotBlank()) {
        LinkTypeBadgeChip(
          label = badgeLabel,
          isHiddenStyle = isHiddenStyle
        )
      }
    }

    Spacer(modifier = Modifier.height(8.dp))

    // Clean bold title (never clipped on 2-column cards)
    Text(
      text = cardTitle,
      fontFamily = activeFontFamily,
      style = VeilThemeTokens.cardTitleStyle.copy(
        fontFamily = activeFontFamily,
        lineHeight = (21.5f * scale).sp
      ),
      color = colors.text,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis
    )

    // Show compact path preview below title only when it adds path detail beyond cleanDomain/title
    if (!domainPreview.equals(cleanDomain, ignoreCase = true) &&
      !domainPreview.equals(cardTitle, ignoreCase = true)
    ) {
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = domainPreview,
        fontFamily = activeFontFamily,
        style = VeilThemeTokens.metaStyle.copy(
          fontFamily = activeFontFamily,
          fontSize = 12.sp,
          lineHeight = (16.5f * scale).sp,
          fontWeight = FontWeight.Normal
        ),
        color = colors.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    // Saved reason ("WHY I SAVED THIS") below the domain preview (avoid repeating if already title)
    if (reasonClean.isNotBlank() && !reasonClean.equals(cardTitle, ignoreCase = true)) {
      Spacer(modifier = Modifier.height(5.dp))
      Text(
        text = reasonClean,
        fontFamily = activeFontFamily,
        style = VeilThemeTokens.cardBodyStyle.copy(
          fontFamily = activeFontFamily,
          fontSize = 13.sp,
          lineHeight = (18.5f * scale).sp,
          fontWeight = FontWeight.Normal
        ),
        color = colors.text.copy(alpha = 0.9f),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }

    if (showNotePills && reminderLabel.isNotEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      LinkReminderInlinePill(
        reminderLabel = reminderLabel,
        reminderPast = reminderPast,
        isHiddenStyle = isHiddenStyle
      )
    }

    if (onOpenLink != null || onCopyLink != null) {
      Spacer(modifier = Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (onOpenLink != null) {
          LinkOpenAccentPill(
            isHiddenStyle = isHiddenStyle,
            testTag = "link_open_${note.id}",
            modifier = Modifier.weight(1f),
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onOpenLink(savedLink.cleanUrl)
            }
          )
        }
        if (onCopyLink != null) {
          LinkCopyIconButton(
            isHiddenStyle = isHiddenStyle,
            testTag = "link_copy_${note.id}",
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onCopyLink(savedLink.cleanUrl)
            }
          )
        }
      }
    }
  }
}

@Composable
private fun LinkTypeBadgeChip(
  label: String,
  isHiddenStyle: Boolean
) {
  val colors = VeilThemeTokens.colors
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(7.dp))
      .background(if (isHiddenStyle) colors.surface else colors.accentContainer)
      .padding(horizontal = 7.dp, vertical = 2.5.dp)
  ) {
    Text(
      text = label,
      style = VeilThemeTokens.labelChipStyle.copy(
        fontSize = 10.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp
      ),
      color = if (isHiddenStyle) colors.accent else colors.onAccentContainer,
      maxLines = 1,
      softWrap = false
    )
  }
}

@Composable
private fun LinkReminderInlinePill(
  reminderLabel: String,
  reminderPast: Boolean,
  isHiddenStyle: Boolean
) {
  val colors = VeilThemeTokens.colors
  val chipTint = when {
    reminderPast -> colors.muted
    isHiddenStyle -> colors.accent
    else -> colors.onAccentContainer
  }
  val chipBg = when {
    reminderPast -> colors.bg.copy(alpha = 0.55f)
    isHiddenStyle -> colors.surface
    else -> colors.accentContainer
  }
  Row(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(chipBg)
      .padding(horizontal = 8.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    VeilIcons.Bell(tint = chipTint, size = 12.dp)
    Text(
      text = if (reminderPast) "Past · $reminderLabel" else reminderLabel,
      style = VeilThemeTokens.labelChipStyle.copy(
        lineHeight = 15.sp,
        textDecoration = if (reminderPast) TextDecoration.LineThrough else TextDecoration.None
      ),
      color = chipTint,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun LinkOpenAccentPill(
  isHiddenStyle: Boolean,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val bg = if (isHiddenStyle) colors.surface else colors.accent
  val tint = if (isHiddenStyle) colors.accent else colors.onAccent
  LinkGesturePillSurface(
    bg = bg,
    borderColor = colors.accent.copy(alpha = 0.35f),
    contentDescription = "Open link",
    testTag = testTag,
    modifier = modifier.height(34.dp),
    onClick = onClick
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 15.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Text(
        text = "Open",
        style = VeilThemeTokens.labelChipStyle.copy(
          fontSize = 12.sp,
          lineHeight = 14.sp,
          fontWeight = FontWeight.Bold
        ),
        color = tint,
        maxLines = 1,
        softWrap = false
      )
      VeilIcons.ExternalLinkOutline(tint = tint, size = 13.dp)
    }
  }
}

@Composable
private fun LinkCopyIconButton(
  isHiddenStyle: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val bg = if (isHiddenStyle) colors.surface.copy(alpha = 0.78f) else colors.bg.copy(alpha = 0.85f)
  LinkGesturePillSurface(
    bg = bg,
    borderColor = colors.hiddenBorder.copy(alpha = 0.28f),
    contentDescription = "Copy link",
    testTag = testTag,
    modifier = Modifier.size(32.dp),
    onClick = onClick
  ) {
    VeilIcons.CopyOutline(tint = colors.text, size = 14.dp)
  }
}

@Composable
private fun LinkGesturePillSurface(
  bg: androidx.compose.ui.graphics.Color,
  borderColor: androidx.compose.ui.graphics.Color,
  contentDescription: String,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
  content: @Composable () -> Unit
) {
  val reduceMotion = VeilThemeTokens.reduceMotion
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed && !reduceMotion) 0.92f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "link_pill_scale"
  )
  val pillShape = RoundedCornerShape(10.dp)
  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(pillShape)
      .background(bg)
      .border(width = 1.dp, color = borderColor, shape = pillShape)
      .indication(interactionSource, ripple())
      .pointerInput(onClick) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          down.consume()
          val press = PressInteraction.Press(down.position)
          interactionSource.tryEmit(press)
          var triggered = false
          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed || change.changedToUpIgnoreConsumed()) {
              change.consume()
              val dist = (change.position - down.position).getDistance()
              if (dist <= touchSlop * 1.5f) {
                triggered = true
                interactionSource.tryEmit(PressInteraction.Release(press))
              } else {
                interactionSource.tryEmit(PressInteraction.Cancel(press))
              }
              break
            }
            if ((change.position - down.position).getDistance() > touchSlop * 1.5f) {
              interactionSource.tryEmit(PressInteraction.Cancel(press))
              break
            }
          }
          if (triggered) {
            onClick()
          }
        }
      }
      .semantics { this.contentDescription = contentDescription }
      .testTag(testTag),
    contentAlignment = Alignment.Center
  ) {
    content()
  }
}
