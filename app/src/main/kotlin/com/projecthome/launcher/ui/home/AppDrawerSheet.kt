package com.projecthome.launcher.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projecthome.launcher.data.apps.LaunchableApp

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AppDrawerSheet(
  apps: List<LaunchableApp>,
  pinnedPackages: Set<String>,
  frictionPackages: Set<String>,
  monochromeIcons: Boolean,
  autoFocusSearch: Boolean,
  onLaunchApp: (LaunchableApp) -> Unit,
  onTogglePin: (LaunchableApp) -> Unit,
  onToggleFriction: (String) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var query by remember { mutableStateOf("") }
  val focusRequester = remember { FocusRequester() }
  val monoFilter = remember {
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
  }

  val filtered = remember(apps, query) {
    val q = query.trim().lowercase()
    if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) }
  }

  LaunchedEffect(autoFocusSearch) {
    if (autoFocusSearch) {
      runCatching { focusRequester.requestFocus() }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = Color(0xFF101010),
    contentColor = Color(0xFFF2F2F2),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.88f)
        .padding(horizontal = 18.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text("ALL APPS", style = MaterialTheme.typography.labelSmall, color = Color(0xFF9E9E9E))
        Text("Long-press to pin or add 5s friction", style = MaterialTheme.typography.labelSmall, color = Color(0xFF787878))
      }

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(focusRequester),
        placeholder = { Text("Type to launch...", color = Color(0xFF888888)) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFFB5B5B5)) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }) {
              Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color(0xFFB5B5B5))
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = Color.White,
          unfocusedBorderColor = Color(0xFF333333),
          focusedTextColor = Color.White,
          unfocusedTextColor = Color.White,
          cursorColor = Color.White
        )
      )

      Spacer(modifier = Modifier.height(12.dp))

      LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        items(filtered, key = { it.packageName }) { app ->
          val isPinned = pinnedPackages.contains(app.packageName)
          val isFriction = frictionPackages.contains(app.packageName)
          var showMenu by remember { mutableStateOf(false) }

          Box(contentAlignment = Alignment.Center) {
            Column(
              modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .combinedClickable(
                  onClick = {
                    onDismiss()
                    onLaunchApp(app)
                  },
                  onLongClick = { showMenu = true }
                )
                .padding(vertical = 8.dp, horizontal = 4.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(contentAlignment = Alignment.TopEnd) {
                if (app.icon != null) {
                  Image(
                    bitmap = app.icon,
                    contentDescription = app.label,
                    colorFilter = if (monochromeIcons) monoFilter else null,
                    modifier = Modifier
                      .size(48.dp)
                      .clip(RoundedCornerShape(14.dp))
                  )
                } else {
                  Box(
                    modifier = Modifier
                      .size(48.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .background(Color(0xFF222222)),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(app.label.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                  }
                }
                if (isFriction || isPinned) {
                  Surface(
                    shape = CircleShape,
                    color = Color(0xFF141414),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.8f)),
                    modifier = Modifier.size(16.dp)
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = if (isFriction) Icons.Default.HourglassBottom else Icons.Default.PushPin,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                      )
                    }
                  }
                }
              }
              Spacer(modifier = Modifier.height(6.dp))
              Text(
                text = app.label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFE5E5E5),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
              )
            }

            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
              DropdownMenuItem(
                text = { Text(if (isPinned) "Unpin from Home" else "Pin to Home") },
                leadingIcon = { Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(16.dp)) },
                onClick = {
                  showMenu = false
                  onTogglePin(app)
                }
              )
              DropdownMenuItem(
                text = { Text(if (isFriction) "Remove 5s Friction Pause" else "Add 5s Friction Pause") },
                leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(16.dp)) },
                onClick = {
                  showMenu = false
                  onToggleFriction(app.packageName)
                }
              )
              DropdownMenuItem(
                text = { Text("App Info") },
                onClick = {
                  showMenu = false
                  onOpenAppInfo(app.packageName)
                }
              )
            }
          }
        }
      }
    }
  }
}
