package com.example.data.network

import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.net.URI

object AdBlocker {
  private val blockedHostFragments =
    setOf(
      "doubleclick.net",
      "googlesyndication.com",
      "googleadservices.com",
      "googletagservices.com",
      "adservice.google",
      "pagead2.googlesyndication",
      "popads.net",
      "popcash.net",
      "propellerads.com",
      "propellerclick.com",
      "adsterra.com",
      "adsterratools.com",
      "highperformanceformat.com",
      "profitablecpmrate.com",
      "topcreativeformat.com",
      "effectivegatecpm.com",
      "exoclick.com",
      "exosrv.com",
      "realsrv.com",
      "juicyads.com",
      "trafficjunky.com",
      "mgid.com",
      "taboola.com",
      "outbrain.com",
      "adskeeper.com",
      "adskeeper.co.uk",
      "hilltopads.net",
      "clickadu.com",
      "tsyndicate.com",
      "adtng.com",
      "acscdn.com",
      "histats.com",
      "mc.yandex.ru",
      "adnxs.com",
      "rubiconproject.com",
      "pubmatic.com",
      "openx.net",
      "criteo.com",
      "criteo.net",
      "smartadserver.com",
      "a-ads.com",
      "coinzilla.com",
      "bitmedia.io",
      "onclickalgo.com",
      "onmarshtomorrow.com",
      "alwingulla.com",
      "dolohen.com",
      "monetag.com",
      "richpush.co",
      "galaksion.com",
      "evadav.com",
      "pushance.com",
      "admaven.com",
      "ad-maven.com",
      "syndication.realsrv",
      "cdn.bmcdn",
      "betweendigital.com",
      "revcontent.com",
      "1xbet",
      "slot",
      "judol",
      "gacor",
    )

  private val blockedPathKeywords =
    listOf(
      "/ads/",
      "/adserver",
      "/adview",
      "/popunder",
      "/popup",
      "/banner-ads",
      "/iklan/",
      "vast.xml",
      "vpaid",
      "/prebid",
      "adsense",
      "pagead/",
      "adclick",
    )

  private val allowedEmbedKeywords =
    listOf(
      "lk21",
      "bestplay",
      "hydrax",
      "dood",
      "fembed",
      "streamtape",
      "filemoon",
      "vidhide",
      "mp4upload",
      "pixeldrain",
      "turbovid",
      "mixdrop",
      "upstream",
      "voe.",
      "lulu",
      "p2p",
      "play",
      "embed",
      "hls",
      "cdn",
      "cloudflare",
      "jsdelivr",
      "unpkg",
      "gstatic",
      "googleapis",
    )

  private fun extractHost(url: String): String {
    return runCatching { URI(url).host.orEmpty().lowercase() }.getOrDefault("")
  }

  fun isAdUrl(url: String): Boolean {
    val lower = url.lowercase()
    val host = extractHost(lower)
    if (host.isNotEmpty()) {
      for (blocked in blockedHostFragments) {
        if (host == blocked || host.endsWith(".$blocked") || host.contains(blocked)) {
          return true
        }
      }
    }
    for (kw in blockedPathKeywords) {
      if (lower.contains(kw)) {
        return true
      }
    }
    return false
  }

  fun isSuspiciousRedirect(targetUrl: String, currentPageUrl: String): Boolean {
    val lower = targetUrl.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
      return true // block intent://, market://, tel:, etc.
    }
    if (isAdUrl(lower)) return true

    val targetHost = extractHost(lower)
    val currentHost = extractHost(currentPageUrl)

    if (targetHost.isBlank() || currentHost.isBlank()) return false
    if (sameBaseDomain(targetHost, currentHost)) return false

    // Allow common video/player embed domains, block unknown aggressive ad redirects
    if (M3uParser.isLikelyDirectMediaUrl(lower)) return false
    if (allowedEmbedKeywords.any { targetHost.contains(it) }) return false

    return false
  }

  fun createEmptyResponse(): WebResourceResponse {
    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
  }

  const val ANTI_AD_INJECTION_JS =
    """
    (function() {
      try {
        window.open = function() { return null; };
        var styleId = 'playlink-adblock-style';
        if (!document.getElementById(styleId)) {
          var style = document.createElement('style');
          style.id = styleId;
          style.textContent = [
            '[id*="iklan"], [class*="iklan"], [class*="banner-ad"], [id*="banner-ad"],',
            '[class*="pop-ad"], [id*="pop-ad"], [class*="ads-"], [id*="ads-"],',
            '.floating-ads, .sticky-ad, .ad-overlay, .popup-overlay, #overlay-ads,',
            'ins.adsbygoogle, iframe[src*="doubleclick"], iframe[src*="adsterra"],',
            'iframe[src*="highperformanceformat"], iframe[src*="popads"],',
            'div[style*="z-index: 999999"], div[style*="z-index:999999"],',
            'div[style*="z-index: 2147483647"], div[style*="z-index:2147483647"] {',
            '  display: none !important; visibility: hidden !important; pointer-events: none !important; height: 0 !important;',
            '}'
          ].join(' ');
          (document.head || document.documentElement).appendChild(style);
        }
        function cleanDomAds() {
          var selectors = [
            '[id*="iklan"]', '[class*="iklan"]', 'ins.adsbygoogle',
            '.floating-ads', '.sticky-ad', '.ad-overlay', '.popup-overlay', '#overlay-ads'
          ];
          selectors.forEach(function(sel) {
            document.querySelectorAll(sel).forEach(function(el) {
              if (!el.querySelector('video')) el.remove();
            });
          });
          document.querySelectorAll('a[target="_blank"]').forEach(function(a) {
            var rect = a.getBoundingClientRect();
            if (rect.width > window.innerWidth * 0.65 && rect.height > window.innerHeight * 0.4 && !a.querySelector('video')) {
              a.style.display = 'none';
            }
          });
        }
        cleanDomAds();
        if (!window.__playlinkAdObserver) {
          window.__playlinkAdObserver = new MutationObserver(cleanDomAds);
          if (document.body) {
            window.__playlinkAdObserver.observe(document.body, { childList: true, subtree: true });
          }
        }
      } catch (e) {}
    })();
    """

  private fun sameBaseDomain(hostA: String, hostB: String): Boolean {
    val partsA = hostA.split('.')
    val partsB = hostB.split('.')
    val baseA = if (partsA.size >= 2) partsA.takeLast(2).joinToString(".") else hostA
    val baseB = if (partsB.size >= 2) partsB.takeLast(2).joinToString(".") else hostB
    return baseA == baseB
  }
}
