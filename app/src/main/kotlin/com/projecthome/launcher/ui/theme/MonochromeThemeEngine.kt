package com.projecthome.launcher.ui.theme

import androidx.compose.ui.graphics.Color
import com.projecthome.launcher.domain.ProgressCalculator
import com.projecthome.launcher.domain.model.ProgressStage
import com.projecthome.launcher.domain.model.ProjectThemeConfig
import com.projecthome.launcher.domain.model.SurfacePolarity
import com.projecthome.launcher.domain.model.ThemeMotif
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Strictly monochromatic single-hue tonal palette resolved dynamically from:
 *  - Base [ProjectThemeConfig] (hue, chroma, motif, polarity)
 *  - Live completion [progress] in [0f, 1f]
 *  - Active roadblock count ([tensionLevel] in [0f, 1f])
 *
 * Every surface, ink, border, accent, and backdrop glow stays strictly inside the page's single hue
 * (or pure achromatic grayscale when chroma == 0f) so each page has calm, distraction-free tonal unity.
 */
data class ResolvedMonoTheme(
  val hue: Float,
  val isAchromatic: Boolean,
  val isDark: Boolean,
  val motif: ThemeMotif,
  val progress: Float,
  val stage: ProgressStage,
  val tensionLevel: Float,
  val background: Color,
  val backgroundSecondary: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val border: Color,
  val borderStrong: Color,
  val inkPrimary: Color,
  val inkMuted: Color,
  val accent: Color,
  val onAccent: Color,
  val accentSoft: Color,
  val backdropLine: Color,
  val backdropGlow: Color,
  val alertSurface: Color,
  val alertInk: Color
) {
  fun toCssVariables(): String = buildString {
    append("--ph-bg: ").append(background.toCssHex()).append(";")
    append("--ph-surface: ").append(surface.toCssHex()).append(";")
    append("--ph-card: ").append(surfaceElevated.toCssHex()).append(";")
    append("--ph-border: ").append(borderStrong.toCssHex()).append(";")
    append("--ph-ink: ").append(inkPrimary.toCssHex()).append(";")
    append("--ph-ink-muted: ").append(inkMuted.toCssHex()).append(";")
    append("--ph-accent: ").append(accent.toCssHex()).append(";")
    append("--ph-on-accent: ").append(onAccent.toCssHex()).append(";")
    append("--ph-progress: ").append("%.3f".format(progress)).append(";")
    append("--ph-tension: ").append("%.3f".format(tensionLevel)).append(";")
    append("--ph-stage: '").append(stage.label).append("';")
  }
}

data class MonoSwatchPreset(
  val name: String,
  val hue: Float,
  val chroma: Float
)

object MonochromeThemeEngine {

  val presets: List<MonoSwatchPreset> = listOf(
    MonoSwatchPreset("Carbon", 0f, 0f),
    MonoSwatchPreset("Cobalt", 215f, 0.72f),
    MonoSwatchPreset("Sage", 148f, 0.56f),
    MonoSwatchPreset("Terracotta", 18f, 0.62f),
    MonoSwatchPreset("Amber", 38f, 0.68f),
    MonoSwatchPreset("Violet", 268f, 0.58f),
    MonoSwatchPreset("Teal", 184f, 0.60f),
    MonoSwatchPreset("Crimson", 352f, 0.58f)
  )

  /** Neutral grayscale monochrome palette used by the Command Center (Page 0). */
  fun commandCenterTheme(
    overallProgress: Float,
    totalActiveRoadblocks: Int,
    systemDark: Boolean
  ): ResolvedMonoTheme {
    return resolve(
      config = ProjectThemeConfig(
        motif = ThemeMotif.TERMINAL,
        accentHue = 0f,
        accentChroma = 0f,
        surfacePolarity = if (systemDark) SurfacePolarity.DARK else SurfacePolarity.DARK
      ),
      progress = overallProgress,
      activeRoadblockCount = totalActiveRoadblocks,
      systemDark = true
    )
  }

