package com.example.ui.navigation

sealed class Screen(val route: String) {
  data object Home : Screen("home")
  data object NewProject : Screen("new_project")
  data object MediaPicker : Screen("media_picker/{projectId}") {
    fun createRoute(projectId: Long): String = "media_picker/$projectId"
  }
  data object Editor : Screen("editor/{projectId}?panel={panel}") {
    fun createRoute(projectId: Long, initialPanel: String = "NONE"): String =
      "editor/$projectId?panel=$initialPanel"
  }
  data object Marketplace : Screen("marketplace/{projectId}") {
    fun createRoute(projectId: Long = 0L): String = "marketplace/$projectId"
  }
  data object Settings : Screen("settings")
}
