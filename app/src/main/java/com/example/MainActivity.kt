package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.PlayLinkOttApp
import com.example.ui.theme.PlayLinkOttTheme
import com.example.ui.viewmodel.OttViewModel

class MainActivity : ComponentActivity() {
  @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      PlayLinkOttTheme(darkTheme = true) {
        val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
        val ottViewModel: OttViewModel = viewModel()
        PlayLinkOttApp(viewModel = ottViewModel, widthSizeClass = widthSizeClass)
      }
    }
  }
}
