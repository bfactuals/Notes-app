package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

// Light Theme Tokens
val VeilLightBg = Color(0xFFF7F7FB)
val VeilLightSurface = Color(0xFFFFFFFF)
val VeilLightText = Color(0xFF1B1B2F)
val VeilLightMuted = Color(0xFF5E5E78)
val VeilLightAccent = Color(0xFF5B5BD6)
val VeilLightAccentSoft = Color(0xFFE8E6FF)
val VeilLightShadow = Color(0x141B1B2F) // rgba(27,27,47,.08)
val VeilLightToolbarShadow = Color(0x241B1B2F) // rgba(27,27,47,.14)
val VeilLightBottomBarShadow = Color(0x0F000000) // rgba(0,0,0,.06)
val VeilLightHiddenBorder = Color(0xFFD4D0FF)
val VeilLightCardBorder = Color(0xFFE0E2EC)
val VeilLightBannerBg = Color(0xFFE3F6EA)
val VeilLightBannerText = Color(0xFF14532D)
val VeilLightHighlight = Color(0xFFFFE066)

// Dark Theme Tokens
val VeilDarkBg = Color(0xFF0F0F1A)
val VeilDarkSurface = Color(0xFF1A1A2B)
val VeilDarkText = Color(0xFFEDEDF7)
val VeilDarkMuted = Color(0xFFA0A0BC)
val VeilDarkAccent = Color(0xFF8B8BFF)
val VeilDarkAccentSoft = Color(0xFF2A2A4A)
val VeilDarkShadow = Color(0x80000000) // rgba(0,0,0,.5)
val VeilDarkToolbarShadow = Color(0x99000000)
val VeilDarkBottomBarShadow = Color(0x66000000)
val VeilDarkHiddenBorder = Color(0xFF3A3A66)
val VeilDarkCardBorder = Color(0x00000000)
val VeilDarkBannerBg = Color(0xFF153B28)
val VeilDarkBannerText = Color(0xFF8EE6B5)
val VeilDarkHighlight = Color(0x99F5C542)

// OLED Black Theme Tokens
val VeilOledBg = Color(0xFF000000)
val VeilOledSurface = Color(0xFF0C0E12)
val VeilOledCardBorder = Color(0xFF1E222B)

// Expanded Note Card Colors - Light
val NoteCardYellowLight = Color(0xFFFFF4C2)
val NoteCardLavenderLight = Color(0xFFE8E6FF)
val NoteCardMintLight = Color(0xFFD9F5E6)
val NoteCardPeachLight = Color(0xFFFFE3D6)
val NoteCardBlueLight = Color(0xFFDCEBFF)
val NoteCardPinkLight = Color(0xFFFCE0EC)
val NoteCardTealLight = Color(0xFFD4F3F4)
val NoteCardCoralLight = Color(0xFFFFDFD8)
val NoteCardStoneLight = Color(0xFFECEBE6)
val NoteCardWhiteLight = Color(0xFFFFFFFF)

// Expanded Muted Note Card Colors - Dark
val NoteCardYellowDark = Color(0xFF423A1C)
val NoteCardLavenderDark = Color(0xFF2C294E)
val NoteCardMintDark = Color(0xFF1D3A2F)
val NoteCardPeachDark = Color(0xFF462B22)
val NoteCardBlueDark = Color(0xFF1C2E45)
val NoteCardPinkDark = Color(0xFF422235)
val NoteCardTealDark = Color(0xFF19383D)
val NoteCardCoralDark = Color(0xFF4A2525)
val NoteCardStoneDark = Color(0xFF282834)
val NoteCardSurfaceDark = Color(0xFF1A1A2B)

