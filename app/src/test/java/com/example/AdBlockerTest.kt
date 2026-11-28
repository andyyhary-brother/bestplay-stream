package com.example

import com.example.data.network.AdBlocker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockerTest {

  @Test
  fun `blocks known ad networks and gambling or popup paths`() {
    assertTrue(AdBlocker.isAdUrl("https://googleads.g.doubleclick.net/pagead/ads"))
    assertTrue(AdBlocker.isAdUrl("https://serve.popads.net/c?a=123"))
    assertTrue(AdBlocker.isAdUrl("https://pl12345.highperformanceformat.com/invoke.js"))
    assertTrue(AdBlocker.isAdUrl("https://cdn.example.com/iklan/banner.jpg"))
    assertTrue(AdBlocker.isAdUrl("https://slotgacor88.xyz/promo"))
  }

  @Test
  fun `allows legitimate LK21 and BestPlay and HLS streams`() {
    assertFalse(AdBlocker.isAdUrl("https://tv13.lk21official.cc/"))
    assertFalse(AdBlocker.isAdUrl("https://bestplay.my.id/wibowo1525"))
    assertFalse(AdBlocker.isAdUrl("https://cdn.videostream.example/live/master.m3u8"))
  }

  @Test
  fun `blocks intent schemes and ad redirects while allowing same-domain and media`() {
    val current = "https://tv13.lk21official.cc/"
    assertTrue(AdBlocker.isSuspiciousRedirect("intent://scan/#Intent;end", current))
    assertTrue(AdBlocker.isSuspiciousRedirect("https://adsterra.com/click", current))
    assertFalse(AdBlocker.isSuspiciousRedirect("https://tv13.lk21official.cc/movie/test/", current))
    assertFalse(AdBlocker.isSuspiciousRedirect("https://cdn.example.net/video/stream.m3u8", current))
  }
}
