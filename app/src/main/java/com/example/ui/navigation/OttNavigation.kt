package com.example.ui.navigation

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.player.NativeStreamPlayerScreen
import com.example.ui.player.WebOttPlayerScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.SourcesScreen
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OnCyanContainer
import com.example.ui.viewmodel.OttViewModel
import com.example.ui.viewmodel.PlaybackLaunchEvent
import kotlinx.serialization.Serializable

@Serializable data object HomeRoute
@Serializable data object SourcesRoute
@Serializable data object LibraryRoute

@Serializable
data class NativePlayerRoute(
  val title: String,
  val streamUrl: String,
  val userAgent: String? = null,
  val referrer: String? = null,
  val isLive: Boolean = true,
  val startPositionMs: Long = 0L,
)

@Serializable
data class WebPlayerRoute(
  val title: String,
  val url: String,
)

private data class TopLevelDestination(
  val label: String,
  val route: Any,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

@Composable
fun PlayLinkOttApp(
  viewModel: OttViewModel,
  widthSizeClass: WindowWidthSizeClass,
) {
  val navController = rememberNavController()
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = backStackEntry?.destination
  val clipboardManager = LocalClipboardManager.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()

  val copyWithFeedback: (String, String) -> Unit = { label, text ->
    clipboardManager.setText(AnnotatedString(text))
    scope.launch {
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar("Disalin: $label")
    }
  }

  LaunchedEffect(viewModel) {
    viewModel.launchEvents.collect { event ->
      when (event) {
        is PlaybackLaunchEvent.OpenNativePlayer -> {
          navController.navigate(
            NativePlayerRoute(
              title = event.title,
              streamUrl = event.streamUrl,
              userAgent = event.userAgent,
              referrer = event.referrer,
              isLive = event.isLive,
              startPositionMs = event.startPositionMs,
            )
          )
        }
        is PlaybackLaunchEvent.OpenWebPortal -> {
          navController.navigate(WebPlayerRoute(title = event.title, url = event.url))
        }
      }
    }
  }

  val topDestinations =
    listOf(
      TopLevelDestination(
        label = "Beranda",
        route = HomeRoute,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_home",
      ),
      TopLevelDestination(
        label = "Sumber",
        route = SourcesRoute,
        selectedIcon = Icons.Filled.Link,
        unselectedIcon = Icons.Outlined.Link,
        testTag = "nav_sources",
      ),
      TopLevelDestination(
        label = "Koleksi",
        route = LibraryRoute,
        selectedIcon = Icons.Filled.Bookmarks,
        unselectedIcon = Icons.Outlined.Bookmarks,
        testTag = "nav_library",
      ),
    )

  val isTopLevelScreen =
    currentDestination?.let { dest ->
      dest.hasRoute<HomeRoute>() || dest.hasRoute<SourcesRoute>() || dest.hasRoute<LibraryRoute>()
    } ?: true

  val useNavRail = widthSizeClass != WindowWidthSizeClass.Compact

  Scaffold(
    containerColor = ObsidianBackground,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    bottomBar = {
      if (isTopLevelScreen && !useNavRail) {
        NavigationBar(
          containerColor = ObsidianSurface,
          windowInsets = WindowInsets.navigationBars,
        ) {
          topDestinations.forEach { item ->
            val selected =
              currentDestination?.hierarchy?.any { it.hasRoute(item.route::class) } == true
            NavigationBarItem(
              selected = selected,
              onClick = {
                navController.navigate(item.route) {
                  popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                  launchSingleTop = true
                  restoreState = true
                }
              },
              icon = {
                Icon(
                  imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                  contentDescription = item.label,
                )
              },
              label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
              colors =
                NavigationBarItemDefaults.colors(
                  selectedIconColor = OnCyanContainer,
                  selectedTextColor = ElectricCyan,
                  indicatorColor = CyanContainer,
                ),
              modifier = Modifier.testTag(item.testTag),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (isTopLevelScreen && useNavRail) {
        NavigationRail(containerColor = ObsidianSurface) {
          topDestinations.forEach { item ->
            val selected =
              currentDestination?.hierarchy?.any { it.hasRoute(item.route::class) } == true
            NavigationRailItem(
              selected = selected,
              onClick = {
                navController.navigate(item.route) {
                  popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                  launchSingleTop = true
                  restoreState = true
                }
              },
              icon = {
                Icon(
                  imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                  contentDescription = item.label,
                )
              },
              label = { Text(item.label) },
              colors =
                NavigationRailItemDefaults.colors(
                  selectedIconColor = OnCyanContainer,
                  selectedTextColor = ElectricCyan,
                  indicatorColor = CyanContainer,
                ),
              modifier = Modifier.testTag(item.testTag),
            )
          }
        }
      }

      NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = Modifier.weight(1f).fillMaxSize(),
      ) {
        composable<HomeRoute> {
          HomeScreen(
            uiState = uiState,
            widthSizeClass = widthSizeClass,
            adBlockEnabled = uiState.preferences.adBlockEnabled,
            onSelectSource = viewModel::selectSource,
            onUrlChanged = viewModel::onUrlInputChanged,
            onSubmitUrl = { viewModel.resolveAndLoadLink() },
            onRefreshSource = {
              val url = uiState.activeSource?.url ?: uiState.urlInput
              viewModel.resolveAndLoadLink(url, autoLaunchDirect = false)
            },
            onCategorySelected = viewModel::onCategorySelected,
            onSearchQueryChanged = viewModel::onSearchQueryChanged,
            onPlayChannel = viewModel::playChannel,
            onCopyText = copyWithFeedback,
            onCopyActiveM3u = {
              val active = uiState.activeSource
              if (active != null) {
                viewModel.copyM3uPlaylistForSource(active) { m3uText ->
                  copyWithFeedback("Playlist M3U (${active.title})", m3uText)
                }
              }
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onOpenWebPortal = viewModel::openActiveSourceInWebPortal,
          )
        }

        composable<SourcesRoute> {
          SourcesScreen(
            uiState = uiState,
            onSelectSource = { source ->
              viewModel.selectSource(source)
              navController.navigate(HomeRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
              }
            },
            onRefreshSource = { source ->
              viewModel.resolveAndLoadLink(source.url, source.title, autoLaunchDirect = false)
            },
            onOpenSourceWeb = { source ->
              viewModel.openUrlInWebPortal(source.title, source.resolvedUrl)
            },
            onCopySourceUrl = { source ->
              copyWithFeedback("Link ${source.title}", source.url)
            },
            onCopySourceM3u = { source ->
              viewModel.copyM3uPlaylistForSource(source) { m3uText ->
                copyWithFeedback("Playlist M3U (${source.title})", m3uText)
              }
            },
            onDeleteSource = viewModel::deleteSource,
            onAddSource = { title, url ->
              viewModel.resolveAndLoadLink(url, title, autoLaunchDirect = false)
            },
          )
        }

        composable<LibraryRoute> {
          LibraryScreen(
            uiState = uiState,
            widthSizeClass = widthSizeClass,
            onPlayChannel = viewModel::playChannel,
            onCopyChannelLink = { channel ->
              copyWithFeedback(channel.title, channel.streamUrl)
            },
            onToggleFavorite = viewModel::toggleFavorite,
          )
        }

        composable<NativePlayerRoute> { entry ->
          val args = entry.toRoute<NativePlayerRoute>()
          NativeStreamPlayerScreen(
            initialTitle = args.title,
            initialStreamUrl = args.streamUrl,
            userAgent = args.userAgent,
            referrer = args.referrer,
            isLiveInitial = args.isLive,
            startPositionMs = args.startPositionMs,
            playlistChannels = uiState.allChannelsForSource,
            initialResizeModeIndex = uiState.preferences.resizeModeIndex,
            initialSpeed = uiState.preferences.playbackSpeed,
            onResizeModeChanged = viewModel::updateResizeMode,
            onSpeedChanged = viewModel::updatePlaybackSpeed,
            onToggleFavorite = viewModel::toggleFavorite,
            onSaveProgress = viewModel::savePlaybackProgress,
            onOpenWebFallback = { title, url ->
              navController.popBackStack()
              navController.navigate(WebPlayerRoute(title = title, url = url))
            },
            onBack = { navController.popBackStack() },
          )
        }

        composable<WebPlayerRoute> { entry ->
          val args = entry.toRoute<WebPlayerRoute>()
          WebOttPlayerScreen(
            initialTitle = args.title,
            initialUrl = args.url,
            adBlockEnabled = uiState.preferences.adBlockEnabled,
            onToggleAdBlock = viewModel::toggleAdBlock,
            onStreamDetected = { title, streamUrl ->
              viewModel.onWebStreamSniffed(title, streamUrl, args.url)
            },
            onPlayDetectedStream = { title, streamUrl, userAgent, referrer ->
              navController.navigate(
                NativePlayerRoute(
                  title = title,
                  streamUrl = streamUrl,
                  userAgent = userAgent,
                  referrer = referrer,
                  isLive = streamUrl.contains(".m3u8", true) || streamUrl.contains(".mpd", true),
                )
              )
            },
            onBack = { navController.popBackStack() },
          )
        }
      }
    }
  }
}
