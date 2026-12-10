package com.projecthome.launcher.ui.agent

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.projecthome.launcher.domain.model.CustomWidget

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeInspectorSheet(
  widget: CustomWidget,
  onSaveAndHotReload: (title: String, htmlCode: String, heightDp: Int) -> Unit,
  onRollback: () -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var title by remember(widget.id, widget.version) { mutableStateOf(widget.title) }
  var code by remember(widget.id, widget.version) { mutableStateOf(widget.htmlCode) }
  var heightDp by remember(widget.id, widget.version) { mutableFloatStateOf(widget.heightDp.toFloat()) }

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
        .fillMaxHeight(0.88f)
        .imePadding()
        .padding(horizontal = 18.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text("LIVE CODE INSPECTOR · v${widget.version}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9A9A9A))
          Text("Edit HTML/CSS/JS & Hot-Reload", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        if (widget.previousHtmlCode != null) {
          OutlinedButton(
            onClick = {
              onRollback()
              onDismiss()
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, Color(0xFF4A4A4A)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
          ) {
            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.size(4.dp))
            Text("Rollback", style = MaterialTheme.typography.labelSmall)
          }
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Widget Title") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = Color.White,
          unfocusedBorderColor = Color(0xFF333333),
          focusedTextColor = Color.White,
          unfocusedTextColor = Color.White
        )
      )

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Height: ${heightDp.toInt()}dp", style = MaterialTheme.typography.labelSmall, color = Color(0xFFB0B0B0))
        Slider(
          value = heightDp,
          onValueChange = { heightDp = it },
          valueRange = 120f..440f,
          modifier = Modifier.weight(1f),
          colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White)
        )
      }

      OutlinedTextField(
        value = code,
        onValueChange = { code = it },
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Color(0xFFEAEAEA), lineHeight = 17.sp),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = Color.White,
          unfocusedBorderColor = Color(0xFF333333),
          cursorColor = Color.White
        )
      )

      Button(
        onClick = {
          onSaveAndHotReload(title.ifBlank { widget.title }, code, heightDp.toInt())
          onDismiss()
        },
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 18.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
      ) {
        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.size(6.dp))
        Text("Save & Hot-Reload Live", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}
