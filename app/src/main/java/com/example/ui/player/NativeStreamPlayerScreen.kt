package com.example.ui.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.data.local.ChannelItemEntity
import com.example.data.network.StreamProbe
import com.example.data.network.StreamProbeResult
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LiveCoral
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.WarmAmber
import java.util.Locale
import kotlinx.coroutines.delay

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun NativeStreamPlayerScreen(
  initialTitle: String,
  initialStreamUrl: String,
  userAgent: String?,
  referrer: String?,
  isLiveInitial: Boolean,
  startPositionMs: Long,
  playlistChannels: List<ChannelItemEntity>,
  initialResizeModeIndex: Int,
  initialSpeed: Float,
  onResizeModeChanged: (Int) -> Unit,
  onSpeedChanged: (Float) -> Unit,
  onToggleFavorite: (ChannelItemEntity) -> Unit,
  onSaveProgress: (streamUrl: String, positionMs: Long, durationMs: Long) -> Unit,
  onOpenWebFallback: (title: String, url: String) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val activity = remember(context) { context.findActivity() }

  val copyStreamLink: (String, String) -> Unit = { label, url ->
    clipboardManager.setText(AnnotatedString(url))
    Toast.makeText(context, "Link disalin: $label", Toast.LENGTH_SHORT).show()
  }

  var currentTitle by remember(initialStreamUrl) { mutableStateOf(initialTitle) }
  var currentStreamUrl by remember(initialStreamUrl) { mutableStateOf(initialStreamUrl) }
  var currentUserAgent by remember(initialStreamUrl) { mutableStateOf(userAgent) }
  var currentReferrer by remember(initialStreamUrl) { mutableStateOf(referrer) }
  var currentIsLive by remember(initialStreamUrl) { mutableStateOf(isLiveInitial) }

  var showControls by remember { mutableStateOf(true) }
  var isLocked by remember { mutableStateOf(false) }
  var isFullscreen by remember { mutableStateOf(false) }
  var isBuffering by remember { mutableStateOf(true) }
  var isPlaying by remember { mutableStateOf(false) }
  var playerError by remember { mutableStateOf<String?>(null) }
  var playerErrorDetail by remember { mutableStateOf<String?>(null) }
  var videoResolutionLabel by remember { mutableStateOf<String?>(null) }

  var retryTrigger by remember { mutableIntStateOf(0) }
  var forcedHlsFallback by remember(currentStreamUrl, retryTrigger) { mutableStateOf(false) }
  var playableSpec by remember(currentStreamUrl, retryTrigger) {
    mutableStateOf<StreamProbeResult.Playable?>(null)
  }

  var currentPositionMs by remember { mutableLongStateOf(startPositionMs) }
  var durationMs by remember { mutableLongStateOf(0L) }
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubPositionMs by remember { mutableLongStateOf(0L) }

  var resizeModeIndex by remember { mutableIntStateOf(initialResizeModeIndex.coerceIn(0, 2)) }
  var playbackSpeed by remember { mutableFloatStateOf(initialSpeed) }
  var showChannelDrawer by remember { mutableStateOf(false) }

  val currentChannelEntity =
    remember(currentStreamUrl, playlistChannels) {
      playlistChannels.find { it.streamUrl == currentStreamUrl }
    }
  val currentChannelIndex =
    remember(currentStreamUrl, playlistChannels) {
      playlistChannels.indexOfFirst { it.streamUrl == currentStreamUrl }
    }

  val resizeModes =
    listOf(
      AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
      AspectRatioFrameLayout.RESIZE_MODE_FILL to "Fill",
      AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
    )
  val speedOptions = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

  // Probe the stream URL first to clean pipe headers, follow redirects, detect HLS/DASH, or detect HTML pages
  LaunchedEffect(currentStreamUrl, currentUserAgent, currentReferrer, retryTrigger) {
    isBuffering = true
    playerError = null
    playerErrorDetail = null
    when (val probe = StreamProbe.probe(currentStreamUrl, currentUserAgent, currentReferrer)) {
      is StreamProbeResult.Playable -> {
        playableSpec = probe
      }
      is StreamProbeResult.HtmlPage -> {
        if (probe.extractedStreamUrl != null) {
          playableSpec =
            StreamProbeResult.Playable(
              finalUrl = probe.extractedStreamUrl,
              mimeType = StreamProbe.inferMimeTypeFromUrl(probe.extractedStreamUrl),
              userAgent = currentUserAgent,
              referrer = probe.finalUrl,
              origin = null,
              cookie = null,
            )
        } else {
          isBuffering = false
          playerError =
            "Tautan ini membuka halaman web OTT, bukan stream video langsung. Gunakan Mode Web untuk memutarnya."
          playerErrorDetail = "URL: ${probe.finalUrl}\nTipe: Halaman HTML (${probe.title ?: "Web Portal"})"
        }
      }
      is StreamProbeResult.HttpError -> {
        isBuffering = false
        playerError = probe.message
        playerErrorDetail = "HTTP ${probe.statusCode}\nURL: ${probe.finalUrl}"
      }
      is StreamProbeResult.NetworkError -> {
        // Fallback to direct ExoPlayer attempt if OkHttp probe hits an unusual socket case
        val parsed = StreamProbe.parsePipeHeaders(currentStreamUrl, currentUserAgent, currentReferrer)
        playableSpec =
          StreamProbeResult.Playable(
            finalUrl = parsed.cleanUrl,
            mimeType = StreamProbe.inferMimeTypeFromUrl(parsed.cleanUrl),
            userAgent = parsed.userAgent,
            referrer = parsed.referrer,
            origin = parsed.origin,
            cookie = parsed.cookie,
          )
      }
    }
  }

  val exoPlayer =
    remember(playableSpec, forcedHlsFallback) {
      val spec = playableSpec
      val parsedFallback =
        StreamProbe.parsePipeHeaders(currentStreamUrl, currentUserAgent, currentReferrer)
      val effectiveUrl = spec?.finalUrl ?: parsedFallback.cleanUrl
      val effectiveUa =
        spec?.userAgent?.takeIf { it.isNotBlank() }
          ?: parsedFallback.userAgent?.takeIf { it.isNotBlank() }
          ?: "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

      val headers = mutableMapOf<String, String>()
      (spec?.referrer ?: parsedFallback.referrer)?.takeIf { it.isNotBlank() }?.let {
        headers["Referer"] = it
      }
      (spec?.origin ?: parsedFallback.origin)?.takeIf { it.isNotBlank() }?.let {
        headers["Origin"] = it
      }
      (spec?.cookie ?: parsedFallback.cookie)?.takeIf { it.isNotBlank() }?.let {
        headers["Cookie"] = it
      }

      val httpFactory =
        DefaultHttpDataSource.Factory()
          .setAllowCrossProtocolRedirects(true)
          .setConnectTimeoutMs(15_000)
          .setReadTimeoutMs(20_000)
          .setUserAgent(effectiveUa)
      if (headers.isNotEmpty()) {
        httpFactory.setDefaultRequestProperties(headers)
      }

      ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
        .build()
        .apply {
          if (spec != null) {
            val effectiveMime =
              if (forcedHlsFallback) MimeTypes.APPLICATION_M3U8 else spec.mimeType
            val mediaItemBuilder = MediaItem.Builder().setUri(effectiveUrl)
            if (effectiveMime != null) {
              mediaItemBuilder.setMimeType(effectiveMime)
            }
            setMediaItem(mediaItemBuilder.build())
            setPlaybackSpeed(playbackSpeed)
            if (startPositionMs > 0L && currentStreamUrl == initialStreamUrl) {
              seekTo(startPositionMs)
            }
            playWhenReady = true
            prepare()
          }
        }
    }

  // Handle orientation & immersive bars for fullscreen mode
  LaunchedEffect(isFullscreen) {
    val window = activity?.window ?: return@LaunchedEffect
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    if (isFullscreen) {
      activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
      controller.hide(WindowInsetsCompat.Type.systemBars())
      controller.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    } else {
      activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
      controller.show(WindowInsetsCompat.Type.systemBars())
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      activity?.let { act ->
        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
    }
  }

  DisposableEffect(exoPlayer) {
    val listener =
      object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
          isPlaying = playing
        }

        override fun onPlaybackStateChanged(state: Int) {
          isBuffering = state == Player.STATE_BUFFERING
          if (state == Player.STATE_READY) {
            playerError = null
            playerErrorDetail = null
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (exoPlayer.isCurrentMediaItemLive) {
              currentIsLive = true
            }
          }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
          if (videoSize.height > 0) {
            videoResolutionLabel = "${videoSize.height}p"
          }
        }

        override fun onPlayerError(error: PlaybackException) {
          val currentSpec = playableSpec
          val canRetryAsHls =
            !forcedHlsFallback &&
              currentSpec != null &&
              currentSpec.mimeType == null &&
              (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
                error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED)
          if (canRetryAsHls) {
            forcedHlsFallback = true
            return
          }

          isBuffering = false
          val (friendly, detail) = formatPlaybackError(error, currentSpec?.finalUrl ?: currentStreamUrl)
          playerError = friendly
          playerErrorDetail = detail
        }
      }
    exoPlayer.addListener(listener)

    val lifecycleObserver = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
        Lifecycle.Event.ON_STOP -> {
          onSaveProgress(
            currentStreamUrl,
            exoPlayer.currentPosition.coerceAtLeast(0L),
            exoPlayer.duration.coerceAtLeast(0L),
          )
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

    onDispose {
      onSaveProgress(
        currentStreamUrl,
        exoPlayer.currentPosition.coerceAtLeast(0L),
        exoPlayer.duration.coerceAtLeast(0L),
      )
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      exoPlayer.removeListener(listener)
      exoPlayer.release()
    }
  }

  // Periodic position poll
  LaunchedEffect(exoPlayer, isPlaying) {
    while (true) {
      if (!isScrubbing) {
        currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
        val dur = exoPlayer.duration
        if (dur > 0L) durationMs = dur
      }
      delay(500L)
    }
  }

  // Auto-hide HUD after 4 seconds while playing
  LaunchedEffect(showControls, isPlaying, isLocked) {
    if (showControls && isPlaying && !isLocked && playerError == null) {
      delay(4000L)
      showControls = false
    }
  }

  val rootFocusRequester = remember { FocusRequester() }
  LaunchedEffect(Unit) {
    runCatching { rootFocusRequester.requestFocus() }
  }

  BackHandler {
    if (isFullscreen) {
      isFullscreen = false
    } else {
      onBack()
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Color.Black)
        .focusRequester(rootFocusRequester)
        .focusable()
        .onPreviewKeyEvent { keyEvent ->
          if (keyEvent.type != KeyEventType.KeyDown || playerError != null) {
            return@onPreviewKeyEvent false
          }
          when (keyEvent.key) {
            Key.MediaPlayPause,
            Key.Spacebar -> {
              if (!isLocked) {
                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                showControls = true
                true
              } else false
            }
            Key.MediaPlay -> {
              if (!isLocked) {
                exoPlayer.play()
                showControls = true
                true
              } else false
            }
            Key.MediaPause -> {
              if (!isLocked) {
                exoPlayer.pause()
                showControls = true
                true
              } else false
            }
            Key.DirectionCenter,
            Key.Enter,
            Key.NumPadEnter -> {
              if (!showControls && !isLocked) {
                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                showControls = true
                true
              } else false
            }
            Key.MediaRewind -> {
              if (!isLocked) {
                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                showControls = true
                true
              } else false
            }
            Key.MediaFastForward -> {
              if (!isLocked) {
                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                showControls = true
                true
              } else false
            }
            Key.DirectionLeft -> {
              if (!showControls && !isLocked) {
                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                showControls = true
                true
              } else false
            }
            Key.DirectionRight -> {
              if (!showControls && !isLocked) {
                exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L)
                showControls = true
                true
              } else false
            }
            Key.DirectionUp,
            Key.DirectionDown -> {
              if (!showControls) {
                showControls = true
                true
              } else false
            }
            Key.ChannelUp -> {
              if (playlistChannels.size > 1 && currentChannelIndex in 0 until playlistChannels.lastIndex) {
                val next = playlistChannels[currentChannelIndex + 1]
                currentTitle = next.title
                currentStreamUrl = next.streamUrl
                currentUserAgent = next.userAgent
                currentReferrer = next.referrer
                currentIsLive = next.isLive
                playerError = null
                isBuffering = true
                showControls = true
                true
              } else false
            }
            Key.ChannelDown -> {
              if (playlistChannels.size > 1 && currentChannelIndex > 0) {
                val prev = playlistChannels[currentChannelIndex - 1]
                currentTitle = prev.title
                currentStreamUrl = prev.streamUrl
                currentUserAgent = prev.userAgent
                currentReferrer = prev.referrer
                currentIsLive = prev.isLive
                playerError = null
                isBuffering = true
                showControls = true
                true
              } else false
            }
            else -> false
          }
        }
        .pointerInput(isLocked) {
          detectTapGestures(
            onTap = { showControls = !showControls },
            onDoubleTap = { offset ->
              if (!isLocked) {
                val halfWidth = size.width / 2f
                val delta = if (offset.x < halfWidth) -10_000L else 10_000L
                val target = (exoPlayer.currentPosition + delta).coerceAtLeast(0L)
                exoPlayer.seekTo(target)
                showControls = true
              }
            },
          )
        }
  ) {
    AndroidView(
      factory = { ctx ->
        PlayerView(ctx).apply {
          useController = false
          layoutParams =
            FrameLayout.LayoutParams(
              ViewGroup.LayoutParams.MATCH_PARENT,
              ViewGroup.LayoutParams.MATCH_PARENT,
            )
          keepScreenOn = true
          player = exoPlayer
          resizeMode = resizeModes[resizeModeIndex].first
        }
      },
      update = { view ->
        if (view.player !== exoPlayer) {
          view.player = exoPlayer
        }
        view.resizeMode = resizeModes[resizeModeIndex].first
      },
      modifier = Modifier.fillMaxSize(),
    )

    if (isBuffering && playerError == null) {
      CircularProgressIndicator(
        color = ElectricCyan,
        strokeWidth = 3.dp,
        modifier = Modifier.align(Alignment.Center).size(48.dp),
      )
    }

    // Error state overlay
    if (playerError != null) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(ObsidianBackground.copy(alpha = 0.88f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = ObsidianSurface,
          tonalElevation = 8.dp,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.ErrorOutline,
              contentDescription = "Kesalahan Pemutaran",
              tint = LiveCoral,
              modifier = Modifier.size(44.dp),
            )
            Text(
              text = "Gagal Memutar Stream",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = playerError.orEmpty(),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!playerErrorDetail.isNullOrBlank()) {
              Surface(
                color = ObsidianSurfaceContainer,
                shape = RoundedCornerShape(12.dp),
                modifier =
                  Modifier.fillMaxWidth()
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(12.dp)),
              ) {
                Text(
                  text = playerErrorDetail.orEmpty(),
                  style = MaterialTheme.typography.labelSmall,
                  color = ElectricCyan.copy(alpha = 0.9f),
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(top = 8.dp),
            ) {
              Button(
                onClick = {
                  playerError = null
                  playerErrorDetail = null
                  isBuffering = true
                  retryTrigger++
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                modifier =
                  Modifier.tvFocusHighlight(RoundedCornerShape(24.dp))
                    .testTag("player_retry_button"),
              ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, tint = Color.Black)
                Spacer(Modifier.width(6.dp))
                Text("Coba Lagi", color = Color.Black)
              }
              OutlinedButton(
                onClick = { onOpenWebFallback(currentTitle, currentStreamUrl) },
                modifier =
                  Modifier.tvFocusHighlight(RoundedCornerShape(24.dp))
                    .testTag("player_web_fallback_button"),
              ) {
                Icon(Icons.Filled.Language, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Mode Web")
              }
              IconButton(
                onClick = {
                  copyStreamLink(currentTitle, playableSpec?.finalUrl ?: currentStreamUrl)
                },
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .tvFocusHighlight(CircleShape)
                    .testTag("player_error_copy_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.ContentCopy,
                  contentDescription = "Salin URL stream",
                  tint = ElectricCyan,
                )
              }
            }
          }
        }
      }
    }

    // Cinema HUD Controls
    AnimatedVisibility(
      visible = showControls && playerError == null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.fillMaxSize(),
    ) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    Color.Black.copy(alpha = 0.78f),
                    Color.Black.copy(alpha = 0.20f),
                    Color.Black.copy(alpha = 0.84f),
                  )
              )
            )
      ) {
        if (isLocked) {
          IconButton(
            onClick = { isLocked = false },
            modifier =
              Modifier.align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(16.dp)
                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                .minimumInteractiveComponentSize()
                .testTag("unlock_controls_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Lock,
              contentDescription = "Buka kunci kontrol",
              tint = WarmAmber,
            )
          }
        } else {
          // Top Bar
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = {
                if (isFullscreen) isFullscreen = false else onBack()
              },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("player_back_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Kembali",
                tint = Color.White,
              )
            }

            Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
              Text(
                text = currentTitle,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (currentIsLive) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier =
                      Modifier.clip(RoundedCornerShape(6.dp))
                        .background(LiveCoral.copy(alpha = 0.22f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                  ) {
                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(LiveCoral))
                    Text(
                      text = "LIVE",
                      style = MaterialTheme.typography.labelSmall,
                      color = LiveCoral,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
                videoResolutionLabel?.let { res ->
                  Text(
                    text = res,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan,
                    modifier =
                      Modifier.clip(RoundedCornerShape(6.dp))
                        .background(ElectricCyan.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
            }

            IconButton(
              onClick = {
                copyStreamLink(currentTitle, playableSpec?.finalUrl ?: currentStreamUrl)
              },
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("player_copy_link_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Salin link stream",
                tint = ElectricCyan,
              )
            }

            if (currentChannelEntity != null) {
              IconButton(
                onClick = { onToggleFavorite(currentChannelEntity) },
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("player_favorite_button"),
              ) {
                Icon(
                  imageVector =
                    if (currentChannelEntity.isFavorite) Icons.Filled.Favorite
                    else Icons.Filled.FavoriteBorder,
                  contentDescription = "Favoritkan saluran",
                  tint = if (currentChannelEntity.isFavorite) LiveCoral else Color.White,
                )
              }
            }

            if (playlistChannels.size > 1) {
              IconButton(
                onClick = { showChannelDrawer = true },
                modifier =
                  Modifier.minimumInteractiveComponentSize().testTag("player_channel_list_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                  contentDescription = "Daftar Saluran",
                  tint = Color.White,
                )
              }
            }
          }

          // Center Transport Controls
          Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (playlistChannels.size > 1 && currentChannelIndex > 0) {
              IconButton(
                onClick = {
                  val prev = playlistChannels[currentChannelIndex - 1]
                  currentTitle = prev.title
                  currentStreamUrl = prev.streamUrl
                  currentUserAgent = prev.userAgent
                  currentReferrer = prev.referrer
                  currentIsLive = prev.isLive
                  playerError = null
                  isBuffering = true
                },
                modifier =
                  Modifier.size(48.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    .tvFocusHighlight(CircleShape)
                    .testTag("player_prev_channel"),
              ) {
                Icon(
                  imageVector = Icons.Filled.SkipPrevious,
                  contentDescription = "Saluran Sebelumnya",
                  tint = Color.White,
                )
              }
            }

            IconButton(
              onClick = {
                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
              },
              modifier =
                Modifier.size(52.dp)
                  .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                  .tvFocusHighlight(CircleShape)
                  .testTag("player_rewind_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Replay10,
                contentDescription = "Mundur 10 detik",
                tint = Color.White,
                modifier = Modifier.size(28.dp),
              )
            }

            Box(
              modifier =
                Modifier.size(72.dp)
                  .clip(CircleShape)
                  .background(ElectricCyan)
                  .tvFocusHighlight(CircleShape)
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                  ) {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                  }
                  .testTag("player_play_pause_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Jeda" else "Putar",
                tint = Color.Black,
                modifier = Modifier.size(38.dp),
              )
            }

            IconButton(
              onClick = { exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L) },
              modifier =
                Modifier.size(52.dp)
                  .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                  .tvFocusHighlight(CircleShape)
                  .testTag("player_forward_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Forward10,
                contentDescription = "Maju 10 detik",
                tint = Color.White,
                modifier = Modifier.size(28.dp),
              )
            }

            if (playlistChannels.size > 1 &&
                currentChannelIndex in 0 until playlistChannels.lastIndex
            ) {
              IconButton(
                onClick = {
                  val next = playlistChannels[currentChannelIndex + 1]
                  currentTitle = next.title
                  currentStreamUrl = next.streamUrl
                  currentUserAgent = next.userAgent
                  currentReferrer = next.referrer
                  currentIsLive = next.isLive
                  playerError = null
                  isBuffering = true
                },
                modifier =
                  Modifier.size(48.dp)
                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                    .tvFocusHighlight(CircleShape)
                    .testTag("player_next_channel"),
              ) {
                Icon(
                  imageVector = Icons.Filled.SkipNext,
                  contentDescription = "Saluran Berikutnya",
                  tint = Color.White,
                )
              }
            }
          }

          // Bottom Control Bar
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            if (durationMs > 0L && !currentIsLive) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = formatMediaTime(if (isScrubbing) scrubPositionMs else currentPositionMs),
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White,
                )
                Slider(
                  value =
                    (if (isScrubbing) scrubPositionMs else currentPositionMs)
                      .toFloat()
                      .coerceIn(0f, durationMs.toFloat()),
                  onValueChange = { value ->
                    isScrubbing = true
                    scrubPositionMs = value.toLong()
                  },
                  onValueChangeFinished = {
                    exoPlayer.seekTo(scrubPositionMs)
                    currentPositionMs = scrubPositionMs
                    isScrubbing = false
                  },
                  valueRange = 0f..durationMs.toFloat(),
                  colors =
                    SliderDefaults.colors(
                      thumbColor = ElectricCyan,
                      activeTrackColor = ElectricCyan,
                      inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                    ),
                  modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                )
                Text(
                  text = formatMediaTime(durationMs),
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White.copy(alpha = 0.85f),
                )
              }
            } else {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text =
                    if (currentIsLive) "Siaran Langsung • ${formatMediaTime(currentPositionMs)}"
                    else formatMediaTime(currentPositionMs),
                  style = MaterialTheme.typography.labelMedium,
                  color = Color.White.copy(alpha = 0.9f),
                )
                Text(
                  text = resizeModes[resizeModeIndex].second,
                  style = MaterialTheme.typography.labelMedium,
                  color = ElectricCyan,
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlayerChipButton(
                  icon = Icons.Filled.Speed,
                  label = "${playbackSpeed}x",
                  onClick = {
                    val nextIdx = (speedOptions.indexOf(playbackSpeed) + 1) % speedOptions.size
                    val nextSpeed = speedOptions[nextIdx]
                    playbackSpeed = nextSpeed
                    exoPlayer.setPlaybackSpeed(nextSpeed)
                    onSpeedChanged(nextSpeed)
                  },
                  testTag = "player_speed_button",
                )
                PlayerChipButton(
                  icon = Icons.Filled.AspectRatio,
                  label = resizeModes[resizeModeIndex].second,
                  onClick = {
                    val next = (resizeModeIndex + 1) % resizeModes.size
                    resizeModeIndex = next
                    onResizeModeChanged(next)
                  },
                  testTag = "player_resize_button",
                )
              }

              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                  onClick = { isLocked = true },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("player_lock_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.LockOpen,
                    contentDescription = "Kunci layar",
                    tint = Color.White,
                  )
                }
                IconButton(
                  onClick = { isFullscreen = !isFullscreen },
                  modifier =
                    Modifier.minimumInteractiveComponentSize().testTag("player_fullscreen_button"),
                ) {
                  Icon(
                    imageVector =
                      if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    contentDescription = if (isFullscreen) "Keluar layar penuh" else "Layar penuh",
                    tint = Color.White,
                  )
                }
              }
            }
          }
        }
      }
    }

    if (showChannelDrawer) {
      ModalBottomSheet(
        onDismissRequest = { showChannelDrawer = false },
        containerColor = ObsidianSurface,
      ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
          Text(
            text = "Daftar Saluran (${playlistChannels.size})",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
          )
          LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.height(340.dp),
          ) {
            items(playlistChannels, key = { "${it.id}_${it.streamUrl}" }) { channel ->
              val selected = channel.streamUrl == currentStreamUrl
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) ElectricCyan.copy(alpha = 0.16f) else ObsidianSurfaceHigh)
                    .border(
                      width = 1.dp,
                      color = if (selected) ElectricCyan else Color.Transparent,
                      shape = RoundedCornerShape(14.dp),
                    )
                    .clickable {
                      currentTitle = channel.title
                      currentStreamUrl = channel.streamUrl
                      currentUserAgent = channel.userAgent
                      currentReferrer = channel.referrer
                      currentIsLive = channel.isLive
                      playerError = null
                      isBuffering = true
                      showChannelDrawer = false
                    }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = null,
                  tint = if (selected) ElectricCyan else Color.White,
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = channel.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) ElectricCyan else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = channel.groupTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                IconButton(
                  onClick = { copyStreamLink(channel.title, channel.streamUrl) },
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .testTag("drawer_copy_channel_${channel.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Salin link ${channel.title}",
                    tint = ElectricCyan,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PlayerChipButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  onClick: () -> Unit,
  testTag: String,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      Modifier.clip(RoundedCornerShape(12.dp))
        .background(Color.White.copy(alpha = 0.14f))
        .tvFocusHighlight(RoundedCornerShape(12.dp))
        .clickable(onClick = onClick)
        .minimumInteractiveComponentSize()
        .padding(horizontal = 12.dp, vertical = 8.dp)
        .testTag(testTag),
  ) {
    Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
    Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
  }
}

