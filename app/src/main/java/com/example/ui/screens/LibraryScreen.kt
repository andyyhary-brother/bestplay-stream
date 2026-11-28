package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelItemEntity
import com.example.ui.components.ChannelCard
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.OnCyanContainer
import com.example.ui.viewmodel.OttUiState

@Composable
fun LibraryScreen(
  uiState: OttUiState,
  widthSizeClass: WindowWidthSizeClass,
  onPlayChannel: (ChannelItemEntity) -> Unit,
  onCopyChannelLink: (ChannelItemEntity) -> Unit,
  onToggleFavorite: (ChannelItemEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  val tabs = listOf("Favorit (${uiState.favorites.size})", "Riwayat (${uiState.recents.size})")
  val items = if (selectedTab == 0) uiState.favorites else uiState.recents

  val columns =
    when (widthSizeClass) {
      WindowWidthSizeClass.Expanded -> 4
      WindowWidthSizeClass.Medium -> 3
      else -> 2
    }

  Box(modifier = modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize().widthIn(max = 1100.dp),
    ) {
      item(span = { GridItemSpan(maxLineSpan) }) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = "Koleksi Saya",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )

          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, label ->
              SegmentedButton(
                selected = selectedTab == index,
                onClick = { selectedTab = index },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                colors =
                  SegmentedButtonDefaults.colors(
                    activeContainerColor = CyanContainer,
                    activeContentColor = OnCyanContainer,
                  ),
                modifier = Modifier.testTag("library_tab_$index"),
              ) {
                Text(label)
              }
            }
          }
        }
      }

      if (items.isEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = ObsidianSurfaceContainer,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
          ) {
            Column(
              modifier = Modifier.padding(32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector =
                  if (selectedTab == 0) Icons.Filled.FavoriteBorder else Icons.Filled.History,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(44.dp),
              )
              Text(
                text =
                  if (selectedTab == 0) "Belum Ada Saluran Favorit"
                  else "Belum Ada Riwayat Tontonan",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (selectedTab == 0)
                    "Ketuk ikon hati pada saluran untuk menyimpannya di sini."
                  else "Saluran atau video yang pernah diputar akan muncul di sini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(items, key = { "${selectedTab}_${it.id}_${it.streamUrl}" }) { channel ->
          ChannelCard(
            channel = channel,
            onPlayClick = { onPlayChannel(channel) },
            onCopyLinkClick = { onCopyChannelLink(channel) },
            onFavoriteClick = { onToggleFavorite(channel) },
          )
        }
      }
    }
  }
}
