package com.sofi.book.feature.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.WindowManager
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.sofi.book.core.designsystem.ErrorState
import com.sofi.book.core.designsystem.LogoLoader
import com.sofi.book.core.designsystem.colors
import com.sofi.book.core.designsystem.isDarkScheme
import com.sofi.book.core.model.FormatGroup
import com.sofi.book.core.model.MediaType
import com.sofi.book.core.model.ReaderSettings
import com.sofi.book.core.model.ReaderTheme
import com.sofi.book.core.model.TocEntry
import com.sofi.book.reader.api.SelectionAction
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

const val READER_ROUTE = "reader/{bookId}/{fileId}/{format}"

fun NavController.navigateToReader(bookId: Long, fileId: Long, format: String) {
    navigate("reader/$bookId/$fileId/$format")
}

fun NavGraphBuilder.readerGraph(onBack: () -> Unit) {
    composable(
        route = READER_ROUTE,
        arguments = listOf(
            navArgument("bookId") { type = NavType.LongType },
            navArgument("fileId") { type = NavType.LongType },
            navArgument("format") { type = NavType.StringType },
        ),
    ) {
        ReaderScreen(onBack = onBack)
    }
}

@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hazeState = rememberHazeState(blurEnabled = true)

    val locale = LocalConfiguration.current.locales[0]
    val percentFormatter = remember(locale) {
        java.text.NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 0 }
    }
    // Textos que se muestran desde callbacks fuera de Composición (HUD, selección).
    val copiedLabel = stringResource(R.string.reader_copied)
    val highlightedLabel = stringResource(R.string.reader_highlighted)
    val savedRemoteLabel = stringResource(R.string.reader_saved_remote)
    val saveFailedLabel = stringResource(R.string.reader_save_failed)
    val brightnessLabel = stringResource(R.string.reader_brightness)
    val fontSizeLabel = stringResource(R.string.reader_font_size)
    val bookmarkLabel = stringResource(R.string.reader_bookmark)
    val bookmarkAddedLabel = stringResource(R.string.reader_bookmark_added)
    val bookmarkFailedLabel = stringResource(R.string.reader_bookmark_failed)
    val caffeineLabel = stringResource(R.string.reader_caffeine)
    val caffeineOnLabel = stringResource(R.string.reader_caffeine_on)
    val caffeineOffLabel = stringResource(R.string.reader_caffeine_off)

    // HUD efímero con el valor que se está ajustando al arrastrar los bordes.
    var hudLabel by remember { mutableStateOf("") }
    var hudValue by remember { mutableStateOf("") }
    var hudVisible by remember { mutableStateOf(false) }
    var hudTick by remember { mutableIntStateOf(0) }
    var liveFontSize by remember { mutableStateOf(18f) }
    var liveBrightness by remember { mutableStateOf(0.5f) }
    LaunchedEffect(state.settings.fontSize) { liveFontSize = state.settings.fontSize }
    LaunchedEffect(state.screenBrightness) {
        if (state.screenBrightness >= 0f) liveBrightness = state.screenBrightness
    }
    LaunchedEffect(hudTick) {
        if (hudVisible) {
            delay(1100)
            hudVisible = false
        }
    }
    fun showHud(label: String, value: String) {
        hudLabel = label
        hudValue = value
        hudVisible = true
        hudTick++
    }

    val readerTheme = state.settings.theme
    val readerColors = readerTheme.colors()
    // Mientras carga (o falla) aún no hay tema del libro aplicado: se usa el
    // fondo de la app, que sigue la apariencia elegida en Ajustes.
    val screenBackground by animateColorAsState(
        targetValue = if (state.loading || state.error != null) {
            MaterialTheme.colorScheme.background
        } else {
            readerColors.background
        },
        animationSpec = tween(300),
        label = "reader-background",
    )
    val view = LocalView.current
    val context = LocalContext.current
    val window = (context as? Activity)?.window
    val appDark = MaterialTheme.colorScheme.isDarkScheme()
    val curlState = rememberPageCurlState()
    val curlScope = rememberCoroutineScope()
    // El page-curl es exclusivo de EPUB (y KEPUB, que usa el mismo motor) y
    // se puede desactivar desde los ajustes de lectura.
    val curlEnabled = (state.format == MediaType.EPUB || state.format == MediaType.KEPUB) &&
        state.settings.pageTurnAnimation

    // La captura incluye lo que haya en pantalla: si el chrome está visible se
    // oculta antes y se espera al fundido para que no salga en la solapa.
    suspend fun captureForCurl(): Boolean {
        if (viewModel.state.value.chromeVisible) {
            viewModel.toggleChrome()
            delay(180)
        }
        return curlState.capture(window, view)
    }

    // Cambio de página con animación para toques y botones; si ya hay un curl
    // en curso se ignora para no navegar dos veces.
    fun turnPage(direction: Int) {
        fun navigate() = if (direction > 0) viewModel.goForward() else viewModel.goBackward()
        if (!curlEnabled) {
            navigate()
            return
        }
        if (!curlState.canStart) return
        curlScope.launch {
            if (captureForCurl()) {
                curlState.begin(direction)
                if (curlState.active) {
                    navigate()
                    curlState.playThrough()
                    return@launch
                }
            }
            curlState.cancel()
            navigate()
        }
    }

    // Menú de selección del lector: copiar y resaltar (se guarda en BookOrbit).
    DisposableEffect(state.session) {
        val session = state.session
        session?.onSelectionAction = { action, selection ->
            when (action) {
                SelectionAction.COPY -> {
                    val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("sofi-book", selection.text),
                    )
                    showHud(copiedLabel, selection.text.take(28))
                }
                SelectionAction.HIGHLIGHT -> viewModel.saveHighlight(selection) { ok ->
                    showHud(highlightedLabel, if (ok) savedRemoteLabel else saveFailedLabel)
                }
            }
        }
        onDispose { session?.onSelectionAction = null }
    }

    // La franja del sistema usa el fondo del libro y sus iconos se ajustan al
    // contraste del tema del lector; al salir se restaura el tema de la app.
    DisposableEffect(readerTheme) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = !readerTheme.dark
        controller?.isAppearanceLightNavigationBars = !readerTheme.dark
        onDispose {
            controller?.isAppearanceLightStatusBars = !appDark
            controller?.isAppearanceLightNavigationBars = !appDark
        }
    }

    BackHandler(enabled = state.showSettings || state.showToc) {
        viewModel.showSettings(false)
        viewModel.showToc(false)
    }
    BackHandler(enabled = !state.showSettings && !state.showToc) {
        viewModel.close()
        onBack()
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.close() }
    }

    // Brillo de ventana para el gesto del borde izquierdo; se restaura al salir.
    DisposableEffect(Unit) {
        val original = window?.attributes?.screenBrightness
        onDispose {
            val params = window?.attributes ?: return@onDispose
            params.screenBrightness = original ?: -1f
            window.attributes = params
        }
    }
    LaunchedEffect(state.screenBrightness) {
        if (state.screenBrightness < 0f) return@LaunchedEffect
        val params = window?.attributes ?: return@LaunchedEffect
        params.screenBrightness = state.screenBrightness
        window.attributes = params
    }

    // Caffeine: solo mantiene la pantalla encendida mientras está activo.
    // Se aplica al window (no solo a la vista) para que el flag se limpie
    // también al salir del lector, incluso si la vista ya se desmontó.
    DisposableEffect(state.keepScreenOn) {
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        fun apply(enabled: Boolean) {
            val params = window?.attributes ?: return
            params.flags = if (enabled) params.flags or flag else params.flags and flag.inv()
            window.attributes = params
            view.keepScreenOn = enabled
        }
        apply(state.keepScreenOn)
        onDispose { apply(false) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBackground),
    ) {
        val session = state.session
        val engine = state.engine

        when {
            state.loading -> LogoLoader(label = stringResource(R.string.reader_opening))
            state.error != null -> ErrorState(
                message = state.error.orEmpty(),
                onRetry = onBack,
            )
            session != null && engine != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                        .pageCurl(curlState),
                ) {
                    engine.Content(
                        session,
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            // Margen extra para que el texto no quede pegado a la barra de estado.
                            .padding(top = 12.dp),
                    )

                    // En cómics y PDF el motor (pager/PDFView con pinch-zoom)
                    // debe recibir los gestos; una capa Compose encima los
                    // bloquearía.
                    if (state.format.group != FormatGroup.COMIC && state.format.group != FormatGroup.PDF) {
                        ReaderGestureLayer(
                            onTapLeft = { turnPage(-1) },
                            onTapRight = { turnPage(1) },
                            onTapCenter = viewModel::toggleChrome,
                            onSwipeLeft = viewModel::goForward,
                            onSwipeRight = viewModel::goBackward,
                            onBrightnessDelta = { delta ->
                                liveBrightness = (liveBrightness + delta).coerceIn(0.05f, 1f)
                                viewModel.setBrightness(liveBrightness)
                                showHud(brightnessLabel, percentFormatter.format(liveBrightness))
                            },
                            onFontSizeDelta = { delta ->
                                liveFontSize = (liveFontSize + delta).coerceIn(12f, 32f)
                                viewModel.setFontSize(liveFontSize)
                                showHud(fontSizeLabel, liveFontSize.roundToInt().toString())
                            },
                            onHorizontalDragStart = if (curlEnabled) {
                                { direction ->
                                    if (curlState.canStart) {
                                        curlScope.launch {
                                            val ok = captureForCurl()
                                            if (ok) {
                                                curlState.begin(direction)
                                                if (curlState.active) {
                                                    // Navega ya para que la página nueva se pinte debajo;
                                                    // el overlay muestra la captura de la página anterior.
                                                    if (direction > 0) viewModel.goForward() else viewModel.goBackward()
                                                }
                                            } else {
                                                curlState.cancel()
                                            }
                                        }
                                    }
                                }
                            } else {
                                null
                            },
                            onHorizontalDrag = if (curlEnabled) {
                                { progress -> curlState.drag(progress) }
                            } else {
                                null
                            },
                            onHorizontalDragEnd = if (curlEnabled) {
                                { commit, direction ->
                                    if (curlState.active) {
                                        curlScope.launch {
                                            if (commit) {
                                                curlState.finish(commit = true)
                                            } else {
                                                // Cancela: devuelve la animación y deshace la navegación.
                                                if (direction > 0) viewModel.goBackward() else viewModel.goForward()
                                                curlState.finish(commit = false)
                                            }
                                        }
                                    } else {
                                        // El gesto terminó antes de que la captura async terminara.
                                        curlState.cancel()
                                    }
                                }
                            } else {
                                null
                            },
                        )
                    }

                    AnimatedVisibility(
                        visible = hudVisible,
                        modifier = Modifier.align(Alignment.Center),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        ReaderHudOverlay(label = hudLabel, value = hudValue)
                    }

                    AnimatedVisibility(
                        visible = state.chromeVisible,
                        modifier = Modifier.align(Alignment.TopCenter),
                        enter = fadeIn() + slideInVertically { -it },
                        exit = fadeOut() + slideOutVertically { -it },
                    ) {
                        ReaderTopBar(
                            title = state.title,
                            onBack = {
                                viewModel.close()
                                onBack()
                            },
                            onBookmark = {
                                viewModel.addBookmark { ok ->
                                    showHud(
                                        bookmarkLabel,
                                        if (ok) bookmarkAddedLabel else bookmarkFailedLabel,
                                    )
                                }
                            },
                            onToc = { viewModel.showToc(true) },
                            onSettings = { viewModel.showSettings(true) },
                            caffeine = state.keepScreenOn,
                            onCaffeine = {
                                viewModel.toggleCaffeine()
                                showHud(
                                    caffeineLabel,
                                    if (viewModel.state.value.keepScreenOn) {
                                        caffeineOnLabel
                                    } else {
                                        caffeineOffLabel
                                    },
                                )
                            },
                        )
                    }
                    AnimatedVisibility(
                        visible = state.chromeVisible,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        enter = fadeIn() + slideInVertically { it },
                        exit = fadeOut() + slideOutVertically { it },
                    ) {
                        ReaderBottomBar(
                            progression = session.locator.collectAsStateWithLifecycle().value.progression,
                            onPrevious = viewModel::goBackward,
                            onNext = viewModel::goForward,
                            onSeek = viewModel::goToProgression,
                        )
                    }
                }
            }
        }

        if (state.showSettings) {
            ReaderSettingsPanel(
                settings = state.settings,
                onDismiss = { viewModel.showSettings(false) },
                onApply = viewModel::updateSettings,
                hazeState = hazeState,
            )
        }

        if (state.showToc) {
            TocSheet(
                entries = state.toc,
                onDismiss = { viewModel.showToc(false) },
                onSelect = viewModel::goToEntry,
            )
        }
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    onBack: () -> Unit,
    onBookmark: () -> Unit,
    onToc: () -> Unit,
    onSettings: () -> Unit,
    caffeine: Boolean,
    onCaffeine: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        // Explícito: con color translúcido Surface no puede derivar onSurface.
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.reader_exit),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onBookmark) {
                Icon(
                    Icons.Default.BookmarkAdd,
                    contentDescription = stringResource(R.string.reader_add_bookmark),
                )
            }
            IconButton(onClick = onCaffeine) {
                Icon(
                    imageVector = if (caffeine) {
                        Icons.Default.Coffee
                    } else {
                        Icons.Default.LocalCafe
                    },
                    contentDescription = if (caffeine) {
                        stringResource(R.string.reader_caffeine_enabled)
                    } else {
                        stringResource(R.string.reader_caffeine_disabled)
                    },
                    tint = if (caffeine) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        LocalContentColor.current
                    },
                )
            }
            IconButton(onClick = onToc) {
                Icon(
                    Icons.AutoMirrored.Filled.List,
                    contentDescription = stringResource(R.string.reader_toc),
                )
            }
            IconButton(onClick = onSettings) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = stringResource(R.string.reader_settings),
                )
            }
        }
    }
}

