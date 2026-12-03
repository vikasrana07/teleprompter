package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.PrompterScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.TeleprompterViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TeleprompterViewModel = viewModel()
            val isLowLightMode by viewModel.isLowLightMode.collectAsState()
            MyApplicationTheme(useLowLightMode = isLowLightMode) {
                TeleprompterApp(viewModel)
            }
        }
    }
}

sealed class Screen(val route: String) {
    object Dashboard : Screen("dashboard")
    object Editor : Screen("editor")
    object Prompter : Screen("prompter")
}

@Composable
fun TeleprompterApp(viewModel: TeleprompterViewModel = viewModel()) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Screen.Dashboard.route,
        modifier = Modifier.fillMaxSize()
    ) {
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                viewModel = viewModel,
                onNavigateToEditor = {
                    navController.navigate(Screen.Editor.route)
                },
                onNavigateToPrompter = {
                    navController.navigate(Screen.Prompter.route)
                }
            )
        }
        
        composable(Screen.Editor.route) {
            EditorScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.navigateUp()
                }
            )
        }
        
        composable(Screen.Prompter.route) {
            PrompterScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.navigateUp()
                }
            )
        }
    }
}
