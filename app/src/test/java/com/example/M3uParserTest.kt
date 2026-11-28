package com.example

import androidx.media3.common.MimeTypes
import com.example.data.network.M3uParser
import com.example.data.network.StreamProbe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uParserTest {
  @Test
  fun parseM3u_extractsChannelsMetadataAndHeaders() {
    val playlist =
      """
      #EXTM3U
      #EXTINF:-1 tvg-id="tv1" tvg-logo="https://cdn.example.com/logo.png" group-title="Berita",Nusantara TV
      #EXTVLCOPT:http-user-agent=CustomPlayer/1.0
      #EXTVLCOPT:http-referrer=https://bestplay.my.id/
      https://stream.example.com/live/tv1.m3u8
      #EXTINF:120 group-title="Film",Cinema Action
      /vod/action.mp4|Referer=https://bestplay.my.id/play&User-Agent=OttClient%2F2.0
      """.trimIndent()

    assertTrue(M3uParser.isM3uPlaylist(playlist))
    assertFalse(M3uParser.isHlsMediaPlaylist(playlist))

    val channels = M3uParser.parseM3u(playlist, "https://bestplay.my.id/wibowo1525")
    assertEquals(2, channels.size)

    assertEquals("Nusantara TV", channels[0].title)
    assertEquals("Berita", channels[0].groupTitle)
    assertEquals("https://cdn.example.com/logo.png", channels[0].logoUrl)
    assertEquals("https://stream.example.com/live/tv1.m3u8", channels[0].streamUrl)
    assertEquals("CustomPlayer/1.0", channels[0].userAgent)
    assertEquals("https://bestplay.my.id/", channels[0].referrer)
    assertTrue(channels[0].isLive)

    assertEquals("Cinema Action", channels[1].title)
    assertEquals("Film", channels[1].groupTitle)
    assertEquals("https://bestplay.my.id/vod/action.mp4", channels[1].streamUrl)
    assertEquals("OttClient/2.0", channels[1].userAgent)
    assertEquals("https://bestplay.my.id/play", channels[1].referrer)
    assertFalse(channels[1].isLive)
  }

  @Test
  fun streamProbe_infersMimeAndParsesPipeHeaders() {
    val parsed =
      StreamProbe.parsePipeHeaders(
        "https://cdn.example.com/live/master.m3u8?token=1|User-Agent=VLC&Origin=https://bestplay.my.id"
      )
    assertEquals("https://cdn.example.com/live/master.m3u8?token=1", parsed.cleanUrl)
    assertEquals("VLC", parsed.userAgent)
    assertEquals("https://bestplay.my.id", parsed.origin)
    assertEquals(MimeTypes.APPLICATION_M3U8, StreamProbe.inferMimeTypeFromUrl(parsed.cleanUrl))
  }

  @Test
  fun isHlsMediaPlaylist_detectsMasterStreamCorrectly() {
    val masterM3u8 =
      """
      #EXTM3U
      #EXT-X-STREAM-INF:BANDWIDTH=1280000,RESOLUTION=1280x720
      720p/index.m3u8
      """.trimIndent()

    assertTrue(M3uParser.isHlsMediaPlaylist(masterM3u8))
  }

  @Test
  fun extractStreamsFromHtml_findsEmbeddedHlsAndMp4() {
    val html =
      """
      <html>
        <head><title>BestPlay OTT Portal</title></head>
        <body>
          <video src="https:\/\/cdn.bestplay.my.id\/live\/stream.m3u8?token=abc"></video>
        </body>
      </html>
      """.trimIndent()

    assertEquals("BestPlay OTT Portal", M3uParser.extractHtmlTitle(html))
    val streams = M3uParser.extractStreamsFromHtml(html, "https://bestplay.my.id/wibowo1525")
    assertEquals(1, streams.size)
    assertEquals("https://cdn.bestplay.my.id/live/stream.m3u8?token=abc", streams[0].streamUrl)
  }
}
