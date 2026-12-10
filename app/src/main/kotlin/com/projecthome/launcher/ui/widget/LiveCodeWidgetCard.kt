package com.projecthome.launcher.ui.widget

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.webkit.JavascriptInterface
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.projecthome.launcher.domain.ProgressCalculator
import com.projecthome.launcher.domain.model.CustomWidget
import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.ui.theme.ResolvedMonoTheme
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class ProjectHomeJsBridge(
  private val projectJsonProvider: () -> String,
  private val widgetStateProvider: () -> String,
  private val onSaveWidgetState: (String) -> Unit,
  private val onToggleTask: (Long) -> Unit,
  private val onResolveRoadblock: (Long) -> Unit,
  private val onAddTask: (String) -> Unit,
  private val onStartSprint: (Int) -> Unit
) {
  @JavascriptInterface
  fun getProjectJson(): String = projectJsonProvider()

  @JavascriptInterface
  fun getWidgetState(): String = widgetStateProvider()

  @JavascriptInterface
  fun saveWidgetState(json: String) {
    onSaveWidgetState(json)
  }

  @JavascriptInterface
  fun toggleTaskStatus(taskId: Long) {
    onToggleTask(taskId)
  }

  @JavascriptInterface
  fun resolveRoadblock(roadblockId: Long) {
    onResolveRoadblock(roadblockId)
  }

  @JavascriptInterface
  fun addTask(title: String) {
    if (title.isNotBlank()) onAddTask(title.trim())
  }

  @JavascriptInterface
  fun startSprintTimer(minutes: Int) {
    onStartSprint(minutes.coerceIn(1, 90))
  }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LiveCodeWidgetCard(
  widget: CustomWidget,
  project: Project,
  theme: ResolvedMonoTheme,
  onEditWithAgent: (CustomWidget) -> Unit,
  onInspectCode: (CustomWidget) -> Unit,
  onRollback: (CustomWidget) -> Unit,
  onDelete: (CustomWidget) -> Unit,
  onSaveWidgetState: (Long, String) -> Unit,
  onToggleTask: (Long) -> Unit,
  onResolveRoadblock: (Long) -> Unit,
  onAddTask: (String) -> Unit,
  onStartSprint: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val latestProjectJson by rememberUpdatedState(buildProjectSnapshotJson(project))
  val latestWidgetState by rememberUpdatedState(widget.widgetStateJson)
  val latestCssVars by rememberUpdatedState(theme.toCssVariables())
  var webViewRef by remember { mutableStateOf<WebView?>(null) }
  var loadedVersionKey by remember { mutableStateOf("") }

  val bridge = remember(widget.id) {
    ProjectHomeJsBridge(
      projectJsonProvider = { latestProjectJson },
      widgetStateProvider = { latestWidgetState },
      onSaveWidgetState = { onSaveWidgetState(widget.id, it) },
      onToggleTask = onToggleTask,
      onResolveRoadblock = onResolveRoadblock,
      onAddTask = onAddTask,
      onStartSprint = onStartSprint
    )
  }

  // Live theme + data sync into running widget without full page flash
  LaunchedEffect(latestProjectJson, latestCssVars) {
    val wv = webViewRef ?: return@LaunchedEffect
    val cssEscaped = latestCssVars.replace("'", "\\'")
    wv.evaluateJavascript(
      "(function(){ document.documentElement.setAttribute('style', '$cssEscaped'); window.dispatchEvent(new Event('projecthome:update')); })();",
      null
    )
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = theme.surface.copy(alpha = 0.90f),
    border = BorderStroke(1.dp, theme.borderStrong.copy(alpha = 0.7f))
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = widget.title,
              style = MaterialTheme.typography.titleMedium,
              color = theme.inkPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = theme.accentSoft,
              border = BorderStroke(1.dp, theme.border)
            ) {
              Text(
                text = "LIVE v${widget.version}",
                style = MaterialTheme.typography.labelSmall,
                color = theme.inkPrimary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
              )
            }
          }
          if (widget.description.isNotBlank()) {
            Text(
              text = widget.description,
              style = MaterialTheme.typography.bodySmall,
              color = theme.inkMuted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClick = { onEditWithAgent(widget) }, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = "Edit with Agent", tint = theme.accent, modifier = Modifier.size(18.dp))
          }
          IconButton(onClick = { onInspectCode(widget) }, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.Code, contentDescription = "Inspect Code", tint = theme.inkMuted, modifier = Modifier.size(18.dp))
          }
          if (widget.previousHtmlCode != null) {
            IconButton(onClick = { onRollback(widget) }, modifier = Modifier.size(34.dp)) {
              Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Rollback Code", tint = theme.inkMuted, modifier = Modifier.size(18.dp))
            }
          }
          IconButton(onClick = { onDelete(widget) }, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Widget", tint = theme.inkMuted, modifier = Modifier.size(18.dp))
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      val versionKey = "${widget.id}_${widget.version}_${widget.htmlCode.hashCode()}"
      AndroidView(
        modifier = Modifier
          .fillMaxWidth()
          .height(widget.heightDp.coerceIn(110, 460).dp),
        factory = { ctx ->
          runCatching {
            WebView(ctx).apply {
              setBackgroundColor(AndroidColor.TRANSPARENT)
              isVerticalScrollBarEnabled = false
              isHorizontalScrollBarEnabled = false
              settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_NO_CACHE
              }
              addJavascriptInterface(bridge, "ProjectHome")
              webViewRef = this
            }
          }.getOrElse {
            android.widget.TextView(ctx).apply {
              text = "WebView unavailable on this device."
              setTextColor(AndroidColor.LTGRAY)
            }
          }
        },
        update = { view ->
          val wv = view as? WebView ?: return@AndroidView
          webViewRef = wv
          if (loadedVersionKey != versionKey) {
            loadedVersionKey = versionKey
            val shell = wrapWidgetHtml(widget.htmlCode, theme.toCssVariables())
            wv.loadDataWithBaseURL("https://projecthome.local/", shell, "text/html", "UTF-8", null)
          }
        }
      )
    }
  }
}

