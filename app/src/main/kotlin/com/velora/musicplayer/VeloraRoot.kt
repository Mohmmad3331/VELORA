package com.velora.musicplayer

import com.velora.musicplayer.core.designsystem.forcedDark
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.only
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import android.net.Uri
import android.widget.Toast
import com.velora.musicplayer.core.common.AccentTheme
import com.velora.musicplayer.core.common.ThemeMode
import com.velora.musicplayer.core.designsystem.AuroraBackground
import com.velora.musicplayer.core.designsystem.LocalArtworkSource
import com.velora.musicplayer.core.designsystem.LocalGlassBackdrop
import com.velora.musicplayer.core.designsystem.glass
import com.velora.musicplayer.core.designsystem.glassSource
import com.velora.musicplayer.core.designsystem.rememberGlassBackdrop
import com.velora.musicplayer.core.designsystem.R
import com.velora.musicplayer.core.designsystem.VeloraTheme
import com.velora.musicplayer.core.media.MediaPermissions
import com.velora.musicplayer.core.playback.PlayerEvent
import com.velora.musicplayer.core.ui.PlayerRecordButton
import com.velora.musicplayer.core.ui.NavDock
import androidx.compose.animation.animateContentSize
import com.velora.musicplayer.feature.home.HomeScreen
import com.velora.musicplayer.feature.home.HomeViewModel
import com.velora.musicplayer.feature.library.CollectionScreen
import com.velora.musicplayer.feature.library.CollectionViewModel
import com.velora.musicplayer.feature.library.LibraryScreen
import com.velora.musicplayer.feature.library.LibraryViewModel
import com.velora.musicplayer.feature.nowplaying.NowPlayingScreen
import com.velora.musicplayer.feature.playlists.PlaylistDetailScreen
import com.velora.musicplayer.feature.playlists.PlaylistDetailViewModel
import com.velora.musicplayer.feature.playlists.PlaylistsScreen
import com.velora.musicplayer.feature.playlists.PlaylistsViewModel
import com.velora.musicplayer.feature.search.SearchScreen
import com.velora.musicplayer.feature.search.SearchViewModel
import com.velora.musicplayer.feature.settings.SettingsScreen
import com.velora.musicplayer.feature.audiostudio.AudioStudioScreen
import com.velora.musicplayer.feature.lyrics.LyricsScreen
import com.velora.musicplayer.feature.musicdna.MusicDnaScreen
import com.velora.musicplayer.feature.onboarding.OnboardingScreen
import com.velora.musicplayer.feature.playlists.SmartDetailScreen
import com.velora.musicplayer.feature.playlists.SmartDetailViewModel
import com.velora.musicplayer.core.playback.AudioEffectsHub
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import kotlinx.coroutines.launch
import com.velora.musicplayer.feature.settings.SettingsViewModel

private object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val SEARCH = "search"
    const val PLAYLISTS = "playlists"
    const val NOW_PLAYING = "nowplaying"
    const val SETTINGS = "settings"
    const val COLLECTION = "collection/{kind}/{arg}"
    const val PLAYLIST = "playlist/{id}"
    const val SMART = "smart/{id}"
    const val LYRICS = "lyrics"
    const val AUDIO_STUDIO = "audiostudio"
    const val DNA = "musicdna"
}

private data class Tab(val route: String, val icon: ImageVector, val label: Int)

private val Tabs = listOf(
    Tab(Routes.HOME, Icons.Rounded.Home, R.string.nav_home),
    Tab(Routes.LIBRARY, Icons.Rounded.LibraryMusic, R.string.nav_library),
    Tab(Routes.SEARCH, Icons.Rounded.Search, R.string.nav_search),
    Tab(Routes.PLAYLISTS, Icons.AutoMirrored.Rounded.QueueMusic, R.string.nav_playlists),
)

@Composable
fun VeloraRoot(container: AppContainer) {
    val themeMode by container.settings.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.Dark)
    val accent by container.settings.accentTheme.collectAsStateWithLifecycle(initialValue = AccentTheme.Gold)
    val uiStyle by container.settings.uiStyle.collectAsStateWithLifecycle(initialValue = com.velora.musicplayer.core.common.UiStyle.Glassmorphism)
    val dark = uiStyle.forcedDark() ?: when (themeMode) {
        ThemeMode.Dark -> true
        ThemeMode.Light -> false
        ThemeMode.System -> isSystemInDarkTheme()
    }
    val activity = LocalContext.current as ComponentActivity
    DisposableEffect(dark) {
        val style = if (dark) SystemBarStyle.dark(Color.Transparent.toArgb())
        else SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
        activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose {}
    }
    VeloraTheme(darkTheme = dark, accent = accent, style = uiStyle) {
        CompositionLocalProvider(LocalArtworkSource provides container.artwork) {
            val backdrop = rememberGlassBackdrop()
            CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                    // Animated aurora = the picture every glass surface blurs.
                    AuroraBackground(Modifier.fillMaxSize().glassSource(backdrop), dark = dark, accent = accent, style = uiStyle)
                    VeloraNavHost(container)
                }
            }
        }
    }
}

