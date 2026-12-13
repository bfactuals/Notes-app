package com.example.ui.screens

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.hypot

enum class RadialQuickAction {
  VOICE,
  CAMERA,
  DRAW
}

@Immutable
data class RadialPillSpec(
  val action: RadialQuickAction,
  val offsetXDp: Dp,
  val offsetYDp: Dp,
  val description: String,
  val testTag: String
)

object HomeFabPositionHelper {
  private const val PREFS_NAME = "veil_fab_prefs"
  private const val KEY_OFFSET_X_DP = "fab_offset_x_dp"
  private const val KEY_OFFSET_Y_DP = "fab_offset_y_dp"
  private const val SNAP_DEFAULT_THRESHOLD_DP = 16f

  fun loadSavedOffsetDp(context: Context): Pair<Float, Float> {
    val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val x = prefs.getFloat(KEY_OFFSET_X_DP, 0f).coerceIn(-480f, 0f)
    val y = prefs.getFloat(KEY_OFFSET_Y_DP, 0f).coerceIn(-210f, 12f)
    return x to y
  }

  fun saveOffsetDp(context: Context, rawXDp: Float, rawYDp: Float): Pair<Float, Float> {
    val nearDefault = hypot(rawXDp.toDouble(), rawYDp.toDouble()) < SNAP_DEFAULT_THRESHOLD_DP
    val x = if (nearDefault) 0f else rawXDp
    val y = if (nearDefault) 0f else rawYDp
    context.applicationContext
      .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      .edit()
      .putFloat(KEY_OFFSET_X_DP, x)
      .putFloat(KEY_OFFSET_Y_DP, y)
      .apply()
    return x to y
  }

  fun buildRadialSpecs(drawingEnabled: Boolean, fanRightward: Boolean): List<RadialPillSpec> {
    val xSign = if (fanRightward) 1f else -1f
    return if (drawingEnabled) {
      listOf(
        RadialPillSpec(
          action = RadialQuickAction.VOICE,
          offsetXDp = (88f * xSign).dp,
          offsetYDp = 0.dp,
          description = "Quick voice note",
          testTag = "radial_voice_pill"
        ),
        RadialPillSpec(
          action = RadialQuickAction.CAMERA,
          offsetXDp = (64f * xSign).dp,
          offsetYDp = (-64).dp,
          description = "Quick camera note",
          testTag = "radial_camera_pill"
        ),
        RadialPillSpec(
          action = RadialQuickAction.DRAW,
          offsetXDp = 0.dp,
          offsetYDp = (-88).dp,
          description = "Quick draw note",
          testTag = "radial_draw_pill"
        )
      )
    } else {
      listOf(
        RadialPillSpec(
          action = RadialQuickAction.VOICE,
          offsetXDp = (84f * xSign).dp,
          offsetYDp = (-14).dp,
          description = "Quick voice note",
          testTag = "radial_voice_pill"
        ),
        RadialPillSpec(
          action = RadialQuickAction.CAMERA,
          offsetXDp = (32f * xSign).dp,
          offsetYDp = (-80).dp,
          description = "Quick camera note",
          testTag = "radial_camera_pill"
        )
      )
    }
  }
}
