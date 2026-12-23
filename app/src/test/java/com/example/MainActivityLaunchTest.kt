package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityLaunchTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivity_launchesWithBundledWebViewAsset() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val html = context.assets.open("sifo-ai.html").bufferedReader().use { it.readText() }
        assertTrue(html.contains("sifo AI"))
        assertTrue(html.contains("gemini-flash-lite-latest"))
        assertTrue(html.contains("gemini-flash-latest"))
        assertTrue(html.contains("SifoAndroid"))

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sifo_webview").assertIsDisplayed()
    }
}
