package com.projecthome.launcher

import com.projecthome.launcher.domain.FocusCoachEngine
import com.projecthome.launcher.domain.model.Phase
import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.RecommendationActionType
import com.projecthome.launcher.domain.model.RecommendationKind
import com.projecthome.launcher.domain.model.Roadblock
import com.projecthome.launcher.domain.model.RoadblockSeverity
import com.projecthome.launcher.domain.model.WorkItem
import com.projecthome.launcher.domain.model.WorkItemStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusCoachEngineTest {

  @Test
  fun flagsWipOverloadWhenMoreThanThreeTasksInProgress() {
    val now = 10_000_000_000L
    val project = Project(
      id = 1,
      name = "Busy Project",
      updatedAt = now,
      phases = listOf(Phase(1, 1, "Build", 0, PhaseStatus.IN_PROGRESS)),
      tasks = listOf(
        WorkItem(1, 1, 1, "Task 1", WorkItemStatus.IN_PROGRESS, isNextAction = true),
        WorkItem(2, 1, 1, "Task 2", WorkItemStatus.IN_PROGRESS),
        WorkItem(3, 1, 1, "Task 3", WorkItemStatus.IN_PROGRESS),
        WorkItem(4, 1, 1, "Task 4", WorkItemStatus.IN_PROGRESS)
      )
    )

    val rec = FocusCoachEngine.recommendForPortfolio(listOf(project), nowMillis = now, localHourOfDay = 10)
    assertEquals(RecommendationKind.WIP_OVERLOAD, rec.kind)
    assertEquals(RecommendationActionType.TRIM_WIP_TO_TOP_ONE, rec.actionType)
    assertEquals(1L, rec.targetTaskId)
  }

  @Test
  fun detectsCloseToFinishQuickWinInPhase() {
    val now = 10_000_000_000L
    val project = Project(
      id = 2,
      name = "Almost Done",
      updatedAt = now,
      phases = listOf(Phase(10, 2, "Core UI", 0, PhaseStatus.IN_PROGRESS)),
      tasks = listOf(
        WorkItem(1, 2, 10, "T1", WorkItemStatus.DONE),
        WorkItem(2, 2, 10, "T2", WorkItemStatus.DONE),
        WorkItem(3, 2, 10, "T3", WorkItemStatus.DONE),
        WorkItem(4, 2, 10, "Final Polish", WorkItemStatus.TODO)
      )
    )

    val rec = FocusCoachEngine.recommendForProject(project, nowMillis = now, localHourOfDay = 14)
    assertEquals(RecommendationKind.QUICK_WIN, rec.kind)
    assertEquals(4L, rec.targetTaskId)
  }

  @Test
  fun surfacesHighSeverityRoadblockUnjammer() {
    val now = 10_000_000_000L
    val project = Project(
      id = 3,
      name = "Blocked Build",
      updatedAt = now,
      phases = listOf(Phase(1, 3, "API", 0, PhaseStatus.BLOCKED)),
      tasks = listOf(WorkItem(1, 3, 1, "Hook auth", WorkItemStatus.TODO)),
      roadblocks = listOf(Roadblock(99, 3, 1, "Missing OAuth secret", severity = RoadblockSeverity.HIGH))
    )

    val rec = FocusCoachEngine.recommendForProject(project, nowMillis = now, localHourOfDay = 11)
    assertEquals(RecommendationKind.UNJAM_BLOCKER, rec.kind)
    assertEquals(RecommendationActionType.ASK_AGENT_UNBLOCK, rec.actionType)
    assertEquals(99L, rec.targetRoadblockId)
  }

  @Test
  fun detectsStalledProjectAndRecommendsMicroStepSlice() {
    val now = 10_000_000_000L
    val threeDaysAgo = now - 3L * 24L * 60L * 60L * 1000L
    val project = Project(
      id = 4,
      name = "Stale Studio",
      updatedAt = threeDaysAgo,
      phases = listOf(Phase(1, 4, "Prep", 0, PhaseStatus.IN_PROGRESS)),
      tasks = listOf(WorkItem(1, 4, 1, "Measure desk", WorkItemStatus.TODO, isNextAction = true))
    )

    val rec = FocusCoachEngine.recommendForProject(project, nowMillis = now, localHourOfDay = 10)
    assertEquals(RecommendationKind.STALLED_IGNITION, rec.kind)
    assertEquals(RecommendationActionType.SLICE_WITH_AGENT, rec.actionType)
  }

  @Test
  fun adaptsSprintDurationByTimeOfDayEnergy() {
    val now = 10_000_000_000L
    val project = Project(
      id = 5,
      name = "Fresh Build",
      updatedAt = now,
      phases = listOf(Phase(1, 5, "Build", 0, PhaseStatus.IN_PROGRESS)),
      tasks = listOf(WorkItem(1, 5, 1, "Write parser", WorkItemStatus.TODO))
    )

    val daytime = FocusCoachEngine.recommendForProject(project, nowMillis = now, localHourOfDay = 10)
    val evening = FocusCoachEngine.recommendForProject(project, nowMillis = now, localHourOfDay = 21)

    assertEquals(RecommendationKind.ENERGY_MATCH, daytime.kind)
    assertEquals(15, daytime.suggestedSprintMinutes)
    assertEquals(5, evening.suggestedSprintMinutes)
  }
}