// Expanded Drawing Stroke Palette Tokens (10 curated inks)
val DoodlePink = Color(0xFFE5527A)
val DoodleYellowHighlighter = Color(0xFFFFE066)
val DoodleMint = Color(0xFF2EAD7B)
val DoodleSkyBlue = Color(0xFF4EA8DE)
val DoodleCoral = Color(0xFFF07167)
val DoodlePurple = Color(0xFFB388FF)
val DoodleOrange = Color(0xFFF4A261)
val DoodleWhite = Color(0xFFF8F8FC)
val DoodleCharcoal = Color(0xFF222233)
val FabShadowColor = Color(0x665B5BD6) // rgba(91,91,214,.4)

val NoteTintedColorOrder = listOf(
  "plain", "yellow", "lavender", "mint", "peach",
  "blue", "pink", "teal", "coral", "stone"
)

val NoteColorOrder = NoteTintedColorOrder

val NoteSolidColorOrder = listOf(
  "solid_sand", "solid_sage", "solid_sky", "solid_rose",
  "solid_lavender", "solid_cream", "solid_clay", "solid_slate"
)

val NotePatternOrder = listOf(
  "none",
  // Featured Keep-Style Vector Illustrations
  "curled_cat", "rose", "tulip", "cherry_blossom", "botanical", "mountains", "moon_stars", "waves",
  // Geometric & Ruled full-page patterns
  "dots", "grid", "lines", "stars", "iso_dots", "cornell", "honeycomb",
  // Additional Single Large Corner Focal Illustrations
  "lotus", "sunflower", "lavender", "monstera", "fern",
  "hearts", "butterflies", "feathers", "sparkles",
  "cloudscape", "raindrops", "origami", "fireworks", "confetti"
)

fun parseCustomNoteHex(raw: String): Color? {
  val clean = raw.trim().removePrefix("#")
  if (clean.length != 6 && clean.length != 8) return null
  val parsed = clean.toLongOrNull(16) ?: return null
  return if (clean.length == 6) Color(0xFF000000L or parsed) else Color(parsed)
}

fun isSolidNoteColorKey(colorKey: String): Boolean {
  val lower = colorKey.trim().lowercase()
  return lower.startsWith("solid_") || lower.startsWith("solid:")
}

