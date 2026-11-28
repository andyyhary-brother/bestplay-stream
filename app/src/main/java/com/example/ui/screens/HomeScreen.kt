package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChannelItemEntity
import com.example.data.local.SavedSourceEntity
import com.example.ui.components.ChannelCard
import com.example.ui.components.HeroOttBanner
import com.example.ui.components.QuickLinkBar
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.OnCyanContainer
import com.example.ui.theme.WarmAmber
import com.example.ui.viewmodel.OttUiState

@Composable
fun HomeScreen(
  uiState: OttUiState,
  widthSizeClass: WindowWidthSizeClass,
  adBlockEnabled: Boolean,
  onSelectSource: (SavedSourceEntity) -> Unit,
  onUrlChanged: (String) -> Unit,
  onSubmitUrl: () -> Unit,
  onRefreshSource: () -> Unit,
  onCategorySelected: (String) -> Unit,
  onSearchQueryChanged: (String) -> Unit,
  onPlayChannel: (ChannelItemEntity) -> Unit,
  onCopyText: (label: String, text: String) -> Unit,
  onCopyActiveM3u: () -> Unit,
  onToggleFavorite: (ChannelItemEntity) -> Unit,
  onOpenWebPortal: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val clipboardManager = LocalClipboardManager.current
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
        HeroOttBanner(
          activeSource = uiState.activeSource,
          channelCount = uiState.allChannelsForSource.size,
          isResolving = uiState.isResolving,
          onPlayNow = {
            val firstChannel = uiState.allChannelsForSource.firstOrNull()
            if (firstChannel != null) {
              onPlayChannel(firstChannel)
            } else {
              onOpenWebPortal()
            }
          },
          onOpenWebPortal = onOpenWebPortal,
          onCopySourceUrl = {
            val source = uiState.activeSource
            val targetUrl = source?.url ?: uiState.urlInput
            onCopyText(source?.title ?: "Tautan OTT", targetUrl)
          },
          onRefresh = onRefreshSource,
        )
      }

      item(span = { GridItemSpan(maxLineSpan) }) {
        QuickLinkBar(
          urlInput = uiState.urlInput,
          isResolving = uiState.isResolving,
          onUrlChanged = onUrlChanged,
          onPasteClick = {
            val pasted = clipboardManager.getText()?.text?.trim()
            if (!pasted.isNullOrEmpty()) {
              onUrlChanged(pasted)
            }
          },
          onSubmitUrl = onSubmitUrl,
        )
      }

      if (uiState.sources.isNotEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(uiState.sources, key = { it.id }) { source ->
              val selected = uiState.activeSource?.id == source.id
              FilterChip(
                selected = selected,
                onClick = { onSelectSource(source) },
                label = {
                  Text(
                    text = source.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = CyanContainer,
                    selectedLabelColor = OnCyanContainer,
                    containerColor = ObsidianSurfaceContainer,
                  ),
                modifier =
                  Modifier.tvFocusHighlight(RoundedCornerShape(10.dp))
                    .testTag("quick_source_chip_${source.id}"),
              )
            }
          }
        }
      }

      // Status / Error Banner
      if (uiState.errorMessage != null || uiState.statusMessage != null) {
        item(span = { GridItemSpan(maxLineSpan) }) {
          val isError = uiState.errorMessage != null
          Surface(
            shape = RoundedCornerShape(16.dp),
            color =
              if (isError) LiveCoral.copy(alpha = 0.14f)
              else ObsidianSurfaceContainer,
            modifier =
              Modifier.fillMaxWidth()
                .border(
                  1.dp,
                  if (isError) LiveCoral.copy(alpha = 0.45f) else ObsidianOutline,
                  RoundedCornerShape(16.dp),
                ),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = if (isError) Icons.Filled.WarningAmber else Icons.Filled.Info,
                contentDescription = null,
                tint = if (isError) LiveCoral else ElectricCyan,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = uiState.errorMessage ?: uiState.statusMessage.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              if (isError && uiState.canFallbackToWebMode) {
                TextButton(
                  onClick = onOpenWebPortal,
                  modifier = Modifier.testTag("error_web_fallback_button"),
                ) {
                  Text("Buka Web", color = WarmAmber)
                }
              }
            }
          }
        }
      }

      // Search & Category Filters when playlist/streams exist
      if (uiState.allChannelsForSource.isNotEmpty()) {
        item(span = { GridItemSpan(maxLineSpan) }) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = uiState.searchQuery,
              onValueChange = onSearchQueryChanged,
              singleLine = true,
              placeholder = { Text("Cari saluran atau film...") },
              leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = ElectricCyan)
              },
              trailingIcon = {
                AnimatedVisibility(visible = uiState.searchQuery.isNotEmpty()) {
                  IconButton(onClick = { onSearchQueryChanged("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = "Hapus pencarian")
                  }
                }
              },
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedBorderColor = ElectricCyan,
                  unfocusedBorderColor = ObsidianOutline,
                  focusedContainerColor = ObsidianSurface,
                  unfocusedContainerColor = ObsidianSurface,
                ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth().testTag("channel_search_input"),
            )

            if (uiState.categories.size > 1) {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.categories) { category ->
                  val selected = category == uiState.selectedCategory
                  FilterChip(
                    selected = selected,
                    onClick = { onCategorySelected(category) },
                    label = { Text(category, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CyanContainer,
                        selectedLabelColor = OnCyanContainer,
                        containerColor = ObsidianSurfaceContainer,
                      ),
                    modifier = Modifier.testTag("category_chip_$category"),
                  )
                }
              }
            }
          }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(
                text = "Daftar Saluran & Media",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "${uiState.filteredChannels.size} item",
                style = MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
              )
            }
            TextButton(
              onClick = onCopyActiveM3u,
              modifier = Modifier.testTag("home_copy_m3u_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text("Salin M3U", color = ElectricCyan)
            }
          }
        }

        if (uiState.filteredChannels.isEmpty()) {
          item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = ObsidianSurfaceContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.LiveTv,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(36.dp),
                )
                Text(
                  text = "Saluran tidak ditemukan untuk pencarian \"${uiState.searchQuery}\"",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(
            items = uiState.filteredChannels,
            key = { "${it.id}_${it.streamUrl}" },
          ) { channel ->
            ChannelCard(
              channel = channel,
              onPlayClick = { onPlayChannel(channel) },
              onCopyLinkClick = { onCopyText(channel.title, channel.streamUrl) },
              onFavoriteClick = { onToggleFavorite(channel) },
            )
          }
        }
      } else {
        // Web Portal / Link Player Ready State
        item(span = { GridItemSpan(maxLineSpan) }) {
          Surface(
            shape = RoundedCornerShape(22.dp),
            color = ObsidianSurfaceContainer,
            modifier =
              Modifier.fillMaxWidth()
                .border(1.dp, ObsidianOutline, RoundedCornerShape(22.dp)),
          ) {
            Column(
              modifier = Modifier.padding(22.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(58.dp)
                    .background(CyanContainer, RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.PlayCircleOutline,
                  contentDescription = null,
                  tint = ElectricCyan,
                  modifier = Modifier.size(34.dp),
                )
              }
              Text(
                text = "Portal Web & Pemutar Tautan Siap",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Surface(
                color = if (adBlockEnabled) CyanContainer else ObsidianSurface,
                shape = RoundedCornerShape(10.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.GppGood,
                    contentDescription = null,
                    tint = if (adBlockEnabled) ElectricCyan else WarmAmber,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text =
                      if (adBlockEnabled) "AdBlock Aktif • Tanpa Iklan & Popup"
                      else "AdBlock Nonaktif",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (adBlockEnabled) OnCyanContainer else WarmAmber,
                  )
                }
              }
              Text(
                text =
                  "Tautan aktif akan diputar melalui pemutar Web OTT tanpa iklan yang mendukung layar penuh, kursor remote TV STB, serta deteksi otomatis stream HLS (.m3u8) dan MP4 ke ExoPlayer.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Button(
                onClick = onOpenWebPortal,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                shape = RoundedCornerShape(14.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .height(48.dp)
                    .tvFocusHighlight(RoundedCornerShape(14.dp))
                    .testTag("open_web_ott_cta"),
              ) {
                Icon(Icons.Filled.Language, contentDescription = null, tint = Color.Black)
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Buka Pemutar Web OTT",
                  color = Color.Black,
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
          }
        }
      }
    }
  }
}
