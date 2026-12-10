package com.projecthome.launcher.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.projecthome.launcher.domain.model.ProjectThemeConfig
import com.projecthome.launcher.domain.model.SurfacePolarity
import com.projecthome.launcher.domain.model.ThemeMotif
import com.projecthome.launcher.ui.theme.DynamicBackdropCanvas
import com.projecthome.launcher.ui.theme.MonochromeThemeEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeCustomizerSheet(
  projectName: String,
  initialConfig: ProjectThemeConfig,
  currentProgress: Float,
  onSaveTheme: (ProjectThemeConfig) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var motif by remember { mutableStateOf(initialConfig.motif) }
  var hue by remember { mutableFloatStateOf(initialConfig.accentHue) }
  var chroma by remember { mutableFloatStateOf(initialConfig.accentChroma) }
  var polarity by remember { mutableStateOf(initialConfig.surfacePolarity) }
  var previewProgress by remember { mutableFloatStateOf(currentProgress.coerceIn(0f, 1f)) }
  var simulateBlocker by remember { mutableStateOf(false) }

  val systemDark = isSystemInDarkTheme()
  val candidateConfig = ProjectThemeConfig(
    motif = motif,
    accentHue = hue,
    accentChroma = chroma,
    surfacePolarity = polarity
  )
  val previewTheme = MonochromeThemeEngine.resolve(
    config = candidateConfig,
    progress = previewProgress,
    activeRoadblockCount = if (simulateBlocker) 2 else 0,
    systemDark = systemDark
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF0E0E0E),
    contentColor = Color(0xFFF2F2F2),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Column {
        Text("MONOCHROMATIC THEME STUDIO", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
        Text(projectName, style = MaterialTheme.typography.headlineMedium, color = Color.White)
      }

      // Live Evolving Monochrome Preview Card
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .height(148.dp),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, previewTheme.borderStrong)
      ) {
        Box(modifier = Modifier.fillMaxSize()) {
          DynamicBackdropCanvas(theme = previewTheme)
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = previewTheme.accentSoft,
                border = BorderStroke(1.dp, previewTheme.borderStrong)
              ) {
                Text(
                  text = "${previewTheme.stage.label.uppercase()} · ${(previewProgress * 100).toInt()}%",
                  style = MaterialTheme.typography.labelSmall,
                  color = previewTheme.inkPrimary,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
              }
              Text(
                text = if (simulateBlocker) "TENSION ACTIVE" else motif.displayName.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = previewTheme.accent
              )
            }
            Column {
              Text(projectName, style = MaterialTheme.typography.titleMedium, color = previewTheme.inkPrimary)
              Text(
                text = if (previewTheme.isAchromatic) "Pure Grayscale Monochrome" else "Single-Hue Monochrome (${hue.toInt()}°)",
                style = MaterialTheme.typography.bodySmall,
                color = previewTheme.inkMuted
              )
            }
          }
        }
      }

      // Preview Evolution Slider + Blocker Tension Simulator
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("PREVIEW PROGRESS EVOLUTION", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
          Text("${(previewProgress * 100).toInt()}% (${previewTheme.stage.label})", style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
        Slider(
          value = previewProgress,
          onValueChange = { previewProgress = it },
          colors = SliderDefaults.colors(thumbColor = previewTheme.accent, activeTrackColor = previewTheme.accent)
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text("Simulate Active Roadblock Tension", style = MaterialTheme.typography.bodySmall, color = Color(0xFFC8C8C8))
          Switch(checked = simulateBlocker, onCheckedChange = { simulateBlocker = it })
        }
      }

      // Monochrome Swatch Presets
      Text("SINGLE-HUE PRESETS", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        MonochromeThemeEngine.presets.forEach { preset ->
          val swatchColor = MonochromeThemeEngine.hslToColor(preset.hue, preset.chroma, 0.65f)
          Surface(
            onClick = {
              hue = preset.hue
              chroma = preset.chroma
            },
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, if (kotlin.math.abs(chroma - preset.chroma) < 0.05f && (preset.chroma == 0f || kotlin.math.abs(hue - preset.hue) < 8f)) Color.White else Color(0xFF323232))
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(14.dp)
                  .clip(CircleShape)
                  .background(swatchColor)
              )
              Text(preset.name, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
          }
        }
      }

      // Fine Hue & Chroma Controls
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("CUSTOM MONO HUE: ${hue.toInt()}°", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
        Slider(
          value = hue,
          onValueChange = { hue = it },
          valueRange = 0f..359f,
          colors = SliderDefaults.colors(thumbColor = previewTheme.accent, activeTrackColor = previewTheme.accent)
        )
        Text("CHROMA INTENSITY: ${(chroma * 100).toInt()}% (0% = PURE GRAYSCALE)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
        Slider(
          value = chroma,
          onValueChange = { chroma = it },
          valueRange = 0f..1f,
          colors = SliderDefaults.colors(thumbColor = previewTheme.accent, activeTrackColor = previewTheme.accent)
        )
      }

      // 6 Procedural Visual Motifs
      Text("EVOLVING VISUAL MOTIF", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        ThemeMotif.entries.forEach { m ->
          val selected = motif == m
          Surface(
            onClick = { motif = m },
            shape = RoundedCornerShape(14.dp),
            color = if (selected) Color.White else Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, if (selected) Color.White else Color(0xFF333333))
          ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
              Text(
                text = m.displayName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) Color(0xFF0E0E0E) else Color.White
              )
              Text(
                text = m.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color(0xFF333333) else Color(0xFF8C8C8C)
              )
            }
          }
        }
      }

      // Surface Polarity
      Text("SURFACE POLARITY", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SurfacePolarity.entries.forEach { p ->
          val selected = polarity == p
          Surface(
            onClick = { polarity = p },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            color = if (selected) Color.White else Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, if (selected) Color.White else Color(0xFF333333))
          ) {
            Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
              Text(
                text = p.displayName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) Color(0xFF0E0E0E) else Color.White
              )
            }
          }
        }
      }

      Button(
        onClick = {
          onSaveTheme(candidateConfig)
          onDismiss()
        },
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 24.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
      ) {
        Text("Apply Monochromatic Theme", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}
