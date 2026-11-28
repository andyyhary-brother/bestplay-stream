package com.example.data.network

import android.webkit.CookieManager
import androidx.media3.common.MimeTypes
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class ParsedStreamUri(
  val cleanUrl: String,
  val userAgent: String? = null,
  val referrer: String? = null,
  val origin: String? = null,
  val cookie: String? = null,
)

sealed interface StreamProbeResult {
  data class Playable(
    val finalUrl: String,
    val mimeType: String?,
    val userAgent: String?,
    val referrer: String?,
    val origin: String?,
    val cookie: String?,
  ) : StreamProbeResult

  data class HtmlPage(
    val finalUrl: String,
    val title: String?,
    val extractedStreamUrl: String?,
  ) : StreamProbeResult

  data class HttpError(
    val finalUrl: String,
    val statusCode: Int,
    val message: String,
  ) : StreamProbeResult

  data class NetworkError(
    val finalUrl: String,
    val message: String,
  ) : StreamProbeResult
}

object StreamProbe {
  private val probeClient =
    OkHttpClient.Builder()
      .followRedirects(true)
      .followSslRedirects(true)
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(12, TimeUnit.SECONDS)
      .build()

  private const val MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
  private const val VLC_UA = "VLC/3.0.20 LibVLC/3.0.20"

  fun parsePipeHeaders(
    rawUrl: String,
    defaultUserAgent: String? = null,
    defaultReferrer: String? = null,
  ): ParsedStreamUri {
    val trimmed = rawUrl.trim()
    val pipeIndex = trimmed.indexOf('|')
    if (pipeIndex < 0) {
      return ParsedStreamUri(
        cleanUrl = trimmed,
        userAgent = defaultUserAgent,
        referrer = defaultReferrer,
        origin = deriveOrigin(defaultReferrer),
      )
    }

    val baseUrl = trimmed.substring(0, pipeIndex).trim()
    val paramsPart = trimmed.substring(pipeIndex + 1)
    var ua = defaultUserAgent
    var ref = defaultReferrer
    var origin: String? = null
    var cookie: String? = null

    paramsPart.split('&').forEach { pair ->
      val idx = pair.indexOf('=')
      if (idx > 0) {
        val key = pair.substring(0, idx).trim().lowercase()
        val value =
          runCatching { java.net.URLDecoder.decode(pair.substring(idx + 1).trim(), "UTF-8") }
            .getOrDefault(pair.substring(idx + 1).trim())
        when (key) {
          "user-agent", "user_agent", "ua" -> if (value.isNotEmpty()) ua = value
          "referer", "referrer" -> if (value.isNotEmpty()) ref = value
          "origin" -> if (value.isNotEmpty()) origin = value
          "cookie" -> if (value.isNotEmpty()) cookie = value
        }
      }
    }

    return ParsedStreamUri(
      cleanUrl = baseUrl,
      userAgent = ua,
      referrer = ref,
      origin = origin ?: deriveOrigin(ref),
      cookie = cookie,
    )
  }

  fun inferMimeTypeFromUrl(url: String): String? {
    val clean = url.substringBefore('?').substringBefore('#').lowercase()
    return when {
      clean.endsWith(".m3u8") || clean.endsWith(".m3u") -> MimeTypes.APPLICATION_M3U8
      clean.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
      clean.endsWith(".ism") || clean.endsWith(".isml") -> MimeTypes.APPLICATION_SS
      else -> null
    }
  }

  suspend fun probe(
    rawUrl: String,
    userAgent: String? = null,
    referrer: String? = null,
  ): StreamProbeResult =
    withContext(Dispatchers.IO) {
      val parsed = parsePipeHeaders(rawUrl, userAgent, referrer)
      val cleanUrl = parsed.cleanUrl
      val webCookie =
        parsed.cookie
          ?: runCatching { CookieManager.getInstance().getCookie(cleanUrl) }.getOrNull()
      val effectiveUa = parsed.userAgent?.takeIf { it.isNotBlank() } ?: MOBILE_CHROME_UA

      // Try primary UA first; if 403/406, retry once with VLC UA (many IPTV servers prefer VLC/Lavf)
      val firstAttempt =
        executeProbe(
          url = cleanUrl,
          userAgent = effectiveUa,
          referrer = parsed.referrer,
          origin = parsed.origin,
          cookie = webCookie,
        )

      if (firstAttempt is StreamProbeResult.HttpError &&
          (firstAttempt.statusCode == 403 || firstAttempt.statusCode == 406) &&
          parsed.userAgent.isNullOrBlank()
      ) {
        val vlcAttempt =
          executeProbe(
            url = cleanUrl,
            userAgent = VLC_UA,
            referrer = parsed.referrer,
            origin = parsed.origin,
            cookie = webCookie,
          )
        if (vlcAttempt is StreamProbeResult.Playable) {
          return@withContext vlcAttempt
        }
      }

      firstAttempt
    }

