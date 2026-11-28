package com.example.ui.components

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricCyan

fun isTvDevice(context: Context): Boolean {
  val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
  val isTvMode = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
  val hasTouchscreen = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
  return isTvMode || !hasTouchscreen
}

fun Modifier.tvFocusHighlight(
  shape: Shape,
  unfocusedBorderColor: Color = Color.Transparent,
): Modifier = composed {
  var isFocused by remember { mutableStateOf(false) }
  val borderColor by
    animateColorAsState(
      targetValue = if (isFocused) ElectricCyan else unfocusedBorderColor,
      label = "tvFocusBorder",
    )
  val scale by
    animateFloatAsState(
      targetValue = if (isFocused) 1.025f else 1f,
      label = "tvFocusScale",
    )

  this.graphicsLayer {
      scaleX = scale
      scaleY = scale
    }
    .border(
      width = if (isFocused) 2.5.dp else if (unfocusedBorderColor == Color.Transparent) 0.dp else 1.dp,
      color = borderColor,
      shape = shape,
    )
    .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
}