private fun wrapWidgetHtml(snippet: String, cssVars: String): String = """
  <!DOCTYPE html>
  <html style="$cssVars">
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no" />
    <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data:;" />
    <style>
      html, body {
        margin: 0;
        padding: 0;
        background: transparent;
        color: var(--ph-ink);
        overflow-x: hidden;
        -webkit-tap-highlight-color: transparent;
      }
      * { box-sizing: border-box; }
    </style>
  </head>
  <body>
    $snippet
  </body>
  </html>
""".trimIndent()

private fun buildProjectSnapshotJson(project: Project): String {
  val summary = ProgressCalculator.summarizeProject(project)
  return buildJsonObject {
    put("id", project.id)
    put("name", project.name)
    put("tagline", project.tagline)
    put("progress", summary.progress)
    put("stage", summary.stage.label)
    put("activeRoadblocks", summary.activeRoadblockCount)
    put(
      "phases",
      buildJsonArray {
        summary.phaseProgress.forEach { pp ->
          add(
            buildJsonObject {
              put("id", pp.phase.id)
              put("name", pp.phase.name)
              put("status", pp.phase.status.name)
              put("progress", pp.progress)
              put("doneTasks", pp.doneTasks)
              put("totalTasks", pp.totalTasks)
            }
          )
        }
      }
    )
    put(
      "tasks",
      buildJsonArray {
        project.tasks.forEach { t ->
          add(
            buildJsonObject {
              put("id", t.id)
              put("title", t.title)
              put("status", t.status.name)
              put("isNextAction", t.isNextAction)
            }
          )
        }
      }
    )
    put(
      "roadblocks",
      buildJsonArray {
        project.activeRoadblocks.forEach { r ->
          add(
            buildJsonObject {
              put("id", r.id)
              put("title", r.title)
              put("severity", r.severity.name)
              put("unblockNote", r.unblockNote)
            }
          )
        }
      }
    )
  }.toString()
}
