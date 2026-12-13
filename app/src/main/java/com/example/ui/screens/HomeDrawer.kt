package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilThemeTokens

@Composable
fun DrawerRowItem(
  label: String,
  selected: Boolean,
  icon: @Composable (Color) -> Unit,
  badgeCount: Int? = null,
  testTag: String? = null,
  onClick: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
  val bg = if (selected) colors.accentContainer else Color.Transparent
  val tint = if (selected) colors.onAccentContainer else colors.text

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(end = 12.dp)
      .clip(shape)
      .background(bg)
      .clickable(onClick = onClick)
      .padding(horizontal = 24.dp, vertical = 12.dp)
      .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    icon(tint)
    Text(
      text = label,
      style = VeilThemeTokens.cardBodyStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Normal),
      color = tint,
      modifier = Modifier.weight(1f)
    )
    if (badgeCount != null && badgeCount > 0) {
      val badgeBg = if (selected) {
        if (colors.isSolidAccent) colors.onAccentContainer.copy(alpha = 0.16f) else colors.surface
      } else {
        colors.accentSoft
      }
      val badgeText = if (selected) colors.onAccentContainer else colors.muted
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(badgeBg)
          .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = badgeCount.toString(),
          style = VeilThemeTokens.labelChipStyle.copy(fontWeight = FontWeight.Medium),
          color = badgeText
        )
      }
    }
  }
}