@Composable
private fun ReaderBottomBar(
    progression: Double,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fraction = progression.toFloat().coerceIn(0f, 1f)
    val locale = LocalConfiguration.current.locales[0]
    val percentFormatter = remember(locale) {
        java.text.NumberFormat.getPercentInstance(locale).apply { maximumFractionDigits = 0 }
    }
    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.reader_progress),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Text(
                        text = percentFormatter.format(fraction),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) {
                    Icon(
                        Icons.Default.ChevronLeft,
                        contentDescription = stringResource(R.string.reader_previous_page),
                    )
                }
                BrandSlider(
                    value = fraction,
                    onValueChange = { onSeek(it.toDouble()) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onNext) {
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = stringResource(R.string.reader_next_page),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrandSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier,
        thumb = {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                            ),
                        ),
                    )
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape),
            )
        },
        track = { sliderState -> BrandTrack(sliderState) },
    )
}

@Composable
private fun ReaderThemeOption(
    theme: ReaderTheme,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val icon = when (theme) {
        ReaderTheme.LIGHT -> Icons.Default.LightMode
        ReaderTheme.DARK -> Icons.Default.DarkMode
        ReaderTheme.SEPIA -> Icons.Default.LocalCafe
        ReaderTheme.OBSIDIAN -> Icons.Default.Diamond
        ReaderTheme.CATPPUCCIN -> Icons.Default.Pets
        ReaderTheme.NORD -> Icons.Default.AcUnit
        ReaderTheme.GRUVBOX -> Icons.Default.Terminal
        ReaderTheme.DRACULA -> Icons.Default.NightsStay
        ReaderTheme.ROSE_PINE -> Icons.Default.LocalFlorist
    }
    val label = stringResource(
        when (theme) {
            ReaderTheme.LIGHT -> R.string.reader_theme_light
            ReaderTheme.DARK -> R.string.reader_theme_dark
            ReaderTheme.SEPIA -> R.string.reader_theme_sepia
            ReaderTheme.OBSIDIAN -> R.string.reader_theme_obsidian
            ReaderTheme.CATPPUCCIN -> R.string.reader_theme_catppuccin
            ReaderTheme.NORD -> R.string.reader_theme_nord
            ReaderTheme.GRUVBOX -> R.string.reader_theme_gruvbox
            ReaderTheme.DRACULA -> R.string.reader_theme_dracula
            ReaderTheme.ROSE_PINE -> R.string.reader_theme_rose_pine
        },
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Surface(
            shape = CircleShape,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = if (selected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

@Composable
private fun ReaderSettingSlider(
    title: String,
    value: Float,
    valueText: String,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
    BrandSlider(
        value = if (range.endInclusive > range.start) {
            ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        } else {
            0f
        },
        onValueChange = { fraction ->
            onChange(range.start + fraction * (range.endInclusive - range.start))
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrandTrack(sliderState: SliderState) {
    val range = sliderState.valueRange
    val fraction = if (range.endInclusive > range.start) {
        ((sliderState.value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary,
                        ),
                    ),
                ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReaderSettingsPanel(
    settings: ReaderSettings,
    onDismiss: () -> Unit,
    onApply: (ReaderSettings) -> Unit,
    hazeState: HazeState,
) {
    var draft by remember { mutableStateOf(settings) }
    val locale = LocalConfiguration.current.locales[0]
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val scope = rememberCoroutineScope()
    var dragOffset by remember { mutableStateOf(0f) }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        )
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset { IntOffset(0, dragOffset.roundToInt()) }
                .clip(shape)
                .hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.70f),
                        tints = listOf(
                            HazeTint(MaterialTheme.colorScheme.surface.copy(alpha = 0.30f)),
                        ),
                        blurRadius = 24.dp,
                        noiseFactor = 0.06f,
                        fallbackTint = HazeTint(
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                        ),
                    ),
                ) {
                    blurEnabled = true
                }
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    shape = shape,
                ),
            shape = shape,
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .heightIn(max = 620.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 14.dp)
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffset = (dragOffset + dragAmount).coerceAtLeast(0f)
                                },
                                onDragEnd = {
                                    val threshold = 140.dp.toPx()
                                    val target = if (dragOffset > threshold) size.height.toFloat() else 0f
                                    scope.launch {
                                        Animatable(dragOffset).animateTo(
                                            targetValue = target,
                                            animationSpec = tween(180),
                                        ) { dragOffset = value }
                                        if (target > 0f) onDismiss()
                                    }
                                },
                            )
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(44.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(stringResource(R.string.reader_settings), style = MaterialTheme.typography.titleLarge)
                }

                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                ) {
                Spacer(Modifier.height(16.dp))

                Text(stringResource(R.string.reader_theme), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ReaderTheme.entries.forEach { theme ->
                        ReaderThemeOption(
                            theme = theme,
                            selected = draft.theme == theme,
                            onClick = {
                                draft = draft.copy(theme = theme)
                                onApply(draft)
                            },
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))
                ReaderSettingSlider(
                    title = stringResource(R.string.reader_font_size),
                    value = draft.fontSize,
                    valueText = "${draft.fontSize.roundToInt()}",
                    range = 12f..32f,
                    onChange = {
                        draft = draft.copy(fontSize = it)
                        onApply(draft)
                    },
                )

                Spacer(Modifier.height(12.dp))
                ReaderSettingSlider(
                    title = stringResource(R.string.reader_line_height),
                    value = draft.lineHeight,
                    valueText = String.format(locale, "%.1f", draft.lineHeight),
                    range = 1.2f..2.2f,
                    onChange = {
                        draft = draft.copy(lineHeight = it)
                        onApply(draft)
                    },
                )

                Spacer(Modifier.height(12.dp))
                ReaderSettingSlider(
                    title = stringResource(R.string.reader_margins),
                    value = draft.margins,
                    valueText = String.format(locale, "%.1f", draft.margins),
                    range = 0f..2f,
                    onChange = {
                        draft = draft.copy(margins = it)
                        onApply(draft)
                    },
                )

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            draft = draft.copy(pageTurnAnimation = !draft.pageTurnAnimation)
                            onApply(draft)
                        }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.reader_page_animation),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.reader_page_animation_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = draft.pageTurnAnimation,
                        onCheckedChange = {
                            draft = draft.copy(pageTurnAnimation = it)
                            onApply(draft)
                        },
                    )
                }
                Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TocSheet(
    entries: List<TocEntry>,
    onDismiss: () -> Unit,
    onSelect: (TocEntry) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = stringResource(R.string.reader_toc_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            if (entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.reader_toc_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.height(420.dp)) {
                    items(entries) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(entry) }
                                .padding(
                                    start = 16.dp + (entry.level * 16).dp,
                                    end = 16.dp,
                                    top = 12.dp,
                                    bottom = 12.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(16.dp)
                                    .background(
                                        if (entry.level == 0) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.Transparent
                                        }
                                    ),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * Zonas táctiles del lector:
 * - toque izquierdo/derecho: página anterior/siguiente;
 * - toque central: muestra u oculta las barras;
 * - arrastre vertical en el borde izquierdo: brillo;
 * - arrastre vertical en el borde derecho: tamaño de fuente.
 *
 * Los arrastres fuera de los bordes no se consumen, así el motor (Readium)
 * sigue recibiendo los gestos propios del libro.
 *
 * Para EPUB, [onHorizontalDragStart/Drag/End] permiten seguir el dedo en vivo
 * (page-curl); si son null se usa el comportamiento clásico al soltar.
 */
@Composable
private fun ReaderGestureLayer(
    onTapLeft: () -> Unit,
    onTapRight: () -> Unit,
    onTapCenter: () -> Unit,
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    onBrightnessDelta: (Float) -> Unit,
    onFontSizeDelta: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onHorizontalDragStart: ((direction: Int) -> Unit)? = null,
    onHorizontalDrag: ((progress: Float) -> Unit)? = null,
    onHorizontalDragEnd: ((commit: Boolean, direction: Int) -> Unit)? = null,
) {
    val latestTapLeft by rememberUpdatedState(onTapLeft)
    val latestTapRight by rememberUpdatedState(onTapRight)
    val latestTapCenter by rememberUpdatedState(onTapCenter)
    val latestSwipeLeft by rememberUpdatedState(onSwipeLeft)
    val latestSwipeRight by rememberUpdatedState(onSwipeRight)
    val latestBrightness by rememberUpdatedState(onBrightnessDelta)
    val latestFontSize by rememberUpdatedState(onFontSizeDelta)
    val latestDragStart by rememberUpdatedState(onHorizontalDragStart)
    val latestDrag by rememberUpdatedState(onHorizontalDrag)
    val latestDragEnd by rememberUpdatedState(onHorizontalDragEnd)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val edge = 56.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val start = down.position
                    var dx = 0f
                    var dy = 0f
                    var mode = GestureMode.UNDECIDED
                    var horizontalDirection = 0
                    val slop = viewConfiguration.touchSlop

                    val completed = drag(down.id) { change ->
                        val delta = change.positionChange()
                        dx += delta.x
                        dy += delta.y

                        if (mode == GestureMode.UNDECIDED) {
                            mode = when {
                                // Horizontal manda: cambiar de página aunque el
                                // dedo venga ligeramente inclinado.
                                abs(dx) > slop && abs(dx) > abs(dy) * 1.4f -> {
                                    horizontalDirection = if (dx < 0f) 1 else -1
                                    latestDragStart?.invoke(horizontalDirection)
                                    GestureMode.HORIZONTAL
                                }
                                abs(dy) > slop && abs(dy) > abs(dx) * 1.4f -> when {
                                    start.x < edge -> GestureMode.BRIGHTNESS
                                    start.x > size.width - edge -> GestureMode.FONT_SIZE
                                    else -> GestureMode.VERTICAL_OTHER
                                }
                                else -> GestureMode.UNDECIDED
                            }
                        }

                        when (mode) {
                            GestureMode.BRIGHTNESS -> {
                                change.consume()
                                latestBrightness(-delta.y / size.height)
                            }
                            GestureMode.FONT_SIZE -> {
                                change.consume()
                                latestFontSize(-delta.y / size.height * 20f)
                            }
                            // Se consume para que el motor no pase página dos veces.
                            GestureMode.HORIZONTAL -> {
                                change.consume()
                                val progress = (abs(dx) / size.width.toFloat()).coerceIn(0f, 1f)
                                latestDrag?.invoke(progress)
                            }
                            else -> Unit
                        }
                    }

                    when (mode) {
                        GestureMode.HORIZONTAL -> {
                            // Si el sistema canceló el gesto (gesto de navegación,
                            // pérdida de foco) no se confirma el cambio de página.
                            val commit = completed && abs(dx) > size.width * 0.2f
                            val dragEnd = latestDragEnd
                            if (dragEnd != null) {
                                dragEnd(commit, horizontalDirection)
                            } else if (commit) {
                                if (horizontalDirection > 0) latestSwipeLeft() else latestSwipeRight()
                            }
                        }
                        GestureMode.UNDECIDED -> when {
                            start.x < size.width / 3f -> latestTapLeft()
                            start.x > size.width * 2f / 3f -> latestTapRight()
                            else -> latestTapCenter()
                        }
                        else -> Unit
                    }
                }
            },
    )
}

private enum class GestureMode { UNDECIDED, HORIZONTAL, BRIGHTNESS, FONT_SIZE, VERTICAL_OTHER }

@Composable
private fun ReaderHudOverlay(label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Black.copy(alpha = 0.38f),
        contentColor = Color.White.copy(alpha = 0.82f),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White.copy(alpha = 0.92f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
            )
        }
    }
}
