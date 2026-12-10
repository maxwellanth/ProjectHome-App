package com.projecthome.launcher.domain

import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.ProductivityRecommendation
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.RecommendationActionType
import com.projecthome.launcher.domain.model.RecommendationKind
import com.projecthome.launcher.domain.model.RoadblockSeverity
import com.projecthome.launcher.domain.model.WorkItemStatus

/**
 * ADHD-focused intelligent productivity recommendation engine.
 *
 * Scores real-time portfolio & project signals to surface ONE single, crisp, zero-decision-paralysis
 * action at a time:
 *  1. WIP Overload Guardrail (> 3 simultaneous In-Progress tasks)
 *  2. Close-to-Finish Dopamine Quick Win (phase >= 70% with 1-2 remaining tasks)
 *  3. High-Severity Roadblock Unjammer
 *  4. Stalled Project Ignition (untouched >= 48h)
 *  5. Time-of-Day Energy Match (deep sprint vs. light micro-sprint)
 */
object FocusCoachEngine {

  private const val STALE_THRESHOLD_MS = 48L * 60L * 60L * 1000L
  private const val WIP_LIMIT = 3

  fun recommendForPortfolio(
    projects: List<Project>,
    nowMillis: Long,
    localHourOfDay: Int
  ): ProductivityRecommendation {
    val active = projects.filterNot { it.isArchived }
    if (active.isEmpty()) {
      return ProductivityRecommendation(
        id = "empty_portfolio",
        kind = RecommendationKind.ALL_CLEAR,
        title = "Create your first project",
        rationale = "One clear target beats ten tabs in your head.",
        actionLabel = "New Project",
        actionType = RecommendationActionType.CREATE_PROJECT,
        priorityScore = 10
      )
    }

    val candidates = mutableListOf<ProductivityRecommendation>()

    // 1. WIP Overload Guardrail
    val allInProgress = active.flatMap { project ->
      project.tasks.filter { it.status == WorkItemStatus.IN_PROGRESS }.map { project to it }
    }
    if (allInProgress.size > WIP_LIMIT) {
      val keep = allInProgress.firstOrNull { it.second.isNextAction } ?: allInProgress.first()
      candidates += ProductivityRecommendation(
        id = "wip_overload_${allInProgress.size}",
        kind = RecommendationKind.WIP_OVERLOAD,
        title = "You're juggling ${allInProgress.size} active tasks",
        rationale = "Context switching burns focus fast. Pause the extras and lock onto \"${keep.second.title}\".",
        actionLabel = "Focus Top 1",
        actionType = RecommendationActionType.TRIM_WIP_TO_TOP_ONE,
        projectId = keep.first.id,
        targetTaskId = keep.second.id,
        priorityScore = 95
      )
    }

    // Collect per-project candidates and pick the highest-impact single move
    active.forEach { project ->
      candidates += buildProjectCandidates(project, nowMillis, localHourOfDay)
    }

    return candidates.maxByOrNull { it.priorityScore } ?: ProductivityRecommendation(
      id = "portfolio_clear",
      kind = RecommendationKind.ALL_CLEAR,
      title = "All active projects are shipped",
      rationale = "Clean slate. Start your next build whenever you're ready.",
      actionLabel = "New Project",
      actionType = RecommendationActionType.CREATE_PROJECT,
      priorityScore = 5
    )
  }

  fun recommendForProject(
    project: Project,
    nowMillis: Long,
    localHourOfDay: Int
  ): ProductivityRecommendation {
    val candidates = buildProjectCandidates(project, nowMillis, localHourOfDay)
    return candidates.maxByOrNull { it.priorityScore } ?: ProductivityRecommendation(
      id = "project_done_${project.id}",
      kind = RecommendationKind.ALL_CLEAR,
      title = "${project.name} is clear",
      rationale = "No open tasks or blockers left. Enjoy the quiet.",
      actionLabel = "Ask Agent",
      actionType = RecommendationActionType.SLICE_WITH_AGENT,
      projectId = project.id,
      priorityScore = 5
    )
  }

