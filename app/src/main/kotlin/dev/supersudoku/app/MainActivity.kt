package dev.supersudoku.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.supersudoku.app.state.AppTheme
import dev.supersudoku.app.state.CustomStore
import dev.supersudoku.app.state.PracticeViewModel
import dev.supersudoku.app.state.PuzzleSource
import dev.supersudoku.app.state.SettingsRepo
import dev.supersudoku.app.state.StandaloneViewModel
import dev.supersudoku.app.state.SuperStore
import dev.supersudoku.app.state.SuperViewModel
import dev.supersudoku.app.state.ThemeRepo
import dev.supersudoku.app.state.VariantGames
import dev.supersudoku.app.ui.AppPalettes
import dev.supersudoku.app.ui.BoardColors
import dev.supersudoku.app.ui.CustomPlayScreen
import dev.supersudoku.app.ui.HomeScreen
import dev.supersudoku.app.ui.ImportScreen
import dev.supersudoku.app.ui.NormalScreen
import dev.supersudoku.app.ui.PracticeScreen
import dev.supersudoku.app.ui.RulesScreen
import dev.supersudoku.app.ui.SettingsScreen
import dev.supersudoku.app.ui.StandaloneScreen
import dev.supersudoku.app.ui.SuperMapsScreen
import dev.supersudoku.app.ui.SuperScreen
import dev.supersudoku.app.ui.VariantGamesScreen
import dev.supersudoku.app.ui.VariantsScreen
import dev.supersudoku.core.MapDifficulty
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // single shared instance (DataStore must not be opened twice)
            val settings = remember { SettingsRepo(applicationContext) }
            val themes = remember { ThemeRepo(applicationContext) }
            val appTheme by themes.theme.collectAsState(initial = AppTheme.MOCHA)
            val accent by themes.accent.collectAsState(initial = dev.supersudoku.app.state.CatppuccinAccent.MAUVE)
            val palette = AppPalettes.forTheme(appTheme, accent)
            val orientation by settings.orientation.collectAsState(initial = SettingsRepo.Orientation.PORTRAIT)
            // Apply the orientation lock (manifest leaves it unspecified).
            androidx.compose.runtime.LaunchedEffect(orientation) {
                requestedOrientation = when (orientation) {
                    SettingsRepo.Orientation.SYSTEM -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    SettingsRepo.Orientation.PORTRAIT -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    SettingsRepo.Orientation.LANDSCAPE -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                }
            }
            // Push the palette into the board renderer before first draw.
            BoardColors.applyPalette(palette)
            // Target SDK 36 enforces edge-to-edge: draw behind the system bars
            // ourselves and keep icon contrast matched to the active theme
            // (app themes don't follow system dark mode). Bars are filled
            // with the board background so the nav bar never shows the board
            // through a transparent scrim.
            val useDarkIcons = palette.material.background.luminance() > 0.5f
            val barColor = palette.bg.toArgb()
            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkIcons) {
                        SystemBarStyle.light(barColor, barColor)
                    } else {
                        SystemBarStyle.dark(barColor)
                    },
                    navigationBarStyle = if (useDarkIcons) {
                        SystemBarStyle.light(barColor, barColor)
                    } else {
                        SystemBarStyle.dark(barColor)
                    },
                )
            }
            MaterialTheme(colorScheme = palette.material) {
                var screenTag by rememberSaveable { mutableStateOf("home") }
                var practiceEntry by rememberSaveable { mutableStateOf("") }
                var customId by rememberSaveable { mutableStateOf("") }
                var customFocus by remember { mutableStateOf<String?>(null) }
                var customReturn by rememberSaveable { mutableStateOf("home") }
                var settingsReturn by rememberSaveable { mutableStateOf("home") }
                var customsTick by remember { mutableStateOf(0) }
                var mapsTick by remember { mutableStateOf(0) }
                var superFocus by remember { mutableStateOf<String?>(null) }
                var superFocusNonce by remember { mutableStateOf(0) }
                var standaloneId by rememberSaveable { mutableStateOf("") }
                var standaloneGame by remember { mutableStateOf<String?>(null) }
                var standaloneReturn by rememberSaveable { mutableStateOf("home") }
                var variantGrid by rememberSaveable { mutableStateOf("") }
                var vgTick by remember { mutableStateOf(0) }
                var generating by remember { mutableStateOf(false) }
                var genError by remember { mutableStateOf<String?>(null) }
                val mapDifficulty by settings.mapDifficulty.collectAsState(initial = MapDifficulty.MEDIUM)
                // activity-scoped: same instances on every screen, state survives navigation
                val superVm: SuperViewModel = viewModel()
                val scope = rememberCoroutineScope()
                // Current generated map (null = Original); re-read on navigation.
                var currentMapId by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(mapsTick) {
                    currentMapId = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        SuperStore.currentMapId(applicationContext)
                    }
                }
                // Customs parsing is file I/O: load async so navigation never janks.
                var customs by remember { mutableStateOf<List<CustomStore.Entry>>(emptyList()) }
                LaunchedEffect(screenTag, customsTick) {
                    customs = CustomStore.list(applicationContext)
                }
                fun openSettings(from: String) {
                    settingsReturn = from
                    screenTag = "settings"
                }
                /** Mint a fresh map at the chosen difficulty, then run [after]. */
                fun generateNewMap(after: (String) -> Unit) {
                    if (generating) return
                    generating = true
                    genError = null
                    scope.launch {
                        try {
                            val entry = SuperStore.createMap(applicationContext, mapDifficulty)
                            if (entry == null) {
                                genError = "Couldn't mint a fresh map — every safe removal broke " +
                                    "uniqueness. Try again, or Restart the Original."
                            } else {
                                mapsTick++
                                currentMapId = entry.id
                                superFocus = null
                                superFocusNonce++
                                after(entry.id)
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            genError = "Couldn't mint a fresh map: ${e.message ?: "storage error"}"
                        } finally {
                            generating = false
                        }
                    }
                }
                // Keep every screen inside the safe-drawing area so the
                // status bar, navigation bar, and display cutout never cover
                // (or steal touches from) top bars and the bottom keypad.
                // Game screens handle their own top/bottom insets so the
                // keypad background extends into the nav area (no gap) and
                // the timer bar background extends into the status area.
                fun navigateBack() {
                    when (screenTag) {
                        "variants" -> screenTag = "home"
                        "variantgames" -> screenTag = "variants"
                        "normal" -> screenTag = "home"
                        "super" -> screenTag = "maps"
                        "standalone" -> screenTag = standaloneReturn
                        "maps" -> screenTag = "home"
                        "custom" -> screenTag = customReturn
                        "practicePlay" -> screenTag = "normal"
                        "rules" -> screenTag = "home"
                        "import" -> screenTag = "home"
                        "settings" -> screenTag = settingsReturn
                        else -> {}
                    }
                }
                // System back mirrors the on-screen back arrows instead of
                // finishing the activity. Super focus-unfocus is consumed by
                // an inner BackHandler before this outer one runs.
                BackHandler(enabled = screenTag != "home") { navigateBack() }
                val isGameScreen = screenTag == "super" ||
                    screenTag == "standalone" ||
                    screenTag == "custom" ||
                    screenTag == "practicePlay"
                Box(
                    Modifier.fillMaxSize()
                        .background(BoardColors.bg)
                        .then(
                            if (isGameScreen) Modifier
                            else Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                        )
                ) {
                    when (screenTag) {
                    "home" -> HomeScreen(
                        currentMapId = currentMapId,
                        onSuperHome = { screenTag = "maps" },
                        onVariants = { screenTag = "variants" },
                        onNormal = { screenTag = "normal" },
                        onRules = { screenTag = "rules" },
                        onImport = { screenTag = "import" },
                        customs = customs,
                        onPlayCustom = {
                            customId = it
                            customFocus = null
                            customReturn = "home"
                            screenTag = "custom"
                        },
                        onDeleteCustom = {
                            scope.launch {
                                CustomStore.delete(applicationContext, it)
                                customsTick++
                            }
                        },
                        onOpenSettings = { openSettings("home") },
                    )
                    "variants" -> VariantsScreen(
                        onBack = { screenTag = "home" },
                        onOpenGames = {
                            variantGrid = it
                            screenTag = "variantgames"
                        },
                    )
                    "variantgames" -> VariantGamesScreen(
                        settings = settings,
                        gridId = variantGrid,
                        onBack = { screenTag = "variants" },
                        onPlayOriginal = {
                            standaloneId = variantGrid
                            standaloneGame = null
                            standaloneReturn = "variantgames"
                            screenTag = "standalone"
                        },
                        onPlayGame = {
                            standaloneId = variantGrid
                            standaloneGame = it
                            standaloneReturn = "variantgames"
                            screenTag = "standalone"
                        },
                        onDeleteGame = {
                            scope.launch {
                                VariantGames.delete(applicationContext, it)
                                vgTick++
                            }
                        },
                        onNewGame = {
                            if (!generating) {
                                generating = true
                                genError = null
                                scope.launch {
                                    try {
                                        val entry = VariantGames.create(
                                            applicationContext, variantGrid, mapDifficulty
                                        )
                                        if (entry == null) {
                                            genError = "Couldn't mint a fresh game — every safe removal broke " +
                                                "uniqueness. Try again."
                                        } else {
                                            vgTick++
                                            standaloneId = variantGrid
                                            standaloneGame = entry.id
                                            standaloneReturn = "variantgames"
                                            screenTag = "standalone"
                                        }
                                    } catch (e: kotlinx.coroutines.CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        genError = "Couldn't mint a fresh game: ${e.message ?: "storage error"}"
                                    } finally {
                                        generating = false
                                    }
                                }
                            }
                        },
                        generating = generating,
                        genError = genError,
                        refreshTick = vgTick,
                    )
                    "normal" -> NormalScreen(
                        settings = settings,
                        onBack = { screenTag = "home" },
                        onPlay = {
                            practiceEntry = it
                            screenTag = "practicePlay"
                        },
                    )
                    "super" -> {
                        val mapId = currentMapId
                        if (mapId == null) {
                            SuperScreen(
                                vm = superVm,
                                settings = settings,
                                source = PuzzleSource.Bundled,
                                initialFocusGridId = superFocus,
                                focusNonce = superFocusNonce,
                                onBack = { screenTag = "maps" },
                                onOpenSettings = { openSettings("super") },
                            )
                        } else {
                            val vm: SuperViewModel = viewModel(key = "map:$mapId")
                            SuperScreen(
                                vm = vm,
                                settings = settings,
                                source = PuzzleSource.SuperMap(mapId),
                                initialFocusGridId = superFocus,
                                focusNonce = superFocusNonce,
                                onBack = { screenTag = "maps" },
                                onOpenSettings = { openSettings("super") },
                            )
                        }
                    }
                    "standalone" -> {
                        val game = standaloneGame
                        val vm: StandaloneViewModel = viewModel(
                            key = if (game == null) "standalone:$standaloneId" else "svgame:$game"
                        )
                        StandaloneScreen(
                            vm = vm,
                            settings = settings,
                            gridId = standaloneId,
                            gameId = game,
                            onBack = { screenTag = standaloneReturn },
                        )
                    }
                    "maps" -> SuperMapsScreen(
                        settings = settings,
                        onBack = { screenTag = "home" },
                        onPlayOriginal = {
                            currentMapId = null
                            scope.launch {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    SuperStore.setCurrentMapId(applicationContext, null)
                                }
                            }
                            superFocus = null
                            superFocusNonce++
                            screenTag = "super"
                        },
                        onRestartOriginal = {
                            superVm.whenReady(PuzzleSource.Bundled) { superVm.resetBoard() }
                        },
                        onPlayMap = { id ->
                            currentMapId = id
                            scope.launch {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    SuperStore.setCurrentMapId(applicationContext, id)
                                }
                            }
                            superFocus = null
                            superFocusNonce++
                            screenTag = "super"
                        },
                        onDeleteMap = {
                            scope.launch {
                                SuperStore.deleteMap(applicationContext, it)
                                mapsTick++
                            }
                        },
                        onNewMap = { generateNewMap { screenTag = "super" } },
                        generating = generating,
                        genError = genError,
                        refreshTick = mapsTick,
                    )
                    "custom" -> {
                        val vm: SuperViewModel = viewModel(key = "custom:$customId")
                        CustomPlayScreen(
                            vm = vm,
                            settings = settings,
                            customId = customId,
                            initialFocusGridId = customFocus,
                            onBack = { screenTag = customReturn },
                            onOpenSettings = { openSettings("custom") },
                        )
                    }
                    "practicePlay" -> {
                        val vm: PracticeViewModel = viewModel(key = "practice:$practiceEntry")
                        PracticeScreen(
                            vm,
                            settings,
                            entryId = practiceEntry,
                            onBack = { screenTag = "normal" },
                        )
                    }
                    "rules" -> RulesScreen(onBack = { screenTag = "home" })
                    "import" -> ImportScreen(
                        onBack = { screenTag = "home" },
                        onImported = {
                            customId = it
                            customFocus = null
                            customReturn = "home"
                            screenTag = "custom"
                        },
                    )
                    else -> SettingsScreen(settings, themes, onBack = { screenTag = settingsReturn })
                    }
                }
            }
        }
    }
}