@Immutable
data class VeilColors(
  val isDark: Boolean,
  val isOled: Boolean = false,
  val bg: Color,
  val surface: Color,
  val text: Color,
  val muted: Color,
  val accent: Color,
  val onAccent: Color,
  val accentSoft: Color,
  val accentContainer: Color,
  val onAccentContainer: Color,
  val isSolidAccent: Boolean = false,
  val shadow: Color,
  val toolbarShadow: Color,
  val bottomBarShadow: Color,
  val hiddenBorder: Color,
  val cardBorder: Color,
  val bannerBg: Color,
  val bannerText: Color,
  val highlight: Color,
  val cardYellow: Color,
  val cardLavender: Color,
  val cardMint: Color,
  val cardPeach: Color,
  val cardBlue: Color,
  val cardPink: Color,
  val cardTeal: Color,
  val cardCoral: Color,
  val cardStone: Color,
  val cardPlain: Color,
  val doodlePink: Color,
  val doodleHighlighter: Color,
  val doodleMint: Color,
  val fabShadow: Color
) {
  fun noteCardColor(colorKey: String): Color {
    val key = colorKey.trim().lowercase()
    if (key.startsWith("tint:")) {
      val base = parseCustomNoteHex(key.removePrefix("tint:")) ?: return cardPlain
      val targetBase = if (isDark) surface else Color.White
      return lerp(targetBase, base, if (isDark) 0.28f else 0.24f)
    }
    if (key.startsWith("solid:")) {
      val base = parseCustomNoteHex(key.removePrefix("solid:")) ?: return cardPlain
      return if (isDark) lerp(base, Color(0xFF0E1018), 0.24f) else base
    }
    return when (key) {
      "yellow" -> cardYellow
      "lavender" -> cardLavender
      "mint" -> cardMint
      "peach" -> cardPeach
      "blue" -> cardBlue
      "pink" -> cardPink
      "teal" -> cardTeal
      "coral" -> cardCoral
      "stone" -> cardStone
      "solid_sand" -> if (isDark) Color(0xFF252019) else Color(0xFFF7F1E3)
      "solid_sage", "solid_emerald" -> if (isDark) Color(0xFF18261E) else Color(0xFFE3EFE6)
      "solid_sky", "solid_teal" -> if (isDark) Color(0xFF17212E) else Color(0xFFE3EEF8)
      "solid_rose" -> if (isDark) Color(0xFF261A20) else Color(0xFFF8E5E8)
      "solid_lavender", "solid_indigo", "solid_violet" -> if (isDark) Color(0xFF1E1B2E) else Color(0xFFECE6F8)
      "solid_cream", "solid_amber" -> if (isDark) Color(0xFF262116) else Color(0xFFFBF3D5)
      "solid_clay" -> if (isDark) Color(0xFF281B18) else Color(0xFFF5E2D8)
      "solid_slate" -> if (isDark) Color(0xFF1E2124) else Color(0xFFE8ECF0)
      else -> cardPlain
    }
  }

  /**
   * Automatic high-contrast text/icon ink for any Tinted or Solid note color.
   */
  fun noteOnSurfaceColor(colorKey: String): Color {
    val key = colorKey.trim().lowercase()
    if (key.isEmpty() || key == "plain" || key == "white") return text
    val bgColor = noteCardColor(colorKey)
    return if (bgColor.luminance() > 0.42f) Color(0xFF171726) else Color(0xFFF7F7FC)
  }

  fun noteMutedOnSurfaceColor(colorKey: String): Color {
    val key = colorKey.trim().lowercase()
    if (key.isEmpty() || key == "plain" || key == "white") return muted
    return noteOnSurfaceColor(colorKey).copy(alpha = 0.74f)
  }

  /**
   * Paired Material You tonal button / chip container color for every note color:
   * - Light Mode: slightly deeper/richer shade of the note hue (cool-gray on plain)
   * - Dark Mode: slightly lighter/elevated tint of the note hue (elevated charcoal on plain)
   */
  fun noteTonalColor(colorKey: String): Color {
    val key = colorKey.trim().lowercase()
    if (key.startsWith("solid_") || key.startsWith("solid:") || key.startsWith("tint:")) {
      val card = noteCardColor(key)
      return if (card.luminance() > 0.42f) {
        lerp(card, Color.Black, 0.10f)
      } else {
        lerp(card, Color.White, 0.14f)
      }
    }
    return if (isDark) {
      when (key) {
        "yellow" -> Color(0xFF5A5029)
        "lavender" -> Color(0xFF3F3B6B)
        "mint" -> Color(0xFF2B5243)
        "peach" -> Color(0xFF5E3D31)
        "blue" -> Color(0xFF2A4361)
        "pink" -> Color(0xFF5A314A)
        "teal" -> Color(0xFF265057)
        "coral" -> Color(0xFF633535)
        "stone" -> Color(0xFF3A3A4B)
        else -> if (isOled) Color(0xFF14171F) else Color(0xFF232336)
      }
    } else {
      when (key) {
        "yellow" -> Color(0xFFF3E298)
        "lavender" -> Color(0xFFD5D1FC)
        "mint" -> Color(0xFFBBEAD2)
        "peach" -> Color(0xFFF9CDB9)
        "blue" -> Color(0xFFC1DBFC)
        "pink" -> Color(0xFFF6C6DB)
        "teal" -> Color(0xFFB6E5E7)
        "coral" -> Color(0xFFFAC6BC)
        "stone" -> Color(0xFFDBD9D1)
        else -> Color(0xFFE7E7F1)
      }
    }
  }

  /**
   * 100% opaque tonal surface for seamless docked sheets (Color/Background picker, Insert, Timer, Menu)
   * matching the active note hue so zero text bleeds through from behind.
   */
  fun noteSheetColor(colorKey: String): Color {
    val key = colorKey.trim().lowercase()
    if (key.startsWith("solid_") || key.startsWith("solid:") || key.startsWith("tint:")) {
      val card = noteCardColor(key)
      return if (card.luminance() > 0.42f) {
        lerp(card, Color.Black, 0.06f)
      } else {
        lerp(card, Color.White, 0.09f)
      }
    }
    return if (isDark) {
      when (key) {
        "yellow" -> Color(0xFF4E4523)
        "lavender" -> Color(0xFF35325C)
        "mint" -> Color(0xFF244539)
        "peach" -> Color(0xFF523429)
        "blue" -> Color(0xFF233952)
        "pink" -> Color(0xFF4E2A40)
        "teal" -> Color(0xFF20444A)
        "coral" -> Color(0xFF562D2D)
        "stone" -> Color(0xFF313140)
        else -> if (isOled) VeilOledSurface else Color(0xFF19192A)
      }
    } else {
      when (key) {
        "yellow" -> Color(0xFFFAECAE)
        "lavender" -> Color(0xFFDFDCFF)
        "mint" -> Color(0xFFC9F0DC)
        "peach" -> Color(0xFFFCD8C7)
        "blue" -> Color(0xFFCFE3FF)
        "pink" -> Color(0xFFF9D3E4)
        "teal" -> Color(0xFFC5ECEE)
        "coral" -> Color(0xFFFDD3CA)
        "stone" -> Color(0xFFE3E1DA)
        else -> Color(0xFFEEEEF6)
      }
    }
  }

  fun noteCardBorderColor(colorKey: String): Color {
    if (isOled) return VeilOledCardBorder
    if (isDark) return cardBorder
    val key = colorKey.lowercase()
    return if (key == "plain" || key == "white") {
      cardBorder
    } else {
      Color(0x171B1B2F)
    }
  }

  fun drawingPalette(): List<Color> = listOf(
    accent,
    doodlePink,
    doodleHighlighter,
    doodleMint,
    text,
    DoodleSkyBlue,
    DoodleCoral,
    DoodlePurple,
    DoodleOrange,
    if (isDark) DoodleWhite else DoodleCharcoal
  )

  fun withAccent(accentKey: String, isIndigoSolid: Boolean = false): VeilColors {
    val option = VeilAccentOption.fromKey(accentKey)
    val solidActive = option != VeilAccentOption.INDIGO || isIndigoSolid
    val nextAccent = option.swatchFill(isDark = isDark, isIndigoSolid = isIndigoSolid)
    val nextOnAccent = option.onAccent(isDark = isDark, isIndigoSolid = isIndigoSolid)
    val nextSoft = if (isDark) option.darkSoft else option.lightSoft
    val nextHiddenBorder = if (isDark) option.darkHiddenBorder else option.lightHiddenBorder
    return copy(
      accent = nextAccent,
      onAccent = nextOnAccent,
      accentSoft = nextSoft,
      accentContainer = if (solidActive) nextAccent else nextSoft,
      onAccentContainer = if (solidActive) nextOnAccent else nextAccent,
      isSolidAccent = solidActive,
      hiddenBorder = nextHiddenBorder,
      fabShadow = nextAccent.copy(alpha = 0.40f)
    )
  }
}