@Composable
fun HomeDrawerContent(
  currentDrawerScreen: String,
  selectedLabelFilter: String?,
  allLabels: List<String>,
  linksCount: Int = 0,
  isLinksSelected: Boolean = false,
  telegramUrl: String = "",
  instagramUrl: String = "",
  githubUrl: String = "",
  pcWorkspaceEnabled: Boolean = true,
  onSelectNotes: () -> Unit,
  onSelectReminders: () -> Unit,
  onSelectLinks: () -> Unit = {},
  onSelectLabel: (String?) -> Unit,
  onOpenArchive: () -> Unit,
  onOpenTrash: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAboutSupport: () -> Unit,
  onOpenPromoUrl: (String) -> Unit = {},
  isPcWorkspaceActive: Boolean = false,
  onOpenPcWorkspace: () -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  var labelsExpanded by rememberSaveable { mutableStateOf(false) }
  val chevronRotation by animateFloatAsState(
    targetValue = if (labelsExpanded) 180f else 0f,
    label = "drawer_labels_chevron"
  )

  Column(
    modifier = Modifier
      .fillMaxHeight()
      .navigationBarsPadding()
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .padding(bottom = 16.dp)
    ) {
      Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
      Spacer(modifier = Modifier.height(24.dp))
      Row(
        modifier = Modifier.padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        VeilIcons.NoteDoc(tint = colors.accent, size = 24.dp)
        Text(
          "Notes",
          style = VeilThemeTokens.editorTitleStyle.copy(fontSize = 22.sp),
          color = colors.text
        )
      }
      Spacer(modifier = Modifier.height(20.dp))
      HorizontalDivider(color = colors.accentSoft, thickness = 1.dp)
      Spacer(modifier = Modifier.height(8.dp))

      DrawerRowItem(
        label = "Notes",
        selected = currentDrawerScreen == "notes" && !isLinksSelected && selectedLabelFilter == null,
        icon = { tint -> VeilIcons.NoteDoc(tint = tint, size = 22.dp) },
        testTag = "drawer_notes_row",
        onClick = onSelectNotes
      )

      DrawerRowItem(
        label = "Reminders",
        selected = currentDrawerScreen == "reminders",
        icon = { tint -> VeilIcons.Bell(tint = tint, size = 22.dp) },
        testTag = "drawer_reminders_row",
        onClick = onSelectReminders
      )

      DrawerRowItem(
        label = "Links",
        selected = isLinksSelected || currentDrawerScreen == "links",
        icon = { tint -> VeilIcons.LinkOutline(tint = tint, size = 21.dp) },
        badgeCount = linksCount,
        testTag = "drawer_links_row",
        onClick = onSelectLinks
      )

      if (pcWorkspaceEnabled) {
        DrawerRowItem(
          label = if (isPcWorkspaceActive) "PC Workspace  ·  ON" else "PC Workspace",
          selected = isPcWorkspaceActive,
          icon = { tint ->
            Box(contentAlignment = Alignment.TopEnd) {
              VeilIcons.LaptopOutline(tint = tint, size = 22.dp)
              if (isPcWorkspaceActive) {
                Box(
                  modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(tint)
                )
              }
            }
          },
          testTag = "drawer_pc_workspace_row",
          onClick = onOpenPcWorkspace
        )
      }

      HorizontalDivider(
        modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp),
        color = colors.accentSoft,
        thickness = 1.dp
      )

      val labelsActive = currentDrawerScreen == "labels" || selectedLabelFilter != null
      val labelsCollapsedSelected = labelsActive && !labelsExpanded
      val labelsTint = when {
        labelsCollapsedSelected -> colors.onAccentContainer
        labelsActive -> colors.accent
        else -> colors.text
      }
      val labelsShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 12.dp)
          .clip(labelsShape)
          .background(if (labelsCollapsedSelected) colors.accentContainer else Color.Transparent)
          .clickable { labelsExpanded = !labelsExpanded }
          .padding(horizontal = 24.dp, vertical = 12.dp)
          .testTag("drawer_labels_toggle"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        VeilIcons.Tag(tint = labelsTint, size = 22.dp)
        Text(
          text = "Labels",
          style = VeilThemeTokens.cardBodyStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Normal),
          color = labelsTint,
          modifier = Modifier.weight(1f)
        )
        Box(
          modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.ChevronDown(
            tint = if (labelsActive) labelsTint else colors.muted,
            size = 18.dp
          )
        }
      }

      AnimatedVisibility(
        visible = labelsExpanded,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
      ) {
        Column {
          if (allLabels.isEmpty()) {
            DrawerRowItem(
              label = "All labeled notes",
              selected = currentDrawerScreen == "labels" && selectedLabelFilter == null,
              icon = { tint -> VeilIcons.Tag(tint = tint, size = 20.dp) },
              onClick = { onSelectLabel(null) }
            )
          } else {
            allLabels.forEach { label ->
              DrawerRowItem(
                label = label,
                selected = selectedLabelFilter == label,
                icon = { tint -> VeilIcons.Tag(tint = tint, size = 20.dp) },
                onClick = { onSelectLabel(label) }
              )
            }
          }
        }
      }

      HorizontalDivider(
        modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp),
        color = colors.accentSoft,
        thickness = 1.dp
      )

      DrawerRowItem(
        label = "Archive",
        selected = false,
        icon = { tint -> VeilIcons.Archive(tint = tint, size = 22.dp) },
        onClick = onOpenArchive
      )

      DrawerRowItem(
        label = "Trash",
        selected = false,
        icon = { tint -> VeilIcons.Trash(tint = tint, size = 22.dp) },
        onClick = onOpenTrash
      )

      DrawerRowItem(
        label = "Settings",
        selected = false,
        icon = { tint -> VeilIcons.SettingsGear(tint = tint, size = 22.dp) },
        onClick = onOpenSettings
      )

      DrawerRowItem(
        label = "About & Support",
        selected = false,
        icon = { tint -> VeilIcons.HeartOutline(tint = tint, size = 22.dp) },
        onClick = onOpenAboutSupport
      )
    }

    // Compact single-row icon footer wired to GitHub Gist URLs (Telegram · Instagram · GitHub)
    val footerLinks = buildList {
      if (telegramUrl.isNotBlank()) add(Triple("Telegram", telegramUrl, "telegram"))
      if (instagramUrl.isNotBlank()) add(Triple("Instagram", instagramUrl, "instagram"))
      if (githubUrl.isNotBlank()) add(Triple("GitHub", githubUrl, "github"))
    }
    if (footerLinks.isNotEmpty()) {
      HorizontalDivider(color = colors.accentSoft, thickness = 1.dp)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 10.dp)
          .testTag("drawer_social_footer"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        footerLinks.forEach { (label, url, key) ->
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .background(colors.accentSoft.copy(alpha = 0.45f))
              .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button) {
                onOpenPromoUrl(url)
              }
              .semantics { contentDescription = label }
              .testTag("drawer_footer_$key"),
            contentAlignment = Alignment.Center
          ) {
            when (key) {
              "telegram" -> DrawerTelegramIcon(tint = colors.text)
              "instagram" -> DrawerInstagramIcon(tint = colors.text)
              else -> DrawerGitHubIcon(tint = colors.text)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DrawerTelegramIcon(tint: Color) {
  Canvas(modifier = Modifier.size(19.dp)) {
    val s = size.width / 24f
    val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val plane = Path().apply {
      moveTo(21f * s, 4f * s)
      lineTo(3f * s, 11.2f * s)
      lineTo(9.8f * s, 13.6f * s)
      lineTo(17.5f * s, 7.8f * s)
      lineTo(12.4f * s, 15.2f * s)
      lineTo(17.6f * s, 19.6f * s)
      close()
    }
    drawPath(plane, tint, style = stroke)
  }
}

@Composable
private fun DrawerInstagramIcon(tint: Color) {
  Canvas(modifier = Modifier.size(19.dp)) {
    val s = size.width / 24f
    val stroke = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawRoundRect(
      color = tint,
      topLeft = Offset(3.5f * s, 3.5f * s),
      size = Size(17f * s, 17f * s),
      cornerRadius = CornerRadius(5f * s, 5f * s),
      style = stroke
    )
    drawCircle(color = tint, radius = 4f * s, center = Offset(12f * s, 12f * s), style = stroke)
    drawCircle(color = tint, radius = 1.2f * s, center = Offset(17.2f * s, 6.8f * s))
  }
}

@Composable
private fun DrawerGitHubIcon(tint: Color) {
  Canvas(modifier = Modifier.size(20.dp)) {
    val s = size.width / 24f
    val octocat = Path().apply {
      moveTo(12f * s, 2f * s)
      cubicTo(6.48f * s, 2f * s, 2f * s, 6.48f * s, 2f * s, 12f * s)
      cubicTo(2f * s, 16.42f * s, 4.87f * s, 20.17f * s, 8.84f * s, 21.5f * s)
      cubicTo(9.34f * s, 21.58f * s, 9.5f * s, 21.27f * s, 9.5f * s, 21f * s)
      lineTo(9.5f * s, 19.31f * s)
      cubicTo(6.73f * s, 19.91f * s, 6.14f * s, 17.97f * s, 6.14f * s, 17.97f * s)
      cubicTo(5.68f * s, 16.81f * s, 5.03f * s, 16.5f * s, 5.03f * s, 16.5f * s)
      cubicTo(4.12f * s, 15.88f * s, 5.1f * s, 15.9f * s, 5.1f * s, 15.9f * s)
      cubicTo(6.1f * s, 15.97f * s, 6.63f * s, 16.93f * s, 6.63f * s, 16.93f * s)
      cubicTo(7.5f * s, 18.45f * s, 8.97f * s, 18f * s, 9.54f * s, 17.76f * s)
      cubicTo(9.63f * s, 17.11f * s, 9.89f * s, 16.67f * s, 10.17f * s, 16.42f * s)
      cubicTo(7.95f * s, 16.17f * s, 5.62f * s, 15.31f * s, 5.62f * s, 11.5f * s)
      cubicTo(5.62f * s, 10.39f * s, 6f * s, 9.5f * s, 6.65f * s, 8.79f * s)
      cubicTo(6.55f * s, 8.54f * s, 6.2f * s, 7.5f * s, 6.75f * s, 6.15f * s)
      cubicTo(6.75f * s, 6.15f * s, 7.59f * s, 5.88f * s, 9.5f * s, 7.17f * s)
      cubicTo(10.29f * s, 6.95f * s, 11.15f * s, 6.84f * s, 12f * s, 6.84f * s)
      cubicTo(12.85f * s, 6.84f * s, 13.71f * s, 6.95f * s, 14.5f * s, 7.17f * s)
      cubicTo(16.41f * s, 5.88f * s, 17.25f * s, 6.15f * s, 17.25f * s, 6.15f * s)
      cubicTo(17.8f * s, 7.5f * s, 17.45f * s, 8.54f * s, 17.35f * s, 8.79f * s)
      cubicTo(18f * s, 9.5f * s, 18.38f * s, 10.39f * s, 18.38f * s, 11.5f * s)
      cubicTo(18.38f * s, 15.32f * s, 16.04f * s, 16.16f * s, 13.81f * s, 16.41f * s)
      cubicTo(14.17f * s, 16.72f * s, 14.5f * s, 17.33f * s, 14.5f * s, 18.26f * s)
      lineTo(14.5f * s, 21f * s)
      cubicTo(14.5f * s, 21.27f * s, 14.66f * s, 21.59f * s, 15.17f * s, 21.5f * s)
      cubicTo(19.14f * s, 20.16f * s, 22f * s, 16.42f * s, 22f * s, 12f * s)
      cubicTo(22f * s, 6.48f * s, 17.52f * s, 2f * s, 12f * s, 2f * s)
      close()
    }
    drawPath(octocat, color = tint)
  }
}

@Composable
fun HomeNavigationDrawer(
  drawerState: DrawerState,
  currentDrawerScreen: String,
  selectedLabelFilter: String?,
  allLabels: List<String>,
  linksCount: Int = 0,
  isLinksSelected: Boolean = false,
  telegramUrl: String = "",
  instagramUrl: String = "",
  githubUrl: String = "",
  pcWorkspaceEnabled: Boolean = true,
  onSelectNotes: () -> Unit,
  onSelectReminders: () -> Unit,
  onSelectLinks: () -> Unit = {},
  onSelectLabel: (String?) -> Unit,
  onOpenArchive: () -> Unit,
  onOpenTrash: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAboutSupport: () -> Unit,
  onOpenPromoUrl: (String) -> Unit = {},
  isPcWorkspaceActive: Boolean = false,
  onOpenPcWorkspace: () -> Unit = {},
  content: @Composable () -> Unit
) {
  val colors = VeilThemeTokens.colors
  ModalNavigationDrawer(
    drawerState = drawerState,
    drawerContent = {
      ModalDrawerSheet(
        drawerContainerColor = if (colors.isOled) colors.bg else colors.surface,
        drawerContentColor = colors.text,
        modifier = Modifier.widthIn(max = 300.dp)
      ) {
        HomeDrawerContent(
          currentDrawerScreen = currentDrawerScreen,
          selectedLabelFilter = selectedLabelFilter,
          allLabels = allLabels,
          linksCount = linksCount,
          isLinksSelected = isLinksSelected,
          telegramUrl = telegramUrl,
          instagramUrl = instagramUrl,
          githubUrl = githubUrl,
          pcWorkspaceEnabled = pcWorkspaceEnabled,
          onSelectNotes = onSelectNotes,
          onSelectReminders = onSelectReminders,
          onSelectLinks = onSelectLinks,
          onSelectLabel = onSelectLabel,
          onOpenArchive = onOpenArchive,
          onOpenTrash = onOpenTrash,
          onOpenSettings = onOpenSettings,
          onOpenAboutSupport = onOpenAboutSupport,
          onOpenPromoUrl = onOpenPromoUrl,
          isPcWorkspaceActive = isPcWorkspaceActive,
          onOpenPcWorkspace = onOpenPcWorkspace
        )
      }
    },
    content = content
  )
}
