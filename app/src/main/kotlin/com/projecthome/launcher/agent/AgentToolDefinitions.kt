package com.projecthome.launcher.agent

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

data class ToolParamSpec(
  val name: String,
  val type: String,
  val description: String,
  val required: Boolean = false,
  val enumValues: List<String>? = null
)

data class ToolSpec(
  val name: String,
  val description: String,
  val params: List<ToolParamSpec>
)

object AgentToolDefinitions {

  val allTools: List<ToolSpec> = listOf(
    ToolSpec(
      name = "list_projects",
      description = "List all active projects with their IDs, progress, phases, tasks, roadblocks, and custom widgets.",
      params = emptyList()
    ),
    ToolSpec(
      name = "create_project",
      description = "Create a new project dashboard with starter phases and an optional monochromatic theme.",
      params = listOf(
        ToolParamSpec("name", "string", "Project title", required = true),
        ToolParamSpec("tagline", "string", "Short 1-line description"),
        ToolParamSpec("motif", "string", "Visual motif", enumValues = listOf("BLUEPRINT", "CONSTELLATION", "TOPOGRAPHIC", "TERMINAL", "EDITORIAL", "ORGANIC_BLOOM")),
        ToolParamSpec("accent_hue", "number", "Monochrome hue in degrees 0..359"),
        ToolParamSpec("accent_chroma", "number", "Monochrome chroma 0.0 (grayscale) to 1.0")
      )
    ),
    ToolSpec(
      name = "update_project",
      description = "Update a project's title or tagline.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Target project ID", required = true),
        ToolParamSpec("name", "string", "New project name", required = true),
        ToolParamSpec("tagline", "string", "New project tagline")
      )
    ),
    ToolSpec(
      name = "request_delete_project",
      description = "Request user confirmation before deleting a project permanently.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Project ID to delete", required = true)
      )
    ),
    ToolSpec(
      name = "add_phase",
      description = "Add a new ordered phase to a project.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Project ID", required = true),
        ToolParamSpec("name", "string", "Phase name", required = true),
        ToolParamSpec("status", "string", "Initial phase status", enumValues = listOf("NOT_STARTED", "IN_PROGRESS", "BLOCKED", "COMPLETED"))
      )
    ),
    ToolSpec(
      name = "update_phase_status",
      description = "Change a phase's status.",
      params = listOf(
        ToolParamSpec("phase_id", "integer", "Phase ID", required = true),
        ToolParamSpec("status", "string", "New status", required = true, enumValues = listOf("NOT_STARTED", "IN_PROGRESS", "BLOCKED", "COMPLETED"))
      )
    ),
    ToolSpec(
      name = "add_task",
      description = "Add a task/work item to a project.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Project ID", required = true),
        ToolParamSpec("title", "string", "Short actionable task title", required = true),
        ToolParamSpec("phase_id", "integer", "Optional phase ID"),
        ToolParamSpec("status", "string", "Initial status", enumValues = listOf("TODO", "IN_PROGRESS", "DONE")),
        ToolParamSpec("is_next_action", "boolean", "Pin as the project's Next Action spotlight")
      )
    ),
    ToolSpec(
      name = "update_task_status",
      description = "Update an existing task's status (TODO, IN_PROGRESS, DONE).",
      params = listOf(
        ToolParamSpec("task_id", "integer", "Task ID", required = true),
        ToolParamSpec("status", "string", "New status", required = true, enumValues = listOf("TODO", "IN_PROGRESS", "DONE"))
      )
    ),
    ToolSpec(
      name = "set_next_action",
      description = "Pin an existing task as the project's #1 Next Action spotlight.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Project ID", required = true),
        ToolParamSpec("task_id", "integer", "Task ID", required = true)
      )
    ),
    ToolSpec(
      name = "slice_task_into_micro_steps",
      description = "ADHD helper: add 2-3 tiny 2-minute micro-steps for an overwhelming task and pin the first step as Next Action.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Project ID", required = true),
        ToolParamSpec("phase_id", "integer", "Optional phase ID"),
        ToolParamSpec("step_1", "string", "First 2-minute starter step", required = true),
        ToolParamSpec("step_2", "string", "Second tiny step", required = true),
        ToolParamSpec("step_3", "string", "Optional third tiny step")
      )
    ),
    ToolSpec(
      name = "trim_wip_to_focus",
      description = "ADHD WIP guardrail: demote all other IN_PROGRESS tasks back to TODO except keep_task_id.",
      params = listOf(
        ToolParamSpec("keep_task_id", "integer", "The single task ID to keep In Progress", required = true)
      )
    ),
    ToolSpec(
      name = "delete_task",
      description = "Delete a task by ID.",
      params = listOf(
        ToolParamSpec("task_id", "integer", "Task ID", required = true)
      )
    ),
    ToolSpec(
      name = "add_roadblock",
      description = "Record a current roadblock/blocker on a project.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Project ID", required = true),
        ToolParamSpec("title", "string", "Clear blocker description", required = true),
        ToolParamSpec("unblock_note", "string", "Suggested next step to unblock"),
        ToolParamSpec("severity", "string", "Severity level", enumValues = listOf("HIGH", "MEDIUM")),
        ToolParamSpec("phase_id", "integer", "Optional phase ID")
      )
    ),
    ToolSpec(
      name = "resolve_roadblock",
      description = "Mark a roadblock resolved so the dashboard's tension relaxes.",
      params = listOf(
        ToolParamSpec("roadblock_id", "integer", "Roadblock ID", required = true)
      )
    ),
    ToolSpec(
      name = "update_project_theme",
      description = "Update a project's strictly monochromatic visual theme.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Project ID", required = true),
        ToolParamSpec("motif", "string", "Procedural motif", enumValues = listOf("BLUEPRINT", "CONSTELLATION", "TOPOGRAPHIC", "TERMINAL", "EDITORIAL", "ORGANIC_BLOOM")),
        ToolParamSpec("accent_hue", "number", "Single monochrome hue 0..359"),
        ToolParamSpec("accent_chroma", "number", "Chroma 0.0 (pure grayscale) to 1.0"),
        ToolParamSpec("surface_polarity", "string", "Surface polarity", enumValues = listOf("DARK", "LIGHT", "AUTO"))
      )
    ),
    ToolSpec(
      name = "list_custom_widgets",
      description = "List live HTML/CSS/JS custom widgets on a project, including their IDs, versions, and code.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Project ID", required = true)
      )
    ),
    ToolSpec(
      name = "create_custom_widget",
      description = "Code and hot-reload a new self-contained monochromatic HTML/CSS/JS widget on a project dashboard. Use CSS vars --ph-bg, --ph-surface, --ph-card, --ph-border, --ph-ink, --ph-ink-muted, --ph-accent, --ph-on-accent and window.ProjectHome JS bridge.",
      params = listOf(
        ToolParamSpec("project_id", "integer", "Project ID", required = true),
        ToolParamSpec("title", "string", "Widget title", required = true),
        ToolParamSpec("description", "string", "Short description"),
        ToolParamSpec("html_code", "string", "Self-contained HTML/CSS/JS snippet (no external CDNs)", required = true),
        ToolParamSpec("height_dp", "integer", "Preferred height in dp (110..460)")
      )
    ),
    ToolSpec(
      name = "update_custom_widget",
      description = "Edit and hot-reload an existing live code widget (auto-saves previous version for 1-tap rollback).",
      params = listOf(
        ToolParamSpec("widget_id", "integer", "Widget ID", required = true),
        ToolParamSpec("html_code", "string", "Updated HTML/CSS/JS snippet", required = true),
        ToolParamSpec("title", "string", "Optional updated title"),
        ToolParamSpec("description", "string", "Optional updated description"),
        ToolParamSpec("height_dp", "integer", "Optional updated height in dp (110..460)")
      )
    ),
    ToolSpec(
      name = "rollback_custom_widget",
      description = "Roll back a custom code widget to its previous version.",
      params = listOf(
        ToolParamSpec("widget_id", "integer", "Widget ID", required = true)
      )
    ),
    ToolSpec(
      name = "delete_custom_widget",
      description = "Remove a custom code widget from a project dashboard.",
      params = listOf(
        ToolParamSpec("widget_id", "integer", "Widget ID", required = true)
      )
    )
  )

  fun toGeminiFunctionDeclarations(): JsonArray = buildJsonArray {
    allTools.forEach { spec ->
      add(
        buildJsonObject {
          put("name", spec.name)
          put("description", spec.description)
          put("parameters", buildParametersSchema(spec, uppercaseTypes = true))
        }
      )
    }
  }

  fun toOpenAiTools(): JsonArray = buildJsonArray {
    allTools.forEach { spec ->
      add(
        buildJsonObject {
          put("type", "function")
          put(
            "function",
            buildJsonObject {
              put("name", spec.name)
              put("description", spec.description)
              put("parameters", buildParametersSchema(spec, uppercaseTypes = false))
            }
          )
        }
      )
    }
  }

  private fun buildParametersSchema(spec: ToolSpec, uppercaseTypes: Boolean): JsonObject = buildJsonObject {
    put("type", if (uppercaseTypes) "OBJECT" else "object")
    put(
      "properties",
      buildJsonObject {
        spec.params.forEach { param ->
          put(
            param.name,
            buildJsonObject {
              put("type", if (uppercaseTypes) param.type.uppercase() else param.type.lowercase())
              put("description", param.description)
              if (!param.enumValues.isNullOrEmpty()) {
                put("enum", JsonArray(param.enumValues.map { JsonPrimitive(it) }))
              }
            }
          )
        }
      }
    )
    val requiredNames = spec.params.filter { it.required }.map { JsonPrimitive(it.name) }
    if (requiredNames.isNotEmpty()) {
      put("required", JsonArray(requiredNames))
    }
  }
}
