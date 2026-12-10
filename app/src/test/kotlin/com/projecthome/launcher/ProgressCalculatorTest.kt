package com.projecthome.launcher

import com.projecthome.launcher.domain.ProgressCalculator
import com.projecthome.launcher.domain.model.Phase
import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.ProgressStage
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.WorkItem
import com.projecthome.launcher.domain.model.WorkItemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProgressCalculatorTest {

  @Test
  fun hybridProgressCombinesTaskDrivenAndPhaseOnlyPhases() {
    val p1 = Phase(id = 1, projectId = 10, name = "Discovery", orderIndex = 0, status = PhaseStatus.COMPLETED)
    val p2 = Phase(id = 2, projectId = 10, name = "Build", orderIndex = 1, status = PhaseStatus.IN_PROGRESS)
    val p3 = Phase(id = 3, projectId = 10, name = "Launch", orderIndex = 2, status = PhaseStatus.NOT_STARTED)

    val project = Project(
      id = 10,
      name = "Hybrid Test",
      phases = listOf(p1, p2, p3),
      tasks = listOf(
        // Phase 2 has 2 tasks, 1 done -> 0.5f; Phase 1 has no tasks & COMPLETED -> 1.0f; Phase 3 has no tasks & NOT_STARTED -> 0.0f
        WorkItem(id = 1, projectId = 10, phaseId = 2, title = "Task A", status = WorkItemStatus.DONE, orderIndex = 0),
        WorkItem(id = 2, projectId = 10, phaseId = 2, title = "Task B", status = WorkItemStatus.IN_PROGRESS, orderIndex = 1)
      )
    )

    val summary = ProgressCalculator.summarizeProject(project)
    // Average of (1.0, 0.5, 0.0) = 0.5f
    assertEquals(0.5f, summary.progress, 0.001f)
    assertEquals(ProgressStage.BUILDING, summary.stage)
    assertEquals(1.0f, summary.phaseProgress[0].progress, 0.001f)
    assertEquals(0.5f, summary.phaseProgress[1].progress, 0.001f)
    assertEquals(0.0f, summary.phaseProgress[2].progress, 0.001f)
  }

  @Test
  fun stageThresholdsMapAccurately() {
    assertEquals(ProgressStage.SPARK, ProgressCalculator.stageForProgress(0.0f))
    assertEquals(ProgressStage.SPARK, ProgressCalculator.stageForProgress(0.24f))
    assertEquals(ProgressStage.BUILDING, ProgressCalculator.stageForProgress(0.25f))
    assertEquals(ProgressStage.BUILDING, ProgressCalculator.stageForProgress(0.59f))
    assertEquals(ProgressStage.VELOCITY, ProgressCalculator.stageForProgress(0.60f))
    assertEquals(ProgressStage.VELOCITY, ProgressCalculator.stageForProgress(0.95f))
    assertEquals(ProgressStage.SHIPPED, ProgressCalculator.stageForProgress(1.0f))
  }

  @Test
  fun nextActionPrioritizesPinnedThenInProgressThenTodo() {
    val pinned = WorkItem(id = 3, title = "Pinned Todo", status = WorkItemStatus.TODO, isNextAction = true, orderIndex = 2)
    val active = WorkItem(id = 2, title = "Active Task", status = WorkItemStatus.IN_PROGRESS, isNextAction = false, orderIndex = 1)
    val todo = WorkItem(id = 1, title = "Plain Todo", status = WorkItemStatus.TODO, isNextAction = false, orderIndex = 0)
    val done = WorkItem(id = 4, title = "Done Pinned", status = WorkItemStatus.DONE, isNextAction = true, orderIndex = 0)

    assertEquals(pinned.id, ProgressCalculator.resolveNextAction(listOf(todo, active, pinned, done))?.id)
    assertEquals(active.id, ProgressCalculator.resolveNextAction(listOf(todo, active, done))?.id)
    assertEquals(todo.id, ProgressCalculator.resolveNextAction(listOf(todo, done))?.id)
    assertNull(ProgressCalculator.resolveNextAction(listOf(done)))
  }
}