@Composable
private fun VeloraNavHost(container: AppContainer) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val route = backStack?.destination?.route

    // ---- audio permission (asked only on user action; denial never breaks the app) ----
    var granted by remember { mutableStateOf(MediaPermissions.hasAudioAccess(context)) }
    val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val requestAudio = { audioLauncher.launch(MediaPermissions.audioPermission()) }
    LaunchedEffect(granted) { container.onAudioAccessChanged(granted) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = MediaPermissions.hasAudioAccess(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // ---- notification permission (Android 13+), asked once when playback first starts ----
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    var askedNotification by remember { mutableStateOf(false) }
    val playerState by container.player.state.collectAsStateWithLifecycle()
    LaunchedEffect(playerState.isPlaying) {
        if (playerState.isPlaying && !askedNotification && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            askedNotification = true
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // ---- unplayable file feedback ----
    LaunchedEffect(Unit) {
        container.player.events.collect { event ->
            if (event is PlayerEvent.PlaybackFailed) {
                Toast.makeText(context, context.getString(R.string.error_playback, event.title), Toast.LENGTH_SHORT).show()
            }
        }
    }

    val onboardingDone by container.settings.onboardingDone.collectAsStateWithLifecycle(initialValue = null)
    val openCollection: (String, String) -> Unit = { kind, arg ->
        navController.navigate("collection/${Uri.encode(kind)}/${Uri.encode(arg.ifEmpty { "-" })}")
    }
    val selectTab: (String) -> Unit = selectTab@{ target ->
        // Already inside this tab (e.g. Settings opened from Home, a collection opened from Library): go back to its root
        // instead of restoring the saved stack, which would just show the same sub-screen again.
        val current = navController.currentBackStackEntry?.destination?.route
        if (current != target && navController.popBackStack(target, inclusive = false)) return@selectTab
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    val selectedTab = when {
        route == null -> Routes.HOME
        route.startsWith("collection") -> Routes.LIBRARY
        route.startsWith("playlist/") || route.startsWith("smart/") -> Routes.PLAYLISTS
        route == Routes.SETTINGS || route == Routes.DNA -> Routes.HOME
        else -> route
    }
    val showBars = route != Routes.NOW_PLAYING && route != Routes.LYRICS && route != Routes.AUDIO_STUDIO

    val done = onboardingDone
    if (done == null) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        return
    }
    if (!done) {
        val obScope = androidx.compose.runtime.rememberCoroutineScope()
        val theme by container.settings.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.Dark)
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            OnboardingScreen(
                permissionGranted = granted,
                onRequestPermission = { requestAudio() },
                currentLanguage = Language.current(),
                onSetLanguage = { Language.set(it) },
                themeMode = theme,
                onSetTheme = { m -> obScope.launch { container.settings.setThemeMode(m) } },
                onFinish = { obScope.launch { container.settings.setOnboardingDone() } },
            )
        }
        return
    }

    var navExpanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    val landscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val drawerScope = androidx.compose.runtime.rememberCoroutineScope()
    val openMenu: () -> Unit = { drawerScope.launch { drawerState.open() } }
    val inDrawer: (() -> Unit) -> (() -> Unit) = { action -> { drawerScope.launch { drawerState.close() }; action() } }

    androidx.compose.material3.ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen || route == Routes.HOME,
        drawerContent = {
            VeloraDrawer(
                versionName = BuildConfig.VERSION_NAME,
                onAudioStudio = inDrawer { navController.navigate(Routes.AUDIO_STUDIO) { launchSingleTop = true } },
                onMusicDna = inDrawer { navController.navigate(Routes.DNA) { launchSingleTop = true } },
                onScan = inDrawer { if (granted) container.library.startScan() else requestAudio() },
                onLanguage = inDrawer { Language.toggle() },
                onSettings = inDrawer { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
            )
        },
    ) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxSize()) {
    if (landscape && showBars) {
        VeloraRail(selectedTab, selectTab, openMenu)
    }
    Scaffold(
        modifier = Modifier.weight(1f),
        containerColor = Color.Transparent,
        contentWindowInsets = if (landscape && showBars) {
            WindowInsets.systemBars.only(androidx.compose.foundation.layout.WindowInsetsSides.End + androidx.compose.foundation.layout.WindowInsetsSides.Vertical)
        } else ScaffoldDefaults.contentWindowInsets,
        bottomBar = {
            if (showBars) Column(Modifier.animateContentSize()) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = navExpanded || landscape,
                    enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut(),
                ) {
                    // The mini player is gone: a small turning record opens the gramophone page instead.
                    if (playerState.hasMedia) androidx.compose.foundation.layout.Box(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        contentAlignment = androidx.compose.ui.Alignment.CenterEnd,
                    ) {
                        PlayerRecordButton(container.player, onOpen = { navController.navigate(Routes.NOW_PLAYING) { launchSingleTop = true } })
                    }
                }
                if (!landscape) NavDock(
                    expanded = navExpanded,
                    onToggle = { navExpanded = !navExpanded },
                    isPlaying = playerState.isPlaying,
                    hasMedia = playerState.hasMedia,
                    currentTrackId = playerState.currentTrackId,
                    artSeed = playerState.album,
                ) {
                    NavigationBar(containerColor = Color.Transparent) {
                        Tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab.route,
                                onClick = { selectTab(tab.route) },
                                icon = { Icon(tab.icon, null) },
                                label = { Text(stringResource(tab.label), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        val dir = androidx.compose.ui.platform.LocalLayoutDirection.current
        // Content is NOT cut at the bars: only top/side insets are applied, the bottom inset travels as a local so lists scroll under the glass.
        val screenModifier = Modifier.padding(start = padding.calculateStartPadding(dir), top = padding.calculateTopPadding(), end = padding.calculateEndPadding(dir))
        CompositionLocalProvider(com.velora.musicplayer.core.designsystem.LocalBottomBarInset provides padding.calculateBottomPadding()) {
        // Wide screens: keep content to a readable column (Spotify-web style) instead of stretching edge to edge.
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
        androidx.compose.foundation.layout.Box(Modifier.widthIn(max = if (landscape) 960.dp else androidx.compose.ui.unit.Dp.Infinity).fillMaxSize()) {
        NavHost(navController, startDestination = Routes.HOME) {
            composable(Routes.HOME) {
                val vm: HomeViewModel = viewModel(factory = viewModelFactory {
                    initializer { HomeViewModel(container.library, container.stats, container.favorites, container.musicDna) }
                })
                HomeScreen(
                    viewModel = vm,
                    actions = container.actions,
                    permissionGranted = granted,
                    onRequestPermission = { requestAudio() },
                    onScan = { container.library.startScan() },
                    onOpenSearch = { selectTab(Routes.SEARCH) },
                    onOpenMenu = openMenu,
                    onOpenCollection = openCollection,
                    modifier = screenModifier,
                )
            }
            composable(Routes.LIBRARY) {
                val vm: LibraryViewModel = viewModel(factory = viewModelFactory {
                    initializer { LibraryViewModel(container.library) }
                })
                LibraryScreen(
                    viewModel = vm,
                    actions = container.actions,
                    permissionGranted = granted,
                    onRequestPermission = { requestAudio() },
                    onScan = { container.library.startScan() },
                    onCancelScan = { container.library.cancelScan() },
                    onOpenCollection = openCollection,
                    modifier = screenModifier,
                )
            }
            composable(Routes.SEARCH) {
                val vm: SearchViewModel = viewModel(factory = viewModelFactory {
                    initializer { SearchViewModel(container.library, container.settings, container.stats, container.onlineMusic) }
                })
                SearchScreen(vm, container.actions, openCollection, screenModifier)
            }
            composable(Routes.PLAYLISTS) {
                val vm: PlaylistsViewModel = viewModel(factory = viewModelFactory {
                    initializer { PlaylistsViewModel(container.playlists, container.favorites, container.stats, container.smartPlaylists) }
                })
                PlaylistsScreen(
                    viewModel = vm,
                    onOpenPlaylist = { id -> navController.navigate("playlist/$id") },
                    onOpenSmart = { id -> navController.navigate("smart/$id") },
                    onOpenCollection = openCollection,
                    modifier = screenModifier,
                )
            }
            composable(
                Routes.COLLECTION,
                arguments = listOf(navArgument("kind") { type = NavType.StringType }, navArgument("arg") { type = NavType.StringType }),
            ) { entry ->
                val kind = entry.arguments?.getString("kind").orEmpty()
                val arg = entry.arguments?.getString("arg").orEmpty().let { if (it == "-") "" else it }
                val vm: CollectionViewModel = viewModel(factory = viewModelFactory {
                    initializer { CollectionViewModel(container.library, kind, arg) }
                })
                CollectionScreen(kind, vm, container.actions, onBack = { navController.popBackStack() }, modifier = screenModifier)
            }
            composable(
                Routes.PLAYLIST,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: -1L
                val vm: PlaylistDetailViewModel = viewModel(factory = viewModelFactory {
                    initializer { PlaylistDetailViewModel(container.playlists, id) }
                })
                PlaylistDetailScreen(vm, container.actions, onBack = { navController.popBackStack() }, modifier = screenModifier)
            }
            composable(
                Routes.SMART,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: -1L
                val vm: SmartDetailViewModel = viewModel(factory = viewModelFactory {
                    initializer { SmartDetailViewModel(container.smartPlaylists, id) }
                })
                SmartDetailScreen(vm, container.actions, onBack = { navController.popBackStack() }, modifier = screenModifier)
            }
            composable(Routes.NOW_PLAYING) {
                NowPlayingScreen(
                    container.actions,
                    container.lyrics,
                    onBack = { navController.popBackStack() },
                    onOpenLyrics = { navController.navigate(Routes.LYRICS) { launchSingleTop = true } },
                    onOpenAudioStudio = { navController.navigate(Routes.AUDIO_STUDIO) { launchSingleTop = true } },
                    // No Scaffold padding here: the screen draws its backdrop edge-to-edge and applies the insets itself.
                    modifier = Modifier,
                )
            }
            composable(Routes.LYRICS) {
                LyricsScreen(container.player, container.lyrics, container.lyricsGenerator, onBack = { navController.popBackStack() }, modifier = screenModifier)
            }
            composable(Routes.AUDIO_STUDIO) {
                val presetScope = androidx.compose.runtime.rememberCoroutineScope()
                val rawPresets by container.settings.customPresets.collectAsStateWithLifecycle(initialValue = null)
                val presets = remember(rawPresets) { com.velora.musicplayer.core.playback.CustomPreset.parseAll(rawPresets) }
                AudioStudioScreen(
                    AudioEffectsHub,
                    customPresets = presets,
                    onSavePreset = { p ->
                        presetScope.launch {
                            val next = presets.filterNot { it.name.equals(p.name, true) } + p
                            container.settings.saveCustomPresets(com.velora.musicplayer.core.playback.CustomPreset.serializeAll(next))
                        }
                    },
                    onDeletePreset = { p ->
                        presetScope.launch {
                            container.settings.saveCustomPresets(com.velora.musicplayer.core.playback.CustomPreset.serializeAll(presets.filterNot { it == p }))
                        }
                    },
                    onBack = { navController.popBackStack() },
                    modifier = screenModifier,
                )
            }
            composable(Routes.DNA) {
                val dnaScope = androidx.compose.runtime.rememberCoroutineScope()
                MusicDnaScreen(
                    container.musicDna, container.actions,
                    onClearTasteData = { dnaScope.launch { container.stats.clear() } },
                    onBack = { navController.popBackStack() },
                    modifier = screenModifier,
                )
            }
            composable(Routes.SETTINGS) {
                val vm: SettingsViewModel = viewModel(factory = viewModelFactory {
                    initializer { SettingsViewModel(container.settings, container.library, container.stats, container.backup) }
                })
                SettingsScreen(
                    viewModel = vm,
                    currentLanguage = Language.current(),
                    onSetLanguage = { Language.set(it) },
                    versionName = BuildConfig.VERSION_NAME,
                    onOpenMusicDna = { navController.navigate(Routes.DNA) },
                    onBack = { navController.popBackStack() },
                    modifier = screenModifier,
                )
            }
        }
        }
        }
        } // LocalBottomBarInset
    }
    }
    }
}

/** Landscape navigation: a glass rail on the start side, like the Spotify web sidebar. */
@Composable
private fun VeloraRail(selected: String, onSelect: (String) -> Unit, onMenu: () -> Unit) {
    androidx.compose.material3.NavigationRail(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.systemBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Start + androidx.compose.foundation.layout.WindowInsetsSides.Vertical))
            .padding(8.dp)
            .glass(RoundedCornerShape(26.dp)),
        containerColor = Color.Transparent,
        header = {
            androidx.compose.material3.IconButton(onClick = onMenu) {
                Icon(Icons.Rounded.Menu, stringResource(R.string.cd_menu), tint = MaterialTheme.colorScheme.primary)
            }
        },
    ) {
        Tabs.forEach { tab ->
            androidx.compose.material3.NavigationRailItem(
                selected = selected == tab.route,
                onClick = { onSelect(tab.route) },
                icon = { Icon(tab.icon, null) },
                label = { Text(stringResource(tab.label), maxLines = 1) },
                colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}
