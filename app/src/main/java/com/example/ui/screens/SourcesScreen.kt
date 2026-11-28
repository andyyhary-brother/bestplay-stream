package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.OttSourceType
import com.example.data.local.SavedSourceEntity
import com.example.ui.components.SourceTypeBadge
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.OnCyanContainer
import com.example.ui.viewmodel.OttUiState

@Composable
fun SourcesScreen(
  uiState: OttUiState,
  onSelectSource: (SavedSourceEntity) -> Unit,
  onRefreshSource: (SavedSourceEntity) -> Unit,
  onOpenSourceWeb: (SavedSourceEntity) -> Unit,
  onCopySourceUrl: (SavedSourceEntity) -> Unit,
  onCopySourceM3u: (SavedSourceEntity) -> Unit,
  onDeleteSource: (SavedSourceEntity) -> Unit,
  onAddSource: (title: String, url: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddDialog by remember { mutableStateOf(false) }

  Box(modifier = modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Sumber & Tautan OTT",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Kelola tautan portal OTT, playlist M3U/M3U8, dan stream langsung Anda.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      items(uiState.sources, key = { it.id }) { source ->
        val isActive = uiState.activeSource?.id == source.id
        val sourceType =
          runCatching { OttSourceType.valueOf(source.sourceType) }
            .getOrDefault(OttSourceType.WEB_PORTAL)

        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceContainer),
          modifier =
            Modifier.fillMaxWidth()
              .tvFocusHighlight(
                shape = RoundedCornerShape(18.dp),
                unfocusedBorderColor = if (isActive) ElectricCyan else ObsidianOutline,
              )
              .clip(RoundedCornerShape(18.dp))
              .clickable { onSelectSource(source) }
              .testTag("source_card_${source.id}"),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                SourceTypeBadge(sourceType = sourceType, count = source.itemCount)
                if (source.isDefault) {
                  Surface(color = CyanContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                      text = "Utama",
                      style = MaterialTheme.typography.labelSmall,
                      color = OnCyanContainer,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }
              }

              if (isActive) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = "Sumber Aktif",
                  tint = ElectricCyan,
                )
              }
            }

            Text(
              text = source.title,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )

            Text(
              text = source.url,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                  onClick = { onCopySourceUrl(source) },
                  modifier = Modifier.testTag("copy_url_source_${source.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = null,
                    tint = ElectricCyan,
                    modifier = Modifier.size(17.dp),
                  )
                  Spacer(Modifier.width(4.dp))
                  Text("Salin Link", color = ElectricCyan)
                }

                if (source.itemCount > 0) {
                  TextButton(
                    onClick = { onCopySourceM3u(source) },
                    modifier = Modifier.testTag("copy_m3u_source_${source.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                      contentDescription = null,
                      tint = ElectricCyan,
                      modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Salin M3U", color = ElectricCyan)
                  }
                }
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = { onOpenSourceWeb(source) },
                  modifier =
                    Modifier.minimumInteractiveComponentSize().testTag("open_web_source_${source.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Language,
                    contentDescription = "Buka dalam Mode Web",
                    tint = Color.White,
                  )
                }

                IconButton(
                  onClick = { onRefreshSource(source) },
                  modifier =
                    Modifier.minimumInteractiveComponentSize().testTag("refresh_source_${source.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Muat ulang sumber",
                    tint = ElectricCyan,
                  )
                }

                if (!source.isDefault) {
                  IconButton(
                    onClick = { onDeleteSource(source) },
                    modifier =
                      Modifier.minimumInteractiveComponentSize().testTag("delete_source_${source.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.DeleteOutline,
                      contentDescription = "Hapus sumber",
                      tint = LiveCoral,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    FloatingActionButton(
      onClick = { showAddDialog = true },
      containerColor = ElectricCyan,
      contentColor = Color.Black,
      modifier =
        Modifier.align(Alignment.BottomEnd)
          .padding(20.dp)
          .testTag("add_source_fab"),
    ) {
      Icon(Icons.Filled.Add, contentDescription = "Tambah tautan OTT")
    }
  }

  if (showAddDialog) {
    AddOttSourceDialog(
      onDismiss = { showAddDialog = false },
      onConfirm = { title, url ->
        showAddDialog = false
        onAddSource(title, url)
      },
    )
  }
}

@Composable
private fun AddOttSourceDialog(
  onDismiss: () -> Unit,
  onConfirm: (title: String, url: String) -> Unit,
) {
  var title by remember { mutableStateOf("") }
  var url by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = ObsidianSurface,
    title = { Text("Tambah Tautan OTT / Playlist") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Nama Sumber (opsional)") },
          placeholder = { Text("Misal: TV Favorit / BestPlay") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("dialog_source_title_input"),
        )
        OutlinedTextField(
          value = url,
          onValueChange = { url = it },
          label = { Text("URL Tautan") },
          placeholder = { Text("https://...") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("dialog_source_url_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(title, url) },
        enabled = url.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
        modifier = Modifier.testTag("dialog_save_source_button"),
      ) {
        Text("Muat & Simpan", color = Color.Black)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Batal")
      }
    },
  )
}