private fun formatMediaTime(ms: Long): String {
  val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  return if (hours > 0) {
    String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format(Locale.US, "%02d:%02d", minutes, seconds)
  }
}

private tailrec fun Context.findActivity(): Activity? {
  return when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }
}

@OptIn(UnstableApi::class)
private fun formatPlaybackError(
  error: PlaybackException,
  streamUrl: String,
): Pair<String, String> {
  var root: Throwable? = error.cause
  var httpCode: Int? = null
  while (root != null) {
    if (root is HttpDataSource.InvalidResponseCodeException) {
      httpCode = root.responseCode
      break
    }
    root = root.cause
  }

  val friendly =
    when {
      httpCode == 401 || httpCode == 403 ->
        "Akses stream ditolak server (HTTP $httpCode). Coba buka lewat Mode Web."
      httpCode == 404 || httpCode == 410 ->
        "Stream tidak ditemukan atau tautan kedaluwarsa (HTTP $httpCode)."
      httpCode != null ->
        "Server streaming merespons HTTP $httpCode."
      error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
        "Koneksi ke server stream gagal atau timeout. Periksa jaringan Anda."
      error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ||
        error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ||
        error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ||
        error.errorCode == PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
        "Format stream tidak dikenali ExoPlayer (kemungkinan halaman web/terproteksi). Coba Mode Web."
      error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ->
        "Perangkat gagal mendekode codec video/audio stream ini."
      else ->
        error.cause?.localizedMessage?.takeIf { it.isNotBlank() }
          ?: "Stream tidak dapat diputar (${error.errorCodeName})."
    }

  val causeMsg = error.cause?.localizedMessage?.takeIf { it.isNotBlank() } ?: error.errorCodeName
  val detail =
    buildString {
      append("Kode: ${error.errorCodeName}")
      if (httpCode != null) append(" (HTTP $httpCode)")
      append("\nInfo: $causeMsg")
      append("\nURL: $streamUrl")
    }

  return friendly to detail
}