enum class VeilAccentOption(
  val key: String,
  val label: String,
  val lightAccent: Color,
  val lightOnAccent: Color,
  val lightSoft: Color,
  val lightHiddenBorder: Color,
  val darkAccent: Color,
  val darkOnAccent: Color,
  val darkSoft: Color,
  val darkHiddenBorder: Color
) {
  INDIGO(
    key = "indigo",
    label = "Indigo",
    lightAccent = Color(0xFF5B5BD6),
    lightOnAccent = Color.White,
    lightSoft = Color(0xFFE8E6FF),
    lightHiddenBorder = Color(0xFFD4D0FF),
    darkAccent = Color(0xFF8B8BFF),
    darkOnAccent = Color.White,
    darkSoft = Color(0xFF2A2A4A),
    darkHiddenBorder = Color(0xFF3A3A66)
  ),
  MONO(
    key = "mono",
    label = "Mono",
    lightAccent = Color(0xFF111315),
    lightOnAccent = Color(0xFFFFFFFF),
    lightSoft = Color(0xFFE6E8EC),
    lightHiddenBorder = Color(0xFFC5C9D2),
    darkAccent = Color(0xFFFFFFFF),
    darkOnAccent = Color(0xFF111315),
    darkSoft = Color(0xFF25272E),
    darkHiddenBorder = Color(0xFF454954)
  ),
  LIME(
    key = "lime",
    label = "Lime",
    lightAccent = Color(0xFFC6F432),
    lightOnAccent = Color(0xFF111315),
    lightSoft = Color(0xFFECFCCB),
    lightHiddenBorder = Color(0xFFBEF264),
    darkAccent = Color(0xFFC6F432),
    darkOnAccent = Color(0xFF111315),
    darkSoft = Color(0xFF242E14),
    darkHiddenBorder = Color(0xFF4D6B1A)
  ),
  EMERALD(
    key = "emerald",
    label = "Emerald",
    lightAccent = Color(0xFF10B981),
    lightOnAccent = Color(0xFFFFFFFF),
    lightSoft = Color(0xFFD1FAE5),
    lightHiddenBorder = Color(0xFF6EE7B7),
    darkAccent = Color(0xFF10B981),
    darkOnAccent = Color(0xFFFFFFFF),
    darkSoft = Color(0xFF123228),
    darkHiddenBorder = Color(0xFF1E6A50)
  ),
  CORAL(
    key = "coral",
    label = "Coral",
    lightAccent = Color(0xFFFF6B57),
    lightOnAccent = Color(0xFFFFFFFF),
    lightSoft = Color(0xFFFFE4DF),
    lightHiddenBorder = Color(0xFFFFB2A6),
    darkAccent = Color(0xFFFF6B57),
    darkOnAccent = Color(0xFFFFFFFF),
    darkSoft = Color(0xFF3B1E1A),
    darkHiddenBorder = Color(0xFF7A362C)
  ),
  PINK(
    key = "pink",
    label = "Pink",
    lightAccent = Color(0xFFFF6FAE),
    lightOnAccent = Color(0xFF111315),
    lightSoft = Color(0xFFFFE4F0),
    lightHiddenBorder = Color(0xFFFFB3D4),
    darkAccent = Color(0xFFFF6FAE),
    darkOnAccent = Color(0xFF111315),
    darkSoft = Color(0xFF3D1D2D),
    darkHiddenBorder = Color(0xFF7E3859)
  ),
  CYAN(
    key = "cyan",
    label = "Cyan",
    lightAccent = Color(0xFF4DD9F5),
    lightOnAccent = Color(0xFF111315),
    lightSoft = Color(0xFFDDF7FD),
    lightHiddenBorder = Color(0xFF9BEAFA),
    darkAccent = Color(0xFF4DD9F5),
    darkOnAccent = Color(0xFF111315),
    darkSoft = Color(0xFF14313A),
    darkHiddenBorder = Color(0xFF256578)
  ),
  AMBER(
    key = "amber",
    label = "Amber",
    lightAccent = Color(0xFFFFB340),
    lightOnAccent = Color(0xFF111315),
    lightSoft = Color(0xFFFEF2D6),
    lightHiddenBorder = Color(0xFFFFD899),
    darkAccent = Color(0xFFFFB340),
    darkOnAccent = Color(0xFF111315),
    darkSoft = Color(0xFF3B2B14),
    darkHiddenBorder = Color(0xFF7A5622)
  );

  fun swatchFill(isDark: Boolean, isIndigoSolid: Boolean = false): Color = when {
    this == INDIGO && isIndigoSolid -> if (isDark) Color(0xFF5B5BD6) else Color(0xFF4F46E5)
    isDark -> darkAccent
    else -> lightAccent
  }

  fun onAccent(isDark: Boolean, isIndigoSolid: Boolean = false): Color = when {
    this == INDIGO && isIndigoSolid -> Color.White
    isDark -> darkOnAccent
    else -> lightOnAccent
  }

  companion object {
    fun fromKey(key: String): VeilAccentOption =
      entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: INDIGO
  }
}

