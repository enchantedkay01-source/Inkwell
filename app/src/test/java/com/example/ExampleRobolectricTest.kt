package com.example

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.Novel
import com.example.ui.DashboardScreen
import com.example.ui.theme.InkwellTheme
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `bundled drawable images decode to valid bitmaps`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val hero = BitmapFactory.decodeResource(context.resources, R.drawable.img_inkwell_hero_1797683994078)
    val defaultCover = BitmapFactory.decodeResource(context.resources, R.drawable.img_default_cover_1797685561207)
    assertNotNull("Expected hero image to decode", hero)
    assertNotNull("Expected default cover image to decode", defaultCover)
    assertTrue("Expected default cover width > 0", defaultCover.width > 0)
    assertTrue("Expected default cover height > 0", defaultCover.height > 0)
  }

  @Test
  fun `dashboard renders empty library and active novel states cleanly`() {
    composeTestRule.setContent {
      InkwellTheme {
        DashboardScreen(
          novels = emptyList(),
          activeNovel = null,
          chapters = emptyList(),
          profile = null,
          todayWords = 0,
          syncing = false,
          onSelectNovel = {},
          onOpenNewNovel = {},
          onEditNovel = {},
          onContinueWriting = {},
          onOpenCoverStudio = {},
          onOpenExport = {},
          onOpenDictionary = {},
          onOpenSettings = {},
          onOpenOutlineBuilder = {},
          onAddChapter = {},
          onEditChapter = {},
          onMoveChapter = { _, _ -> },
          onDeleteChapter = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("create_first_novel_button").assertIsDisplayed()
  }

  @Test
  fun `dashboard renders active novel card with default cover cleanly`() {
    val sampleNovel = Novel(
      id = "novel_1",
      userId = "user_1",
      title = "The Amber Lantern",
      genre = "Fantasy",
      logline = "A watchmaker discovers a lantern that remembers forgotten futures."
    )
    composeTestRule.setContent {
      InkwellTheme {
        DashboardScreen(
          novels = listOf(sampleNovel),
          activeNovel = sampleNovel,
          chapters = emptyList(),
          profile = null,
          todayWords = 250,
          syncing = false,
          onSelectNovel = {},
          onOpenNewNovel = {},
          onEditNovel = {},
          onContinueWriting = {},
          onOpenCoverStudio = {},
          onOpenExport = {},
          onOpenDictionary = {},
          onOpenSettings = {},
          onOpenOutlineBuilder = {},
          onAddChapter = {},
          onEditChapter = {},
          onMoveChapter = { _, _ -> },
          onDeleteChapter = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("hero_cover_thumbnail").assertIsDisplayed()
    composeTestRule.onNodeWithTag("continue_writing_button").assertIsDisplayed()
  }
}
