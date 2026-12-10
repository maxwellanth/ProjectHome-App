package com.projecthome.launcher.ui.commandcenter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projecthome.launcher.data.update.AppReleaseInfo
import com.projecthome.launcher.data.update.AppUpdateState
import com.projecthome.launcher.domain.model.PortfolioSummary
import com.projecthome.launcher.domain.model.ProductivityRecommendation
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.ProjectProgressSummary
import com.projecthome.launcher.domain.model.SprintTimerState
import com.projecthome.launcher.ui.theme.DynamicBackdropCanvas
import com.projecthome.launcher.ui.theme.MonochromeThemeEngine
import com.projecthome.launcher.ui.theme.ResolvedMonoTheme

@Composable
fun CommandCenterPage(
  projects: List<Project>,
  summaries: Map<Long, ProjectProgressSummary>,
  portfolioSummary: PortfolioSummary,
  recommendation: ProductivityRecommendation?,
  sprintTimer: SprintTimerState?,
  updateState: AppUpdateState,
  onCheckUpdates: () -> Unit,
  onDownloadUpdate: (AppReleaseInfo) -> Unit,
  onInstallPendingUpdate: () -> Unit,
  onRecommendationAction: (ProductivityRecommendation) -> Unit,
  onJumpToProject: (Long) -> Unit,
  onResolveRoadblock: (Long) -> Unit,
  onStartSprint: (projectId: Long, projectName: String, taskTitle: String, minutes: Int) -> Unit,
  onToggleSprintPause: () -> Unit,
  onStopSprint: () -> Unit,
  onCreateProject: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAgent: () -> Unit,
  modifier: Modifier = Modifier
) {
  val theme = MonochromeThemeEngine.commandCenterTheme(
    overallProgress = portfolioSummary.overallProgress,
    totalActiveRoadblocks = portfolioSummary.totalActiveRoadblocks,
    systemDark = true
  )

  val allActiveRoadblocks = projects.flatMap { p -> p.activeRoadblocks.map { p to it } }

  Box(modifier = modifier.fillMaxSize()) {
    DynamicBackdropCanvas(theme = theme)

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 76.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Top Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "COMMAND CENTER",
              style = MaterialTheme.typography.labelSmall,
              color = theme.inkMuted
            )
            Text(
              text = "All Projects · ${(portfolioSummary.overallProgress * 100).toInt()}%",
              style = MaterialTheme.typography.headlineMedium,
              color = theme.inkPrimary
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(onClick = onOpenAgent) {
              Icon(Icons.Default.AutoAwesome, contentDescription = "Open Agent", tint = theme.accent)
            }
            IconButton(onClick = onCheckUpdates) {
              Icon(
                Icons.Default.SystemUpdate,
                contentDescription = "Check for App Update",
                tint = if (updateState is AppUpdateState.UpdateAvailable || updateState is AppUpdateState.ReadyToInstall) theme.accent else theme.inkMuted
              )
            }
            IconButton(onClick = onCreateProject) {
              Icon(Icons.Default.Add, contentDescription = "New Project", tint = theme.inkPrimary)
            }
            IconButton(onClick = onOpenSettings) {
              Icon(Icons.Default.Settings, contentDescription = "Settings", tint = theme.inkMuted)
            }
          }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
          progress = { portfolioSummary.overallProgress },
          modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp)),
          color = theme.accent,
          trackColor = theme.border
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "${portfolioSummary.activeProjectCount} projects · ${portfolioSummary.totalInProgressTasks} in progress · ${portfolioSummary.totalActiveRoadblocks} roadblocks",
          style = MaterialTheme.typography.labelSmall,
          color = theme.inkMuted
        )
      }

      // Live In-App Update Banner (when checking, available, downloading, ready, or errored)
      if (updateState !is AppUpdateState.Idle) {
        item {
          InAppUpdateBanner(
            state = updateState,
            theme = theme,
            onDownload = onDownloadUpdate,
            onInstall = onInstallPendingUpdate,
            onOpenSettings = onOpenSettings
          )
        }
      }

      // Active Sprint Strip
      if (sprintTimer != null) {
        item {
          ActiveSprintBanner(
            sprint = sprintTimer,
            theme = theme,
            onTogglePause = onToggleSprintPause,
            onStop = onStopSprint
          )
        }
      }

      // ADHD Focus Coach Recommendation Card
      if (recommendation != null) {
        item {
          FocusCoachCard(
            recommendation = recommendation,
            theme = theme,
            onAction = { onRecommendationAction(recommendation) }
          )
        }
      }

      // Global Next Action Spotlight
      if (portfolioSummary.topNextAction != null && portfolioSummary.topNextActionProject != null) {
        item {
          val proj = portfolioSummary.topNextActionProject
          val task = portfolioSummary.topNextAction
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = theme.surfaceElevated,
            border = BorderStroke(1.dp, theme.borderStrong)
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Default.Bolt, contentDescription = null, tint = theme.accent, modifier = Modifier.size(16.dp))
                  Text("TOP NEXT ACTION · ${proj.name.uppercase()}", style = MaterialTheme.typography.labelSmall, color = theme.inkMuted)
                }
              }
              Text(task.title, style = MaterialTheme.typography.titleMedium, color = theme.inkPrimary)
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { onStartSprint(proj.id, proj.name, task.title, 10) },
                  shape = RoundedCornerShape(12.dp),
                  colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                  Text("10m Sprint", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                  onClick = { onJumpToProject(proj.id) },
                  shape = RoundedCornerShape(12.dp),
                  border = BorderStroke(1.dp, theme.borderStrong),
                  colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.inkPrimary),
                  contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                  Text("Open Dashboard", style = MaterialTheme.typography.labelMedium)
                }
              }
            }
          }
        }
      }

      // Cross-Project Active Roadblocks
      if (allActiveRoadblocks.isNotEmpty()) {
        item {
          Text(
            text = "ACTIVE ROADBLOCKS (${allActiveRoadblocks.size})",
            style = MaterialTheme.typography.labelSmall,
            color = theme.inkMuted
          )
        }
        items(allActiveRoadblocks, key = { it.second.id }) { (project, blocker) ->
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = theme.alertSurface,
            border = BorderStroke(1.5.dp, theme.inkPrimary)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Icon(Icons.Default.WarningAmber, contentDescription = null, tint = theme.alertInk, modifier = Modifier.size(15.dp))
                  Text(
                    text = "${project.name.uppercase()} · ${blocker.severity.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.alertInk.copy(alpha = 0.78f)
                  )
                }
                Text(
                  text = blocker.title,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = theme.alertInk
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              OutlinedButton(
                onClick = { onResolveRoadblock(blocker.id) },
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, theme.alertInk),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.alertInk),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
              ) {
                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Resolve", style = MaterialTheme.typography.labelSmall)
              }
            }
          }
        }
      }

      // All Projects Deck
      item {
        Text(
          text = "PROJECTS (${projects.size})",
          style = MaterialTheme.typography.labelSmall,
          color = theme.inkMuted
        )
      }

      if (projects.isEmpty()) {
        item {
          Surface(
            onClick = onCreateProject,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = theme.surface,
            border = BorderStroke(1.dp, theme.borderStrong)
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text("No projects yet", style = MaterialTheme.typography.titleMedium, color = theme.inkPrimary)
              Text(
                "Tap here to create your first monochromatic project dashboard.",
                style = MaterialTheme.typography.bodyMedium,
                color = theme.inkMuted
              )
            }
          }
        }
      } else {
        items(projects, key = { it.id }) { project ->
          val summary = summaries[project.id]
          val progress = summary?.progress ?: 0f
          val pct = (progress * 100).toInt()
          Surface(
            onClick = { onJumpToProject(project.id) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = theme.surface.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, theme.border)
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = theme.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = "${project.themeConfig.motif.displayName.uppercase()} · ${summary?.stage?.label?.uppercase().orEmpty()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = theme.inkMuted
                  )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = theme.inkPrimary
                  )
                  Icon(Icons.Default.ChevronRight, contentDescription = null, tint = theme.inkMuted, modifier = Modifier.size(18.dp))
                }
              }

              LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(5.dp)
                  .clip(RoundedCornerShape(999.dp)),
                color = theme.accent,
                trackColor = theme.border
              )

              val nextLine = summary?.nextAction?.title ?: "All tasks completed"
              val blockerTag = if ((summary?.activeRoadblockCount ?: 0) > 0) {
                " · ${summary?.activeRoadblockCount} blocked"
              } else {
                ""
              }
              Text(
                text = "Next: $nextLine$blockerTag",
                style = MaterialTheme.typography.bodySmall,
                color = theme.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun FocusCoachCard(
  recommendation: ProductivityRecommendation,
  theme: ResolvedMonoTheme,
  onAction: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = theme.accentSoft,
    border = BorderStroke(1.2.dp, theme.borderStrong)
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Icon(Icons.Default.Psychology, contentDescription = null, tint = theme.accent, modifier = Modifier.size(17.dp))
          Text(
            text = "FOCUS COACH · ${recommendation.kind.badge}",
            style = MaterialTheme.typography.labelSmall,
            color = theme.accent,
            fontWeight = FontWeight.Bold
          )
        }
      }
      Text(
        text = recommendation.title,
        style = MaterialTheme.typography.titleMedium,
        color = theme.inkPrimary
      )
      Text(
        text = recommendation.rationale,
        style = MaterialTheme.typography.bodySmall,
        color = theme.inkMuted
      )
      Button(
        onClick = onAction,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
      ) {
        Text(recommendation.actionLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
fun ActiveSprintBanner(
  sprint: SprintTimerState,
  theme: ResolvedMonoTheme,
  onTogglePause: () -> Unit,
  onStop: () -> Unit
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = theme.accent,
    border = BorderStroke(1.dp, theme.accent)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "ACTIVE SPRINT · ${sprint.projectName.uppercase()}",
          style = MaterialTheme.typography.labelSmall,
          color = theme.onAccent.copy(alpha = 0.78f)
        )
        Text(
          text = "${sprint.formattedRemaining} — ${sprint.taskTitle}",
          style = MaterialTheme.typography.titleMedium,
          color = theme.onAccent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Row {
        IconButton(onClick = onTogglePause) {
          Icon(
            imageVector = if (sprint.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
            contentDescription = "Pause or Resume Sprint",
            tint = theme.onAccent
          )
        }
        IconButton(onClick = onStop) {
          Icon(Icons.Default.Stop, contentDescription = "Stop Sprint", tint = theme.onAccent)
        }
      }
    }
  }
}

@Composable
fun InAppUpdateBanner(
  state: AppUpdateState,
  theme: ResolvedMonoTheme,
  onDownload: (AppReleaseInfo) -> Unit,
  onInstall: () -> Unit,
  onOpenSettings: () -> Unit
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = theme.surfaceElevated,
    border = BorderStroke(1.2.dp, theme.borderStrong)
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = theme.accent, modifier = Modifier.size(18.dp))
        Text(
          text = when (state) {
            is AppUpdateState.Checking -> "CHECKING FOR UPDATES..."
            is AppUpdateState.UpToDate -> "UP TO DATE · v${state.currentVersion}"
            is AppUpdateState.UpdateAvailable -> "UPDATE READY · ${state.release.versionTag}"
            is AppUpdateState.Downloading -> "DOWNLOADING ${state.release.versionTag} · ${(state.progress * 100).toInt()}%"
            is AppUpdateState.ReadyToInstall -> "READY TO INSTALL · ${state.release.versionTag}"
            is AppUpdateState.Error -> "UPDATE CHECK"
            AppUpdateState.Idle -> ""
          },
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = theme.inkPrimary
        )
      }

      when (state) {
        is AppUpdateState.Checking -> {
          LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
            color = theme.accent,
            trackColor = theme.border
          )
        }
        is AppUpdateState.UpToDate -> {
          Text("ProjectHome is on the latest build.", style = MaterialTheme.typography.bodySmall, color = theme.inkMuted)
        }
        is AppUpdateState.UpdateAvailable -> {
          if (state.release.releaseNotes.isNotBlank()) {
            Text(
              text = state.release.releaseNotes,
              style = MaterialTheme.typography.bodySmall,
              color = theme.inkMuted,
              maxLines = 3,
              overflow = TextOverflow.Ellipsis
            )
          }
          Button(
            onClick = { onDownload(state.release) },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
          ) {
            Text("Download & Install ${state.release.versionTag}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
          }
        }
        is AppUpdateState.Downloading -> {
          LinearProgressIndicator(
            progress = { state.progress },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp)),
            color = theme.accent,
            trackColor = theme.border
          )
        }
        is AppUpdateState.ReadyToInstall -> {
          Text(
            text = if (state.needsInstallPermission) {
              "Enable \"Allow from this source\" once, then tap Install."
            } else {
              "APK downloaded. Tap below to launch Android's installer."
            },
            style = MaterialTheme.typography.bodySmall,
            color = theme.inkMuted
          )
          Button(
            onClick = onInstall,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = theme.accent, contentColor = theme.onAccent),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
          ) {
            Text(
              text = if (state.needsInstallPermission) "Allow Install Permission" else "Install ${state.release.versionTag}",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold
            )
          }
        }
        is AppUpdateState.Error -> {
          Text(state.message, style = MaterialTheme.typography.bodySmall, color = theme.inkMuted)
          OutlinedButton(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, theme.borderStrong),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.inkPrimary),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
          ) {
            Text("Configure Update Source", style = MaterialTheme.typography.labelSmall)
          }
        }
        AppUpdateState.Idle -> Unit
      }
    }
  }
}
