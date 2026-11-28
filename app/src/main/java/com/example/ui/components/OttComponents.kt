package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChannelItemEntity
import com.example.data.local.OttSourceType
import com.example.data.local.SavedSourceEntity
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.OnAmberContainer
import com.example.ui.theme.OnCyanContainer
import com.example.ui.theme.WarmAmber

@Composable
fun HeroOttBanner(
  activeSource: SavedSourceEntity?,
  channelCount: Int,
  isResolving: Boolean,
  onPlayNow: () -> Unit,
  onOpenWebPortal: () -> Unit,
  onCopySourceUrl: () -> Unit,
  onRefresh: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val sourceType =
    runCatching {
      OttSourceType.valueOf(activeSource?.sourceType ?: OttSourceType.WEB_PORTAL.name)
    }.getOrDefault(OttSourceType.WEB_PORTAL)

  Card(
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceContainer),
    modifier = modifier.fillMaxWidth().border(1.dp, ObsidianOutline, RoundedCornerShape(24.dp)),
  ) {
    Box(modifier = Modifier.fillMaxWidth().height(210.dp)) {
      Image(
        painter = painterResource(id = R.drawable.img_ott_hero_banner),
        contentDescription = "Latar cinema PlayLink OTT",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )

      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    ObsidianBackground.copy(alpha = 0.35f),
                    ObsidianBackground.copy(alpha = 0.78f),
                    ObsidianBackground.copy(alpha = 0.96f),
                  )
              )
            )
      )

      Column(
        modifier = Modifier.fillMaxSize().padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          SourceTypeBadge(sourceType = sourceType, count = channelCount)

          IconButton(
            onClick = onRefresh,
            enabled = !isResolving,
            modifier =
              Modifier.clip(CircleShape)
                .background(ObsidianBackground.copy(alpha = 0.6f))
                .minimumInteractiveComponentSize()
                .testTag("hero_refresh_button"),
          ) {
            if (isResolving) {
              CircularProgressIndicator(
                color = ElectricCyan,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
              )
            } else {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "Muat ulang sumber OTT",
                tint = Color.White,
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = activeSource?.title ?: "LK21 TV13 (Tanpa Iklan)",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = activeSource?.url ?: "https://tv13.lk21official.cc/",
              style = MaterialTheme.typography.labelMedium,
              color = ElectricCyan,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            IconButton(
              onClick = onCopySourceUrl,
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(ObsidianBackground.copy(alpha = 0.55f))
                  .testTag("hero_copy_url_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Salin link sumber OTT",
                tint = ElectricCyan,
                modifier = Modifier.size(16.dp),
              )
            }
          }

          Spacer(Modifier.height(4.dp))

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = onPlayNow,
              colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.testTag("hero_play_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(20.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text =
                  when {
                    channelCount > 0 -> "Putar Sekarang"
                    sourceType == OttSourceType.WEB_PORTAL -> "Buka OTT"
                    else -> "Putar Link"
                  },
                color = Color.Black,
                style = MaterialTheme.typography.labelLarge,
              )
            }

            OutlinedButton(
              onClick = onOpenWebPortal,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.testTag("hero_web_mode_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Language,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text("Mode Web", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
          }
        }
      }
    }
  }
}

@Composable
fun QuickLinkBar(
  urlInput: String,
  isResolving: Boolean,
  onUrlChanged: (String) -> Unit,
  onPasteClick: () -> Unit,
  onSubmitUrl: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = urlInput,
        onValueChange = onUrlChanged,
        singleLine = true,
        label = { Text("Tautan OTT / Film / M3U / HLS (.m3u8)") },
        placeholder = { Text("https://tv13.lk21official.cc/") },
        textStyle = MaterialTheme.typography.labelMedium,
        keyboardOptions =
          KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onSubmitUrl() }),
        trailingIcon = {
          IconButton(
            onClick = onPasteClick,
            modifier = Modifier.testTag("paste_url_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.ContentPaste,
              contentDescription = "Tempel tautan dari papan klip",
              tint = ElectricCyan,
            )
          }
        },
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = ElectricCyan,
            unfocusedBorderColor = ObsidianOutline,
            focusedContainerColor = ObsidianSurface,
            unfocusedContainerColor = ObsidianSurface,
          ),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.weight(1f).testTag("ott_url_input"),
      )

      Button(
        onClick = onSubmitUrl,
        enabled = !isResolving,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = WarmAmber),
        modifier = Modifier.height(56.dp).testTag("load_link_button"),
      ) {
        if (isResolving) {
          CircularProgressIndicator(
            color = Color.Black,
            strokeWidth = 2.dp,
            modifier = Modifier.size(20.dp),
          )
        } else {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = "Muat dan Putar",
            tint = Color.Black,
          )
        }
      }
    }
  }
}

