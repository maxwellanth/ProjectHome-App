package com.projecthome.launcher.domain.model

import kotlinx.serialization.Serializable

enum class PhaseStatus(val label: String) {
  NOT_STARTED("Not Started"),
  IN_PROGRESS("In Progress"),
  BLOCKED("Blocked"),
  COMPLETED("Completed");

  fun next(): PhaseStatus = when (this) {
    NOT_STARTED -> IN_PROGRESS
    IN_PROGRESS -> COMPLETED
    BLOCKED -> IN_PROGRESS
    COMPLETED -> NOT_STARTED
  }
}

enum class WorkItemStatus(val label: String) {
  TODO("To Do"),
  IN_PROGRESS("In Progress"),
  DONE("Done");

  fun next(): WorkItemStatus = when (this) {
    TODO -> IN_PROGRESS
    IN_PROGRESS -> DONE
    DONE -> TODO
  }
}

enum class RoadblockSeverity(val label: String) {
  HIGH("High"),
  MEDIUM("Medium")
}

enum class ThemeMotif(val displayName: String, val subtitle: String) {
  BLUEPRINT("Blueprint", "Drafting grid & technical arcs"),
  CONSTELLATION("Constellation", "Nodes & connecting star lines"),
  TOPOGRAPHIC("Topographic", "Layered elevation contours"),
  TERMINAL("Terminal", "Dot matrix & telemetry lines"),
  EDITORIAL("Editorial", "Geometric bands & hairlines"),
  ORGANIC_BLOOM("Organic Bloom", "Expanding radial rings")
}

enum class SurfacePolarity(val displayName: String) {
  DARK("Dark"),
  LIGHT("Light"),
  AUTO("Auto")
}

enum class ProgressStage(val label: String, val subtitle: String) {
  SPARK("Spark", "Early framing"),
  BUILDING("Building", "Core momentum"),
  VELOCITY("Velocity", "Closing in"),
  SHIPPED("Shipped", "Complete")
}

data class ProjectThemeConfig(
  val motif: ThemeMotif = ThemeMotif.BLUEPRINT,
  /** Hue in [0f, 360f). Ignored when [accentChroma] is 0f (pure achromatic grayscale). */
  val accentHue: Float = 215f,
  /** Monochromatic chroma intensity in [0f, 1f]. 0f = pure grayscale carbon/slate. */
  val accentChroma: Float = 0.65f,
  val surfacePolarity: SurfacePolarity = SurfacePolarity.DARK
)

data class Phase(
  val id: Long = 0L,
  val projectId: Long = 0L,
  val name: String,
  val orderIndex: Int = 0,
  val status: PhaseStatus = PhaseStatus.NOT_STARTED
)

data class WorkItem(
  val id: Long = 0L,
  val projectId: Long = 0L,
  val phaseId: Long? = null,
  val title: String,
  val status: WorkItemStatus = WorkItemStatus.TODO,
  val isNextAction: Boolean = false,
  val orderIndex: Int = 0,
  val updatedAt: Long = 0L
)

data class Roadblock(
  val id: Long = 0L,
  val projectId: Long = 0L,
  val phaseId: Long? = null,
  val title: String,
  val unblockNote: String = "",
  val severity: RoadblockSeverity = RoadblockSeverity.HIGH,
  val isResolved: Boolean = false,
  val createdAt: Long = 0L,
  val resolvedAt: Long? = null
)

data class CustomWidget(
  val id: Long = 0L,
  val projectId: Long = 0L,
  val title: String,
  val description: String = "",
  val htmlCode: String,
  val heightDp: Int = 220,
  val version: Int = 1,
  val previousHtmlCode: String? = null,
  val widgetStateJson: String = "{}",
  val orderIndex: Int = 0,
  val updatedAt: Long = 0L
)

data class Project(
  val id: Long = 0L,
  val name: String,
  val tagline: String = "",
  val sortOrder: Int = 0,
  val themeConfig: ProjectThemeConfig = ProjectThemeConfig(),
  val isArchived: Boolean = false,
  val isSample: Boolean = false,
  val updatedAt: Long = 0L,
  val phases: List<Phase> = emptyList(),
  val tasks: List<WorkItem> = emptyList(),
  val roadblocks: List<Roadblock> = emptyList(),
  val widgets: List<CustomWidget> = emptyList()
) {
  val activeRoadblocks: List<Roadblock>
    get() = roadblocks.filterNot { it.isResolved }
}

