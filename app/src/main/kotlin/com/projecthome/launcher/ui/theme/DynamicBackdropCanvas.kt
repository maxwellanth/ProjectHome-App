package com.projecthome.launcher.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.projecthome.launcher.domain.model.ThemeMotif
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural monochromatic backdrop canvas that dynamically evolves with project completion (0%..100%)
 * and pulses with monochromatic tension scanlines whenever active roadblocks exist.
 */
@Composable
fun DynamicBackdropCanvas(
  theme: ResolvedMonoTheme,
  modifier: Modifier = Modifier
) {
  val animatedProgress by animateFloatAsState(
    targetValue = theme.progress,
    animationSpec = tween(durationMillis = 650),
    label = "backdropProgress"
  )
  val animatedTension by animateFloatAsState(
    targetValue = theme.tensionLevel,
    animationSpec = tween(durationMillis = 500),
    label = "backdropTension"
  )
  val pulseTransition = rememberInfiniteTransition(label = "tensionPulse")
  val tensionPulse by pulseTransition.animateFloat(
    initialValue = 0.45f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 1800, easing = LinearEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "pulseVal"
  )

  Canvas(modifier = modifier.fillMaxSize()) {
    if (size.width < 1f || size.height < 1f) return@Canvas

    // Base monochromatic vertical tonal gradient
    drawRect(
      brush = Brush.verticalGradient(
        colors = listOf(theme.backgroundSecondary, theme.background, theme.background)
      )
    )

    // Subtle single-hue radial atmospheric bloom whose radius & luminance grow with progress
    val glowRadius = (size.maxDimension * (0.45f + animatedProgress * 0.45f)).coerceAtLeast(1f)
    val glowAlpha = 0.08f + animatedProgress * 0.16f
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(theme.backdropGlow.copy(alpha = glowAlpha), Color.Transparent),
        center = Offset(size.width * 0.78f, size.height * 0.14f),
        radius = glowRadius
      ),
      radius = glowRadius,
      center = Offset(size.width * 0.78f, size.height * 0.14f)
    )

    when (theme.motif) {
      ThemeMotif.BLUEPRINT -> drawBlueprint(theme.backdropLine, animatedProgress)
      ThemeMotif.CONSTELLATION -> drawConstellation(theme.backdropLine, theme.accent, animatedProgress)
      ThemeMotif.TOPOGRAPHIC -> drawTopographic(theme.backdropLine, animatedProgress)
      ThemeMotif.TERMINAL -> drawTerminal(theme.backdropLine, animatedProgress)
      ThemeMotif.EDITORIAL -> drawEditorial(theme.backdropLine, animatedProgress)
      ThemeMotif.ORGANIC_BLOOM -> drawOrganicBloom(theme.backdropLine, theme.accent, animatedProgress)
    }

    // Monochromatic roadblock tension framing: sharp top edge vignette + subtle scanlines
    if (animatedTension > 0.01f) {
      val edgeAlpha = (0.14f + 0.14f * animatedTension) * tensionPulse
      drawRect(
        brush = Brush.verticalGradient(
          colors = listOf(theme.accent.copy(alpha = edgeAlpha), Color.Transparent),
          startY = 0f,
          endY = size.height * 0.22f
        ),
        size = Size(size.width, size.height * 0.22f)
      )
      val scanStep = 14f
      var y = 6f
      while (y < size.height * 0.16f) {
        drawLine(
          color = theme.inkPrimary.copy(alpha = 0.05f * animatedTension * tensionPulse),
          start = Offset(0f, y),
          end = Offset(size.width, y),
          strokeWidth = 1f
        )
        y += scanStep
      }
    }
  }
}

