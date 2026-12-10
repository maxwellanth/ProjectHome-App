package com.projecthome.launcher.agent

import com.projecthome.launcher.domain.model.Project
import com.projecthome.launcher.domain.model.SurfacePolarity
import com.projecthome.launcher.domain.model.ThemeMotif
import com.projecthome.launcher.ui.theme.MonochromeThemeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class LlmToolCall(
  val id: String,
  val name: String,
  val arguments: JsonObject
)

data class LlmTurnResponse(
  val text: String,
  val toolCalls: List<LlmToolCall> = emptyList()
)

sealed class LlmConversationMessage {
  data class User(val text: String) : LlmConversationMessage()
  data class Assistant(val text: String, val toolCalls: List<LlmToolCall> = emptyList()) : LlmConversationMessage()
  data class ToolResult(val callId: String, val toolName: String, val resultJson: String) : LlmConversationMessage()
}

interface AgentLlmClient {
  suspend fun complete(
    systemPrompt: String,
    messages: List<LlmConversationMessage>,
    activeProject: Project?
  ): LlmTurnResponse
}

/**
 * Direct Google Gemini REST API client with native multi-turn function calling.
 */
class GeminiLlmClient(
  private val apiKey: String,
  private val modelName: String
) : AgentLlmClient {

  private val json = Json { ignoreUnknownKeys = true }

  override suspend fun complete(
    systemPrompt: String,
    messages: List<LlmConversationMessage>,
    activeProject: Project?
  ): LlmTurnResponse = withContext(Dispatchers.IO) {
    val cleanModel = modelName.trim().ifBlank { "gemini-2.5-flash" }
    val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent?key=$apiKey"

    val body = buildJsonObject {
      put(
        "system_instruction",
        buildJsonObject {
          put("parts", buildJsonArray { add(buildJsonObject { put("text", systemPrompt) }) })
        }
      )
      put(
        "contents",
        buildJsonArray {
          messages.forEach { msg ->
            when (msg) {
              is LlmConversationMessage.User -> add(
                buildJsonObject {
                  put("role", "user")
                  put("parts", buildJsonArray { add(buildJsonObject { put("text", msg.text) }) })
                }
              )
              is LlmConversationMessage.Assistant -> add(
                buildJsonObject {
                  put("role", "model")
                  put(
                    "parts",
                    buildJsonArray {
                      if (msg.text.isNotBlank()) add(buildJsonObject { put("text", msg.text) })
                      msg.toolCalls.forEach { call ->
                        add(
                          buildJsonObject {
                            put(
                              "functionCall",
                              buildJsonObject {
                                put("name", call.name)
                                put("args", call.arguments)
                              }
                            )
                          }
                        )
                      }
                    }
                  )
                }
              )
              is LlmConversationMessage.ToolResult -> add(
                buildJsonObject {
                  put("role", "user")
                  put(
                    "parts",
                    buildJsonArray {
                      add(
                        buildJsonObject {
                          put(
                            "functionResponse",
                            buildJsonObject {
                              put("name", msg.toolName)
                              put(
                                "response",
                                buildJsonObject { put("result", msg.resultJson) }
                              )
                            }
                          )
                        }
                      )
                    }
                  )
                }
              )
            }
          }
        }
      )
      put(
        "tools",
        buildJsonArray {
          add(buildJsonObject { put("functionDeclarations", AgentToolDefinitions.toGeminiFunctionDeclarations()) })
        }
      )
    }

    val rawResponse = postJson(endpoint, body.toString(), headers = emptyMap())
    val root = json.parseToJsonElement(rawResponse).jsonObject
    val parts = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
      ?.get("content")?.jsonObject
      ?.get("parts")?.jsonArray
      ?: JsonArray(emptyList())

    val textBuilder = StringBuilder()
    val calls = mutableListOf<LlmToolCall>()
    parts.forEachIndexed { idx, el ->
      val obj = el.jsonObject
      obj["text"]?.let { partText ->
        val str = (partText as? JsonPrimitive)?.contentOrNull.orEmpty()
        if (str.isNotBlank()) {
          if (textBuilder.isNotEmpty()) textBuilder.append("\n")
          textBuilder.append(str)
        }
      }
      obj["functionCall"]?.jsonObject?.let { fc ->
        val name = (fc["name"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val args = fc["args"]?.jsonObject ?: JsonObject(emptyMap())
        if (name.isNotBlank()) {
          calls += LlmToolCall(id = "gemini_${idx}_$name", name = name, arguments = args)
        }
      }
    }

    LlmTurnResponse(text = textBuilder.toString().trim(), toolCalls = calls)
  }
}

/**
 * OpenAI-compatible Chat Completions client (works with OpenAI, OpenRouter, Ollama, or custom relays).
 */
class OpenAiCompatibleLlmClient(
  private val baseUrl: String,
  private val apiKey: String,
  private val modelName: String
) : AgentLlmClient {

  private val json = Json { ignoreUnknownKeys = true }

  override suspend fun complete(
    systemPrompt: String,
    messages: List<LlmConversationMessage>,
    activeProject: Project?
  ): LlmTurnResponse = withContext(Dispatchers.IO) {
    val cleanBase = baseUrl.trim().trimEnd('/').ifBlank { "https://api.openai.com/v1" }
    val endpoint = "$cleanBase/chat/completions"

    val body = buildJsonObject {
      put("model", modelName.trim().ifBlank { "gpt-4o-mini" })
      put("tools", AgentToolDefinitions.toOpenAiTools())
      put(
        "messages",
        buildJsonArray {
          add(
            buildJsonObject {
              put("role", "system")
              put("content", systemPrompt)
            }
          )
          messages.forEach { msg ->
            when (msg) {
              is LlmConversationMessage.User -> add(
                buildJsonObject {
                  put("role", "user")
                  put("content", msg.text)
                }
              )
              is LlmConversationMessage.Assistant -> add(
                buildJsonObject {
                  put("role", "assistant")
                  put("content", msg.text)
                  if (msg.toolCalls.isNotEmpty()) {
                    put(
                      "tool_calls",
                      buildJsonArray {
                        msg.toolCalls.forEach { tc ->
                          add(
                            buildJsonObject {
                              put("id", tc.id)
                              put("type", "function")
                              put(
                                "function",
                                buildJsonObject {
                                  put("name", tc.name)
                                  put("arguments", tc.arguments.toString())
                                }
                              )
                            }
                          )
                        }
                      }
                    )
                  }
                }
              )
              is LlmConversationMessage.ToolResult -> add(
                buildJsonObject {
                  put("role", "tool")
                  put("tool_call_id", msg.callId)
                  put("content", msg.resultJson)
                }
              )
            }
          }
        }
      )
    }

    val headers = if (apiKey.isNotBlank()) mapOf("Authorization" to "Bearer $apiKey") else emptyMap()
    val rawResponse = postJson(endpoint, body.toString(), headers = headers)
    val root = json.parseToJsonElement(rawResponse).jsonObject
    val msgObj = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
      ?.get("message")?.jsonObject
      ?: JsonObject(emptyMap())

    val content = (msgObj["content"] as? JsonPrimitive)?.contentOrNull.orEmpty()
    val calls = msgObj["tool_calls"]?.jsonArray?.mapNotNull { tcEl ->
      val tcObj = tcEl.jsonObject
      val id = (tcObj["id"] as? JsonPrimitive)?.contentOrNull ?: "call"
      val fnObj = tcObj["function"]?.jsonObject ?: return@mapNotNull null
      val name = (fnObj["name"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
      val rawArgs = (fnObj["arguments"] as? JsonPrimitive)?.contentOrNull ?: "{}"
      val parsedArgs = runCatching { json.parseToJsonElement(rawArgs).jsonObject }
        .getOrDefault(JsonObject(emptyMap()))
      LlmToolCall(id = id, name = name, arguments = parsedArgs)
    }.orEmpty()

    LlmTurnResponse(text = content.trim(), toolCalls = calls)
  }
}

/**
 * Zero-key offline fallback agent so ProjectHome's live tool calling, ADHD task slicing,
 * monochromatic theming, and hot-reloading code widgets work out of the box immediately.
 */
class LocalFallbackAgent : AgentLlmClient {

  override suspend fun complete(
    systemPrompt: String,
    messages: List<LlmConversationMessage>,
    activeProject: Project?
  ): LlmTurnResponse {
    // If the previous message is already a ToolResult, summarize and conclude cleanly
    val lastMsg = messages.lastOrNull()
    if (lastMsg is LlmConversationMessage.ToolResult) {
      return LlmTurnResponse(
        text = "Done—applied live to your dashboard. Tap any action chip below to inspect code or undo, or connect a Gemini / OpenAI API key in Settings for full freeform AI coding."
      )
    }

    val prompt = messages.filterIsInstance<LlmConversationMessage.User>().lastOrNull()?.text?.trim().orEmpty()
    val lower = prompt.lowercase()
    val pid = activeProject?.id

    // 1. Delete project (confirmation-gated)
    if (lower.contains("delete project") && pid != null) {
      return LlmTurnResponse(
        text = "",
        toolCalls = listOf(
          LlmToolCall("local_del", "request_delete_project", buildJsonObject { put("project_id", pid) })
        )
      )
    }

    // 2. Create project
    if (lower.startsWith("create project") || lower.startsWith("new project")) {
      val name = prompt.substringAfter(":", prompt.replace(Regex("(?i)^(create|new)\\s+project\\s*"), ""))
        .trim().ifBlank { "New Focus Project" }
      return LlmTurnResponse(
        text = "",
        toolCalls = listOf(
          LlmToolCall(
            "local_create_proj",
            "create_project",
            buildJsonObject {
              put("name", name)
              put("tagline", "Created live via ProjectHome Agent")
              put("motif", "BLUEPRINT")
              put("accent_hue", 215f)
              put("accent_chroma", 0.65f)
            }
          )
        )
      )
    }

    // 3. Slice task into 2-minute ADHD micro-steps
    if ((lower.contains("slice") || lower.contains("micro") || lower.contains("2-min") || lower.contains("break down")) && pid != null) {
      val subject = prompt.substringAfter(":", activeProject.tasks.firstOrNull { it.status.name != "DONE" }?.title ?: "current task")
        .trim().take(48)
      val phaseId = activeProject.phases.firstOrNull { it.status.name == "IN_PROGRESS" }?.id ?: activeProject.phases.firstOrNull()?.id
      return LlmTurnResponse(
        text = "",
        toolCalls = listOf(
          LlmToolCall(
            "local_slice",
            "slice_task_into_micro_steps",
            buildJsonObject {
              put("project_id", pid)
              if (phaseId != null) put("phase_id", phaseId)
              put("step_1", "Open workspace & write 1-line goal for: $subject")
              put("step_2", "Complete the smallest 2-min piece of: $subject")
              put("step_3", "Check off result & log next blocker/step")
            }
          )
        )
      )
    }

    // 4. Add roadblock / blocker
    if ((lower.contains("add blocker") || lower.contains("add roadblock") || lower.startsWith("blocker")) && pid != null) {
      val title = prompt.substringAfter(":", prompt.replace(Regex("(?i)^(add\\s+)?(road)?blocker\\s*"), ""))
        .trim().ifBlank { "Blocked item — needs follow-up" }
      return LlmTurnResponse(
        text = "",
        toolCalls = listOf(
          LlmToolCall(
            "local_blocker",
            "add_roadblock",
            buildJsonObject {
              put("project_id", pid)
              put("title", title)
              put("severity", "HIGH")
              put("unblock_note", "Define the smallest 2-min move to unblock")
            }
          )
        )
      )
    }

    // 5. Resolve roadblock
    if ((lower.contains("resolve") || lower.contains("unblock") || lower.contains("clear blocker")) && pid != null) {
      val activeBlocker = activeProject.activeRoadblocks.firstOrNull()
      if (activeBlocker != null) {
        if (lower.contains("brainstorm") || lower.contains("help") || lower.contains("option")) {
          return LlmTurnResponse(
            text = "To unjam \"${activeBlocker.title}\", try a 2-minute move right now:\n1. Isolate the smallest unknown and write a 1-sentence question.\n2. Create a temporary stub/workaround so the rest of the phase keeps moving.\n3. Timebox research to 10 minutes—then tap Resolve or add a micro-step."
          )
        }
        return LlmTurnResponse(
          text = "",
          toolCalls = listOf(
            LlmToolCall(
              "local_resolve",
              "resolve_roadblock",
              buildJsonObject { put("roadblock_id", activeBlocker.id) }
            )
          )
        )
      }
    }

    // 6. Add phase
    if ((lower.startsWith("add phase") || lower.startsWith("new phase")) && pid != null) {
      val name = prompt.substringAfter(":", prompt.replace(Regex("(?i)^(add|new)\\s+phase\\s*"), ""))
        .trim().ifBlank { "Next Phase" }
      return LlmTurnResponse(
        text = "",
        toolCalls = listOf(
          LlmToolCall("local_phase", "add_phase", buildJsonObject { put("project_id", pid); put("name", name) })
        )
      )
    }

    // 7. Add task
    if ((lower.startsWith("add task") || lower.startsWith("todo") || lower.startsWith("add ")) &&
      !lower.contains("widget") && pid != null
    ) {
      val title = prompt.substringAfter(":", prompt.replace(Regex("(?i)^(add\\s+task|todo|add)\\s*"), ""))
        .trim().ifBlank { "Next focused step" }
      val phaseId = activeProject.phases.firstOrNull { it.status.name == "IN_PROGRESS" }?.id ?: activeProject.phases.firstOrNull()?.id
      return LlmTurnResponse(
        text = "",
        toolCalls = listOf(
          LlmToolCall(
            "local_task",
            "add_task",
            buildJsonObject {
              put("project_id", pid)
              put("title", title)
              if (phaseId != null) put("phase_id", phaseId)
              put("status", "TODO")
            }
          )
        )
      )
    }

    // 8. Theme customization
    if ((lower.contains("theme") || lower.contains("motif") || lower.contains("monochrome") ||
        lower.contains("dark") || lower.contains("light") ||
        ThemeMotif.entries.any { lower.contains(it.name.lowercase().replace("_", " ")) || lower.contains(it.displayName.lowercase()) } ||
        MonochromeThemeEngine.presets.any { lower.contains(it.name.lowercase()) }) && pid != null
    ) {
      val matchedMotif = ThemeMotif.entries.firstOrNull {
        lower.contains(it.displayName.lowercase()) || lower.contains(it.name.lowercase().replace("_", " "))
      }
      val matchedPreset = MonochromeThemeEngine.presets.firstOrNull { lower.contains(it.name.lowercase()) }
      val polarity = when {
        lower.contains("light") -> SurfacePolarity.LIGHT
        lower.contains("dark") -> SurfacePolarity.DARK
        else -> null
      }
      return LlmTurnResponse(
        text = "",
        toolCalls = listOf(
          LlmToolCall(
            "local_theme",
            "update_project_theme",
            buildJsonObject {
              put("project_id", pid)
              if (matchedMotif != null) put("motif", matchedMotif.name)
              if (matchedPreset != null) {
                put("accent_hue", matchedPreset.hue)
                put("accent_chroma", matchedPreset.chroma)
              }
              if (polarity != null) put("surface_polarity", polarity.name)
            }
          )
        )
      )
    }

    // 9. Code & hot-reload a live monochrome widget
    if ((lower.contains("widget") || lower.contains("code") || lower.contains("build") ||
        lower.contains("timer") || lower.contains("chart") || lower.contains("scratchpad")) && pid != null
    ) {
      val (title, desc, html, height) = when {
        lower.contains("timer") || lower.contains("pomodoro") -> Quad(
          "Mono Focus Timer",
          "Interactive 15-min monochrome countdown with session counter",
          LOCAL_TIMER_WIDGET_HTML,
          185
        )
        lower.contains("scratchpad") || lower.contains("note") || lower.contains("dump") -> Quad(
          "Brain-Dump Scratchpad",
          "Instant ADHD thought-park notepad persisted per project",
          LOCAL_SCRATCHPAD_WIDGET_HTML,
          210
        )
        else -> Quad(
          "Live Phase Matrix",
          "Real-time monochrome phase & blocker telemetry card",
          LOCAL_CHART_WIDGET_HTML,
          200
        )
      }
      return LlmTurnResponse(
        text = "",
        toolCalls = listOf(
          LlmToolCall(
            "local_widget",
            "create_custom_widget",
            buildJsonObject {
              put("project_id", pid)
              put("title", title)
              put("description", desc)
              put("html_code", html)
              put("height_dp", height)
            }
          )
        )
      )
    }

    return LlmTurnResponse(
      text = buildString {
        append("Offline Local Agent is active. Try commands like:\n")
        append("• \"Add task: Ship onboarding flow\"\n")
        append("• \"Add blocker: Waiting on icon assets\"\n")
        append("• \"Slice my next task into 2-min steps\"\n")
        append("• \"Set theme to Constellation Sage\"\n")
        append("• \"Build a Pomodoro timer widget\" or \"Build a brain-dump scratchpad widget\"\n\n")
        append("Add a Gemini or OpenAI-compatible API key in Settings anytime for unrestricted AI coding and live widget generation.")
      }
    )
  }

  private data class Quad(val title: String, val desc: String, val html: String, val height: Int)

  companion object {
    private val LOCAL_TIMER_WIDGET_HTML = """
      <style>
        .wrap { display:flex; flex-direction:column; gap:10px; font-family:ui-monospace,monospace; color:var(--ph-ink); }
        .clock { font-size:38px; font-weight:700; letter-spacing:0.04em; text-align:center; }
        .bar { height:6px; background:var(--ph-border); border-radius:4px; overflow:hidden; }
        .fill { height:100%; width:0%; background:var(--ph-accent); transition:width 0.4s linear; }
        .row { display:flex; gap:8px; justify-content:center; }
        button { background:var(--ph-accent); color:var(--ph-on-accent); border:none; border-radius:8px; padding:7px 14px; font-weight:700; font-size:12px; }
        .ghost { background:transparent; color:var(--ph-ink); border:1px solid var(--ph-border); }
      </style>
      <div class="wrap">
        <div class="clock" id="t">15:00</div>
        <div class="bar"><div class="fill" id="f"></div></div>
        <div class="row">
          <button id="go">Start</button>
          <button class="ghost" id="m5">5m</button>
          <button class="ghost" id="m15">15m</button>
          <button class="ghost" id="rst">Reset</button>
        </div>
      </div>
      <script>
        let total = 900, rem = 900, timer = null;
        function draw(){
          const m = String(Math.floor(rem/60)).padStart(2,'0');
          const s = String(rem%60).padStart(2,'0');
          document.getElementById('t').textContent = m + ':' + s;
          document.getElementById('f').style.width = (((total-rem)/total)*100) + '%';
        }
        document.getElementById('go').onclick = () => {
          if(timer){ clearInterval(timer); timer=null; document.getElementById('go').textContent='Resume'; return; }
          document.getElementById('go').textContent='Pause';
          timer = setInterval(()=>{ if(rem>0){ rem--; draw(); } else { clearInterval(timer); timer=null; } }, 1000);
        };
        document.getElementById('m5').onclick = () => { total=300; rem=300; draw(); };
        document.getElementById('m15').onclick = () => { total=900; rem=900; draw(); };
        document.getElementById('rst').onclick = () => { clearInterval(timer); timer=null; rem=total; document.getElementById('go').textContent='Start'; draw(); };
        draw();
      </script>
    """.trimIndent()

    private val LOCAL_SCRATCHPAD_WIDGET_HTML = """
      <style>
        .wrap { display:flex; flex-direction:column; gap:8px; font-family:system-ui,sans-serif; color:var(--ph-ink); }
        textarea { width:100%; height:112px; box-sizing:border-box; background:var(--ph-surface); color:var(--ph-ink); border:1px solid var(--ph-border); border-radius:10px; padding:10px; font-size:13px; resize:none; }
        .row { display:flex; justify-content:space-between; align-items:center; }
        .hint { font-size:11px; color:var(--ph-ink-muted); }
        button { background:var(--ph-accent); color:var(--ph-on-accent); border:none; border-radius:8px; padding:6px 12px; font-size:12px; font-weight:600; }
      </style>
      <div class="wrap">
        <textarea id="pad" placeholder="Park distracting thoughts here so you stay in flow..."></textarea>
        <div class="row">
          <span class="hint" id="status">Saved locally</span>
          <button id="promote">Promote line → Task</button>
        </div>
      </div>
      <script>
        const pad = document.getElementById('pad');
        const st = JSON.parse(window.ProjectHome.getWidgetState() || '{}');
        pad.value = st.text || '';
        pad.oninput = () => {
          window.ProjectHome.saveWidgetState(JSON.stringify({ text: pad.value }));
          document.getElementById('status').textContent = 'Saved ' + pad.value.length + ' chars';
        };
        document.getElementById('promote').onclick = () => {
          const line = (pad.value.split('\n').find(l => l.trim().length > 0) || '').trim();
          if (line) {
            window.ProjectHome.addTask(line);
            pad.value = pad.value.replace(line, '').trim();
            window.ProjectHome.saveWidgetState(JSON.stringify({ text: pad.value }));
            document.getElementById('status').textContent = 'Added task!';
          }
        };
      </script>
    """.trimIndent()

    private val LOCAL_CHART_WIDGET_HTML = """
      <style>
        .wrap { display:flex; flex-direction:column; gap:9px; font-family:system-ui,sans-serif; color:var(--ph-ink); }
        .item { display:flex; flex-direction:column; gap:4px; }
        .head { display:flex; justify-content:space-between; font-size:12px; }
        .muted { color:var(--ph-ink-muted); }
        .track { height:7px; border-radius:4px; background:var(--ph-border); overflow:hidden; }
        .fill { height:100%; background:var(--ph-accent); transition:width 0.35s ease; }
      </style>
      <div class="wrap" id="root"></div>
      <script>
        function render() {
          const data = JSON.parse(window.ProjectHome.getProjectJson());
          const root = document.getElementById('root');
          root.innerHTML = '';
          (data.phases || []).forEach(p => {
            const pct = Math.round(p.progress * 100);
            const el = document.createElement('div');
            el.className = 'item';
            el.innerHTML = '<div class="head"><span>' + p.name + '</span><span class="muted">' + pct + '%</span></div>' +
              '<div class="track"><div class="fill" style="width:' + Math.max(4, pct) + '%"></div></div>';
            root.appendChild(el);
          });
        }
        window.addEventListener('projecthome:update', render);
        render();
      </script>
    """.trimIndent()
  }
}

private fun postJson(endpoint: String, payload: String, headers: Map<String, String>): String {
  val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
    requestMethod = "POST"
    connectTimeout = 20_000
    readTimeout = 45_000
    doOutput = true
    setRequestProperty("Content-Type", "application/json; charset=utf-8")
    headers.forEach { (k, v) -> setRequestProperty(k, v) }
  }
  OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload) }
  val code = conn.responseCode
  val stream = if (code in 200..299) conn.inputStream else conn.errorStream
  val text = stream?.let { BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use(BufferedReader::readText) }.orEmpty()
  conn.disconnect()
  if (code !in 200..299) {
    throw IllegalStateException("LLM HTTP $code: ${text.take(260)}")
  }
  return text
}
