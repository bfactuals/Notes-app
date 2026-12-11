package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PinnedLinkConfig
import com.example.data.PromoCardConfig
import com.example.ui.components.DrawerPromoCard
import com.example.ui.components.RemotePinnedLinkCard
import com.example.ui.components.VeilIcons
import com.example.ui.theme.VeilTextStyles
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
  promoCard: PromoCardConfig = PromoCardConfig(),
  drawerPinnedLinks: List<PinnedLinkConfig> = emptyList(),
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
  onDismissPinnedLink: (String) -> Unit = {},
  isPcWorkspaceActive: Boolean = false,
  onOpenPcWorkspace: () -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val showPinnedPromo = promoCard.isValidDisplayable && promoCard.showInDrawer
  val hasBottomRemoteCards = showPinnedPromo || drawerPinnedLinks.isNotEmpty()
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
        .padding(bottom = if (hasBottomRemoteCards) 12.dp else 24.dp)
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
      VeilIcons.Tag(
        tint = labelsTint,
        size = 22.dp
      )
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

    if (drawerPinnedLinks.isNotEmpty()) {
      HorizontalDivider(color = colors.accentSoft, thickness = 1.dp)
      Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        drawerPinnedLinks.forEach { link ->
          RemotePinnedLinkCard(
            link = link,
            onOpenUrl = onOpenPromoUrl,
            onCardClick = { onOpenPromoUrl(it.url) },
            onDismiss = if (link.allowDelete) onDismissPinnedLink else null,
            compact = true
          )
        }
      }
    } else if (showPinnedPromo) {
      HorizontalDivider(color = colors.accentSoft, thickness = 1.dp)
      DrawerPromoCard(
        promoCard = promoCard,
        onOpenUrl = onOpenPromoUrl
      )
    }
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
  promoCard: PromoCardConfig = PromoCardConfig(),
  drawerPinnedLinks: List<PinnedLinkConfig> = emptyList(),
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
  onDismissPinnedLink: (String) -> Unit = {},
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
          promoCard = promoCard,
          drawerPinnedLinks = drawerPinnedLinks,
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
          onDismissPinnedLink = onDismissPinnedLink,
          isPcWorkspaceActive = isPcWorkspaceActive,
          onOpenPcWorkspace = onOpenPcWorkspace
        )
      }
    },
    content = content
  )
}

