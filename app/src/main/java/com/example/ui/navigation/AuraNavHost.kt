package com.example.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.editor.EditorScreen
import com.example.ui.editor.EditorViewModel
import com.example.ui.home.HomeScreen
import com.example.ui.home.HomeViewModel
import com.example.ui.marketplace.MarketplaceScreen
import com.example.ui.newproject.NewProjectScreen
import com.example.ui.picker.MediaPickerScreen
import com.example.ui.settings.SettingsScreen

@Composable
fun AuraNavHost() {
  val navController = rememberNavController()

  NavHost(
    navController = navController,
    startDestination = Screen.Home.route,
    enterTransition = {
      fadeIn(animationSpec = tween(210)) + slideInHorizontally(animationSpec = tween(240)) { it / 16 }
    },
    exitTransition = {
      fadeOut(animationSpec = tween(160))
    },
    popEnterTransition = {
      fadeIn(animationSpec = tween(200))
    },
    popExitTransition = {
      fadeOut(animationSpec = tween(180)) + slideOutHorizontally(animationSpec = tween(220)) { it / 16 }
    }
  ) {
    composable(Screen.Home.route) {
      val homeViewModel: HomeViewModel = viewModel()
      HomeScreen(
        viewModel = homeViewModel,
        onNavigateToNewProject = { navController.navigate(Screen.NewProject.route) },
        onNavigateToEditor = { projectId, panel ->
          navController.navigate(Screen.Editor.createRoute(projectId, panel))
        },
        onNavigateToMarketplace = { navController.navigate(Screen.Marketplace.createRoute(0L)) },
        onNavigateToSettings = { navController.navigate(Screen.Settings.route) }
      )
    }

    composable(Screen.NewProject.route) {
      NewProjectScreen(
        onNavigateBack = { navController.popBackStack() },
        onProjectCreated = { newId ->
          navController.navigate(Screen.Editor.createRoute(newId)) {
            popUpTo(Screen.Home.route)
          }
        }
      )
    }

    composable(
      route = Screen.MediaPicker.route,
      arguments = listOf(navArgument("projectId") { type = NavType.LongType })
    ) { backStackEntry ->
      val projectId = backStackEntry.arguments?.getLong("projectId") ?: 0L
      MediaPickerScreen(
        projectId = projectId,
        onNavigateBack = { navController.popBackStack() },
        onNavigateToMarketplace = {
          navController.navigate(Screen.Marketplace.createRoute(projectId))
        },
        onMediaAdded = { navController.popBackStack() }
      )
    }

    composable(
      route = Screen.Marketplace.route,
      arguments = listOf(navArgument("projectId") { type = NavType.LongType })
    ) { backStackEntry ->
      val projectId = backStackEntry.arguments?.getLong("projectId") ?: 0L
      MarketplaceScreen(
        projectId = projectId,
        onNavigateBack = { navController.popBackStack() },
        onOpenProjectInEditor = { targetId, panel ->
          navController.navigate(Screen.Editor.createRoute(targetId, panel)) {
            popUpTo(Screen.Home.route)
          }
        }
      )
    }

    composable(
      route = Screen.Editor.route,
      arguments = listOf(
        navArgument("projectId") { type = NavType.LongType },
        navArgument("panel") {
          type = NavType.StringType
          defaultValue = "NONE"
        }
      )
    ) { backStackEntry ->
      val projectId = backStackEntry.arguments?.getLong("projectId") ?: 0L
      val initialPanel = backStackEntry.arguments?.getString("panel") ?: "NONE"
      val editorViewModel: EditorViewModel = viewModel()
      EditorScreen(
        projectId = projectId,
        initialPanelKey = initialPanel,
        viewModel = editorViewModel,
        onNavigateBack = { navController.popBackStack() },
        onNavigateToMediaPicker = { pid ->
          navController.navigate(Screen.MediaPicker.createRoute(pid))
        },
        onNavigateToMarketplace = { pid ->
          navController.navigate(Screen.Marketplace.createRoute(pid))
        }
      )
    }

    composable(Screen.Settings.route) {
      SettingsScreen(
        onNavigateBack = { navController.popBackStack() }
      )
    }
  }
}
