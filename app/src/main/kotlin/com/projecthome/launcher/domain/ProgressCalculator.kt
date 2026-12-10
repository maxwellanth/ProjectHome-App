package com.projecthome.launcher.domain

import com.projecthome.launcher.domain.model.Phase
import com.projecthome.launcher.domain.model.PhaseProgress
import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.PortfolioSummary
import com.projecthome.launcher.domain.model.ProgressStage
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.ProjectProgressSummary
import com.projecthome.launcher.domain.model.WorkItem
import com.projecthome.launcher.domain.model.WorkItemStatus

/**
 * Pure hybrid progress calculation engine.
 *
 * Per-phase progress:
 *  - If tasks exist for the phase: doneTasks / totalTasks.
 *  - Otherwise (phase-only fallback): COMPLETED -> 1.0f, IN_PROGRESS/BLOCKED -> 0.5f, NOT_STARTED -> 0.0f.
 *
 * Overall project progress:
 *  - Average of phase progress across all phases.
 *  - If no phases exist, falls back to doneTasks / totalTasks (or 0f if empty).
 */
object ProgressCalculator {

  fun phaseProgress(phase: Phase, tasks: List<WorkItem>, activeRoadblockCount: Int = 0): PhaseProgress {
    val phaseTasks = tasks.filter { it.phaseId == phase.id }
    val done = phaseTasks.count { it.status == WorkItemStatus.DONE }
    val fraction = if (phaseTasks.isNotEmpty()) {
      done.toFloat() / phaseTasks.size.toFloat()
    } else {
      when (phase.status) {
        PhaseStatus.COMPLETED -> 1.0f
        PhaseStatus.IN_PROGRESS, PhaseStatus.BLOCKED -> 0.5f
        PhaseStatus.NOT_STARTED -> 0.0f
      }
    }
    return PhaseProgress(
      phase = phase,
      progress = fraction.coerceIn(0f, 1f),
      totalTasks = phaseTasks.size,
      doneTasks = done,
      activeRoadblocks = activeRoadblockCount
    )
  }

  fun stageForProgress(progress: Float): ProgressStage {
    val clamped = progress.coerceIn(0f, 1f)
    return when {
      clamped >= 0.999f -> ProgressStage.SHIPPED
      clamped >= 0.60f -> ProgressStage.VELOCITY
      clamped >= 0.25f -> ProgressStage.BUILDING
      else -> ProgressStage.SPARK
    }
  }

  fun resolveNextAction(tasks: List<WorkItem>): WorkItem? {
    val openTasks = tasks
      .filter { it.status != WorkItemStatus.DONE }
      .sortedBy { it.orderIndex }

    return openTasks.firstOrNull { it.isNextAction }
      ?: openTasks.firstOrNull { it.status == WorkItemStatus.IN_PROGRESS }
      ?: openTasks.firstOrNull { it.status == WorkItemStatus.TODO }
  }

  fun summarizeProject(project: Project): ProjectProgressSummary {
    val sortedPhases = project.phases.sortedBy { it.orderIndex }
    val activeRoadblocks = project.activeRoadblocks
    val phaseSummaries = sortedPhases.map { phase ->
      val blockersInPhase = activeRoadblocks.count { it.phaseId == phase.id }
      phaseProgress(phase, project.tasks, blockersInPhase)
    }

    val overall = when {
      phaseSummaries.isNotEmpty() -> {
        val avg = phaseSummaries.map { it.progress }.average().toFloat()
        avg.coerceIn(0f, 1f)
      }
      project.tasks.isNotEmpty() -> {
        val done = project.tasks.count { it.status == WorkItemStatus.DONE }
        (done.toFloat() / project.tasks.size.toFloat()).coerceIn(0f, 1f)
      }
      else -> 0f
    }

    return ProjectProgressSummary(
      projectId = project.id,
      progress = overall,
      stage = stageForProgress(overall),
      phaseProgress = phaseSummaries,
      nextAction = resolveNextAction(project.tasks),
      activeRoadblockCount = activeRoadblocks.size,
      inProgressCount = project.tasks.count { it.status == WorkItemStatus.IN_PROGRESS },
      todoCount = project.tasks.count { it.status == WorkItemStatus.TODO },
      doneCount = project.tasks.count { it.status == WorkItemStatus.DONE }
    )
  }

  fun summarizePortfolio(projects: List<Project>): PortfolioSummary {
    val activeProjects = projects.filterNot { it.isArchived }.sortedBy { it.sortOrder }
    if (activeProjects.isEmpty()) {
      return PortfolioSummary(
        overallProgress = 0f,
        activeProjectCount = 0,
        totalActiveRoadblocks = 0,
        totalInProgressTasks = 0,
        topNextActionProject = null,
        topNextAction = null
      )
    }

    val summaries = activeProjects.associateWith { summarizeProject(it) }
    val overall = summaries.values.map { it.progress }.average().toFloat().coerceIn(0f, 1f)
    val totalBlockers = summaries.values.sumOf { it.activeRoadblockCount }
    val totalInProgress = summaries.values.sumOf { it.inProgressCount }

    // Pick the highest-priority actionable project (prefers projects with pinned Next Action or active work)
    val topEntry = summaries.entries
      .filter { it.value.nextAction != null }
      .sortedWith(
        compareByDescending<Map.Entry<Project, ProjectProgressSummary>> { it.value.nextAction?.isNextAction == true }
          .thenByDescending { it.value.nextAction?.status == WorkItemStatus.IN_PROGRESS }
          .thenBy { it.key.sortOrder }
      )
      .firstOrNull()

    return PortfolioSummary(
      overallProgress = overall,
      activeProjectCount = activeProjects.size,
      totalActiveRoadblocks = totalBlockers,
      totalInProgressTasks = totalInProgress,
      topNextActionProject = topEntry?.key,
      topNextAction = topEntry?.value?.nextAction
    )
  }
}
