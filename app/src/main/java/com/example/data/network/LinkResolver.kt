package com.example.data.network

import com.example.data.local.OttSourceType
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface LinkResolutionResult {
  data class Playlist(
    val sourceTitle: String,
    val originalUrl: String,
    val resolvedUrl: String,
    val sourceType: OttSourceType,
    val channels: List<ParsedChannel>,
  ) : LinkResolutionResult

  data class DirectStream(
    val sourceTitle: String,
    val originalUrl: String,
    val resolvedUrl: String,
    val streamUrl: String,
    val isLive: Boolean,
  ) : LinkResolutionResult

  data class WebPortal(
    val sourceTitle: String,
    val originalUrl: String,
    val resolvedUrl: String,
    val extractedStreams: List<ParsedChannel>,
  ) : LinkResolutionResult

  data class Failure(
    val originalUrl: String,
    val message: String,
    val canTryWebMode: Boolean = true,
  ) : LinkResolutionResult
}

class LinkResolver {
  val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .followRedirects(true)
      .followSslRedirects(true)
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(20, TimeUnit.SECONDS)
      .build()

  suspend fun resolve(rawUrl: String): LinkResolutionResult =
    withContext(Dispatchers.IO) {
      val normalizedUrl = normalizeUrl(rawUrl)
      if (!normalizedUrl.startsWith("http://", true) &&
          !normalizedUrl.startsWith("https://", true)
      ) {
        return@withContext LinkResolutionResult.Failure(
          originalUrl = normalizedUrl,
          message = "Format tautan tidak valid. Gunakan awalan http:// atau https://",
          canTryWebMode = false,
        )
      }

      // Fast path for obvious direct video files (not .m3u8 which might be either master stream or IPTV playlist)
      val lowerPath = normalizedUrl.substringBefore('?').lowercase()
      if (lowerPath.endsWith(".mp4") ||
          lowerPath.endsWith(".mkv") ||
          lowerPath.endsWith(".mpd") ||
          lowerPath.endsWith(".webm") ||
          lowerPath.endsWith(".ts")
      ) {
        return@withContext LinkResolutionResult.DirectStream(
          sourceTitle = M3uParser.deriveNameFromUrl(normalizedUrl),
          originalUrl = normalizedUrl,
          resolvedUrl = normalizedUrl,
          streamUrl = normalizedUrl,
          isLive = lowerPath.endsWith(".mpd") || lowerPath.endsWith(".ts"),
        )
      }

      try {
        val request =
          Request.Builder()
            .url(normalizedUrl)
            .header(
              "User-Agent",
              "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36",
            )
            .header("Accept", "*/*")
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
          val finalUrl = response.request.url.toString()
          val contentType = response.header("Content-Type").orEmpty().lowercase()

          if (!response.isSuccessful) {
            return@withContext LinkResolutionResult.Failure(
              originalUrl = normalizedUrl,
              message = "Server merespons kode ${response.code}. Coba buka lewat Mode Web OTT.",
              canTryWebMode = true,
            )
          }

          if (contentType.startsWith("video/") || contentType.startsWith("audio/")) {
            return@withContext LinkResolutionResult.DirectStream(
              sourceTitle = M3uParser.deriveNameFromUrl(finalUrl),
              originalUrl = normalizedUrl,
              resolvedUrl = finalUrl,
              streamUrl = finalUrl,
              isLive = false,
            )
          }

          if (contentType.contains("dash+xml")) {
            return@withContext LinkResolutionResult.DirectStream(
              sourceTitle = M3uParser.deriveNameFromUrl(finalUrl),
              originalUrl = normalizedUrl,
              resolvedUrl = finalUrl,
              streamUrl = finalUrl,
              isLive = true,
            )
          }

          // Read up to 2 MB of text payload safely
          val bodyText =
            response.body?.source()?.let { source ->
              source.request(2L * 1024L * 1024L)
              source.buffer.clone().readUtf8()
            }.orEmpty()

          if (M3uParser.isM3uPlaylist(bodyText)) {
            if (M3uParser.isHlsMediaPlaylist(bodyText)) {
              return@withContext LinkResolutionResult.DirectStream(
                sourceTitle = M3uParser.deriveNameFromUrl(finalUrl),
                originalUrl = normalizedUrl,
                resolvedUrl = finalUrl,
                streamUrl = finalUrl,
                isLive = !bodyText.contains("#EXT-X-ENDLIST", ignoreCase = true),
              )
            }
            val parsedChannels = M3uParser.parseM3u(bodyText, finalUrl)
            if (parsedChannels.isNotEmpty()) {
              return@withContext LinkResolutionResult.Playlist(
                sourceTitle = deriveSourceTitle(finalUrl),
                originalUrl = normalizedUrl,
                resolvedUrl = finalUrl,
                sourceType = OttSourceType.M3U_PLAYLIST,
                channels = parsedChannels,
              )
            }
          }

          if (contentType.contains("json") ||
              bodyText.trimStart().startsWith("{") ||
              bodyText.trimStart().startsWith("[")
          ) {
            val jsonChannels = M3uParser.parseJsonCatalog(bodyText, finalUrl)
            if (jsonChannels.isNotEmpty()) {
              return@withContext LinkResolutionResult.Playlist(
                sourceTitle = deriveSourceTitle(finalUrl),
                originalUrl = normalizedUrl,
                resolvedUrl = finalUrl,
                sourceType = OttSourceType.JSON_CATALOG,
                channels = jsonChannels,
              )
            }
          }

          // Check if HTML page contains embedded media streams or is an interactive OTT web portal
          val htmlTitle = M3uParser.extractHtmlTitle(bodyText) ?: deriveSourceTitle(finalUrl)
          val extractedStreams = M3uParser.extractStreamsFromHtml(bodyText, finalUrl)
          return@withContext LinkResolutionResult.WebPortal(
            sourceTitle = htmlTitle,
            originalUrl = normalizedUrl,
            resolvedUrl = finalUrl,
            extractedStreams = extractedStreams,
          )
        }
      } catch (e: Exception) {
        LinkResolutionResult.Failure(
          originalUrl = normalizedUrl,
          message = e.localizedMessage ?: "Gagal terhubung ke server tautan.",
          canTryWebMode = true,
        )
      }
    }

  companion object {
    fun normalizeUrl(raw: String): String {
      val trimmed = raw.trim()
      if (trimmed.isEmpty()) return trimmed
      return if (trimmed.contains("://")) trimmed else "https://$trimmed"
    }

    fun deriveSourceTitle(url: String): String {
      return runCatching {
        val uri = java.net.URI(url)
        val host = uri.host?.removePrefix("www.") ?: url
        val pathLast = uri.path?.trim('/')?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        if (pathLast != null) "$host / $pathLast" else host
      }.getOrDefault(url)
    }
  }
}
