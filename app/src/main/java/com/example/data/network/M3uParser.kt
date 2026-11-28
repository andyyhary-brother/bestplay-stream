package com.example.data.network

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

data class ParsedChannel(
  val title: String,
  val groupTitle: String,
  val logoUrl: String?,
  val streamUrl: String,
  val userAgent: String? = null,
  val referrer: String? = null,
  val isLive: Boolean = true,
)

object M3uParser {
  private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }
  private val attrRegex = Regex("""([a-zA-Z0-9_-]+)=["']([^"']*)["']""")
  private val htmlTitleRegex =
    Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
  private val mediaUrlInHtmlRegex =
    Regex(
      """https?://[^\s"'<>\\]+?\.(?:m3u8|mpd|mp4|mkv|ts|m3u)(?:\?[^\s"'<>\\]*)?""",
      RegexOption.IGNORE_CASE,
    )
  private val videoSrcRegex =
    Regex("""<(?:video|source)[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

  fun isM3uPlaylist(content: String): Boolean {
    val trimmed = content.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
    return trimmed.startsWith("#EXTM3U", ignoreCase = true) ||
      trimmed.contains("#EXTINF:", ignoreCase = true)
  }

  fun isHlsMediaPlaylist(content: String): Boolean {
    val trimmed = content.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
    return trimmed.startsWith("#EXTM3U", ignoreCase = true) &&
      (trimmed.contains("#EXT-X-STREAM-INF", ignoreCase = true) ||
        trimmed.contains("#EXT-X-TARGETDURATION", ignoreCase = true) ||
        trimmed.contains("#EXT-X-MEDIA-SEQUENCE", ignoreCase = true)) &&
      !trimmed.contains("#EXTINF:-1", ignoreCase = true) &&
      !trimmed.contains("tvg-", ignoreCase = true) &&
      !trimmed.contains("group-title", ignoreCase = true)
  }

  fun parseM3u(content: String, baseUrl: String): List<ParsedChannel> {
    val channels = mutableListOf<ParsedChannel>()
    val lines = content.lineSequence().map { it.trim() }.toList()

    var currentTitle: String? = null
    var currentGroup = "Live TV"
    var currentLogo: String? = null
    var currentUserAgent: String? = null
    var currentReferrer: String? = null

    for (line in lines) {
      if (line.isEmpty()) continue
      when {
        line.startsWith("#EXTINF:", ignoreCase = true) -> {
          val commaIdx = line.lastIndexOf(',')
          val metadataPart = if (commaIdx >= 0) line.substring(0, commaIdx) else line
          val displayTitle =
            if (commaIdx >= 0 && commaIdx + 1 < line.length) {
              line.substring(commaIdx + 1).trim()
            } else {
              ""
            }

          val attrs = mutableMapOf<String, String>()
          attrRegex.findAll(metadataPart).forEach { match ->
            attrs[match.groupValues[1].lowercase()] = match.groupValues[2].trim()
          }

          currentTitle =
            displayTitle.ifBlank { attrs["tvg-name"]?.takeIf { it.isNotBlank() } ?: "Channel" }
          currentGroup =
            attrs["group-title"]?.takeIf { it.isNotBlank() } ?: currentGroup.ifBlank { "Live TV" }
          currentLogo = attrs["tvg-logo"]?.takeIf { it.isNotBlank() }
        }
        line.startsWith("#EXTGRP:", ignoreCase = true) -> {
          val grp = line.substringAfter(':').trim()
          if (grp.isNotEmpty()) currentGroup = grp
        }
        line.startsWith("#EXTVLCOPT:http-user-agent=", ignoreCase = true) -> {
          currentUserAgent = line.substringAfter('=').trim().takeIf { it.isNotEmpty() }
        }
        line.startsWith("#EXTVLCOPT:http-referrer=", ignoreCase = true) -> {
          currentReferrer = line.substringAfter('=').trim().takeIf { it.isNotEmpty() }
        }
        line.startsWith("#EXTHTTP:", ignoreCase = true) -> {
          val jsonPart = line.substringAfter(':').trim()
          runCatching {
            val obj = jsonParser.parseToJsonElement(jsonPart) as? JsonObject
            obj?.firstString("User-Agent", "user-agent")?.let { currentUserAgent = it }
            obj?.firstString("Referer", "referer", "Referrer")?.let { currentReferrer = it }
          }
        }
        line.startsWith("#KODIPROP:inputstream.adaptive.stream_headers=", ignoreCase = true) -> {
          val headerVal = line.substringAfter('=').trim()
          headerVal.split('&').forEach { pair ->
            val parts = pair.split('=', limit = 2)
            if (parts.size == 2) {
              if (parts[0].equals("User-Agent", ignoreCase = true)) {
                currentUserAgent = parts[1]
              } else if (parts[0].equals("Referer", ignoreCase = true)) {
                currentReferrer = parts[1]
              }
            }
          }
        }
        line.startsWith("#") -> {
          // Other directive
        }
        else -> {
          val parsedPipe =
            StreamProbe.parsePipeHeaders(
              rawUrl = line,
              defaultUserAgent = currentUserAgent,
              defaultReferrer = currentReferrer,
            )
          val resolvedStream = resolveRelativeUrl(baseUrl, parsedPipe.cleanUrl)
          if (resolvedStream.startsWith("http://", true) ||
              resolvedStream.startsWith("https://", true) ||
              resolvedStream.startsWith("rtsp://", true) ||
              resolvedStream.startsWith("rtmp://", true)
          ) {
            val isLiveGuess =
              !resolvedStream.substringBefore('?').endsWith(".mp4", true) &&
                !resolvedStream.substringBefore('?').endsWith(".mkv", true) &&
                !resolvedStream.substringBefore('?').endsWith(".avi", true)
            channels.add(
              ParsedChannel(
                title = currentTitle ?: deriveNameFromUrl(resolvedStream),
                groupTitle = currentGroup.ifBlank { "Umum" },
                logoUrl = currentLogo?.let { resolveRelativeUrl(baseUrl, it) },
                streamUrl = resolvedStream,
                userAgent = parsedPipe.userAgent,
                referrer = parsedPipe.referrer,
                isLive = isLiveGuess,
              )
            )
          }
          currentTitle = null
          currentLogo = null
          currentUserAgent = null
          currentReferrer = null
        }
      }
    }
    return channels
  }

  fun parseJsonCatalog(content: String, baseUrl: String): List<ParsedChannel> {
    return runCatching {
      val element = jsonParser.parseToJsonElement(content)
      val list = extractJsonArray(element) ?: return emptyList()
      list.mapNotNull { item ->
        val obj = item as? JsonObject ?: return@mapNotNull null
        val url =
          obj.firstString("url", "stream_url", "streamUrl", "src", "link", "file", "hls")
            ?: return@mapNotNull null
        val title =
          obj.firstString("title", "name", "channel", "label") ?: deriveNameFromUrl(url)
        val group = obj.firstString("group", "category", "genre", "group_title") ?: "OTT Catalog"
        val logo = obj.firstString("logo", "poster", "image", "thumbnail", "icon")
        val parsedPipe = StreamProbe.parsePipeHeaders(url)
        val resolvedStream = resolveRelativeUrl(baseUrl, parsedPipe.cleanUrl)
        ParsedChannel(
          title = title,
          groupTitle = group,
          logoUrl = logo?.let { resolveRelativeUrl(baseUrl, it) },
          streamUrl = resolvedStream,
          userAgent = parsedPipe.userAgent,
          referrer = parsedPipe.referrer,
          isLive = !resolvedStream.endsWith(".mp4", true) && !resolvedStream.endsWith(".mkv", true),
        )
      }
    }.getOrDefault(emptyList())
  }

  fun extractHtmlTitle(html: String): String? {
    val raw = htmlTitleRegex.find(html)?.groupValues?.getOrNull(1) ?: return null
    return raw.replace(Regex("\\s+"), " ").trim().takeIf { it.isNotEmpty() }
  }

  fun extractStreamsFromHtml(html: String, baseUrl: String): List<ParsedChannel> {
    val normalizedHtml = html.replace("\\/", "/").replace("\\u002F", "/").replace("\\u0026", "&")
    val foundUrls = linkedSetOf<String>()
    mediaUrlInHtmlRegex.findAll(normalizedHtml).forEach { match ->
      val candidate = match.value
      if (!candidate.endsWith(".ts", ignoreCase = true)) {
        foundUrls.add(candidate)
      }
    }
    videoSrcRegex.findAll(normalizedHtml).forEach { match ->
      val rawSrc = match.groupValues[1].trim()
      if (rawSrc.isNotEmpty() &&
          !rawSrc.startsWith("javascript:", true) &&
          !rawSrc.startsWith("blob:", true)
      ) {
        val resolved = resolveRelativeUrl(baseUrl, rawSrc)
        if (isLikelyDirectMediaUrl(resolved)) {
          foundUrls.add(resolved)
        }
      }
    }
    return foundUrls.mapIndexed { idx, url ->
      ParsedChannel(
        title = "Stream ${idx + 1} (${deriveNameFromUrl(url)})",
        groupTitle = "Stream Terdeteksi",
        logoUrl = null,
        streamUrl = url,
        referrer = baseUrl,
        isLive = url.contains(".m3u8", true) || url.contains(".mpd", true),
      )
    }
  }

  fun isLikelyDirectMediaUrl(url: String): Boolean {
    val clean = url.substringBefore('?').substringBefore('#').lowercase()
    return clean.endsWith(".m3u8") ||
      clean.endsWith(".mpd") ||
      clean.endsWith(".mp4") ||
      clean.endsWith(".mkv") ||
      clean.endsWith(".webm") ||
      clean.endsWith(".flv") ||
      clean.endsWith(".mp3") ||
      clean.endsWith(".aac")
  }

  fun deriveNameFromUrl(url: String): String {
    val path = url.substringBefore('?').trimEnd('/')
    val lastSegment = path.substringAfterLast('/')
    return lastSegment
      .substringBeforeLast('.')
      .ifBlank { url.substringAfter("://").substringBefore('/') }
      .replace('-', ' ')
      .replace('_', ' ')
      .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
  }

  private fun resolveRelativeUrl(baseUrl: String, target: String): String {
    if (target.startsWith("http://", true) ||
        target.startsWith("https://", true) ||
        target.startsWith("rtsp://", true) ||
        target.startsWith("rtmp://", true)
    ) {
      return target
    }
    return runCatching { java.net.URI(baseUrl).resolve(target).toString() }.getOrDefault(target)
  }

  private fun extractJsonArray(element: JsonElement): JsonArray? {
    return when (element) {
      is JsonArray -> element
      is JsonObject -> {
        val keys = listOf("channels", "items", "data", "streams", "playlist", "results")
        keys.firstNotNullOfOrNull { k -> element[k] as? JsonArray }
      }
      else -> null
    }
  }

  private fun JsonObject.firstString(vararg keys: String): String? {
    for (key in keys) {
      val value = this[key]?.jsonPrimitive?.contentOrNull?.trim()
      if (!value.isNullOrEmpty()) return value
    }
    return null
  }
}
