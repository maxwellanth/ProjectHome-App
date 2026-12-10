package com.projecthome.launcher

import com.projecthome.launcher.domain.model.ProgressStage
import com.projecthome.launcher.domain.model.ProjectThemeConfig
import com.projecthome.launcher.domain.model.SurfacePolarity
import com.projecthome.launcher.domain.model.ThemeMotif
import com.projecthome.launcher.ui.theme.MonochromeThemeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonochromeThemeEngineTest {

  @Test
  fun enforcesStrictSingleHueMonochromeInvariantAcrossAllStagesAndPolarities() {
    val targetHue = 215f
    val progressPoints = listOf(0f, 0.35f, 0.78f, 1.0f)

    for (polarity in listOf(SurfacePolarity.DARK, SurfacePolarity.LIGHT)) {
      for (motif in ThemeMotif.entries) {
        for (p in progressPoints) {
          val theme = MonochromeThemeEngine.resolve(
            config = ProjectThemeConfig(motif = motif, accentHue = targetHue, accentChroma = 0.70f, surfacePolarity = polarity),
            progress = p,
            activeRoadblockCount = 2,
            systemDark = true
          )

          val tokens = listOf(
            theme.background,
            theme.backgroundSecondary,
            theme.surface,
            theme.surfaceElevated,
            theme.border,
            theme.borderStrong,
            theme.inkPrimary,
            theme.inkMuted,
            theme.accent,
            theme.onAccent,
            theme.accentSoft,
            theme.backdropLine,
            theme.backdropGlow,
            theme.alertSurface,
            theme.alertInk
          )

          for (color in tokens) {
            val delta = maxOf(color.red, color.green, color.blue) - minOf(color.red, color.green, color.blue)
            val (h, _) = MonochromeThemeEngine.extractHueAndSaturation(color)
            if (delta > 0.005f) {
              // Exact 8-bit sRGB rounding bound: +-1/255 on the middle channel shifts hue by up to 60/(delta*255) deg
              val quantizationBound = (60f / (delta * 255f)) + 1.5f
              val dist = MonochromeThemeEngine.angularHueDistance(h, targetHue)
              assertTrue(
                "Expected monochrome hue near $targetHue, got $h (dist=$dist, bound=$quantizationBound, delta=$delta)",
                dist <= quantizationBound
              )
            }
          }
        }
      }
    }
  }

  @Test
  fun commandCenterThemeIsPureAchromaticGrayscale() {
    val cc = MonochromeThemeEngine.commandCenterTheme(overallProgress = 0.6f, totalActiveRoadblocks = 1, systemDark = true)
    assertTrue(cc.isAchromatic)
    val (_, accentSat) = MonochromeThemeEngine.extractHueAndSaturation(cc.accent)
    val (_, bgSat) = MonochromeThemeEngine.extractHueAndSaturation(cc.background)
    assertEquals(0f, accentSat, 0.001f)
    assertEquals(0f, bgSat, 0.001f)
  }

  @Test
  fun tensionScalesWithActiveRoadblocksAndExportsValidCssVariables() {
    val calm = MonochromeThemeEngine.resolve(ProjectThemeConfig(), progress = 0.1f, activeRoadblockCount = 0, systemDark = true)
    val tense = MonochromeThemeEngine.resolve(ProjectThemeConfig(), progress = 0.8f, activeRoadblockCount = 4, systemDark = true)

    assertEquals(ProgressStage.SPARK, calm.stage)
    assertEquals(0f, calm.tensionLevel, 0.001f)
    assertEquals(ProgressStage.VELOCITY, tense.stage)
    assertEquals(1f, tense.tensionLevel, 0.001f)

    val css = tense.toCssVariables()
    assertTrue(css.contains("--ph-accent: #"))
    assertTrue(css.contains("--ph-bg: #"))
    assertTrue(css.contains("--ph-progress: 0.800"))
    assertTrue(css.contains("--ph-tension: 1.000"))
  }
}
