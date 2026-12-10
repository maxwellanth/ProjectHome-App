package com.projecthome.launcher.agent

import com.projecthome.launcher.data.repository.ProjectRepository
import com.projecthome.launcher.domain.ProgressCalculator
import com.projecthome.launcher.domain.model.AgentActionChip
import com.projecthome.launcher.domain.model.PendingConfirmation
import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.ProjectThemeConfig
import com.projecthome.launcher.domain.model.RoadblockSeverity
import com.projecthome.launcher.domain.model.SurfacePolarity
import com.projecthome.launcher.domain.model.ThemeMotif
import com.projecthome.launcher.domain.model.WorkItemStatus
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class ToolExecutionResult(
  val ok: Boolean,
  val outputJson: String,
  val chip: AgentActionChip? = null,
  val pendingConfirmation: PendingConfirmation? = null
)

class AgentToolExecutor(
  private val repository: ProjectRepository
) {
  suspend fun execute(
    toolName: String,
    args: JsonObject,
    fallbackProjectId: Long? = null
  ): ToolExecutionResult {
    return try {
      when (toolName) {
        "list_projects" -> executeListProjects()
        "create_project" -> executeCreateProject(args)
        "update_project" -> executeUpdateProject(args, fallbackProjectId)
        "request_delete_project" -> executeRequestDeleteProject(args, fallbackProjectId)
        "add_phase" -> executeAddPhase(args, fallbackProjectId)
        "update_phase_status" -> executeUpdatePhaseStatus(args)
        "add_task" -> executeAddTask(args, fallbackProjectId)
        "update_task_status" -> executeUpdateTaskStatus(args)
        "set_next_action" -> executeSetNextAction(args, fallbackProjectId)
        "slice_task_into_micro_steps" -> executeSliceTask(args, fallbackProjectId)
        "trim_wip_to_focus" -> executeTrimWip(args)
        "delete_task" -> executeDeleteTask(args)
        "add_roadblock" -> executeAddRoadblock(args, fallbackProjectId)
        "resolve_roadblock" -> executeResolveRoadblock(args)
        "update_project_theme" -> executeUpdateTheme(args, fallbackProjectId)
        "list_custom_widgets" -> executeListWidgets(args, fallbackProjectId)
        "create_custom_widget" -> executeCreateWidget(args, fallbackProjectId)
        "update_custom_widget" -> executeUpdateWidget(args)
        "rollback_custom_widget" -> executeRollbackWidget(args)
        "delete_custom_widget" -> executeDeleteWidget(args)
        else -> ToolExecutionResult(false, """{"error":"Unknown tool: $toolName"}""")
      }
    } catch (e: Exception) {
      ToolExecutionResult(false, """{"error":"${(e.message ?: "Execution failed").replace("\"", "'")}"}""")
    }
  }

  suspend fun performUndo(chip: AgentActionChip): String {
    val targetId = chip.targetId ?: return "Nothing to undo."
    return when (chip.undoKind) {
      "DELETE_TASK" -> {
        repository.deleteTask(targetId)
        "Removed added task."
      }
      "REVERT_TASK_STATUS" -> {
        val prev = chip.secondaryPayload?.let { runCatching { WorkItemStatus.valueOf(it) }.getOrNull() }
          ?: WorkItemStatus.TODO
        repository.updateTaskStatus(targetId, prev)
        "Reverted task status to ${prev.label}."
      }
      "DELETE_ROADBLOCK" -> {
        repository.deleteRoadblock(targetId)
        "Removed added roadblock."
      }
      "REOPEN_ROADBLOCK" -> {
        repository.setRoadblockResolved(targetId, false)
        "Reopened roadblock."
      }
      "DELETE_PHASE" -> {
        repository.deletePhase(targetId)
        "Removed added phase."
      }
      "ROLLBACK_WIDGET" -> {
        val rolled = repository.rollbackCustomWidget(targetId)
        if (rolled != null) "Rolled back ${rolled.title} to previous code (v${rolled.version})."
        else "No previous code version to roll back."
      }
      "DELETE_WIDGET" -> {
        repository.deleteCustomWidget(targetId)
        "Removed created widget."
      }
      else -> "Undo unavailable for this action."
    }
  }

  suspend fun executeConfirmedAction(confirmation: PendingConfirmation): String {
    return when (confirmation.toolName) {
      "request_delete_project" -> {
        repository.deleteProject(confirmation.targetId)
        "Deleted project permanently."
      }
      else -> "Confirmed action completed."
    }
  }

  private suspend fun executeListProjects(): ToolExecutionResult {
    val projects = repository.getProjectsOnce()
    val payload = buildJsonObject {
      put(
        "projects",
        buildJsonArray {
          projects.forEach { p ->
            val summary = ProgressCalculator.summarizeProject(p)
            add(
              buildJsonObject {
                put("id", p.id)
                put("name", p.name)
                put("tagline", p.tagline)
                put("progress_pct", (summary.progress * 100).toInt())
                put("stage", summary.stage.label)
                put("theme_motif", p.themeConfig.motif.name)
                put("accent_hue", p.themeConfig.accentHue)
                put("active_roadblocks", summary.activeRoadblockCount)
                put("widgets_count", p.widgets.size)
              }
            )
          }
        }
      )
    }
    return ToolExecutionResult(true, payload.toString())
  }

  private suspend fun executeCreateProject(args: JsonObject): ToolExecutionResult {
    val name = args.str("name") ?: return err("Missing project name")
    val tagline = args.str("tagline").orEmpty()
    val motif = args.str("motif")?.let { runCatching { ThemeMotif.valueOf(it.uppercase()) }.getOrNull() }
      ?: ThemeMotif.BLUEPRINT
    val hue = args.float("accent_hue") ?: 215f
    val chroma = args.float("accent_chroma") ?: 0.65f
    val id = repository.createProject(
      name = name,
      tagline = tagline,
      themeConfig = ProjectThemeConfig(motif = motif, accentHue = hue, accentChroma = chroma)
    )
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"created_project_id":$id,"name":"${name.escapeJson()}"}""",
      chip = AgentActionChip(label = "Created project \"$name\"", toolName = "create_project", targetId = id)
    )
  }

  private suspend fun executeUpdateProject(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val name = args.str("name") ?: return err("Missing name")
    val tagline = args.str("tagline").orEmpty()
    repository.updateProjectMeta(projectId, name, tagline)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"updated_project_id":$projectId}""",
      chip = AgentActionChip(label = "Updated \"$name\"", toolName = "update_project", targetId = projectId)
    )
  }

  private suspend fun executeRequestDeleteProject(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val project = repository.getProjectById(projectId) ?: return err("Project $projectId not found")
    val confirmation = PendingConfirmation(
      toolName = "request_delete_project",
      targetId = projectId,
      summary = "Permanently delete project \"${project.name}\" and all its phases, tasks, blockers, and widgets?"
    )
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"status":"awaiting_user_confirmation","project_name":"${project.name.escapeJson()}"}""",
      pendingConfirmation = confirmation
    )
  }

  private suspend fun executeAddPhase(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val name = args.str("name") ?: return err("Missing phase name")
    val status = args.str("status")?.let { runCatching { PhaseStatus.valueOf(it.uppercase()) }.getOrNull() }
      ?: PhaseStatus.NOT_STARTED
    val id = repository.addPhase(projectId, name, status)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"phase_id":$id,"name":"${name.escapeJson()}"}""",
      chip = AgentActionChip(
        label = "Added phase \"$name\"",
        toolName = "add_phase",
        undoKind = "DELETE_PHASE",
        targetId = id
      )
    )
  }

  private suspend fun executeUpdatePhaseStatus(args: JsonObject): ToolExecutionResult {
    val phaseId = args.long("phase_id") ?: return err("Missing phase_id")
    val statusStr = args.str("status") ?: return err("Missing status")
    val status = runCatching { PhaseStatus.valueOf(statusStr.uppercase()) }.getOrNull()
      ?: return err("Invalid phase status: $statusStr")
    repository.updatePhaseStatus(phaseId, status)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"phase_id":$phaseId,"status":"${status.name}"}""",
      chip = AgentActionChip(label = "Phase → ${status.label}", toolName = "update_phase_status", targetId = phaseId)
    )
  }

  private suspend fun executeAddTask(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val title = args.str("title") ?: return err("Missing task title")
    val phaseId = args.long("phase_id")
    val status = args.str("status")?.let { runCatching { WorkItemStatus.valueOf(it.uppercase()) }.getOrNull() }
      ?: WorkItemStatus.TODO
    val isNext = args.bool("is_next_action") ?: false
    val id = repository.addTask(projectId, title, phaseId, status, isNext)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"task_id":$id,"title":"${title.escapeJson()}"}""",
      chip = AgentActionChip(
        label = "Added task \"$title\"",
        toolName = "add_task",
        undoKind = "DELETE_TASK",
        targetId = id
      )
    )
  }

  private suspend fun executeUpdateTaskStatus(args: JsonObject): ToolExecutionResult {
    val taskId = args.long("task_id") ?: return err("Missing task_id")
    val statusStr = args.str("status") ?: return err("Missing status")
    val status = runCatching { WorkItemStatus.valueOf(statusStr.uppercase()) }.getOrNull()
      ?: return err("Invalid status: $statusStr")
    val prev = repository.getProjectsOnce().flatMap { it.tasks }.firstOrNull { it.id == taskId }?.status
    repository.updateTaskStatus(taskId, status)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"task_id":$taskId,"status":"${status.name}"}""",
      chip = AgentActionChip(
        label = "Task → ${status.label}",
        toolName = "update_task_status",
        undoKind = "REVERT_TASK_STATUS",
        targetId = taskId,
        secondaryPayload = prev?.name
      )
    )
  }

  private suspend fun executeSetNextAction(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val taskId = args.long("task_id") ?: return err("Missing task_id")
    repository.setNextAction(projectId, taskId)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"project_id":$projectId,"next_action_task_id":$taskId}""",
      chip = AgentActionChip(label = "Pinned Next Action", toolName = "set_next_action", targetId = taskId)
    )
  }

  private suspend fun executeSliceTask(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val phaseId = args.long("phase_id")
    val steps = listOfNotNull(args.str("step_1"), args.str("step_2"), args.str("step_3"))
      .filter { it.isNotBlank() }
    if (steps.isEmpty()) return err("Provide at least step_1")

    val ids = steps.mapIndexed { idx, step ->
      repository.addTask(
        projectId = projectId,
        title = step,
        phaseId = phaseId,
        status = if (idx == 0) WorkItemStatus.IN_PROGRESS else WorkItemStatus.TODO,
        isNextAction = idx == 0
      )
    }
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"created_step_ids":${ids.joinToString(",", "[", "]")}}""",
      chip = AgentActionChip(
        label = "Sliced into ${ids.size} micro-steps",
        toolName = "slice_task_into_micro_steps",
        undoKind = "DELETE_TASK",
        targetId = ids.first()
      )
    )
  }

  private suspend fun executeTrimWip(args: JsonObject): ToolExecutionResult {
    val keepTaskId = args.long("keep_task_id") ?: return err("Missing keep_task_id")
    val demoted = repository.trimWipToSingleTask(keepTaskId)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"kept_task_id":$keepTaskId,"paused_other_tasks":$demoted}""",
      chip = AgentActionChip(label = "Trimmed WIP (paused $demoted)", toolName = "trim_wip_to_focus", targetId = keepTaskId)
    )
  }

  private suspend fun executeDeleteTask(args: JsonObject): ToolExecutionResult {
    val taskId = args.long("task_id") ?: return err("Missing task_id")
    repository.deleteTask(taskId)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"deleted_task_id":$taskId}""",
      chip = AgentActionChip(label = "Deleted task", toolName = "delete_task", targetId = taskId)
    )
  }

  private suspend fun executeAddRoadblock(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val title = args.str("title") ?: return err("Missing blocker title")
    val note = args.str("unblock_note").orEmpty()
    val severity = args.str("severity")?.let { runCatching { RoadblockSeverity.valueOf(it.uppercase()) }.getOrNull() }
      ?: RoadblockSeverity.HIGH
    val phaseId = args.long("phase_id")
    val id = repository.addRoadblock(projectId, title, note, severity, phaseId)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"roadblock_id":$id,"title":"${title.escapeJson()}"}""",
      chip = AgentActionChip(
        label = "Logged blocker \"$title\"",
        toolName = "add_roadblock",
        undoKind = "DELETE_ROADBLOCK",
        targetId = id
      )
    )
  }

  private suspend fun executeResolveRoadblock(args: JsonObject): ToolExecutionResult {
    val id = args.long("roadblock_id") ?: return err("Missing roadblock_id")
    repository.setRoadblockResolved(id, true)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"resolved_roadblock_id":$id}""",
      chip = AgentActionChip(
        label = "Resolved blocker",
        toolName = "resolve_roadblock",
        undoKind = "REOPEN_ROADBLOCK",
        targetId = id
      )
    )
  }

  private suspend fun executeUpdateTheme(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val current = repository.getProjectById(projectId)?.themeConfig ?: ProjectThemeConfig()
    val motif = args.str("motif")?.let { runCatching { ThemeMotif.valueOf(it.uppercase()) }.getOrNull() }
      ?: current.motif
    val hue = args.float("accent_hue") ?: current.accentHue
    val chroma = args.float("accent_chroma") ?: current.accentChroma
    val polarity = args.str("surface_polarity")?.let { runCatching { SurfacePolarity.valueOf(it.uppercase()) }.getOrNull() }
      ?: current.surfacePolarity

    val updated = ProjectThemeConfig(motif = motif, accentHue = hue, accentChroma = chroma, surfacePolarity = polarity)
    repository.updateProjectTheme(projectId, updated)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"project_id":$projectId,"motif":"${motif.name}","accent_hue":$hue,"accent_chroma":$chroma,"surface_polarity":"${polarity.name}"}""",
      chip = AgentActionChip(
        label = "Theme → ${motif.displayName} (${polarity.displayName})",
        toolName = "update_project_theme",
        targetId = projectId
      )
    )
  }

  private suspend fun executeListWidgets(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val project = repository.getProjectById(projectId) ?: return err("Project not found")
    val payload = buildJsonObject {
      put(
        "widgets",
        buildJsonArray {
          project.widgets.forEach { w ->
            add(
              buildJsonObject {
                put("id", w.id)
                put("title", w.title)
                put("description", w.description)
                put("version", w.version)
                put("height_dp", w.heightDp)
                put("html_code", w.htmlCode)
              }
            )
          }
        }
      )
    }
    return ToolExecutionResult(true, payload.toString())
  }

  private suspend fun executeCreateWidget(args: JsonObject, fallbackProjectId: Long?): ToolExecutionResult {
    val projectId = args.long("project_id") ?: fallbackProjectId ?: return err("Missing project_id")
    val title = args.str("title") ?: return err("Missing widget title")
    val description = args.str("description").orEmpty()
    val htmlCode = args.str("html_code") ?: return err("Missing html_code")
    val heightDp = args.int("height_dp") ?: 220
    val id = repository.createCustomWidget(projectId, title, description, htmlCode, heightDp)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"widget_id":$id,"version":1,"title":"${title.escapeJson()}"}""",
      chip = AgentActionChip(
        label = "Coded widget \"$title\" v1",
        toolName = "create_custom_widget",
        undoKind = "DELETE_WIDGET",
        targetId = id,
        widgetIdForCodeView = id
      )
    )
  }

  private suspend fun executeUpdateWidget(args: JsonObject): ToolExecutionResult {
    val widgetId = args.long("widget_id") ?: return err("Missing widget_id")
    val htmlCode = args.str("html_code") ?: return err("Missing html_code")
    val updated = repository.updateCustomWidget(
      widgetId = widgetId,
      title = args.str("title"),
      description = args.str("description"),
      htmlCode = htmlCode,
      heightDp = args.int("height_dp")
    ) ?: return err("Widget $widgetId not found")
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"widget_id":${updated.id},"version":${updated.version},"title":"${updated.title.escapeJson()}"}""",
      chip = AgentActionChip(
        label = "Hot-reloaded \"${updated.title}\" v${updated.version}",
        toolName = "update_custom_widget",
        undoKind = "ROLLBACK_WIDGET",
        targetId = updated.id,
        widgetIdForCodeView = updated.id
      )
    )
  }

  private suspend fun executeRollbackWidget(args: JsonObject): ToolExecutionResult {
    val widgetId = args.long("widget_id") ?: return err("Missing widget_id")
    val rolled = repository.rollbackCustomWidget(widgetId) ?: return err("No previous version available")
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"widget_id":${rolled.id},"version":${rolled.version}}""",
      chip = AgentActionChip(
        label = "Rolled back \"${rolled.title}\" (v${rolled.version})",
        toolName = "rollback_custom_widget",
        targetId = rolled.id,
        widgetIdForCodeView = rolled.id
      )
    )
  }

  private suspend fun executeDeleteWidget(args: JsonObject): ToolExecutionResult {
    val widgetId = args.long("widget_id") ?: return err("Missing widget_id")
    repository.deleteCustomWidget(widgetId)
    return ToolExecutionResult(
      ok = true,
      outputJson = """{"deleted_widget_id":$widgetId}""",
      chip = AgentActionChip(label = "Deleted widget", toolName = "delete_custom_widget", targetId = widgetId)
    )
  }

  private fun err(msg: String) = ToolExecutionResult(false, """{"error":"${msg.escapeJson()}"}""")

  private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
  private fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.longOrNull
  private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
  private fun JsonObject.float(key: String): Float? = (this[key] as? JsonPrimitive)?.floatOrNull
  private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
  private fun String.escapeJson(): String = replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")
}