@Composable
fun ChannelCard(
  channel: ChannelItemEntity,
  onPlayClick: () -> Unit,
  onCopyLinkClick: () -> Unit,
  onFavoriteClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = ObsidianSurfaceContainer),
    modifier =
      modifier
        .fillMaxWidth()
        .tvFocusHighlight(
          shape = RoundedCornerShape(18.dp),
          unfocusedBorderColor = ObsidianOutline.copy(alpha = 0.7f),
        )
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onPlayClick)
        .testTag("channel_card_${channel.id}"),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Box(
          modifier =
            Modifier.size(48.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(
                Brush.linearGradient(
                  colors = listOf(ObsidianSurfaceHigh, CyanContainer.copy(alpha = 0.8f))
                )
              ),
          contentAlignment = Alignment.Center,
        ) {
          if (!channel.logoUrl.isNullOrBlank()) {
            AsyncImage(
              model = channel.logoUrl,
              contentDescription = "Logo ${channel.title}",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize().padding(6.dp),
            )
          } else {
            Icon(
              imageVector = if (channel.isLive) Icons.Filled.LiveTv else Icons.Filled.Tv,
              contentDescription = null,
              tint = ElectricCyan,
              modifier = Modifier.size(24.dp),
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onCopyLinkClick,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("copy_channel_${channel.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.ContentCopy,
              contentDescription = "Salin link ${channel.title}",
              tint = ElectricCyan,
              modifier = Modifier.size(19.dp),
            )
          }
          IconButton(
            onClick = onFavoriteClick,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("favorite_channel_${channel.id}"),
          ) {
            Icon(
              imageVector =
                if (channel.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
              contentDescription = if (channel.isFavorite) "Hapus dari favorit" else "Tambah favorit",
              tint = if (channel.isFavorite) LiveCoral else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = channel.title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (channel.isLive) {
            LivePill()
          }
          Text(
            text = channel.groupTitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      if (!channel.isLive && channel.durationMs > 0L && channel.lastPositionMs > 0L) {
        val progress = (channel.lastPositionMs.toFloat() / channel.durationMs.toFloat()).coerceIn(0f, 1f)
        LinearProgressIndicator(
          progress = { progress },
          color = ElectricCyan,
          trackColor = ObsidianSurfaceHigh,
          modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
        )
      }
    }
  }
}

@Composable
fun LivePill() {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      Modifier.clip(RoundedCornerShape(6.dp))
        .background(LiveCoral.copy(alpha = 0.16f))
        .padding(horizontal = 6.dp, vertical = 2.dp),
  ) {
    Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(LiveCoral))
    Text(
      text = "LIVE",
      style = MaterialTheme.typography.labelSmall,
      color = LiveCoral,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
fun SourceTypeBadge(sourceType: OttSourceType, count: Int) {
  val (label, bg, fg) =
    when (sourceType) {
      OttSourceType.M3U_PLAYLIST ->
        Triple(
          if (count > 0) "M3U • $count Saluran" else "Playlist M3U",
          CyanContainer,
          OnCyanContainer,
        )
      OttSourceType.JSON_CATALOG ->
        Triple("Katalog OTT • $count", CyanContainer, OnCyanContainer)
      OttSourceType.DIRECT_STREAM ->
        Triple("Stream Langsung", AmberContainer, OnAmberContainer)
      OttSourceType.WEB_PORTAL ->
        Triple(
          if (count > 0) "Portal Web • $count Stream" else "Portal Web OTT",
          AmberContainer,
          OnAmberContainer,
        )
    }

  Surface(
    color = bg.copy(alpha = 0.92f),
    shape = RoundedCornerShape(10.dp),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = fg,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    )
  }
}