  fun resolve(
    config: ProjectThemeConfig,
    progress: Float,
    activeRoadblockCount: Int,
    systemDark: Boolean
  ): ResolvedMonoTheme {
    val p = progress.coerceIn(0f, 1f)
    val stage = ProgressCalculator.stageForProgress(p)
    val tension = (activeRoadblockCount.coerceAtLeast(0).coerceAtMost(3) / 3f)
    val hue = ((config.accentHue % 360f) + 360f) % 360f
    val baseChroma = config.accentChroma.coerceIn(0f, 1f)
    val isAchromatic = baseChroma < 0.03f

    val isDark = when (config.surfacePolarity) {
      SurfacePolarity.DARK -> true
      SurfacePolarity.LIGHT -> false
      SurfacePolarity.AUTO -> systemDark
    }

    // Dynamic evolution factor: Spark is whisper-muted; Building deepens; Velocity intensifies; Shipped brightens cleanly.
    val evolutionChromaBoost = when (stage) {
      ProgressStage.SPARK -> 0.55f + p * 0.4f
      ProgressStage.BUILDING -> 0.72f + p * 0.35f
      ProgressStage.VELOCITY -> 0.90f + p * 0.20f
      ProgressStage.SHIPPED -> 1.0f
    }
    val effectiveChroma = if (isAchromatic) 0f else (baseChroma * evolutionChromaBoost).coerceIn(0.05f, 0.95f)

    return if (isDark) {
      val bgLightness = (0.055f + p * 0.035f).coerceIn(0.05f, 0.11f)
      val bgSecondaryLightness = (bgLightness + 0.045f + p * 0.025f).coerceIn(0.08f, 0.17f)
      val surfaceLightness = (0.105f + p * 0.028f).coerceIn(0.10f, 0.16f)
      val surfaceElevatedLightness = (0.155f + p * 0.032f).coerceIn(0.14f, 0.21f)
      val accentLightness = when (stage) {
        ProgressStage.SPARK -> 0.64f
        ProgressStage.BUILDING -> 0.69f
        ProgressStage.VELOCITY -> 0.74f
        ProgressStage.SHIPPED -> 0.84f
      }
      val bgSat = effectiveChroma * 0.36f
      val surfaceSat = effectiveChroma * 0.34f
      val borderSat = effectiveChroma * (0.42f + tension * 0.25f)

      val bg = hslToColor(hue, bgSat, bgLightness)
      val bg2 = hslToColor(hue, bgSat * 1.15f, bgSecondaryLightness)
      val surface = hslToColor(hue, surfaceSat, surfaceLightness)
      val elevated = hslToColor(hue, surfaceSat * 1.05f, surfaceElevatedLightness)
      val border = hslToColor(hue, borderSat, 0.25f + p * 0.06f)
      val borderStrong = hslToColor(hue, borderSat, (0.38f + p * 0.09f + tension * 0.16f).coerceAtMost(0.75f))
      val inkPrimary = hslToColor(hue, effectiveChroma * 0.14f, 0.94f)
      val inkMuted = hslToColor(hue, effectiveChroma * 0.20f, 0.68f)
      val accent = hslToColor(hue, effectiveChroma, accentLightness)
      val onAccent = hslToColor(hue, effectiveChroma * 0.35f, 0.08f)
      val accentSoft = hslToColor(hue, effectiveChroma * 0.55f, 0.22f + p * 0.05f)
      val backdropLine = hslToColor(hue, effectiveChroma * 0.65f, 0.58f + p * 0.16f)
      val backdropGlow = hslToColor(hue, effectiveChroma * 0.85f, 0.44f + p * 0.16f)
      // High-contrast inverted monochrome alert card for blockers (zero hue drift!)
      val alertSurface = hslToColor(hue, effectiveChroma * 0.25f, 0.90f)
      val alertInk = hslToColor(hue, effectiveChroma * 0.40f, 0.09f)

      ResolvedMonoTheme(
        hue = hue,
        isAchromatic = isAchromatic,
        isDark = true,
        motif = config.motif,
        progress = p,
        stage = stage,
        tensionLevel = tension,
        background = bg,
        backgroundSecondary = bg2,
        surface = surface,
        surfaceElevated = elevated,
        border = border,
        borderStrong = borderStrong,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        accent = accent,
        onAccent = onAccent,
        accentSoft = accentSoft,
        backdropLine = backdropLine,
        backdropGlow = backdropGlow,
        alertSurface = alertSurface,
        alertInk = alertInk
      )
    } else {
      val bgLightness = (0.965f - p * 0.025f).coerceIn(0.92f, 0.97f)
      val bgSecondaryLightness = (bgLightness - 0.045f).coerceIn(0.86f, 0.94f)
      val surfaceLightness = (0.93f - p * 0.02f).coerceIn(0.89f, 0.95f)
      val surfaceElevatedLightness = 0.985f
      val accentLightness = when (stage) {
        ProgressStage.SPARK -> 0.34f
        ProgressStage.BUILDING -> 0.30f
        ProgressStage.VELOCITY -> 0.26f
        ProgressStage.SHIPPED -> 0.20f
      }
      val bgSat = effectiveChroma * 0.22f
      val surfaceSat = effectiveChroma * 0.26f
      val borderSat = effectiveChroma * (0.35f + tension * 0.25f)

      val bg = hslToColor(hue, bgSat, bgLightness)
      val bg2 = hslToColor(hue, bgSat * 1.25f, bgSecondaryLightness)
      val surface = hslToColor(hue, surfaceSat, surfaceLightness)
      val elevated = hslToColor(hue, surfaceSat * 0.5f, surfaceElevatedLightness)
      val border = hslToColor(hue, borderSat, 0.78f - p * 0.06f)
      val borderStrong = hslToColor(hue, borderSat, (0.60f - p * 0.10f - tension * 0.18f).coerceAtLeast(0.24f))
      val inkPrimary = hslToColor(hue, effectiveChroma * 0.28f, 0.12f)
      val inkMuted = hslToColor(hue, effectiveChroma * 0.25f, 0.38f)
      val accent = hslToColor(hue, effectiveChroma, accentLightness)
      val onAccent = hslToColor(hue, effectiveChroma * 0.12f, 0.97f)
      val accentSoft = hslToColor(hue, effectiveChroma * 0.42f, 0.85f - p * 0.05f)
      val backdropLine = hslToColor(hue, effectiveChroma * 0.60f, 0.42f - p * 0.10f)
      val backdropGlow = hslToColor(hue, effectiveChroma * 0.70f, 0.62f - p * 0.10f)
      // High-contrast inverted monochrome alert card for blockers (zero hue drift!)
      val alertSurface = hslToColor(hue, effectiveChroma * 0.35f, 0.14f)
      val alertInk = hslToColor(hue, effectiveChroma * 0.12f, 0.96f)

      ResolvedMonoTheme(
        hue = hue,
        isAchromatic = isAchromatic,
        isDark = false,
        motif = config.motif,
        progress = p,
        stage = stage,
        tensionLevel = tension,
        background = bg,
        backgroundSecondary = bg2,
        surface = surface,
        surfaceElevated = elevated,
        border = border,
        borderStrong = borderStrong,
        inkPrimary = inkPrimary,
        inkMuted = inkMuted,
        accent = accent,
        onAccent = onAccent,
        accentSoft = accentSoft,
        backdropLine = backdropLine,
        backdropGlow = backdropGlow,
        alertSurface = alertSurface,
        alertInk = alertInk
      )
    }
  }

