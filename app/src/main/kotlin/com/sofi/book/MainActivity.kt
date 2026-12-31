package com.sofi.book

import android.os.Bundle
import android.app.Activity
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.sofi.book.core.designsystem.BrandLoader
import com.sofi.book.core.designsystem.SofiBookTheme
import androidx.compose.material3.MaterialTheme
import com.sofi.book.core.domain.ObserveAppearanceUseCase
import com.sofi.book.core.domain.ObserveSessionUseCase
import com.sofi.book.core.domain.ObserveThemeModeUseCase
import com.sofi.book.core.common.AppMessages
import com.sofi.book.core.model.AppAppearance
import com.sofi.book.core.model.AppLanguage
import com.sofi.book.core.model.ThemeMode
import com.sofi.book.core.sync.SyncScheduler
import com.sofi.book.feature.dashboard.DashboardScreen
import com.sofi.book.feature.dashboard.HOME_ROUTE
import com.sofi.book.feature.downloads.DOWNLOADS_ROUTE
import com.sofi.book.feature.explore.exploreGraph
import com.sofi.book.feature.explore.navigateToExplore
import com.sofi.book.feature.downloads.DownloadsScreen
import com.sofi.book.feature.library.BOOK_DETAIL_ROUTE
import com.sofi.book.feature.library.LIBRARY_ROUTE
import com.sofi.book.feature.library.navigateToLibrary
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
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class AppViewModel @Inject constructor(
    observeSession: ObserveSessionUseCase,
    observeThemeMode: ObserveThemeModeUseCase,
    observeAppearance: ObserveAppearanceUseCase,
    private val syncScheduler: SyncScheduler,
) : ViewModel() {

    private val _authenticated = MutableStateFlow<Boolean?>(null)
    val authenticated: StateFlow<Boolean?> = _authenticated.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _appearance = MutableStateFlow(AppAppearance())
    val appearance: StateFlow<AppAppearance> = _appearance.asStateFlow()

    init {
        viewModelScope.launch {
            observeSession().collect { isAuthenticated ->
                _authenticated.value = isAuthenticated
                if (isAuthenticated) syncScheduler.schedulePeriodicWork()
            }
        }
        viewModelScope.launch {
            observeThemeMode().collect { mode -> _themeMode.value = mode }
        }
        viewModelScope.launch {
            observeAppearance().collect { appearance -> _appearance.value = appearance }
        }
    }
}

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AppMessages.language = currentAppLanguage().languageTag()
        setContent {
            SofiBookApp()
        }
    }
}

@Composable
fun SofiBookApp(viewModel: AppViewModel = hiltViewModel()) {
    val authenticated by viewModel.authenticated.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()

    // Reloj que avanza solo para el modo automático día/noche.
    val now by produceState(initialValue = LocalTime.now(), themeMode) {
        while (true) {
            value = LocalTime.now()
            delay(30_000)
        }
    }

    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.AUTO -> isNightHour(
            hour = now.hour,
            darkStart = appearance.autoDarkStartHour,
            lightStart = appearance.autoLightStartHour,
        ) ?: isSystemInDarkTheme()
    }

    // Mantiene legibles los iconos del sistema al forzar claro/oscuro.
    val view = LocalView.current
    val context = LocalContext.current
    SideEffect {
        val window = (context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }

    SofiBookTheme(darkTheme = darkTheme, appearance = appearance) {
        when (authenticated) {
            null -> BrandLoader()
            false -> LoginScreen(onAuthenticated = {})
            true -> SofiBookNavHost()
        }
    }
}

