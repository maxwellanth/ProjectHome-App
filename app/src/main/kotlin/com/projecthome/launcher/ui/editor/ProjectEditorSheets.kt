package com.projecthome.launcher.ui.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.projecthome.launcher.domain.model.AgentProviderType
import com.projecthome.launcher.domain.model.LauncherSettings
import com.projecthome.launcher.domain.model.Phase
import com.projecthome.launcher.domain.model.PhaseStatus
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.ProjectThemeConfig
import com.projecthome.launcher.domain.model.RoadblockSeverity
import com.projecthome.launcher.domain.model.WorkItemStatus
import com.projecthome.launcher.ui.theme.MonochromeThemeEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectFormSheet(
  existing: Project?,
  onSaveNew: (name: String, tagline: String, theme: ProjectThemeConfig, phases: List<String>) -> Unit,
  onSaveEdit: (projectId: Long, name: String, tagline: String) -> Unit,
  onDelete: ((Long) -> Unit)? = null,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var tagline by remember { mutableStateOf(existing?.tagline.orEmpty()) }
  var phasesCsv by remember { mutableStateOf("Discovery, Build, Launch") }
  var selectedPresetIndex by remember { mutableStateOf(1) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF0E0E0E),
    contentColor = Color(0xFFF2F2F2),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        text = if (existing == null) "NEW MONOCHROME PROJECT" else "EDIT PROJECT",
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xFF9A9A9A)
      )
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Project Name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = monoFieldColors()
      )
      OutlinedTextField(
        value = tagline,
        onValueChange = { tagline = it },
        label = { Text("Short Tagline (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = monoFieldColors()
      )

      if (existing == null) {
        OutlinedTextField(
          value = phasesCsv,
          onValueChange = { phasesCsv = it },
          label = { Text("Starter Phases (comma-separated)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = monoFieldColors()
        )
        Text("STARTING MONO TONE", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          MonochromeThemeEngine.presets.forEachIndexed { idx, preset ->
            val selected = selectedPresetIndex == idx
            Surface(
              onClick = { selectedPresetIndex = idx },
              shape = RoundedCornerShape(10.dp),
              color = if (selected) Color.White else Color(0xFF1A1A1A),
              border = BorderStroke(1.dp, if (selected) Color.White else Color(0xFF333333))
            ) {
              Text(
                text = preset.name,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) Color(0xFF0E0E0E) else Color.White,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
              )
            }
          }
        }
      }

      Button(
        onClick = {
          if (name.isBlank()) return@Button
          if (existing == null) {
            val preset = MonochromeThemeEngine.presets[selectedPresetIndex]
            val phases = phasesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            onSaveNew(
              name,
              tagline,
              ProjectThemeConfig(accentHue = preset.hue, accentChroma = preset.chroma),
              phases
            )
          } else {
            onSaveEdit(existing.id, name, tagline)
          }
          onDismiss()
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
      ) {
        Text(if (existing == null) "Create Project Dashboard" else "Save Changes", fontWeight = FontWeight.SemiBold)
      }

      if (existing != null && onDelete != null) {
        OutlinedButton(
          onClick = {
            onDelete(existing.id)
            onDismiss()
          },
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, Color(0xFF555555)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD0D0D0))
        ) {
          Text("Delete Project")
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPhaseSheet(
  onAdd: (name: String, status: PhaseStatus) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember { mutableStateOf("") }
  var status by remember { mutableStateOf(PhaseStatus.NOT_STARTED) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF0E0E0E),
    contentColor = Color(0xFFF2F2F2),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .padding(horizontal = 18.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text("ADD PHASE", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("Phase Name (e.g., QA & Polish)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = monoFieldColors()
      )
      Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PhaseStatus.entries.forEach { st ->
          val sel = status == st
          Surface(
            onClick = { status = st },
            shape = RoundedCornerShape(10.dp),
            color = if (sel) Color.White else Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, if (sel) Color.White else Color(0xFF333333))
          ) {
            Text(st.label, style = MaterialTheme.typography.labelSmall, color = if (sel) Color(0xFF0E0E0E) else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
          }
        }
      }
      Button(
        onClick = {
          if (name.isNotBlank()) {
            onAdd(name, status)
            onDismiss()
          }
        },
        modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
      ) {
        Text("Add Phase", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTaskSheet(
  phases: List<Phase>,
  initialPhaseId: Long?,
  onAdd: (title: String, phaseId: Long?, status: WorkItemStatus, isNextAction: Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var title by remember { mutableStateOf("") }
  var selectedPhaseId by remember { mutableStateOf(initialPhaseId ?: phases.firstOrNull()?.id) }
  var status by remember { mutableStateOf(WorkItemStatus.TODO) }
  var pinNext by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF0E0E0E),
    contentColor = Color(0xFFF2F2F2),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .padding(horizontal = 18.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text("ADD WORK ITEM", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Concrete Next Step") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = monoFieldColors()
      )
      if (phases.isNotEmpty()) {
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          phases.forEach { ph ->
            val sel = selectedPhaseId == ph.id
            Surface(
              onClick = { selectedPhaseId = ph.id },
              shape = RoundedCornerShape(10.dp),
              color = if (sel) Color.White else Color(0xFF1A1A1A),
              border = BorderStroke(1.dp, if (sel) Color.White else Color(0xFF333333))
            ) {
              Text(ph.name, style = MaterialTheme.typography.labelSmall, color = if (sel) Color(0xFF0E0E0E) else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
            }
          }
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WorkItemStatus.entries.forEach { st ->
          val sel = status == st
          Surface(
            onClick = { status = st },
            shape = RoundedCornerShape(10.dp),
            color = if (sel) Color.White else Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, if (sel) Color.White else Color(0xFF333333))
          ) {
            Text(st.label, style = MaterialTheme.typography.labelSmall, color = if (sel) Color(0xFF0E0E0E) else Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
          }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text("Pin as Next Action Spotlight", style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Switch(checked = pinNext, onCheckedChange = { pinNext = it })
      }
      Button(
        onClick = {
          if (title.isNotBlank()) {
            onAdd(title, selectedPhaseId, status, pinNext)
            onDismiss()
          }
        },
        modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
      ) {
        Text("Add Task", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddRoadblockSheet(
  phases: List<Phase>,
  onAdd: (title: String, unblockNote: String, severity: RoadblockSeverity, phaseId: Long?) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var title by remember { mutableStateOf("") }
  var unblockNote by remember { mutableStateOf("") }
  var severity by remember { mutableStateOf(RoadblockSeverity.HIGH) }
  var phaseId by remember { mutableStateOf(phases.firstOrNull()?.id) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF0E0E0E),
    contentColor = Color(0xFFF2F2F2),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .padding(horizontal = 18.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text("LOG ROADBLOCK", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("What is blocking progress?") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = monoFieldColors()
      )
      OutlinedTextField(
        value = unblockNote,
        onValueChange = { unblockNote = it },
        label = { Text("Smallest next unblock step (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = monoFieldColors()
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RoadblockSeverity.entries.forEach { sev ->
          val sel = severity == sev
          Surface(
            onClick = { severity = sev },
            shape = RoundedCornerShape(10.dp),
            color = if (sel) Color.White else Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, if (sel) Color.White else Color(0xFF333333))
          ) {
            Text("${sev.label} Severity", style = MaterialTheme.typography.labelSmall, color = if (sel) Color(0xFF0E0E0E) else Color.White, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
          }
        }
      }
      Button(
        onClick = {
          if (title.isNotBlank()) {
            onAdd(title, unblockNote, severity, phaseId)
            onDismiss()
          }
        },
        modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
      ) {
        Text("Log Roadblock", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherSettingsSheet(
  settings: LauncherSettings,
  installedVersionName: String,
  updateState: com.projecthome.launcher.data.update.AppUpdateState,
  onSaveUpdateSource: (repoSlug: String, directApkUrl: String) -> Unit,
  onCheckUpdates: () -> Unit,
  onDownloadUpdate: (com.projecthome.launcher.data.update.AppReleaseInfo) -> Unit,
  onInstallPendingUpdate: () -> Unit,
  onToggleFocusPill: (Boolean) -> Unit,
  onToggleMonoIcons: (Boolean) -> Unit,
  onToggleCollapseBacklog: (Boolean) -> Unit,
  onSaveAgentConfig: (AgentProviderType, String, String, String?) -> Unit,
  onClearSamples: () -> Unit,
  onRestoreSamples: () -> Unit,
  onOpenDefaultHomeSettings: () -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var provider by remember { mutableStateOf(settings.agentConfig.provider) }
  var baseUrl by remember { mutableStateOf(settings.agentConfig.baseUrl) }
  var modelName by remember { mutableStateOf(settings.agentConfig.modelName) }
  var apiKeyInput by remember { mutableStateOf("") }
  var repoSlugInput by remember(settings.updateRepoSlug) { mutableStateOf(settings.updateRepoSlug) }
  var directApkUrlInput by remember(settings.updateDirectApkUrl) { mutableStateOf(settings.updateDirectApkUrl) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF0E0E0E),
    contentColor = Color(0xFFF2F2F2),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text("PROJECTHOME SETTINGS · v$installedVersionName", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))

      SettingToggleRow(
        title = "Monochrome App Icons",
        subtitle = "Desaturates Home & Drawer icons to cut visual dopamine bait",
        checked = settings.monochromeAppIcons,
        onCheckedChange = onToggleMonoIcons
      )
      SettingToggleRow(
        title = "Home Focus Pill",
        subtitle = "Shows active Sprint Timer or #1 Next Action on Home",
        checked = settings.showHomeFocusPill,
        onCheckedChange = onToggleFocusPill
      )
      SettingToggleRow(
        title = "Collapse Backlog by Default",
        subtitle = "Hides To Do list on dashboards until expanded to prevent overwhelm",
        checked = settings.focusModeCollapseBacklog,
        onCheckedChange = onToggleCollapseBacklog
      )

      OutlinedButton(
        onClick = onOpenDefaultHomeSettings,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF4A4A4A)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
      ) {
        Text("Set ProjectHome as Default Phone Launcher")
      }

      HorizontalDivider(color = Color(0xFF262626))

      Text("LIVE AGENT MODEL (ENCRYPTED KEYSTORE)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AgentProviderType.entries.forEach { p ->
          val sel = provider == p
          Surface(
            onClick = {
              provider = p
              modelName = when (p) {
                AgentProviderType.GEMINI -> "gemini-2.5-flash"
                AgentProviderType.OPENAI_COMPATIBLE -> "gpt-4o-mini"
                AgentProviderType.OFFLINE_LOCAL -> "local-command-v1"
              }
            },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(10.dp),
            color = if (sel) Color.White else Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, if (sel) Color.White else Color(0xFF333333))
          ) {
            Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
              Text(
                text = when (p) {
                  AgentProviderType.OFFLINE_LOCAL -> "Offline"
                  AgentProviderType.GEMINI -> "Gemini"
                  AgentProviderType.OPENAI_COMPATIBLE -> "OpenAI+"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (sel) Color(0xFF0E0E0E) else Color.White,
                fontWeight = FontWeight.SemiBold
              )
            }
          }
        }
      }

      if (provider != AgentProviderType.OFFLINE_LOCAL) {
        OutlinedTextField(
          value = modelName,
          onValueChange = { modelName = it },
          label = { Text("Model Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = monoFieldColors()
        )
        if (provider == AgentProviderType.OPENAI_COMPATIBLE) {
          OutlinedTextField(
            value = baseUrl,
            onValueChange = { baseUrl = it },
            label = { Text("Base URL (OpenAI, OpenRouter, Ollama)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = monoFieldColors()
          )
        }
        OutlinedTextField(
          value = apiKeyInput,
          onValueChange = { apiKeyInput = it },
          label = { Text(if (settings.agentConfig.hasApiKey) "API Key (saved — enter new to replace)" else "API Key (stored via AndroidKeyStore)") },
          visualTransformation = PasswordVisualTransformation(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          colors = monoFieldColors()
        )
      }

      Button(
        onClick = {
          onSaveAgentConfig(
            provider,
            baseUrl,
            modelName,
            if (apiKeyInput.isNotBlank()) apiKeyInput else null
          )
          apiKeyInput = ""
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
      ) {
        Text("Save Agent Configuration", fontWeight = FontWeight.SemiBold)
      }

      HorizontalDivider(color = Color(0xFF262626))

      Text("APP UPDATES (1-TAP SELF-UPDATE)", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
      OutlinedTextField(
        value = repoSlugInput,
        onValueChange = { repoSlugInput = it },
        label = { Text("GitHub Repo (owner/repo)") },
        placeholder = { Text("maxwellanth/ProjectHome-App", color = Color(0xFF686868)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = monoFieldColors()
      )
      OutlinedTextField(
        value = directApkUrlInput,
        onValueChange = { directApkUrlInput = it },
        label = { Text("Or Direct APK URL (LAN / Mac / Server)") },
        placeholder = { Text("http://192.168.1.50:8080/app-debug.apk", color = Color(0xFF686868)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = monoFieldColors()
      )

      when (val st = updateState) {
        is com.projecthome.launcher.data.update.AppUpdateState.Checking -> {
          Text("Checking for updates...", style = MaterialTheme.typography.bodySmall, color = Color(0xFFB5B5B5))
        }
        is com.projecthome.launcher.data.update.AppUpdateState.UpToDate -> {
          Text("Up to date on v${st.currentVersion}.", style = MaterialTheme.typography.bodySmall, color = Color(0xFFD0D0D0))
        }
        is com.projecthome.launcher.data.update.AppUpdateState.UpdateAvailable -> {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, Color.White)
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text("Update Ready: ${st.release.versionTag}", style = MaterialTheme.typography.titleSmall, color = Color.White)
              if (st.release.releaseNotes.isNotBlank()) {
                Text(st.release.releaseNotes, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB0B0B0))
              }
              Button(
                onClick = { onDownloadUpdate(st.release) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
              ) {
                Text("Download & Install ${st.release.versionTag}", fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
        is com.projecthome.launcher.data.update.AppUpdateState.Downloading -> {
          Text(
            text = "Downloading ${st.release.versionTag}: ${(st.progress * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White
          )
          androidx.compose.material3.LinearProgressIndicator(
            progress = { st.progress },
            modifier = Modifier.fillMaxWidth().height(5.dp),
            color = Color.White,
            trackColor = Color(0xFF2E2E2E)
          )
        }
        is com.projecthome.launcher.data.update.AppUpdateState.ReadyToInstall -> {
          Button(
            onClick = onInstallPendingUpdate,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
          ) {
            Text(
              text = if (st.needsInstallPermission) "Allow Install Permission (1-Time)" else "Install ${st.release.versionTag} Now",
              fontWeight = FontWeight.SemiBold
            )
          }
        }
        is com.projecthome.launcher.data.update.AppUpdateState.Error -> {
          Text(st.message, style = MaterialTheme.typography.bodySmall, color = Color(0xFFC8C8C8))
        }
        com.projecthome.launcher.data.update.AppUpdateState.Idle -> Unit
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { onSaveUpdateSource(repoSlugInput, directApkUrlInput) },
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, Color(0xFF4A4A4A)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
          Text("Save Source", style = MaterialTheme.typography.labelMedium)
        }
        Button(
          onClick = {
            onSaveUpdateSource(repoSlugInput, directApkUrlInput)
            onCheckUpdates()
          },
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
        ) {
          Text("Check Updates", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
      }

      HorizontalDivider(color = Color(0xFF262626))

      Text("STARTER SAMPLE PROJECTS", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
      Row(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = onClearSamples,
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, Color(0xFF4A4A4A)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
          Text("Clear Samples", style = MaterialTheme.typography.labelMedium)
        }
        OutlinedButton(
          onClick = onRestoreSamples,
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, Color(0xFF4A4A4A)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
          Text("Reset Samples", style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

@Composable
private fun SettingToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Medium)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF8E8E8E))
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
private fun monoFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedBorderColor = Color.White,
  unfocusedBorderColor = Color(0xFF333333),
  focusedTextColor = Color.White,
  unfocusedTextColor = Color.White,
  focusedLabelColor = Color.White,
  unfocusedLabelColor = Color(0xFF9A9A9A),
  cursorColor = Color.White
)