private fun DrawScope.drawBlueprint(lineColor: Color, progress: Float) {
  val step = (size.width / 8f).coerceAtLeast(12f)
  val gridAlpha = 0.06f + progress * 0.06f
  var x = 0f
  while (x <= size.width) {
    drawLine(lineColor.copy(alpha = gridAlpha), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
    x += step
  }
  var y = 0f
  while (y <= size.height) {
    drawLine(lineColor.copy(alpha = gridAlpha), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
    y += step
  }

  val center = Offset(size.width * 0.82f, size.height * 0.16f)
  val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
  for (i in 1..4) {
    val r = size.width * (0.14f * i)
    val sweep = 90f + 270f * progress
    drawArc(
      color = lineColor.copy(alpha = 0.10f + progress * 0.14f),
      startAngle = -90f,
      sweepAngle = sweep,
      useCenter = false,
      topLeft = Offset(center.x - r, center.y - r),
      size = Size(r * 2f, r * 2f),
      style = Stroke(width = if (i == 2) 2f else 1.2f, pathEffect = if (progress < 0.6f && i % 2 == 1) dash else null)
    )
  }
}

private fun DrawScope.drawConstellation(lineColor: Color, accent: Color, progress: Float) {
  val nodes = listOf(
    Offset(0.14f, 0.12f), Offset(0.36f, 0.08f), Offset(0.58f, 0.17f),
    Offset(0.84f, 0.11f), Offset(0.74f, 0.28f), Offset(0.46f, 0.26f),
    Offset(0.20f, 0.30f), Offset(0.88f, 0.44f), Offset(0.62f, 0.42f),
    Offset(0.28f, 0.50f), Offset(0.78f, 0.64f), Offset(0.16f, 0.72f)
  ).map { Offset(it.x * size.width, it.y * size.height) }

  val activeEdgeCount = ((nodes.size - 1) * (0.25f + progress * 0.75f)).toInt().coerceIn(1, nodes.size - 1)
  for (i in 0 until activeEdgeCount) {
    drawLine(
      color = lineColor.copy(alpha = 0.10f + progress * 0.16f),
      start = nodes[i],
      end = nodes[i + 1],
      strokeWidth = 1.4f
    )
  }
  nodes.forEachIndexed { idx, pt ->
    val lit = idx <= activeEdgeCount
    drawCircle(
      color = if (lit) accent.copy(alpha = 0.32f + progress * 0.30f) else lineColor.copy(alpha = 0.14f),
      radius = if (lit) 4.5f + progress * 2.5f else 2.5f,
      center = pt
    )
  }
}

private fun DrawScope.drawTopographic(lineColor: Color, progress: Float) {
  val layers = (4 + (progress * 6).toInt()).coerceIn(4, 10)
  for (layer in 0 until layers) {
    val path = Path()
    val baseY = size.height * (0.06f + layer * 0.085f)
    val amp = 14f + layer * 5f + progress * 12f
    path.moveTo(0f, baseY)
    var x = 0f
    val step = size.width / 16f
    while (x <= size.width + step) {
      val rad = (x / size.width) * 2.0 * PI + layer * 0.7
      val y = baseY + (sin(rad) * amp + cos(rad * 1.6) * (amp * 0.35f)).toFloat()
      path.lineTo(x, y)
      x += step
    }
    drawPath(
      path = path,
      color = lineColor.copy(alpha = 0.08f + progress * 0.10f),
      style = Stroke(width = 1.3f)
    )
  }
}

private fun DrawScope.drawTerminal(lineColor: Color, progress: Float) {
  val spacing = (size.width / 14f).coerceAtLeast(10f)
  val activeRows = (size.height / spacing * (0.35f + progress * 0.65f)).toInt()
  var row = 0
  var y = spacing * 0.6f
  while (y < size.height) {
    val alpha = if (row <= activeRows) 0.12f + progress * 0.10f else 0.05f
    var x = spacing * 0.6f
    while (x < size.width) {
      drawCircle(color = lineColor.copy(alpha = alpha), radius = 1.6f, center = Offset(x, y))
      x += spacing
    }
    y += spacing
    row++
  }
  val progressY = size.height * (0.08f + progress * 0.25f)
  drawLine(
    color = lineColor.copy(alpha = 0.20f + progress * 0.15f),
    start = Offset(0f, progressY),
    end = Offset(size.width * (0.3f + progress * 0.7f), progressY),
    strokeWidth = 2f
  )
}

private fun DrawScope.drawEditorial(lineColor: Color, progress: Float) {
  val bandWidth = size.width * (0.18f + progress * 0.14f)
  drawRect(
    color = lineColor.copy(alpha = 0.06f + progress * 0.05f),
    topLeft = Offset(size.width - bandWidth, 0f),
    size = Size(bandWidth, size.height)
  )
  val lines = 5
  for (i in 0 until lines) {
    val y = size.height * (0.10f + i * 0.18f)
    val startX = if (i % 2 == 0) 0f else size.width * 0.28f
    val endX = startX + (size.width - startX) * (0.4f + progress * 0.6f)
    drawLine(
      color = lineColor.copy(alpha = 0.10f + progress * 0.10f),
      start = Offset(startX, y),
      end = Offset(endX, y),
      strokeWidth = 1.2f
    )
  }
}

private fun DrawScope.drawOrganicBloom(lineColor: Color, accent: Color, progress: Float) {
  val origin = Offset(size.width * 0.86f, size.height * 0.15f)
  val rings = 3 + (progress * 5).toInt()
  for (i in 1..rings) {
    val radius = size.width * (0.09f * i) * (0.75f + progress * 0.35f)
    drawCircle(
      color = lineColor.copy(alpha = (0.16f - i * 0.015f).coerceAtLeast(0.04f) + progress * 0.08f),
      radius = radius,
      center = origin,
      style = Stroke(width = if (i == rings) 2f else 1.2f)
    )
  }
  val petals = 6
  for (k in 0 until petals) {
    val angle = (k * (2.0 * PI / petals)) + progress * 0.45
    val dist = size.width * (0.12f + progress * 0.16f)
    val center = Offset(
      origin.x + (cos(angle) * dist).toFloat(),
      origin.y + (sin(angle) * dist).toFloat()
    )
    drawCircle(
      color = accent.copy(alpha = 0.06f + progress * 0.08f),
      radius = size.width * (0.06f + progress * 0.05f),
      center = center,
      style = Stroke(width = 1.2f)
    )
  }
}
