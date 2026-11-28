package com.example.ui.player

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Message
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.network.AdBlocker
import com.example.data.network.M3uParser
import com.example.ui.components.isTvDevice
import com.example.ui.components.tvFocusHighlight
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianBackground
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceContainer
import com.example.ui.theme.OnCyanContainer
import com.example.ui.theme.WarmAmber
import kotlin.math.roundToInt

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebOttPlayerScreen(
  initialTitle: String,
  initialUrl: String,
  adBlockEnabled: Boolean,
  onToggleAdBlock: () -> Unit,
  onStreamDetected: (title: String, streamUrl: String) -> Unit,
  onPlayDetectedStream: (title: String, streamUrl: String, userAgent: String, referrer: String) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val density = LocalDensity.current
  val activity = remember(context) { context.findWebActivity() }

  val copyLink: (String, String) -> Unit = { label, link ->
    clipboardManager.setText(AnnotatedString(link))
    Toast.makeText(context, "Disalin: $label", Toast.LENGTH_SHORT).show()
  }

  var currentTitle by remember { mutableStateOf(initialTitle) }
  var currentUrl by remember { mutableStateOf(initialUrl) }
  var loadProgress by remember { mutableIntStateOf(0) }
  var isLoading by remember { mutableStateOf(true) }
  var desktopMode by remember { mutableStateOf(false) }
  var detectedStreamUrl by remember { mutableStateOf<String?>(null) }
  var blockedAdsCount by remember { mutableIntStateOf(0) }
  var customFullscreenView by remember { mutableStateOf<View?>(null) }
  var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }

  var latestAdBlockEnabled by remember { mutableStateOf(adBlockEnabled) }
  latestAdBlockEnabled = adBlockEnabled

  // Virtual D-pad Mouse Cursor for IndiHome TV / Android TV STBs
  var virtualCursorEnabled by remember { mutableStateOf(isTvDevice(context)) }
  var webAreaSize by remember { mutableStateOf(IntSize.Zero) }
  var cursorXRatio by remember { mutableFloatStateOf(0.5f) }
  var cursorYRatio by remember { mutableFloatStateOf(0.5f) }
  val cursorContainerFocusRequester = remember { FocusRequester() }

  val mobileUserAgent =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
  val desktopUserAgent =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

  LaunchedEffect(virtualCursorEnabled) {
    if (virtualCursorEnabled) {
      runCatching { cursorContainerFocusRequester.requestFocus() }
    }
  }

  LaunchedEffect(adBlockEnabled) {
    if (adBlockEnabled) {
      webViewRef?.evaluateJavascript(AdBlocker.ANTI_AD_INJECTION_JS, null)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      activity?.let { act ->
        act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
      }
      webViewRef?.destroy()
    }
  }

  BackHandler {
    when {
      customFullscreenView != null -> {
        customViewCallback?.onCustomViewHidden()
        customFullscreenView = null
        customViewCallback = null
      }
      webViewRef?.canGoBack() == true -> {
        webViewRef?.goBack()
      }
      else -> onBack()
    }
  }

  Box(modifier = Modifier.fillMaxSize().background(ObsidianBackground)) {
    Column(modifier = Modifier.fillMaxSize()) {
      Surface(
        color = ObsidianSurface,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.statusBarsPadding()) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = {
                if (webViewRef?.canGoBack() == true) webViewRef?.goBack() else onBack()
              },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .tvFocusHighlight(CircleShape)
                  .testTag("web_back_button"),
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
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = currentUrl,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            // AdBlock status & toggle pill
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (adBlockEnabled) CyanContainer else ObsidianSurfaceContainer,
              modifier =
                Modifier.tvFocusHighlight(
                    shape = RoundedCornerShape(12.dp),
                    unfocusedBorderColor = if (adBlockEnabled) ElectricCyan.copy(alpha = 0.5f) else ObsidianOutline,
                  )
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    onToggleAdBlock()
                    webViewRef?.reload()
                  }
                  .minimumInteractiveComponentSize()
                  .testTag("web_adblock_toggle"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              ) {
                Icon(
                  imageVector =
                    if (adBlockEnabled) Icons.Filled.GppGood else Icons.Filled.GppMaybe,
                  contentDescription =
                    if (adBlockEnabled) "AdBlock Aktif" else "AdBlock Nonaktif",
                  tint = if (adBlockEnabled) ElectricCyan else WarmAmber,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = if (adBlockEnabled) "$blockedAdsCount" else "Off",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = if (adBlockEnabled) OnCyanContainer else WarmAmber,
                )
              }
            }

            IconButton(
              onClick = {
                virtualCursorEnabled = !virtualCursorEnabled
                Toast.makeText(
                    context,
                    if (virtualCursorEnabled) "Kursor Remote TV Aktif (Arah + OK)"
                    else "Kursor Remote TV Nonaktif",
                    Toast.LENGTH_SHORT,
                  )
                  .show()
              },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .tvFocusHighlight(CircleShape)
                  .testTag("web_cursor_toggle"),
            ) {
              Icon(
                imageVector = Icons.Filled.Mouse,
                contentDescription = "Aktifkan/nonaktifkan kursor remote TV",
                tint = if (virtualCursorEnabled) ElectricCyan else Color.White,
              )
            }

            IconButton(
              onClick = {
                desktopMode = !desktopMode
                webViewRef?.settings?.userAgentString =
                  if (desktopMode) desktopUserAgent else mobileUserAgent
                webViewRef?.reload()
              },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .tvFocusHighlight(CircleShape)
                  .testTag("web_ua_toggle"),
            ) {
              Icon(
                imageVector =
                  if (desktopMode) Icons.Filled.DesktopWindows else Icons.Filled.PhoneAndroid,
                contentDescription = "Ubah mode desktop/seluler",
                tint = if (desktopMode) ElectricCyan else Color.White,
              )
            }

            IconButton(
              onClick = { copyLink(currentTitle, currentUrl) },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .tvFocusHighlight(CircleShape)
                  .testTag("web_copy_url_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "Salin URL halaman",
                tint = ElectricCyan,
              )
            }

            IconButton(
              onClick = { webViewRef?.reload() },
              modifier =
                Modifier.minimumInteractiveComponentSize()
                  .tvFocusHighlight(CircleShape)
                  .testTag("web_reload_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "Muat ulang halaman",
                tint = Color.White,
              )
            }
          }

          if (isLoading && loadProgress < 100) {
            LinearProgressIndicator(
              progress = { loadProgress / 100f },
              color = ElectricCyan,
              trackColor = ObsidianBackground,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }

      Box(
        modifier =
          Modifier.weight(1f)
            .fillMaxWidth()
            .navigationBarsPadding()
            .onSizeChanged { webAreaSize = it }
            .focusRequester(cursorContainerFocusRequester)
            .focusable(enabled = virtualCursorEnabled)
            .onPreviewKeyEvent { keyEvent ->
              if (!virtualCursorEnabled || keyEvent.type != KeyEventType.KeyDown) {
                return@onPreviewKeyEvent false
              }
              val webView = webViewRef ?: return@onPreviewKeyEvent false
              val step = 0.04f
              when (keyEvent.key) {
                Key.DirectionLeft -> {
                  cursorXRatio = (cursorXRatio - step).coerceIn(0.02f, 0.98f)
                  true
                }
                Key.DirectionRight -> {
                  cursorXRatio = (cursorXRatio + step).coerceIn(0.02f, 0.98f)
                  true
                }
                Key.DirectionUp -> {
                  if (cursorYRatio <= 0.04f) {
                    if (webView.canScrollVertically(-1)) {
                      webView.scrollBy(0, -180)
                      true
                    } else {
                      false // Allow focus to move up to Top Bar on STB
                    }
                  } else {
                    cursorYRatio = (cursorYRatio - step).coerceIn(0.02f, 0.98f)
                    true
                  }
                }
                Key.DirectionDown -> {
                  if (cursorYRatio >= 0.95f) {
                    if (webView.canScrollVertically(1)) {
                      webView.scrollBy(0, 180)
                      true
                    } else {
                      false
                    }
                  } else {
                    cursorYRatio = (cursorYRatio + step).coerceIn(0.02f, 0.98f)
                    true
                  }
                }
                Key.DirectionCenter,
                Key.Enter,
                Key.NumPadEnter -> {
                  if (webAreaSize.width > 0 && webAreaSize.height > 0) {
                    val tapX = cursorXRatio * webAreaSize.width
                    val tapY = cursorYRatio * webAreaSize.height
                    dispatchVirtualClick(webView, tapX, tapY)
                  }
                  true
                }
                else -> false
              }
            }
      ) {
        AndroidView(
          factory = { ctx ->
            WebView(ctx).apply {
              layoutParams =
                ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT,
                )
              setBackgroundColor(android.graphics.Color.parseColor("#0B0F1A"))
              isFocusable = !virtualCursorEnabled
              isFocusableInTouchMode = !virtualCursorEnabled
              settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = mobileUserAgent
              }

              webViewClient =
                object : WebViewClient() {
                  override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    isLoading = true
                    if (!url.isNullOrBlank()) currentUrl = url
                    if (latestAdBlockEnabled) {
                      view?.evaluateJavascript(AdBlocker.ANTI_AD_INJECTION_JS, null)
                    }
                  }

                  override fun onPageFinished(view: WebView?, url: String?) {
                    isLoading = false
                    if (!url.isNullOrBlank()) currentUrl = url
                    if (latestAdBlockEnabled) {
                      view?.evaluateJavascript(AdBlocker.ANTI_AD_INJECTION_JS, null)
                    }
                  }

                  override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?,
                  ): Boolean {
                    val reqUrl = request?.url?.toString() ?: return false
                    if (latestAdBlockEnabled && AdBlocker.isSuspiciousRedirect(reqUrl, currentUrl)) {
                      blockedAdsCount++
                      return true
                    }
                    if (!AdBlocker.isAdUrl(reqUrl) && M3uParser.isLikelyDirectMediaUrl(reqUrl)) {
                      detectedStreamUrl = reqUrl
                      onStreamDetected(currentTitle, reqUrl)
                    }
                    return false
                  }

                  override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?,
                  ): WebResourceResponse? {
                    val reqUrl = request?.url?.toString()
                    if (reqUrl != null && latestAdBlockEnabled && AdBlocker.isAdUrl(reqUrl)) {
                      post { blockedAdsCount++ }
                      return AdBlocker.createEmptyResponse()
                    }
                    if (reqUrl != null &&
                        !AdBlocker.isAdUrl(reqUrl) &&
                        M3uParser.isLikelyDirectMediaUrl(reqUrl) &&
                        !reqUrl.substringBefore('?').endsWith(".ts", ignoreCase = true)
                    ) {
                      post {
                        if (detectedStreamUrl != reqUrl) {
                          detectedStreamUrl = reqUrl
                          onStreamDetected(currentTitle, reqUrl)
                        }
                      }
                    }
                    return super.shouldInterceptRequest(view, request)
                  }
                }

              webChromeClient =
                object : WebChromeClient() {
                  override fun onCreateWindow(
                    view: WebView?,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message?,
                  ): Boolean {
                    if (latestAdBlockEnabled) {
                      blockedAdsCount++
                      return false
                    }
                    return super.onCreateWindow(view, isDialog, isUserGesture, resultMsg)
                  }

                  override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    loadProgress = newProgress
                  }

                  override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) currentTitle = title
                  }

                  override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                    if (customFullscreenView != null) {
                      callback?.onCustomViewHidden()
                      return
                    }
                    customFullscreenView = view
                    customViewCallback = callback
                    activity?.let { act ->
                      act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                      val controller =
                        WindowCompat.getInsetsController(act.window, act.window.decorView)
                      controller.hide(WindowInsetsCompat.Type.systemBars())
                      controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    }
                  }

                  override fun onHideCustomView() {
                    customFullscreenView = null
                    customViewCallback?.onCustomViewHidden()
                    customViewCallback = null
                    activity?.let { act ->
                      act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                      val controller =
                        WindowCompat.getInsetsController(act.window, act.window.decorView)
                      controller.show(WindowInsetsCompat.Type.systemBars())
                    }
                  }
                }

              loadUrl(initialUrl)
              webViewRef = this
            }
          },
          update = { view ->
            view.isFocusable = !virtualCursorEnabled
            view.isFocusableInTouchMode = !virtualCursorEnabled
          },
          modifier = Modifier.fillMaxSize(),
        )

        // Virtual Cursor overlay for Android TV / IndiHome STB D-pad remote
        if (virtualCursorEnabled && webAreaSize.width > 0 && webAreaSize.height > 0) {
          val pointerRadiusPx = with(density) { 14.dp.toPx() }
          val offsetX = (cursorXRatio * webAreaSize.width - pointerRadiusPx).roundToInt()
          val offsetY = (cursorYRatio * webAreaSize.height - pointerRadiusPx).roundToInt()
          Box(
            modifier =
              Modifier.offset { IntOffset(offsetX, offsetY) }
                .size(28.dp)
                .clip(CircleShape)
                .background(ElectricCyan.copy(alpha = 0.25f))
                .border(2.5.dp, ElectricCyan, CircleShape)
                .testTag("web_virtual_cursor"),
            contentAlignment = Alignment.Center,
          ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color.White))
          }
        }

        // Floating pill when WebView sniffs a native .m3u8 / .mpd / .mp4 stream
        androidx.compose.animation.AnimatedVisibility(
          visible = detectedStreamUrl != null,
          modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        ) {
          detectedStreamUrl?.let { stream ->
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Button(
                onClick = {
                  val activeUa = if (desktopMode) desktopUserAgent else mobileUserAgent
                  onPlayDetectedStream(currentTitle, stream, activeUa, currentUrl)
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan),
                modifier =
                  Modifier.tvFocusHighlight(RoundedCornerShape(24.dp))
                    .testTag("play_sniffed_stream_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = null,
                  tint = Color.Black,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Stream Terdeteksi • Putar di ExoPlayer",
                  color = Color.Black,
                  style = MaterialTheme.typography.labelLarge,
                )
              }

              Surface(
                shape = RoundedCornerShape(24.dp),
                color = ObsidianSurface,
                tonalElevation = 6.dp,
              ) {
                IconButton(
                  onClick = { copyLink("URL Stream", stream) },
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .tvFocusHighlight(CircleShape)
                      .testTag("copy_sniffed_stream_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Salin URL stream terdeteksi",
                    tint = ElectricCyan,
                  )
                }
              }
            }
          }
        }
      }
    }

    // HTML5 Video Fullscreen Overlay
    customFullscreenView?.let { fsView ->
      AndroidView(
        factory = { ctx ->
          FrameLayout(ctx).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            (fsView.parent as? ViewGroup)?.removeView(fsView)
            addView(
              fsView,
              FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
              ),
            )
          }
        },
        modifier = Modifier.fillMaxSize(),
      )
    }
  }
}

private fun dispatchVirtualClick(webView: WebView, x: Float, y: Float) {
  val downTime = SystemClock.uptimeMillis()
  val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
  val upEvent = MotionEvent.obtain(downTime, downTime + 40L, MotionEvent.ACTION_UP, x, y, 0)
  webView.dispatchTouchEvent(downEvent)
  webView.dispatchTouchEvent(upEvent)
  downEvent.recycle()
  upEvent.recycle()
}

private tailrec fun Context.findWebActivity(): Activity? {
  return when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findWebActivity()
    else -> null
  }
}
