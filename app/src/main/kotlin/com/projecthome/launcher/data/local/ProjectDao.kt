package com.projecthome.launcher.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

  @Transaction
  @Query("SELECT * FROM projects WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
  fun observeActiveProjects(): Flow<List<ProjectWithDetails>>

  @Transaction
  @Query("SELECT * FROM projects WHERE isArchived = 0 ORDER BY sortOrder ASC, id ASC")
  suspend fun getActiveProjectsOnce(): List<ProjectWithDetails>

  @Transaction
  @Query("SELECT * FROM projects WHERE id = :projectId")
  suspend fun getProjectById(projectId: Long): ProjectWithDetails?

  @Query("SELECT COUNT(*) FROM projects")
  suspend fun getProjectCount(): Int

  @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM projects")
  suspend fun getMaxProjectSortOrder(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertProject(entity: ProjectEntity): Long

  @Update
  suspend fun updateProject(entity: ProjectEntity)

  @Query("UPDATE projects SET updatedAt = :updatedAt WHERE id = :projectId")
  suspend fun touchProject(projectId: Long, updatedAt: Long)

  @Query("UPDATE projects SET themeMotif = :motif, accentHue = :hue, accentChroma = :chroma, surfacePolarity = :polarity, updatedAt = :updatedAt WHERE id = :projectId")
  suspend fun updateProjectTheme(
    projectId: Long,
    motif: String,
    hue: Float,
    chroma: Float,
    polarity: String,
    updatedAt: Long
  )

  @Query("DELETE FROM projects WHERE id = :projectId")
  suspend fun deleteProjectById(projectId: Long)

  @Query("DELETE FROM projects WHERE isSample = 1")
  suspend fun deleteSampleProjects()

  // --- Phases ---

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPhase(entity: PhaseEntity): Long

  @Query("SELECT * FROM phases WHERE id = :phaseId")
  suspend fun getPhaseById(phaseId: Long): PhaseEntity?

  @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM phases WHERE projectId = :projectId")
  suspend fun getMaxPhaseOrder(projectId: Long): Int

  @Query("UPDATE phases SET status = :status WHERE id = :phaseId")
  suspend fun updatePhaseStatus(phaseId: Long, status: String)

  @Query("DELETE FROM phases WHERE id = :phaseId")
  suspend fun deletePhaseById(phaseId: Long)

  // --- Work Items ---

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertWorkItem(entity: WorkItemEntity): Long

  @Query("SELECT * FROM work_items WHERE id = :taskId")
  suspend fun getWorkItemById(taskId: Long): WorkItemEntity?

  @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM work_items WHERE projectId = :projectId")
  suspend fun getMaxWorkItemOrder(projectId: Long): Int

  @Query("UPDATE work_items SET status = :status, updatedAt = :updatedAt WHERE id = :taskId")
  suspend fun updateWorkItemStatus(taskId: Long, status: String, updatedAt: Long)

  @Query("UPDATE work_items SET isNextAction = 0 WHERE projectId = :projectId")
  suspend fun clearNextActionInProject(projectId: Long)

  @Query("UPDATE work_items SET isNextAction = 1, updatedAt = :updatedAt WHERE id = :taskId")
  suspend fun markNextAction(taskId: Long, updatedAt: Long)

  @Query("UPDATE work_items SET status = 'TODO', updatedAt = :updatedAt WHERE status = 'IN_PROGRESS' AND id != :keepTaskId")
  suspend fun demoteOtherInProgressTasks(keepTaskId: Long, updatedAt: Long)

  @Query("DELETE FROM work_items WHERE id = :taskId")
  suspend fun deleteWorkItemById(taskId: Long)

  // --- Roadblocks ---

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRoadblock(entity: RoadblockEntity): Long

  @Query("SELECT * FROM roadblocks WHERE id = :roadblockId")
  suspend fun getRoadblockById(roadblockId: Long): RoadblockEntity?

  @Query("UPDATE roadblocks SET isResolved = :resolved, resolvedAt = :resolvedAt WHERE id = :roadblockId")
  suspend fun setRoadblockResolved(roadblockId: Long, resolved: Boolean, resolvedAt: Long?)

  @Query("DELETE FROM roadblocks WHERE id = :roadblockId")
  suspend fun deleteRoadblockById(roadblockId: Long)

  // --- Custom Live Code Widgets ---

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertWidget(entity: CustomWidgetEntity): Long

  @Query("SELECT * FROM custom_widgets WHERE id = :widgetId")
  suspend fun getWidgetById(widgetId: Long): CustomWidgetEntity?

  @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM custom_widgets WHERE projectId = :projectId")
  suspend fun getMaxWidgetOrder(projectId: Long): Int

  @Update
  suspend fun updateWidget(entity: CustomWidgetEntity)

  @Query("UPDATE custom_widgets SET widgetStateJson = :stateJson, updatedAt = :updatedAt WHERE id = :widgetId")
  suspend fun updateWidgetState(widgetId: Long, stateJson: String, updatedAt: Long)

  @Query("DELETE FROM custom_widgets WHERE id = :widgetId")
  suspend fun deleteWidgetById(widgetId: Long)

  // --- Agent Chat Messages ---

  @Query("SELECT * FROM agent_messages ORDER BY timestamp ASC, id ASC")
  fun observeAgentMessages(): Flow<List<AgentMessageEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAgentMessage(entity: AgentMessageEntity): Long

  @Query("UPDATE agent_messages SET pendingConfirmationJson = NULL WHERE id = :messageId")
  suspend fun clearPendingConfirmation(messageId: Long)

  @Query("DELETE FROM agent_messages")
  suspend fun clearAgentMessages()

  // --- Pinned & Friction Apps ---

  @Query("SELECT * FROM pinned_apps ORDER BY orderIndex ASC")
  fun observePinnedApps(): Flow<List<PinnedAppEntity>>

  @Query("SELECT COUNT(*) FROM pinned_apps")
  suspend fun getPinnedAppCount(): Int

  @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM pinned_apps")
  suspend fun getMaxPinnedOrder(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPinnedApp(entity: PinnedAppEntity)

  @Query("DELETE FROM pinned_apps WHERE packageName = :packageName")
  suspend fun deletePinnedApp(packageName: String)

  @Query("SELECT * FROM friction_apps ORDER BY addedAt ASC")
  fun observeFrictionApps(): Flow<List<FrictionAppEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFrictionApp(entity: FrictionAppEntity)

  @Query("DELETE FROM friction_apps WHERE packageName = :packageName")
  suspend fun deleteFrictionApp(packageName: String)
}