  private fun buildProjectCandidates(
    project: Project,
    nowMillis: Long,
    localHourOfDay: Int
  ): List<ProductivityRecommendation> {
    val summary = ProgressCalculator.summarizeProject(project)
    if (summary.progress >= 0.999f && summary.activeRoadblockCount == 0) {
      return emptyList()
    }

    val list = mutableListOf<ProductivityRecommendation>()
    val isEvening = localHourOfDay >= 18 || localHourOfDay < 6

    // A. Close-to-Finish Dopamine Win (phase >= 70% with 1-2 open tasks)
    val nearFinishPhase = summary.phaseProgress.firstOrNull { phaseProg ->
      val remaining = phaseProg.totalTasks - phaseProg.doneTasks
      phaseProg.totalTasks >= 2 &&
        phaseProg.progress >= 0.65f &&
        phaseProg.progress < 1.0f &&
        remaining in 1..2 &&
        phaseProg.phase.status != PhaseStatus.COMPLETED
    }
    if (nearFinishPhase != null) {
      val remainingTask = project.tasks.firstOrNull {
        it.phaseId == nearFinishPhase.phase.id && it.status != WorkItemStatus.DONE
      }
      val remainingCount = nearFinishPhase.totalTasks - nearFinishPhase.doneTasks
      if (remainingTask != null) {
        list += ProductivityRecommendation(
          id = "quick_win_${project.id}_${nearFinishPhase.phase.id}",
          kind = RecommendationKind.QUICK_WIN,
          title = "Finish $remainingCount task to complete ${nearFinishPhase.phase.name}",
          rationale = "${(nearFinishPhase.progress * 100).toInt()}% done on ${project.name}. Closing \"${remainingTask.title}\" levels up this dashboard.",
          actionLabel = "10m Sprint",
          actionType = RecommendationActionType.START_SPRINT,
          projectId = project.id,
          targetTaskId = remainingTask.id,
          suggestedSprintMinutes = 10,
          priorityScore = if (isEvening) 92 else 88
        )
      }
    }

    // B. High-Severity Blocker Unjammer
    val highBlocker = project.activeRoadblocks.firstOrNull { it.severity == RoadblockSeverity.HIGH }
      ?: project.activeRoadblocks.firstOrNull()
    if (highBlocker != null) {
      list += ProductivityRecommendation(
        id = "unjam_${project.id}_${highBlocker.id}",
        kind = RecommendationKind.UNJAM_BLOCKER,
        title = "Unblock: ${highBlocker.title}",
        rationale = if (highBlocker.unblockNote.isNotBlank()) {
          "Next move: ${highBlocker.unblockNote}"
        } else {
          "Stuck roadblocks drain mental RAM. Let the agent draft 2-min unblock options."
        },
        actionLabel = "Unblock w/ Agent",
        actionType = RecommendationActionType.ASK_AGENT_UNBLOCK,
        projectId = project.id,
        targetRoadblockId = highBlocker.id,
        priorityScore = if (highBlocker.severity == RoadblockSeverity.HIGH) 90 else 76
      )
    }

    // C. Stalled Project Ignition (>= 48h untouched)
    val ageMs = (nowMillis - project.updatedAt).coerceAtLeast(0L)
    if (project.updatedAt > 0L && ageMs >= STALE_THRESHOLD_MS && summary.nextAction != null) {
      val days = (ageMs / (24L * 60L * 60L * 1000L)).toInt().coerceAtLeast(2)
      list += ProductivityRecommendation(
        id = "stalled_${project.id}",
        kind = RecommendationKind.STALLED_IGNITION,
        title = "${project.name} stalled for ${days}d",
        rationale = "Shrink the activation barrier—slice \"${summary.nextAction.title}\" into tiny 2-min starter steps.",
        actionLabel = "Slice into 2m Steps",
        actionType = RecommendationActionType.SLICE_WITH_AGENT,
        projectId = project.id,
        targetTaskId = summary.nextAction.id,
        suggestedSprintMinutes = 5,
        priorityScore = 82
      )
    }

    // D. Time-of-Day Energy Match on Next Action
    val nextTask = summary.nextAction
    if (nextTask != null) {
      val sprintMinutes = if (isEvening) 5 else 15
      val title = if (isEvening) {
        "Low-friction 5m win: ${nextTask.title}"
      } else {
        "Deep focus sprint: ${nextTask.title}"
      }
      val rationale = if (isEvening) {
        "Evening energy—just touch this for 5 minutes to keep momentum alive without burnout."
      } else {
        "Prime focus window. Ignore the backlog and lock in for $sprintMinutes minutes."
      }
      list += ProductivityRecommendation(
        id = "energy_${project.id}_${nextTask.id}",
        kind = RecommendationKind.ENERGY_MATCH,
        title = title,
        rationale = rationale,
        actionLabel = "Start ${sprintMinutes}m Sprint",
        actionType = RecommendationActionType.START_SPRINT,
        projectId = project.id,
        targetTaskId = nextTask.id,
        suggestedSprintMinutes = sprintMinutes,
        priorityScore = 65
      )
    }

    return list
  }
}