val LightVeilColors = VeilColors(
  isDark = false,
  bg = VeilLightBg,
  surface = VeilLightSurface,
  text = VeilLightText,
  muted = VeilLightMuted,
  accent = VeilLightAccent,
  onAccent = Color.White,
  accentSoft = VeilLightAccentSoft,
  accentContainer = VeilLightAccentSoft,
  onAccentContainer = VeilLightAccent,
  isSolidAccent = false,
  shadow = VeilLightShadow,
  toolbarShadow = VeilLightToolbarShadow,
  bottomBarShadow = VeilLightBottomBarShadow,
  hiddenBorder = VeilLightHiddenBorder,
  cardBorder = VeilLightCardBorder,
  bannerBg = VeilLightBannerBg,
  bannerText = VeilLightBannerText,
  highlight = VeilLightHighlight,
  cardYellow = NoteCardYellowLight,
  cardLavender = NoteCardLavenderLight,
  cardMint = NoteCardMintLight,
  cardPeach = NoteCardPeachLight,
  cardBlue = NoteCardBlueLight,
  cardPink = NoteCardPinkLight,
  cardTeal = NoteCardTealLight,
  cardCoral = NoteCardCoralLight,
  cardStone = NoteCardStoneLight,
  cardPlain = NoteCardWhiteLight,
  doodlePink = DoodlePink,
  doodleHighlighter = DoodleYellowHighlighter,
  doodleMint = DoodleMint,
  fabShadow = FabShadowColor
)

