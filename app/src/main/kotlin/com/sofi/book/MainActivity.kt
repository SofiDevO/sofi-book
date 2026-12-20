package com.sofi.book

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sofi.book.core.designsystem.SofiBookTheme
import com.sofi.book.core.domain.ObserveSessionUseCase
import com.sofi.book.core.sync.SyncScheduler
import com.sofi.book.feature.downloads.DOWNLOADS_ROUTE
import com.sofi.book.feature.downloads.DownloadsScreen
import com.sofi.book.feature.library.BOOK_DETAIL_ROUTE
import com.sofi.book.feature.library.LIBRARY_ROUTE
import com.sofi.book.feature.library.libraryGraph
import com.sofi.book.feature.library.navigateToBook
import com.sofi.book.feature.reader.READER_ROUTE
import com.sofi.book.feature.reader.navigateToReader
import com.sofi.book.feature.reader.readerGraph
import com.sofi.book.feature.settings.LoginScreen
import com.sofi.book.feature.settings.SETTINGS_ROUTE
import com.sofi.book.feature.settings.SettingsScreen
import com.sofi.book.feature.stats.STATS_ROUTE
import com.sofi.book.feature.stats.StatsScreen
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel @Inject constructor(
    observeSession: ObserveSessionUseCase,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {

    private val _authenticated = MutableStateFlow<Boolean?>(null)
    val authenticated: StateFlow<Boolean?> = _authenticated.asStateFlow()

    init {
        viewModelScope.launch {
            observeSession().collect { isAuthenticated ->
                _authenticated.value = isAuthenticated
                if (isAuthenticated) syncScheduler.schedulePeriodicWork()
            }
        }
    }
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SofiBookTheme {
                SofiBookApp()
            }
        }
    }
}

@Composable
fun SofiBookApp(viewModel: AppViewModel = hiltViewModel()) {
    val authenticated by viewModel.authenticated.collectAsStateWithLifecycle()

    when (authenticated) {
        null -> Unit
        false -> LoginScreen(onAuthenticated = {})
        true -> SofiBookNavHost()
    }
}

@Composable
private fun SofiBookNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val tabs = remember {
        listOf(
            BottomTab("Biblioteca", LIBRARY_ROUTE, Icons.Rounded.MenuBook),
            BottomTab("Descargas", DOWNLOADS_ROUTE, Icons.Rounded.Download),
            BottomTab("Progreso", STATS_ROUTE, Icons.Rounded.EmojiEvents),
            BottomTab("Ajustes", SETTINGS_ROUTE, Icons.Rounded.Settings),
        )
    }

    val showChrome = currentRoute != READER_ROUTE && currentRoute != BOOK_DETAIL_ROUTE

    Scaffold(
        bottomBar = {
            if (showChrome) {
                NavigationBar {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.startDestinationId) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            NavHost(
                navController = navController,
                startDestination = LIBRARY_ROUTE,
            ) {
                libraryGraph(
                    navController = navController,
                    onRead = { bookId, fileId, format ->
                        navController.navigateToReader(bookId, fileId, format)
                    },
                )
                readerGraph(onBack = { navController.popBackStack() })
                composable(DOWNLOADS_ROUTE) {
                    DownloadsScreen(onOpenBook = navController::navigateToBook)
                }
                composable(STATS_ROUTE) { StatsScreen() }
                composable(SETTINGS_ROUTE) {
                    SettingsScreen(onLoggedOut = {})
                }
            }
        }
    }
}

private data class BottomTab(
    val label: String,
    val route: String,
    val icon: ImageVector,
)
