package com.projecthome.launcher.ui.agent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.projecthome.launcher.agent.AgentRunStatus
import com.projecthome.launcher.domain.model.AgentActionChip
import com.projecthome.launcher.domain.model.AgentChatMessage
import com.projecthome.launcher.domain.model.AgentProviderConfig
import com.projecthome.launcher.domain.model.AgentRole
import com.projecthome.launcher.domain.model.PendingConfirmation
import com.projecthome.launcher.domain.model.Project

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentChatSheet(
  activeProject: Project?,
  messages: List<AgentChatMessage>,
  runStatus: AgentRunStatus,
  agentConfig: AgentProviderConfig,
  initialPrompt: String?,
  onSendPrompt: (String) -> Unit,
  onUndoChip: (AgentActionChip) -> Unit,
  onInspectWidgetById: (Long) -> Unit,
  onConfirmAction: (Long, PendingConfirmation) -> Unit,
  onCancelAction: (Long) -> Unit,
  onClearHistory: () -> Unit,
  onOpenSettings: () -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var input by remember(initialPrompt) { mutableStateOf(initialPrompt.orEmpty()) }
  val listState = rememberLazyListState()

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  val suggestions = remember(activeProject?.id) {
    if (activeProject != null) {
      listOf(
        "Slice my next task into 2-min steps",
        "Build a Pomodoro timer widget",
        "Build a brain-dump scratchpad widget",
        "Set theme to Constellation Sage",
        "Add blocker: Waiting on review"
      )
    } else {
      listOf(
        "Create project: Weekend Side Quest",
        "List my projects"
      )
    }
  }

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
        .fillMaxHeight(0.86f)
        .imePadding()
        .padding(horizontal = 16.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text("PROJECTHOME LIVE AGENT", style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
          }
          Text(
            text = buildString {
              append(if (activeProject != null) "Scope: ${activeProject.name}" else "Scope: All Projects")
              append(" · ")
              append(agentConfig.provider.displayName)
            },
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF9A9A9A)
          )
        }
        Row {
          IconButton(onClick = onClearHistory) {
            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear chat", tint = Color(0xFF8C8C8C))
          }
          IconButton(onClick = onOpenSettings) {
            Icon(Icons.Default.Settings, contentDescription = "Agent Settings", tint = Color(0xFFB5B5B5))
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Quick suggestion chips
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        suggestions.forEach { suggestion ->
          Surface(
            onClick = { onSendPrompt(suggestion) },
            shape = RoundedCornerShape(999.dp),
            color = Color(0xFF1A1A1A),
            border = BorderStroke(1.dp, Color(0xFF333333))
          ) {
            Text(
              text = suggestion,
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFDADADA),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Chat Messages
      LazyColumn(
        state = listState,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (messages.isEmpty()) {
          item {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(16.dp),
              color = Color(0xFF161616),
              border = BorderStroke(1.dp, Color(0xFF2B2B2B))
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Prompt, code, and update live", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(
                  "Ask me to add tasks/roadblocks, slice overwhelming work into 2-minute steps, redesign your monochromatic theme, or code a live interactive widget right onto this dashboard.",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color(0xFFA0A0A0)
                )
              }
            }
          }
        }

        items(messages, key = { it.id }) { msg ->
          val isUser = msg.role == AgentRole.USER
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = if (isUser) Color.White else Color(0xFF191919),
              border = if (isUser) null else BorderStroke(1.dp, Color(0xFF303030))
            ) {
              Text(
                text = msg.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) Color(0xFF0E0E0E) else Color(0xFFF0F0F0),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
              )
            }

            if (msg.actionChips.isNotEmpty()) {
              Spacer(modifier = Modifier.height(6.dp))
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                msg.actionChips.forEach { chip ->
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF141414),
                    border = BorderStroke(1.dp, Color(0xFF383838))
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      Text(
                        text = "✓ ${chip.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE0E0E0)
                      )
                      if (chip.widgetIdForCodeView != null) {
                        Surface(
                          onClick = { onInspectWidgetById(chip.widgetIdForCodeView) },
                          shape = RoundedCornerShape(6.dp),
                          color = Color(0xFF282828)
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                          ) {
                            Icon(Icons.Default.Code, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Code", style = MaterialTheme.typography.labelSmall, color = Color.White)
                          }
                        }
                      }
                      if (chip.undoKind != null) {
                        Surface(
                          onClick = { onUndoChip(chip) },
                          shape = RoundedCornerShape(6.dp),
                          color = Color(0xFF282828)
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                          ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Undo", style = MaterialTheme.typography.labelSmall, color = Color.White)
                          }
                        }
                      }
                    }
                  }
                }
              }
            }

            // Destructive Action Confirmation Card
            val pending = msg.pendingConfirmation
            if (pending != null) {
              Spacer(modifier = Modifier.height(8.dp))
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFEBEBEB),
                border = BorderStroke(1.5.dp, Color.White)
              ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text("CONFIRM DESTRUCTIVE ACTION", style = MaterialTheme.typography.labelSmall, color = Color(0xFF141414), fontWeight = FontWeight.Bold)
                  Text(pending.summary, style = MaterialTheme.typography.bodySmall, color = Color(0xFF141414))
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                      onClick = { onConfirmAction(msg.id, pending) },
                      shape = RoundedCornerShape(10.dp),
                      colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF121212), contentColor = Color.White),
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                      Text("Confirm Delete", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                      onClick = { onCancelAction(msg.id) },
                      shape = RoundedCornerShape(10.dp),
                      border = BorderStroke(1.dp, Color(0xFF121212)),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF121212)),
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                      Text("Cancel", style = MaterialTheme.typography.labelSmall)
                    }
                  }
                }
              }
            }
          }
        }
      }

      if (runStatus.isRunning) {
        Row(
          modifier = Modifier.padding(vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
          Text(runStatus.statusLabel.ifBlank { "Working..." }, style = MaterialTheme.typography.labelSmall, color = Color(0xFFB5B5B5))
        }
      }

      // Prompt Composer
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 18.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = input,
          onValueChange = { input = it },
          modifier = Modifier.weight(1f),
          placeholder = { Text("Prompt agent to update or code live...", color = Color(0xFF7D7D7D)) },
          maxLines = 3,
          shape = RoundedCornerShape(14.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.White,
            unfocusedBorderColor = Color(0xFF333333),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = Color.White
          )
        )
        Surface(
          onClick = {
            val text = input.trim()
            if (text.isNotEmpty() && !runStatus.isRunning) {
              input = ""
              onSendPrompt(text)
            }
          },
          shape = RoundedCornerShape(14.dp),
          color = if (input.isNotBlank() && !runStatus.isRunning) Color.White else Color(0xFF282828)
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = "Send prompt",
            tint = if (input.isNotBlank() && !runStatus.isRunning) Color(0xFF0E0E0E) else Color(0xFF707070),
            modifier = Modifier.padding(13.dp).size(20.dp)
          )
        }
      }
    }
  }
}