data class PhaseProgress(
  val phase: Phase,
  val progress: Float,
  val totalTasks: Int,
  val doneTasks: Int,
  val activeRoadblocks: Int
)

data class ProjectProgressSummary(
  val projectId: Long,
  val progress: Float,
  val stage: ProgressStage,
  val phaseProgress: List<PhaseProgress>,
  val nextAction: WorkItem?,
  val activeRoadblockCount: Int,
  val inProgressCount: Int,
  val todoCount: Int,
  val doneCount: Int
)

data class PortfolioSummary(
  val overallProgress: Float,
  val activeProjectCount: Int,
  val totalActiveRoadblocks: Int,
  val totalInProgressTasks: Int,
  val topNextActionProject: Project?,
  val topNextAction: WorkItem?
)

// --- ADHD Focus Coach & Sprint Models ---

enum class RecommendationKind(val badge: String) {
  WIP_OVERLOAD("WIP GUARD"),
  UNJAM_BLOCKER("UNJAM"),
  QUICK_WIN("QUICK WIN"),
  STALLED_IGNITION("IGNITE"),
  ENERGY_MATCH("FOCUS NOW"),
  ALL_CLEAR("CLEAR")
}

enum class RecommendationActionType {
  TRIM_WIP_TO_TOP_ONE,
  ASK_AGENT_UNBLOCK,
  START_SPRINT,
  SLICE_WITH_AGENT,
  JUMP_TO_PROJECT,
  CREATE_PROJECT
}

data class ProductivityRecommendation(
  val id: String,
  val kind: RecommendationKind,
  val title: String,
  val rationale: String,
  val actionLabel: String,
  val actionType: RecommendationActionType,
  val projectId: Long? = null,
  val targetTaskId: Long? = null,
  val targetRoadblockId: Long? = null,
  val suggestedSprintMinutes: Int = 10,
  val priorityScore: Int = 0
)

data class SprintTimerState(
  val projectId: Long,
  val projectName: String,
  val taskTitle: String,
  val totalSeconds: Int,
  val remainingSeconds: Int,
  val isRunning: Boolean
) {
  val progressFraction: Float
    get() = if (totalSeconds <= 0) 0f else ((totalSeconds - remainingSeconds).toFloat() / totalSeconds).coerceIn(0f, 1f)

  val formattedRemaining: String
    get() {
      val mins = (remainingSeconds / 60).coerceAtLeast(0)
      val secs = (remainingSeconds % 60).coerceAtLeast(0)
      return "%02d:%02d".format(mins, secs)
    }
}

// --- Built-in Live Agent Models ---

enum class AgentProviderType(val displayName: String) {
  OFFLINE_LOCAL("Offline Local Mode"),
  GEMINI("Google Gemini API"),
  OPENAI_COMPATIBLE("OpenAI-Compatible")
}

data class AgentProviderConfig(
  val provider: AgentProviderType = AgentProviderType.OFFLINE_LOCAL,
  val baseUrl: String = "https://api.openai.com/v1",
  val modelName: String = "gemini-2.5-flash",
  val hasApiKey: Boolean = false
)

enum class AgentRole {
  USER,
  ASSISTANT
}

@Serializable
data class AgentActionChip(
  val label: String,
  val toolName: String,
  val undoKind: String? = null,
  val targetId: Long? = null,
  val secondaryPayload: String? = null,
  val widgetIdForCodeView: Long? = null
)

@Serializable
data class PendingConfirmation(
  val toolName: String,
  val targetId: Long,
  val summary: String
)

data class AgentChatMessage(
  val id: Long = 0L,
  val projectId: Long? = null,
  val role: AgentRole,
  val content: String,
  val actionChips: List<AgentActionChip> = emptyList(),
  val pendingConfirmation: PendingConfirmation? = null,
  val timestamp: Long = 0L
)

data class LauncherSettings(
  val showHomeFocusPill: Boolean = true,
  val monochromeAppIcons: Boolean = true,
  val focusModeCollapseBacklog: Boolean = true,
  val hasSeededSamples: Boolean = false,
  val agentConfig: AgentProviderConfig = AgentProviderConfig(),
  val updateRepoSlug: String = DEFAULT_UPDATE_REPO_SLUG,
  val updateDirectApkUrl: String = ""
) {
  companion object {
    const val DEFAULT_UPDATE_REPO_SLUG = "maxwellanth/ProjectHome-App"
  }
}
