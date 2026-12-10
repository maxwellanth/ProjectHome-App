package com.projecthome.launcher.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projecthome.launcher.data.apps.LaunchableApp
import com.projecthome.launcher.domain.model.PortfolioSummary
import com.projecthome.launcher.domain.model.SprintTimerState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeLauncherPage(
  pinnedApps: List<LaunchableApp>,
  frictionPackages: Set<String>,
  monochromeIcons: Boolean,
  showFocusPill: Boolean,
  portfolioSummary: PortfolioSummary,
  sprintTimer: SprintTimerState?,
  onLaunchApp: (LaunchableApp) -> Unit,
  onUnpinApp: (LaunchableApp) -> Unit,
  onToggleFrictionApp: (String) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onOpenAppDrawer: (focusSearch: Boolean) -> Unit,
  onFocusPillClick: () -> Unit,
  onOpenAgent: () -> Unit,
  onSwipeHintLeft: () -> Unit,
  onSwipeHintRight: () -> Unit,
  hasProjects: Boolean,
  modifier: Modifier = Modifier
) {
  var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      nowMillis = System.currentTimeMillis()
      delay(15_000L)
    }
  }

  val timeText = remember(nowMillis) {
    SimpleDateFormat("h:mm", Locale.getDefault()).format(Date(nowMillis))
  }
  val dateText = remember(nowMillis) {
    SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMillis)).uppercase()
  }

  val monoFilter = remember {
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .pointerInput(Unit) {
        var accumulatedDrag = 0f
        detectVerticalDragGestures(
          onDragStart = { accumulatedDrag = 0f },
          onVerticalDrag = { _, dragAmount ->
            accumulatedDrag += dragAmount
            if (accumulatedDrag < -90f) {
              accumulatedDrag = 0f
              onOpenAppDrawer(false)
            }
          }
        )
      }
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 22.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      // Subtle swipe edge hints (Command Center ← | → Projects)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          onClick = onSwipeHintLeft,
          shape = RoundedCornerShape(999.dp),
          color = Color.Black.copy(alpha = 0.34f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.ChevronLeft, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
            Text("COMMAND", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
          }
        }
        if (hasProjects) {
          Surface(
            onClick = onSwipeHintRight,
            shape = RoundedCornerShape(999.dp),
            color = Color.Black.copy(alpha = 0.34f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("PROJECTS", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
              Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(26.dp))

      // Clean Monochrome Clock & Date
      Text(
        text = timeText,
        style = MaterialTheme.typography.displayLarge,
        color = Color.White,
        fontWeight = FontWeight.Light
      )
      Text(
        text = dateText,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.78f)
      )

      Spacer(modifier = Modifier.height(18.dp))

      // Optional Home Focus Pill (Sprint Timer > Next Action / Blockers)
      if (showFocusPill && (sprintTimer != null || portfolioSummary.topNextAction != null || portfolioSummary.totalActiveRoadblocks > 0)) {
        HomeFocusPill(
          sprintTimer = sprintTimer,
          portfolioSummary = portfolioSummary,
          onClick = onFocusPillClick
        )
      }

      Spacer(modifier = Modifier.weight(1f))

      // Pinned Favorites Grid (4 columns, non-lazy wrap-content layout safe inside Column)
      if (pinnedApps.isNotEmpty()) {
        val rows = remember(pinnedApps) { pinnedApps.take(12).chunked(4) }
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(24.dp),
          color = Color.Black.copy(alpha = 0.38f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 10.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            rows.forEach { rowApps ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                rowApps.forEach { app ->
                  Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    HomeAppTile(
                      app = app,
                      isFrictionFlagged = frictionPackages.contains(app.packageName),
                      colorFilter = if (monochromeIcons) monoFilter else null,
                      onLaunch = { onLaunchApp(app) },
                      onUnpin = { onUnpinApp(app) },
                      onToggleFriction = { onToggleFrictionApp(app.packageName) },
                      onOpenInfo = { onOpenAppInfo(app.packageName) }
                    )
                  }
                }
                repeat(4 - rowApps.size) {
                  Spacer(modifier = Modifier.weight(1f))
                }
              }
            }
          }
        }
      } else {
        Surface(
          onClick = { onOpenAppDrawer(false) },
          shape = RoundedCornerShape(20.dp),
          color = Color.Black.copy(alpha = 0.36f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
          Text(
            text = "Swipe up or tap Apps to pin favorites",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Bottom Monochrome Search Bar + Agent Sparkle Trigger + All Apps Button
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Surface(
          onClick = { onOpenAppDrawer(true) },
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(999.dp),
          color = Color.Black.copy(alpha = 0.52f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.Search, contentDescription = "Search apps", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = "Search apps...",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.68f),
              modifier = Modifier.weight(1f)
            )
            Icon(Icons.Default.Apps, contentDescription = "All apps", tint = Color.White.copy(alpha = 0.68f), modifier = Modifier.size(18.dp))
          }
        }

        Surface(
          onClick = onOpenAgent,
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.92f),
          border = BorderStroke(1.dp, Color.White)
        ) {
          Box(
            modifier = Modifier.size(46.dp),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.AutoAwesome,
              contentDescription = "Open Live Agent",
              tint = Color(0xFF0E0E0E),
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HomeFocusPill(
  sprintTimer: SprintTimerState?,
  portfolioSummary: PortfolioSummary,
  onClick: () -> Unit
) {
  val isSprint = sprintTimer != null
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(999.dp),
    color = if (isSprint) Color.White.copy(alpha = 0.92f) else Color.Black.copy(alpha = 0.52f),
    border = BorderStroke(1.dp, Color.White.copy(alpha = if (isSprint) 1f else 0.24f))
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      val tint = if (isSprint) Color(0xFF101010) else Color.White
      Icon(
        imageVector = if (isSprint) Icons.Default.Timer else Icons.Default.Bolt,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(16.dp)
      )
      val label = when {
        sprintTimer != null -> "${sprintTimer.formattedRemaining} · ${sprintTimer.taskTitle}"
        portfolioSummary.topNextAction != null -> {
          val pName = portfolioSummary.topNextActionProject?.name.orEmpty()
          val blockerSuffix = if (portfolioSummary.totalActiveRoadblocks > 0) " · ${portfolioSummary.totalActiveRoadblocks} blocked" else ""
          "$pName: ${portfolioSummary.topNextAction.title}$blockerSuffix"
        }
        else -> "${portfolioSummary.totalActiveRoadblocks} active roadblock(s)"
      }
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = tint,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeAppTile(
  app: LaunchableApp,
  isFrictionFlagged: Boolean,
  colorFilter: ColorFilter?,
  onLaunch: () -> Unit,
  onUnpin: () -> Unit,
  onToggleFriction: () -> Unit,
  onOpenInfo: () -> Unit
) {
  var showMenu by remember { mutableStateOf(false) }

  Box(contentAlignment = Alignment.Center) {
    Column(
      modifier = Modifier
        .clip(RoundedCornerShape(14.dp))
        .combinedClickable(
          onClick = onLaunch,
          onLongClick = { showMenu = true }
        )
        .padding(vertical = 6.dp, horizontal = 4.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Box(contentAlignment = Alignment.TopEnd) {
        if (app.icon != null) {
          Image(
            bitmap = app.icon,
            contentDescription = app.label,
            colorFilter = colorFilter,
            modifier = Modifier
              .size(46.dp)
              .clip(RoundedCornerShape(13.dp))
          )
        } else {
          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(RoundedCornerShape(13.dp))
              .background(Color.White.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
          ) {
            Text(app.label.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
        if (isFrictionFlagged) {
          Surface(
            shape = CircleShape,
            color = Color(0xFF121212),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.85f)),
            modifier = Modifier.size(16.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.HourglassBottom, contentDescription = "Friction Gate", tint = Color.White, modifier = Modifier.size(10.dp))
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = app.label,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White.copy(alpha = 0.90f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
      )
    }

    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
      DropdownMenuItem(
        text = { Text("Unpin from Home") },
        onClick = {
          showMenu = false
          onUnpin()
        }
      )
      DropdownMenuItem(
        text = { Text(if (isFrictionFlagged) "Remove 5s Friction Pause" else "Add 5s Friction Pause (ADHD)") },
        leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
        onClick = {
          showMenu = false
          onToggleFriction()
        }
      )
      DropdownMenuItem(
        text = { Text("App Info") },
        onClick = {
          showMenu = false
          onOpenInfo()
        }
      )
    }
  }
}
