package com.projecthome.launcher

import com.projecthome.launcher.agent.AgentOrchestrator
import com.projecthome.launcher.agent.AgentToolExecutor
import com.projecthome.launcher.agent.LocalFallbackAgent
import com.projecthome.launcher.domain.model.ThemeMotif
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentToolExecutorAndOrchestratorTest {

  @Test
  fun createsUpdatesAndRollsBackLiveCustomCodeWidget() = runTest {
    val repo = FakeProjectRepository()
    val executor = AgentToolExecutor(repo)
    val pid = repo.createProject("Launcher", "Test")

    val created = executor.execute(
      "create_custom_widget",
      buildJsonObject {
        put("project_id", pid)
        put("title", "Pulse")
        put("html_code", "<div>v1</div>")
      }
    )
    assertTrue(created.ok)
    val widgetId = repo.getProjectById(pid)!!.widgets.first().id

    val updated = executor.execute(
      "update_custom_widget",
      buildJsonObject {
        put("widget_id", widgetId)
        put("html_code", "<div>v2</div>")
      }
    )
    assertTrue(updated.ok)
    val afterUpdate = repo.getProjectById(pid)!!.widgets.first()
    assertEquals(2, afterUpdate.version)
    assertEquals("<div>v2</div>", afterUpdate.htmlCode)
    assertEquals("<div>v1</div>", afterUpdate.previousHtmlCode)

    // 1-tap Undo chip rolls back to v1 HTML
    executor.performUndo(updated.chip!!)
    val afterRollback = repo.getProjectById(pid)!!.widgets.first()
    assertEquals("<div>v1</div>", afterRollback.htmlCode)
    assertEquals(3, afterRollback.version)
  }

  @Test
  fun destructiveProjectDeleteRequiresExplicitConfirmation() = runTest {
    val repo = FakeProjectRepository()
    val orchestrator = AgentOrchestrator(repo)
    val pid = repo.createProject("Delete Me", "Temp")

    orchestrator.sendPrompt("delete project", activeProjectId = pid, llmClient = LocalFallbackAgent())

    // Project must still exist until confirmed
    assertNotNull(repo.getProjectById(pid))
    val lastAssistant = repo.observeAgentMessages().first().last()
    val pending = lastAssistant.pendingConfirmation
    assertNotNull(pending)

    // Confirming executes the delete permanently
    orchestrator.confirmPendingAction(lastAssistant.id, pending!!, activeProjectId = pid)
    assertNull(repo.getProjectById(pid))
  }

  @Test
  fun localFallbackAgentExecutesLiveMutationsThemeAndWidgetCoding() = runTest {
    val repo = FakeProjectRepository()
    val orchestrator = AgentOrchestrator(repo)
    val pid = repo.createProject("ADHD Focus", "Test")

    orchestrator.sendPrompt("Add blocker: Waiting on API key", pid, LocalFallbackAgent())
    orchestrator.sendPrompt("Slice my task into 2-min steps: Build launcher", pid, LocalFallbackAgent())
    orchestrator.sendPrompt("Set theme to Constellation Sage", pid, LocalFallbackAgent())
    orchestrator.sendPrompt("Build a Pomodoro timer widget", pid, LocalFallbackAgent())

    val project = repo.getProjectById(pid)!!
    assertEquals(1, project.activeRoadblocks.size)
    assertEquals(3, project.tasks.size)
    assertEquals(ThemeMotif.CONSTELLATION, project.themeConfig.motif)
    assertEquals(1, project.widgets.size)
    assertTrue(project.widgets.first().htmlCode.contains("var(--ph-accent)"))
  }
}