@Composable
private fun SofiBookNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val tabs = remember {
        listOf(
            BottomTab(R.string.nav_home, HOME_ROUTE, Icons.Rounded.Home),
            BottomTab(R.string.nav_library, LIBRARY_ROUTE, Icons.Rounded.MenuBook),
            BottomTab(R.string.nav_downloads, DOWNLOADS_ROUTE, Icons.Rounded.Download),
            BottomTab(R.string.nav_progress, STATS_ROUTE, Icons.Rounded.EmojiEvents),
            BottomTab(R.string.nav_settings, SETTINGS_ROUTE, Icons.Rounded.Settings),
        )
    }

    val showChrome = currentRoute != READER_ROUTE && currentRoute != BOOK_DETAIL_ROUTE
    // blurEnabled = true fuerza el blur también en Android 10/11 (RenderScript);
    // en Android 12+ Haze usa RenderEffect.
    val hazeState = rememberHazeState(blurEnabled = true)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        NavHost(
            navController = navController,
            startDestination = HOME_ROUTE,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState),
        ) {
            composable(HOME_ROUTE) {
                DashboardScreen(
                    onBookClick = navController::navigateToBook,
                    onExplore = { category -> navController.navigateToExplore(category) },
                    onRead = { bookId, fileId, format ->
                        navController.navigateToReader(bookId, fileId, format)
                    },
                    onLibraryClick = { libraryId ->
                        navController.navigateToLibrary(libraryId)
                    },
                )
            }
            exploreGraph(
                navController = navController,
                onBookClick = navController::navigateToBook,
                onRead = { bookId, fileId, format ->
                    navController.navigateToReader(bookId, fileId, format)
                },
            )
            libraryGraph(
                navController = navController,
                onRead = { bookId, fileId, format ->
                    navController.navigateToReader(bookId, fileId, format)
                },
                onExplore = { navController.navigateToExplore() },
            )
            readerGraph(onBack = { navController.popBackStack() })
            composable(DOWNLOADS_ROUTE) {
                DownloadsScreen(
                    onOpenBook = navController::navigateToBook,
                    onRead = { bookId, fileId, format ->
                        navController.navigateToReader(bookId, fileId, format)
                    },
                )
            }
            composable(STATS_ROUTE) { StatsScreen() }
            composable(SETTINGS_ROUTE) {
                SettingsScreen(
                    onLoggedOut = {},
                    appLanguage = currentAppLanguage(),
                    onAppLanguageChange = { language ->
                        AppMessages.language = language.languageTag()
                        AppCompatDelegate.setApplicationLocales(language.toLocaleList())
                    },
                )
            }
        }

        if (showChrome) {
            FloatingGlassNavBar(
                tabs = tabs,
                currentRoute = currentRoute,
                onSelect = { tab ->
                    if (currentRoute != tab.route) {
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.startDestinationId) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                hazeState = hazeState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 18.dp, end = 18.dp, bottom = 10.dp)
                    .fillMaxWidth(),
            )
        }
    }
}

/**
 * true si a esa hora toca modo oscuro. `null` cuando el horario es ambiguo
 * (misma hora de encendido y apagado), para caer al modo del sistema.
 */
private fun isNightHour(hour: Int, darkStart: Int, lightStart: Int): Boolean? = when {
    darkStart == lightStart -> null
    darkStart > lightStart -> hour >= darkStart || hour < lightStart
    else -> hour in darkStart until lightStart
}

/** Idioma efectivo elegido en la app (vacío = seguir al sistema). */
private fun currentAppLanguage(): AppLanguage {
    val locales = AppCompatDelegate.getApplicationLocales()
    return when {
        locales.isEmpty -> AppLanguage.SYSTEM
        locales[0]?.language == "es" -> AppLanguage.SPANISH
        else -> AppLanguage.ENGLISH
    }
}

/**
 * Etiqueta de idioma para los mensajes fuera de Compose: el idioma fijado en
 * la app o, si es «Sistema», el del dispositivo.
 */
private fun AppLanguage.languageTag(): String = when (this) {
    AppLanguage.SYSTEM -> java.util.Locale.getDefault().language
    AppLanguage.SPANISH -> "es"
    AppLanguage.ENGLISH -> "en"
}

private fun AppLanguage.toLocaleList(): LocaleListCompat = when (this) {
    AppLanguage.SYSTEM -> LocaleListCompat.getEmptyLocaleList()
    AppLanguage.SPANISH -> LocaleListCompat.forLanguageTags("es")
    AppLanguage.ENGLISH -> LocaleListCompat.forLanguageTags("en")
}
