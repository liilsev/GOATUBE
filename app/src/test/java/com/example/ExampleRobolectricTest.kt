package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.YouTubeRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("GOATUBE", appName)
  }

  @Test
  fun `format iso durations accurately`() {
    assertEquals("12:04", YouTubeRepository.formatIsoDuration("PT12M4S"))
    assertEquals("1:05:09", YouTubeRepository.formatIsoDuration("PT1H5M9S"))
    assertEquals("0:45", YouTubeRepository.formatIsoDuration("PT45S"))
  }

  @Test
  fun `format compact counts accurately`() {
    assertEquals("950", YouTubeRepository.formatCompactCount(950))
    assertEquals("1.5K", YouTubeRepository.formatCompactCount(1500))
    assertEquals("2.4M", YouTubeRepository.formatCompactCount(2400000))
  }
}