  private fun executeProbe(
    url: String,
    userAgent: String,
    referrer: String?,
    origin: String?,
    cookie: String?,
  ): StreamProbeResult {
    return try {
      val reqBuilder =
        Request.Builder()
          .url(url)
          .header("User-Agent", userAgent)
          .header("Accept", "*/*")
      referrer?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("Referer", it) }
      origin?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("Origin", it) }
      cookie?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("Cookie", it) }

      probeClient.newCall(reqBuilder.get().build()).execute().use { response ->
        val finalUrl = response.request.url.toString()
        val contentType = response.header("Content-Type").orEmpty().lowercase()

        if (!response.isSuccessful) {
          return StreamProbeResult.HttpError(
            finalUrl = finalUrl,
            statusCode = response.code,
            message =
              when (response.code) {
                401 -> "Server meminta autentikasi (HTTP 401)."
                403 -> "Akses stream ditolak server (HTTP 403 Forbidden)."
                404 -> "Stream tidak ditemukan atau kedaluwarsa (HTTP 404)."
                410 -> "Tautan stream sudah tidak berlaku (HTTP 410)."
                in 500..599 -> "Server streaming sedang bermasalah (HTTP ${response.code})."
                else -> "Server mengembalikan HTTP ${response.code}."
              },
          )
        }

        val urlInferredMime = inferMimeTypeFromUrl(finalUrl)
        if (contentType.contains("mpegurl") || contentType.contains("m3u")) {
          return StreamProbeResult.Playable(
            finalUrl = finalUrl,
            mimeType = MimeTypes.APPLICATION_M3U8,
            userAgent = userAgent,
            referrer = referrer,
            origin = origin,
            cookie = cookie,
          )
        }
        if (contentType.contains("dash+xml")) {
          return StreamProbeResult.Playable(
            finalUrl = finalUrl,
            mimeType = MimeTypes.APPLICATION_MPD,
            userAgent = userAgent,
            referrer = referrer,
            origin = origin,
            cookie = cookie,
          )
        }
        if (contentType.startsWith("video/") ||
            contentType.startsWith("audio/") ||
            contentType.contains("mp2t")
        ) {
          return StreamProbeResult.Playable(
            finalUrl = finalUrl,
            mimeType = urlInferredMime,
            userAgent = userAgent,
            referrer = referrer,
            origin = origin,
            cookie = cookie,
          )
        }

        // Peek first 8 KB to distinguish #EXTM3U / <MPD / HTML even on text/plain or octet-stream
        val source = response.body?.source()
        val sampleText =
          if (source != null) {
            source.request(8192L)
            source.buffer.clone().readUtf8().trimStart('\uFEFF', ' ', '\t', '\r', '\n')
          } else {
            ""
          }

        when {
          sampleText.startsWith("#EXTM3U", ignoreCase = true) -> {
            StreamProbeResult.Playable(
              finalUrl = finalUrl,
              mimeType = MimeTypes.APPLICATION_M3U8,
              userAgent = userAgent,
              referrer = referrer,
              origin = origin,
              cookie = cookie,
            )
          }
          sampleText.contains("<MPD", ignoreCase = true) -> {
            StreamProbeResult.Playable(
              finalUrl = finalUrl,
              mimeType = MimeTypes.APPLICATION_MPD,
              userAgent = userAgent,
              referrer = referrer,
              origin = origin,
              cookie = cookie,
            )
          }
          contentType.contains("text/html") ||
            sampleText.startsWith("<!DOCTYPE html", ignoreCase = true) ||
            sampleText.startsWith("<html", ignoreCase = true) -> {
            val extracted = M3uParser.extractStreamsFromHtml(sampleText, finalUrl).firstOrNull()
            StreamProbeResult.HtmlPage(
              finalUrl = finalUrl,
              title = M3uParser.extractHtmlTitle(sampleText),
              extractedStreamUrl = extracted?.streamUrl,
            )
          }
          else -> {
            StreamProbeResult.Playable(
              finalUrl = finalUrl,
              mimeType = urlInferredMime,
              userAgent = userAgent,
              referrer = referrer,
              origin = origin,
              cookie = cookie,
            )
          }
        }
      }
    } catch (e: Exception) {
      StreamProbeResult.NetworkError(
        finalUrl = url,
        message = e.localizedMessage ?: "Gagal terhubung ke server stream.",
      )
    }
  }

  private fun deriveOrigin(referrer: String?): String? {
    if (referrer.isNullOrBlank()) return null
    return runCatching {
      val uri = java.net.URI(referrer)
      if (uri.scheme != null && uri.host != null) {
        val portPart = if (uri.port != -1) ":${uri.port}" else ""
        "${uri.scheme}://${uri.host}$portPart"
      } else {
        null
      }
    }.getOrNull()
  }
}