val DarkVeilColors = VeilColors(
  isDark = true,
  bg = VeilDarkBg,
  surface = VeilDarkSurface,
  text = VeilDarkText,
  muted = VeilDarkMuted,
  accent = VeilDarkAccent,
  onAccent = Color.White,
  accentSoft = VeilDarkAccentSoft,
  accentContainer = VeilDarkAccentSoft,
  onAccentContainer = VeilDarkAccent,
  isSolidAccent = false,
  shadow = VeilDarkShadow,
  toolbarShadow = VeilDarkToolbarShadow,
  bottomBarShadow = VeilDarkBottomBarShadow,
  hiddenBorder = VeilDarkHiddenBorder,
  cardBorder = VeilDarkCardBorder,
  bannerBg = VeilDarkBannerBg,
  bannerText = VeilDarkBannerText,
  highlight = VeilDarkHighlight,
  cardYellow = NoteCardYellowDark,
  cardLavender = NoteCardLavenderDark,
  cardMint = NoteCardMintDark,
  cardPeach = NoteCardPeachDark,
  cardBlue = NoteCardBlueDark,
  cardPink = NoteCardPinkDark,
  cardTeal = NoteCardTealDark,
  cardCoral = NoteCardCoralDark,
  cardStone = NoteCardStoneDark,
  cardPlain = NoteCardSurfaceDark,
  doodlePink = DoodlePink,
  doodleHighlighter = DoodleYellowHighlighter,
  doodleMint = DoodleMint,
  fabShadow = FabShadowColor
)

val OledVeilColors = DarkVeilColors.copy(
  isDark = true,
  isOled = true,
  bg = VeilOledBg,
  surface = VeilOledSurface,
  cardPlain = VeilOledSurface,
  cardBorder = VeilOledCardBorder,
  shadow = Color.Transparent,
  toolbarShadow = Color.Transparent,
  bottomBarShadow = Color.Transparent
)
