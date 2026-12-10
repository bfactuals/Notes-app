package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LinkPlatform
import com.example.ui.theme.VeilThemeTokens

object LinkPlatformIcons {

  fun accentColor(
    platform: LinkPlatform,
    isDark: Boolean,
    themeAccent: Color = Color(0xFF4F46E5)
  ): Color {
    return when (platform) {
      LinkPlatform.INSTAGRAM -> if (isDark) Color(0xFFF472B6) else Color(0xFFDD2A7B)
      LinkPlatform.YOUTUBE -> if (isDark) Color(0xFFFF4D4D) else Color(0xFFFF0000)
      LinkPlatform.DRIVE -> if (isDark) Color(0xFF60A5FA) else Color(0xFF0066DA)
      LinkPlatform.TELEGRAM -> Color(0xFF26A5E4)
      LinkPlatform.WHATSAPP -> if (isDark) Color(0xFF25D366) else Color(0xFF16A34A)
      LinkPlatform.GITHUB -> if (isDark) Color(0xFFFFFFFF) else Color(0xFF181717)
      LinkPlatform.AMAZON -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
      LinkPlatform.SHOP,
      LinkPlatform.DOC,
      LinkPlatform.WEB -> themeAccent
    }
  }

  @Composable
  fun PlatformIcon(
    platform: LinkPlatform,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    preserveBrandColors: Boolean = true
  ) {
    val colors = VeilThemeTokens.colors
    val drawableRes = when (platform) {
      LinkPlatform.INSTAGRAM -> R.drawable.ic_brand_instagram
      LinkPlatform.YOUTUBE -> R.drawable.ic_brand_youtube
      LinkPlatform.DRIVE -> R.drawable.ic_brand_drive
      LinkPlatform.TELEGRAM -> R.drawable.ic_brand_telegram
      LinkPlatform.WHATSAPP -> R.drawable.ic_brand_whatsapp
      LinkPlatform.GITHUB -> R.drawable.ic_brand_github
      LinkPlatform.AMAZON,
      LinkPlatform.SHOP -> R.drawable.ic_link_shop
      LinkPlatform.DOC -> R.drawable.ic_link_doc
      LinkPlatform.WEB -> R.drawable.ic_link_web
    }

    val colorFilter: ColorFilter? = when (platform) {
      LinkPlatform.INSTAGRAM,
      LinkPlatform.YOUTUBE,
      LinkPlatform.DRIVE,
      LinkPlatform.TELEGRAM,
      LinkPlatform.WHATSAPP -> if (preserveBrandColors) null else ColorFilter.tint(tint)
      LinkPlatform.GITHUB -> ColorFilter.tint(
        if (preserveBrandColors) {
          if (colors.isDark) Color(0xFFFFFFFF) else Color(0xFF181717)
        } else {
          tint
        }
      )
      LinkPlatform.AMAZON,
      LinkPlatform.SHOP,
      LinkPlatform.DOC,
      LinkPlatform.WEB -> ColorFilter.tint(tint)
    }

    Image(
      painter = painterResource(id = drawableRes),
      contentDescription = platform.label,
      contentScale = ContentScale.Fit,
      colorFilter = colorFilter,
      modifier = modifier.size(size)
    )
  }
}
