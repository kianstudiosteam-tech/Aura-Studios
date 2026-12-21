package com.example.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.core.effects.EffectCatalog
import com.example.core.effects.SavedCustomEffect
import com.example.core.model.AspectRatio
import com.example.core.model.VideoClip
import com.example.ui.editor.panels.EffectsStudioPanel
import com.example.ui.marketplace.MarketplaceScreen
import com.example.ui.newproject.NewProjectScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuraStudioUiTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun newProjectScreen_displaysAllAspectRatiosAndCustomCanvas() {
    composeTestRule.setContent {
      MyApplicationTheme {
        NewProjectScreen(onNavigateBack = {}, onProjectCreated = {})
      }
    }

    composeTestRule.onNodeWithText("New Canvas & Project").assertIsDisplayed()
    composeTestRule.onNodeWithTag("orientation_tab_custom").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("custom_canvas_width").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("custom_canvas_height").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("ratio_card_${AspectRatio.CUSTOM.name}").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun marketplaceScreen_switchesCategoriesAndShowsTemplates() {
    var backClicked = false
    composeTestRule.setContent {
      MyApplicationTheme {
        MarketplaceScreen(
          projectId = 0L,
          onNavigateBack = { backClicked = true },
          onOpenProjectInEditor = { _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithText("Cyberpunk Velocity Reel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("marketplace_cat_LUTS").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("marketplace_lazy_list").performScrollToNode(hasText("Film Portra"))
    composeTestRule.onNodeWithText("Film Portra").assertIsDisplayed()
    composeTestRule.onNodeWithTag("marketplace_back_btn").performClick()
    assertTrue(backClicked)
  }

  @Test
  fun effectsStudioPanel_displays260EffectsBrowserStackAndMyEffects() {
    val sampleDef = EffectCatalog.allEffects.first()
    val clip = VideoClip(
      uri = "sample://video_neon_city",
      title = "Cyber Clip",
      effects = listOf(EffectCatalog.createItem(sampleDef, 0.75f))
    )
    val customCombo = SavedCustomEffect(
      id = "my_1",
      name = "Tokyo Neon Stack",
      items = listOf(EffectCatalog.createItem(sampleDef, 0.8f))
    )

    composeTestRule.setContent {
      MyApplicationTheme {
        EffectsStudioPanel(
          selectedClip = clip,
          playheadLocalMs = 500L,
          selectedEffectItemId = clip.effects.first().id,
          previewingEffect = null,
          favoriteEffectIds = setOf(sampleDef.id),
          recentEffectIds = listOf(sampleDef.id),
          savedCustomEffects = listOf(customCombo),
          onPreviewEffect = {},
          onUpdatePreviewIntensity = {},
          onClearPreview = {},
          onCommitPreview = {},
          onAddEffect = {},
          onSelectEffectInStack = {},
          onUpdateEffectInStack = { _, _ -> },
          onReorderEffect = { _, _ -> },
          onToggleEffectEnabled = {},
          onDuplicateEffect = {},
          onRemoveEffectFromStack = {},
          onAddEffectKeyframe = {},
          onClearEffectKeyframes = {},
          onToggleFavoriteEffect = {},
          onSaveStackAsCustom = {},
          onApplyCustomCombo = { _, _ -> },
          onRenameCustomCombo = { _, _ -> },
          onDuplicateCustomCombo = {},
          onDeleteCustomCombo = {},
          onSetMask = { _, _ -> },
          onSetChromaKey = {},
          onAddOverlay = {}
        )
      }
    }

    composeTestRule.onNodeWithText("EFFECTS STUDIO 3.0").assertIsDisplayed()
    composeTestRule.onNodeWithTag("fx_verified_badge").performClick()
    composeTestRule.onNodeWithText("260 / 260 FX Verified").assertIsDisplayed()
    composeTestRule.onNodeWithText("Done").performClick()

    composeTestRule.onNodeWithTag("effect_search_input").performTextInput("Teal & Orange")
    composeTestRule.onNodeWithTag("effect_card_cin_teal_orange").assertIsDisplayed()

    composeTestRule.onNodeWithTag("fx_tab_1").performClick()
    composeTestRule.onNodeWithTag("fx_save_combo_btn").assertIsDisplayed()

    composeTestRule.onNodeWithTag("fx_tab_2").performClick()
    composeTestRule.onNodeWithText("Tokyo Neon Stack").assertIsDisplayed()
  }
}
