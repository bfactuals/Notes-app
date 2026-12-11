package com.example.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.data.VeilPreferences

val VeilSansFontFamily: FontFamily = FontFamily(
  Typeface.create("sans-serif", Typeface.NORMAL)
)
val VeilSerifFontFamily: FontFamily = FontFamily(
  Typeface.create("serif", Typeface.NORMAL)
)
val VeilMonoFontFamily: FontFamily = FontFamily(
  Typeface.create("monospace", Typeface.NORMAL)
)

val InterFontFamily: FontFamily = VeilSansFontFamily

fun resolveVeilFontFamily(fontStyle: String): FontFamily =
  when (VeilPreferences.normalizeFontStyle(fontStyle)) {
    VeilPreferences.FONT_STYLE_SERIF -> VeilSerifFontFamily
    VeilPreferences.FONT_STYLE_MONO -> VeilMonoFontFamily
    else -> VeilSansFontFamily
  }

object VeilTextStyles {
  val editorTitle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 26.sp,
    lineHeight = 32.sp,
    letterSpacing = (-0.3).sp
  )

  val editorBody = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 16.sp,
    lineHeight = 25.6.sp, // 1.6 line height
    letterSpacing = 0.sp
  )

  val cardTitle = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 15.sp,
    lineHeight = 20.sp,
    letterSpacing = (-0.1).sp
  )

  val cardBody = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 14.sp,
    lineHeight = 20.3.sp, // 1.45 line height
    letterSpacing = 0.sp
  )

  val sectionLabel = TextStyle(
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.6.sp
  )

  val meta = TextStyle(
    fontWeight = FontWeight.Normal,
    fontSize = 12.sp,
    lineHeight = 16.sp,
    letterSpacing = 0.sp
  )

  val labelChip = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.1.sp
  )

  val avatarLetter = TextStyle(
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
    lineHeight = 16.sp
  )

  val bannerText = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 18.sp
  )

  val toolbarLabel = TextStyle(
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 14.sp
  )
}

val Typography = buildVeilTypography(VeilTypographyPrefs())

fun buildVeilTypography(prefs: VeilTypographyPrefs): Typography {
  val family = prefs.family
  val scale = prefs.scale
  return Typography(
    displayLarge = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = (57f * scale).sp,
      lineHeight = (64f * scale).sp,
      letterSpacing = (-0.25).sp
    ),
    displayMedium = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = (45f * scale).sp,
      lineHeight = (52f * scale).sp
    ),
    displaySmall = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = (36f * scale).sp,
      lineHeight = (44f * scale).sp
    ),
    headlineLarge = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Bold,
      fontSize = (32f * scale).sp,
      lineHeight = (40f * scale).sp
    ),
    headlineMedium = VeilTextStyles.editorTitle.copy(
      fontFamily = family,
      fontSize = (26f * scale).sp,
      lineHeight = (32f * scale).sp
    ),
    headlineSmall = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.SemiBold,
      fontSize = (22f * scale).sp,
      lineHeight = (28f * scale).sp
    ),
    titleLarge = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.SemiBold,
      fontSize = (20f * scale).sp,
      lineHeight = (26f * scale).sp
    ),
    titleMedium = VeilTextStyles.cardTitle.copy(
      fontFamily = family,
      fontSize = (15f * scale).sp,
      lineHeight = (20f * scale).sp
    ),
    titleSmall = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Medium,
      fontSize = (14f * scale).sp,
      lineHeight = (20f * scale).sp
    ),
    bodyLarge = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = (16f * scale).sp,
      lineHeight = (24f * scale).sp
    ),
    bodyMedium = VeilTextStyles.cardBody.copy(
      fontFamily = family,
      fontSize = (14f * scale).sp,
      lineHeight = (20.3f * scale).sp
    ),
    bodySmall = TextStyle(
      fontFamily = family,
      fontWeight = FontWeight.Normal,
      fontSize = (12f * scale).sp,
      lineHeight = (16f * scale).sp
    ),
    labelLarge = VeilTextStyles.sectionLabel.copy(
      fontFamily = family,
      fontSize = (12f * scale).sp,
      lineHeight = (16f * scale).sp
    ),
    labelMedium = VeilTextStyles.meta.copy(
      fontFamily = family,
      fontSize = (12f * scale).sp,
      lineHeight = (16f * scale).sp
    ),
    labelSmall = VeilTextStyles.labelChip.copy(
      fontFamily = family,
      fontSize = (11f * scale).sp,
      lineHeight = (14f * scale).sp
    )
  )
}
