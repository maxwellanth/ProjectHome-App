package com.projecthome.launcher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.projecthome.launcher.data.apps.LaunchableApp
import kotlinx.coroutines.delay

/**
 * Calm monochromatic 5-second ADHD Distraction Friction Gate shown before opening user-flagged apps.
 */
@Composable
fun FrictionGateOverlay(
  app: LaunchableApp,
  nextActionProjectName: String?,
  nextActionTitle: String?,
  onJumpToNextAction: () -> Unit,
  onStartFiveMinSprint: () -> Unit,
  onProceedToApp: () -> Unit,
  onDismiss: () -> Unit
) {
  var secondsLeft by remember(app.packageName) { mutableIntStateOf(5) }
  LaunchedEffect(app.packageName) {
    while (secondsLeft > 0) {
      delay(1_000L)
      secondsLeft--
    }
  }

  val ringProgress by animateFloatAsState(
    targetValue = (5 - secondsLeft) / 5f,
    animationSpec = tween(durationMillis = 850),
    label = "frictionRing"
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xF50A0A0A))
      .padding(28.dp),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
          progress = { ringProgress },
          modifier = Modifier.size(84.dp),
          color = Color.White,
          trackColor = Color(0xFF282828),
          strokeWidth = 3.dp
        )
        if (secondsLeft > 0) {
          Text(
            text = "${secondsLeft}s",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            fontWeight = FontWeight.Light
          )
        } else {
          Icon(Icons.Default.HourglassBottom, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
        }
      }

      Text(
        text = "PAUSE BEFORE ${app.label.uppercase()}",
        style = MaterialTheme.typography.labelSmall,
        color = Color(0xFF9A9A9A)
      )

      Text(
        text = "Is this what you picked up your phone for?",
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White,
        textAlign = TextAlign.Center
      )

      if (nextActionTitle != null) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = Color(0xFF171717),
          border = BorderStroke(1.dp, Color(0xFF3A3A3A))
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "NEXT ACTION · ${nextActionProjectName.orEmpty().uppercase()}",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFFA0A0A0)
            )
            Text(
              text = nextActionTitle,
              style = MaterialTheme.typography.titleMedium,
              color = Color.White
            )
          }
        }

        Button(
          onClick = onStartFiveMinSprint,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0E0E0E))
        ) {
          Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.size(8.dp))
          Text("Do 5-Min Sprint Instead", fontWeight = FontWeight.SemiBold)
        }

        OutlinedButton(
          onClick = onJumpToNextAction,
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, Color(0xFF4A4A4A)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
          Text("Open Project Dashboard")
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      OutlinedButton(
        onClick = onProceedToApp,
        enabled = secondsLeft == 0,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (secondsLeft == 0) Color(0xFF666666) else Color(0xFF262626)),
        colors = ButtonDefaults.outlinedButtonColors(
          contentColor = Color(0xFFD0D0D0),
          disabledContentColor = Color(0xFF555555)
        )
      ) {
        Text(if (secondsLeft == 0) "Open ${app.label} Anyway" else "Wait ${secondsLeft}s to open ${app.label}")
      }

      TextButton(onClick = onDismiss) {
        Text("Never mind — stay on Home", color = Color(0xFF8C8C8C))
      }
    }
  }
}
