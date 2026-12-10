package com.projecthome.launcher

import com.projecthome.launcher.data.apps.LaunchableApp
import com.projecthome.launcher.domain.model.ProjectThemeConfig
import com.projecthome.launcher.ui.ProjectHomeController
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProjectHomeViewModelTest {

  @Test
  fun managesSprintTimerFrictionAppsAndMonochromeSettings() = runTest {
    val dispatcher = StandardTestDispatcher(testScheduler)
    val repo = FakeProjectRepository()
    val settings = FakeSettingsStore()
    val apps = MutableStateFlow(
      listOf(
        LaunchableApp("Messages", "com.example.msg", ".Main", null),
        LaunchableApp("Social", "com.example.social", ".Main", null)
      )
    )

    val controller = ProjectHomeController(
      repository = repo,
      settingsStore = settings,
      installedAppsFlow = apps,
      dispatcher = dispatcher
    )
    advanceUntilIdle()

    // Sample project seeded & default apps pinned
    assertEquals(1, controller.uiState.value.projects.size)
    assertEquals(2, controller.uiState.value.pinnedApps.size)
    assertTrue(controller.uiState.value.settings.monochromeAppIcons)

    // Toggle ADHD Friction App flag
    controller.toggleFrictionApp("com.example.social")
    advanceUntilIdle()
    assertTrue(controller.uiState.value.frictionPackages.contains("com.example.social"))

    // Toggle monochrome icon mode
    controller.setMonochromeAppIcons(false)
    advanceUntilIdle()
    assertFalse(controller.uiState.value.settings.monochromeAppIcons)

    // Start & advance micro-sprint timer
    val projectId = controller.uiState.value.projects.first().id
    controller.startSprint(projectId, "Sample A", "Ship v1", minutes = 1)
    runCurrent()
    assertNotNull(controller.uiState.value.sprintTimer)
    assertEquals(60, controller.uiState.value.sprintTimer!!.remainingSeconds)

    advanceTimeBy(5_000L)
    runCurrent()
    assertEquals(55, controller.uiState.value.sprintTimer!!.remainingSeconds)

    controller.stopSprint()
    runCurrent()
    assertNull(controller.uiState.value.sprintTimer)

    // Create custom project & clear samples
    controller.createProject("Real Build", "Mine", ProjectThemeConfig(), listOf("Plan", "Ship"))
    advanceUntilIdle()
    controller.clearSampleProjects()
    advanceUntilIdle()
    assertEquals(1, controller.uiState.value.projects.size)
    assertEquals("Real Build", controller.uiState.value.projects.first().name)

    controller.dispose()
  }
}