  /** Pure HSL -> Compose [Color] conversion (JVM-safe, no android.graphics dependency). */
  fun hslToColor(hueDeg: Float, saturation: Float, lightness: Float, alpha: Float = 1f): Color {
    val h = (((hueDeg % 360f) + 360f) % 360f) / 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)

    if (s == 0f) {
      return Color(l, l, l, alpha.coerceIn(0f, 1f))
    }

    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    val r = hueToRgb(p, q, h + 1f / 3f)
    val g = hueToRgb(p, q, h)
    val b = hueToRgb(p, q, h - 1f / 3f)
    return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), alpha.coerceIn(0f, 1f))
  }

  /** Extracts hue in [0f, 360f) and saturation in [0f, 1f] from any [Color] (used in unit tests). */
  fun extractHueAndSaturation(color: Color): Pair<Float, Float> {
    val r = color.red
    val g = color.green
    val b = color.blue
    val maxVal = max(r, max(g, b))
    val minVal = min(r, min(g, b))
    val delta = maxVal - minVal
    if (delta < 0.0001f) return 0f to 0f

    val l = (maxVal + minVal) / 2f
    val sat = if (l > 0.5f) delta / (2f - maxVal - minVal) else delta / (maxVal + minVal)
    val rawHue = when (maxVal) {
      r -> ((g - b) / delta) + (if (g < b) 6f else 0f)
      g -> ((b - r) / delta) + 2f
      else -> ((r - g) / delta) + 4f
    }
    return ((rawHue * 60f) % 360f + 360f) % 360f to sat.coerceIn(0f, 1f)
  }

  fun angularHueDistance(h1: Float, h2: Float): Float {
    val diff = abs(((h1 % 360f) + 360f) % 360f - ((h2 % 360f) + 360f) % 360f)
    return min(diff, 360f - diff)
  }

  private fun hueToRgb(p: Float, q: Float, tInput: Float): Float {
    var t = tInput
    if (t < 0f) t += 1f
    if (t > 1f) t -= 1f
    return when {
      t < 1f / 6f -> p + (q - p) * 6f * t
      t < 1f / 2f -> q
      t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
      else -> p
    }
  }
}

fun Color.toCssHex(): String {
  val r = (red * 255f).roundToInt().coerceIn(0, 255)
  val g = (green * 255f).roundToInt().coerceIn(0, 255)
  val b = (blue * 255f).roundToInt().coerceIn(0, 255)
  return "#%02x%02x%02x".format(r, g, b)
}
