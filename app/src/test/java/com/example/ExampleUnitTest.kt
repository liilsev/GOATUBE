package com.example

import com.example.data.remote.StreamResolver
import com.example.data.repository.YouTubeRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun formatIsoDuration_parsesMinutesHoursSeconds() {
    assertEquals("12:04", YouTubeRepository.formatIsoDuration("PT12M4S"))
    assertEquals("1:05:09", YouTubeRepository.formatIsoDuration("PT1H5M9S"))
    assertEquals("0:45", YouTubeRepository.formatIsoDuration("PT45S"))
  }

  @Test
  fun formatCompactCount_formatsThousandsAndMillions() {
    assertEquals("950", YouTubeRepository.formatCompactCount(950))
    assertEquals("1.5K", YouTubeRepository.formatCompactCount(1500))
    assertEquals("2.4M", YouTubeRepository.formatCompactCount(2400000))
  }

  @Test
  fun formatFileSize_formatsBytesCorrectly() {
    assertEquals("0 MB", YouTubeRepository.formatFileSize(0L))
    assertEquals("512 KB", YouTubeRepository.formatFileSize(512 * 1024L))
    assertEquals("2.5 MB", YouTubeRepository.formatFileSize((2.5 * 1024 * 1024).toLong()))
  }

  @Test
  fun streamResolver_normalizesRelativeUrlsCorrectly() {
    assertEquals(
      "https://inv.nadeko.net/latest_version?id=abc&itag=18&local=true",
      StreamResolver.normalizeRelativeUrl(
        "https://inv.nadeko.net/",
        "/latest_version?id=abc&itag=18&local=true"
      )
    )
    assertEquals(
      "https://cdn.example.com/video.mp4",
      StreamResolver.normalizeRelativeUrl("https://inv.nadeko.net", "https://cdn.example.com/video.mp4")
    )
    assertNull(StreamResolver.normalizeRelativeUrl("https://inv.nadeko.net", "   "))
  }

  @Test
  fun streamResolver_parsesInvidiousAndPipedInstanceLists() {
    val invJson = """
      [
        ["inv.nadeko.net", {"type":"https","api":true,"cloudflare":false,"uri":"https://inv.nadeko.net/","monitor":{"down":false}}],
        ["cf.example", {"type":"https","api":true,"cloudflare":true,"uri":"https://cf.example/","monitor":{"down":false}}],
        ["down.example", {"type":"https","api":true,"uri":"https://down.example","monitor":{"down":true}}],
        ["onion.example", {"type":"onion","api":true,"uri":"http://onion.example"}]
      ]
    """.trimIndent()
    assertEquals(listOf("https://inv.nadeko.net"), StreamResolver.parseInvidiousInstancesJson(invJson))

    val pipedJson = """
      [
        {"name":"Piped Main","api_url":"https://pipedapi.kavin.rocks/"},
        {"name":"Invalid","api_url":"http://insecure.example"}
      ]
    """.trimIndent()
    assertEquals(listOf("https://pipedapi.kavin.rocks"), StreamResolver.parsePipedInstancesJson(pipedJson))
  }

  @Test
  fun streamResolver_parsesTeamPipedMarkdownAndVisitorDataAndWatchJson() {
    val md = """
      | Name | API URL | Locations |
      | --- | --- | --- |
      | Kavin | [pipedapi.kavin.rocks](https://pipedapi.kavin.rocks/) | US |
      | Badge | ![badge](https://pipedapi.kavin.rocks/registered/badge) | US |
      | Frontend | https://piped.video | US |
      | Coffee | https://api.piped.private.coffee | DE |
    """.trimIndent()
    assertEquals(
      listOf("https://pipedapi.kavin.rocks", "https://api.piped.private.coffee"),
      StreamResolver.parseTeamPipedMarkdown(md)
    )

    assertEquals(
      "Cgt1234567890abcdef",
      StreamResolver.extractVisitorDataFromText("""{"responseContext":{"visitorData":"Cgt1234567890abcdef"}}""")
    )
    assertEquals(
      "CgsAbCdEfGhIjKlMnOpQr",
      StreamResolver.extractVisitorDataFromText(""")]}'\n["CgsAbCdEfGhIjKlMnOpQr",null]""")
    )

    val html = """
      <html><script>var ytInitialPlayerResponse = {"playabilityStatus":{"status":"OK"},"streamingData":{"hlsManifestUrl":"https://manifest.googlevideo.com/test.m3u8"}};</script></html>
    """.trimIndent()
    assertEquals(
      """{"playabilityStatus":{"status":"OK"},"streamingData":{"hlsManifestUrl":"https://manifest.googlevideo.com/test.m3u8"}}""",
      StreamResolver.extractWatchHtmlPlayerJson(html)
    )
  }

  @Test
  fun streamResolver_initializesWithMoshiAndOkHttp() {
    val moshi = com.squareup.moshi.Moshi.Builder()
      .addLast(com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory())
      .build()
    val resolver = StreamResolver(okhttp3.OkHttpClient(), moshi)
    val candidate = com.example.data.remote.PlaybackCandidate(
      videoUrl = "https://cdn.example.com/video.mp4",
      audioUrl = "https://cdn.example.com/audio.m4a",
      userAgent = "CustomAgent/1.0"
    )
    assertEquals("https://cdn.example.com/video.mp4", candidate.videoUrl)
    assertEquals("https://cdn.example.com/audio.m4a", candidate.audioUrl)
    assertEquals("CustomAgent/1.0", candidate.userAgent)
    assertEquals(true, StreamResolver.ANDROID_USER_AGENT.contains("Android"))
    assertEquals(StreamResolver::class.java, resolver::class.java)
  }
}
