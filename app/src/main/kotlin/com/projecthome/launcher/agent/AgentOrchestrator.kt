package com.projecthome.launcher.agent

import com.projecthome.launcher.data.repository.ProjectRepository
import com.projecthome.launcher.domain.ProgressCalculator
import com.projecthome.launcher.domain.model.AgentActionChip
import com.projecthome.launcher.domain.model.AgentRole
import com.projecthome.launcher.domain.model.PendingConfirmation
import com.projecthome.launcher.domain.model.Project
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AgentRunStatus(
  val isRunning: Boolean = false,
  val statusLabel: String = ""
)

class AgentOrchestrator(
  private val repository: ProjectRepository,
  private val toolExecutor: AgentToolExecutor = AgentToolExecutor(repository)
) {
  private val _status = MutableStateFlow(AgentRunStatus())
  val status: StateFlow<AgentRunStatus> = _status.asStateFlow()

  suspend fun sendPrompt(
    prompt: String,
    activeProjectId: Long?,
    llmClient: AgentLlmClient
  ) {
    val cleanPrompt = prompt.trim()
    if (cleanPrompt.isEmpty()) return

    repository.addAgentMessage(
      projectId = activeProjectId,
      role = AgentRole.USER,
      content = cleanPrompt
    )

    _status.value = AgentRunStatus(isRunning = true, statusLabel = "Thinking...")
    val collectedChips = mutableListOf<AgentActionChip>()
    var pendingConfirmation: PendingConfirmation? = null

    try {
      val projects = repository.getProjectsOnce()
      val activeProject = activeProjectId?.let { id -> projects.firstOrNull { it.id == id } }
      val systemPrompt = buildSystemPrompt(projects, activeProject)
      val conversation = mutableListOf<LlmConversationMessage>(LlmConversationMessage.User(cleanPrompt))

      var finalText = ""
      val maxSteps = 6
      for (step in 0 until maxSteps) {
        val refreshedActive = activeProjectId?.let { repository.getProjectById(it) }
        val turn = llmClient.complete(systemPrompt, conversation, refreshedActive)

        if (turn.toolCalls.isEmpty()) {
          finalText = turn.text
          break
        }

        conversation += LlmConversationMessage.Assistant(turn.text, turn.toolCalls)
        for (call in turn.toolCalls) {
          _status.value = AgentRunStatus(isRunning = true, statusLabel = "Running ${call.name}...")
          val result = toolExecutor.execute(call.name, call.arguments, fallbackProjectId = activeProjectId)
          result.chip?.let { collectedChips += it }
          if (result.pendingConfirmation != null) {
            pendingConfirmation = result.pendingConfirmation
          }
          conversation += LlmConversationMessage.ToolResult(
            callId = call.id,
            toolName = call.name,
            resultJson = result.outputJson
          )
        }
      }

      val assistantReply = finalText.ifBlank {
        when {
          pendingConfirmation != null -> "Confirm below before I permanently delete that project."
          collectedChips.isNotEmpty() -> "Updated live on your dashboard."
          else -> "Done."
        }
      }

      repository.addAgentMessage(
        projectId = activeProjectId,
        role = AgentRole.ASSISTANT,
        content = assistantReply,
        actionChips = collectedChips,
        pendingConfirmation = pendingConfirmation
      )
    } catch (e: Exception) {
      repository.addAgentMessage(
        projectId = activeProjectId,
        role = AgentRole.ASSISTANT,
        content = "Agent error: ${e.message ?: "Request failed"}. Check your API key/model in Settings or switch to Offline Local Mode.",
        actionChips = collectedChips
      )
    } finally {
      _status.value = AgentRunStatus(isRunning = false, statusLabel = "")
    }
  }

  suspend fun undoChip(chip: AgentActionChip, activeProjectId: Long?) {
    val msg = toolExecutor.performUndo(chip)
    repository.addAgentMessage(
      projectId = activeProjectId,
      role = AgentRole.ASSISTANT,
      content = msg
    )
  }

  suspend fun confirmPendingAction(messageId: Long, confirmation: PendingConfirmation, activeProjectId: Long?) {
    repository.clearPendingConfirmation(messageId)
    val result = toolExecutor.executeConfirmedAction(confirmation)
    repository.addAgentMessage(
      projectId = activeProjectId,
      role = AgentRole.ASSISTANT,
      content = result
    )
  }

  suspend fun cancelPendingAction(messageId: Long, activeProjectId: Long?) {
    repository.clearPendingConfirmation(messageId)
    repository.addAgentMessage(
      projectId = activeProjectId,
      role = AgentRole.ASSISTANT,
      content = "Canceled destructive action."
    )
  }

  private fun buildSystemPrompt(projects: List<Project>, activeProject: Project?): String = buildString {
    appendLine("You are the built-in live productivity & coding agent inside ProjectHome, a strictly monochromatic, ADHD-proof Android launcher.")
    appendLine("Rules:")
    appendLine("1. Be concise, calm, and action-oriented. Never overwhelm the user with walls of text.")
    appendLine("2. Use tools to make real live updates immediately (tasks, phases, roadblocks, themes, micro-step slicing, and live HTML/CSS/JS widgets).")
    appendLine("3. For live widgets (create_custom_widget / update_custom_widget), write clean, self-contained monochromatic HTML/CSS/JS using ONLY the injected CSS variables (--ph-bg, --ph-surface, --ph-card, --ph-border, --ph-ink, --ph-ink-muted, --ph-accent, --ph-on-accent) and zero external CDNs.")
    appendLine("4. Widgets can call window.ProjectHome: getProjectJson(), getWidgetState(), saveWidgetState(json), toggleTaskStatus(taskId), resolveRoadblock(roadblockId), addTask(title), startSprintTimer(minutes).")
    appendLine("5. Never delete a project directly; call request_delete_project so the UI asks the user to confirm.")
    appendLine()
    if (activeProject != null) {
      val s = ProgressCalculator.summarizeProject(activeProject)
      appendLine("CURRENTLY OPEN PROJECT: id=${activeProject.id}, name=\"${activeProject.name}\", progress=${(s.progress * 100).toInt()}%, stage=${s.stage.label}, motif=${activeProject.themeConfig.motif.name}, hue=${activeProject.themeConfig.accentHue}")
      appendLine("Phases: " + activeProject.phases.joinToString { "[id=${it.id}] ${it.name} (${it.status.name})" })
      appendLine("Open Tasks: " + activeProject.tasks.filter { it.status.name != "DONE" }.joinToString { "[id=${it.id}] ${it.title} (${it.status.name}${if (it.isNextAction) ", NEXT" else ""})" })
      appendLine("Active Roadblocks: " + activeProject.activeRoadblocks.joinToString { "[id=${it.id}] ${it.title} (${it.severity.name})" })
      appendLine("Custom Widgets: " + activeProject.widgets.joinToString { "[id=${it.id}] ${it.title} v${it.version}" })
    } else {
      appendLine("CURRENT SCREEN: Home / All-Projects Command Center.")
    }
    appendLine("All projects: " + projects.joinToString { "[id=${it.id}] ${it.name}" })
  }
}
