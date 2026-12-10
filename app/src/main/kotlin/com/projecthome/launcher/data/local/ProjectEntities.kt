package com.projecthome.launcher.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "projects")
data class ProjectEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val tagline: String,
  val sortOrder: Int,
  val themeMotif: String,
  val accentHue: Float,
  val accentChroma: Float,
  val surfacePolarity: String,
  val isArchived: Boolean,
  val isSample: Boolean,
  val updatedAt: Long
)

@Entity(
  tableName = "phases",
  foreignKeys = [
    ForeignKey(
      entity = ProjectEntity::class,
      parentColumns = ["id"],
      childColumns = ["projectId"],
      onDelete = ForeignKey.CASCADE
    )
  ],
  indices = [Index("projectId")]
)
data class PhaseEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val projectId: Long,
  val name: String,
  val orderIndex: Int,
  val status: String
)

@Entity(
  tableName = "work_items",
  foreignKeys = [
    ForeignKey(
      entity = ProjectEntity::class,
      parentColumns = ["id"],
      childColumns = ["projectId"],
      onDelete = ForeignKey.CASCADE
    )
  ],
  indices = [Index("projectId"), Index("phaseId")]
)
data class WorkItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val projectId: Long,
  val phaseId: Long?,
  val title: String,
  val status: String,
  val isNextAction: Boolean,
  val orderIndex: Int,
  val updatedAt: Long
)

@Entity(
  tableName = "roadblocks",
  foreignKeys = [
    ForeignKey(
      entity = ProjectEntity::class,
      parentColumns = ["id"],
      childColumns = ["projectId"],
      onDelete = ForeignKey.CASCADE
    )
  ],
  indices = [Index("projectId"), Index("phaseId")]
)
data class RoadblockEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val projectId: Long,
  val phaseId: Long?,
  val title: String,
  val unblockNote: String,
  val severity: String,
  val isResolved: Boolean,
  val createdAt: Long,
  val resolvedAt: Long?
)

@Entity(
  tableName = "custom_widgets",
  foreignKeys = [
    ForeignKey(
      entity = ProjectEntity::class,
      parentColumns = ["id"],
      childColumns = ["projectId"],
      onDelete = ForeignKey.CASCADE
    )
  ],
  indices = [Index("projectId")]
)
data class CustomWidgetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val projectId: Long,
  val title: String,
  val description: String,
  val htmlCode: String,
  val heightDp: Int,
  val version: Int,
  val previousHtmlCode: String?,
  val widgetStateJson: String,
  val orderIndex: Int,
  val updatedAt: Long
)

@Entity(
  tableName = "agent_messages",
  indices = [Index("projectId")]
)
data class AgentMessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val projectId: Long?,
  val role: String,
  val content: String,
  val actionChipsJson: String,
  val pendingConfirmationJson: String?,
  val timestamp: Long
)

@Entity(tableName = "pinned_apps")
data class PinnedAppEntity(
  @PrimaryKey val packageName: String,
  val activityName: String,
  val orderIndex: Int
)

@Entity(tableName = "friction_apps")
data class FrictionAppEntity(
  @PrimaryKey val packageName: String,
  val addedAt: Long
)

data class ProjectWithDetails(
  @Embedded val project: ProjectEntity,
  @Relation(parentColumn = "id", entityColumn = "projectId")
  val phases: List<PhaseEntity>,
  @Relation(parentColumn = "id", entityColumn = "projectId")
  val tasks: List<WorkItemEntity>,
  @Relation(parentColumn = "id", entityColumn = "projectId")
  val roadblocks: List<RoadblockEntity>,
  @Relation(parentColumn = "id", entityColumn = "projectId")
  val widgets: List<CustomWidgetEntity>
)
