package com.example.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.BuildConfig
import com.example.navigation.NexbarRoutes
import com.example.navigation.NexbarToolCatalog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HttpLabScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsHubScreen
import com.example.ui.screens.tools.CookieInspectorScreen
import com.example.ui.screens.tools.CurlImporterScreen
import com.example.ui.screens.tools.DnsLookupScreen
import com.example.ui.screens.tools.EncodingLabScreen
import com.example.ui.screens.tools.HashingLabScreen
import com.example.ui.screens.tools.IpDomainInfoScreen
import com.example.ui.screens.tools.JwtInspectorScreen
import com.example.ui.screens.tools.RedirectInspectorScreen
import com.example.ui.screens.tools.RegexLabScreen
import com.example.ui.screens.tools.SecurityHeadersScreen
import com.example.ui.screens.tools.SnippetsScreen
import com.example.ui.screens.tools.StructuredViewerScreen
import com.example.ui.screens.tools.TlsInspectorScreen
import com.example.ui.screens.tools.UrlToolkitScreen
import com.example.ui.screens.tools.WorkspacesScreen
import com.example.ui.theme.NexbarTheme

@Composable
fun NexbarApp(viewModel: NexbarMainViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val workspaces by viewModel.allWorkspaces.collectAsStateWithLifecycle()
    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val history by viewModel.allHistory.collectAsStateWithLifecycle()
    val recentHttpHistory by viewModel.recentHttpHistory.collectAsStateWithLifecycle()
    val snippets by viewModel.allSnippets.collectAsStateWithLifecycle()
    val savedRequests by viewModel.allSavedRequests.collectAsStateWithLifecycle()
    val httpLabState by viewModel.httpLabState.collectAsStateWithLifecycle()

    var pendingCookieInput by remember { mutableStateOf("") }

    NexbarTheme(
        themeMode = settings.themeMode,
        accentPreset = settings.accentPreset
    ) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination
        val currentRoute = currentDestination?.route ?: NexbarRoutes.HOME

        val bottomRoutes = remember {
            NexbarToolCatalog.bottomNavItems.map { it.route }.toSet()
        }
        val showMainNav = currentRoute in bottomRoutes

        fun navigateTopLevel(route: String) {
            if (route == NexbarRoutes.HTTP_LAB) {
                viewModel.recordToolOpened("http_lab")
            }
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        fun navigateToToolRoute(route: String) {
            NexbarToolCatalog.allTools.firstOrNull { it.route == route }?.let {
                viewModel.recordToolOpened(it.id)
            }
            if (route in bottomRoutes) {
                navigateTopLevel(route)
            } else {
                navController.navigate(route) {
                    launchSingleTop = true
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (showMainNav && !useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NexbarToolCatalog.bottomNavItems.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (showMainNav && useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            NexbarToolCatalog.bottomNavItems.forEach { dest ->
                                val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("rail_${dest.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = NexbarRoutes.HOME,
                        enterTransition = { fadeIn() + slideInHorizontally { it / 16 } },
                        exitTransition = { fadeOut() },
                        popEnterTransition = { fadeIn() },
                        popExitTransition = { fadeOut() + slideOutHorizontally { it / 16 } },
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(NexbarRoutes.HOME) {
                            DashboardScreen(
                                settings = settings,
                                activeWorkspace = activeWorkspace,
                                workspaces = workspaces,
                                recentHttpHistory = recentHttpHistory,
                                appVersion = BuildConfig.VERSION_NAME,
                                onNavigateToRoute = ::navigateToToolRoute,
                                onReplayHistory = { entry ->
                                    viewModel.replayHistoryEntry(entry)
                                    navigateTopLevel(NexbarRoutes.HTTP_LAB)
                                },
                                onSelectWorkspace = viewModel::setActiveWorkspace
                            )
                        }

                        composable(NexbarRoutes.TOOLS) {
                            ToolsHubScreen(
                                favoriteToolIds = settings.favoriteToolIds,
                                onToggleFavorite = viewModel::toggleFavoriteTool,
                                onOpenTool = { tool -> navigateToToolRoute(tool.route) }
                            )
                        }

                        composable(NexbarRoutes.HTTP_LAB) {
                            HttpLabScreen(
                                uiState = httpLabState,
                                defaultSaveSensitive = settings.saveSensitiveDataOptIn,
                                onUpdateConfig = viewModel::updateHttpConfig,
                                onSendRequest = { viewModel.sendHttpRequest() },
                                onCancelRequest = viewModel::cancelHttpRequest,
                                onSaveRequest = viewModel::saveCurrentRequestToWorkspace,
                                onOpenCurlImporter = { navigateToToolRoute(NexbarRoutes.CURL_IMPORTER) },
                                onInspectResponseCookies = { cookies ->
                                    pendingCookieInput = cookies
                                    navigateToToolRoute(NexbarRoutes.COOKIE_INSPECTOR)
                                }
                            )
                        }

                        composable(NexbarRoutes.HISTORY) {
                            HistoryScreen(
                                historyEntries = history,
                                onToggleFavorite = viewModel::toggleHistoryFavorite,
                                onDeleteEntry = viewModel::deleteHistoryEntry,
                                onClearHistory = viewModel::clearAllHistory,
                                onReplayRequest = { entry ->
                                    viewModel.replayHistoryEntry(entry)
                                    navigateTopLevel(NexbarRoutes.HTTP_LAB)
                                }
                            )
                        }

                        composable(NexbarRoutes.SETTINGS) {
                            SettingsScreen(
                                settings = settings,
                                appVersion = BuildConfig.VERSION_NAME,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSetAccentPreset = viewModel::setAccentPreset,
                                onSetTimeoutSeconds = viewModel::setTimeoutSeconds,
                                onSetDefaultUserAgent = viewModel::setDefaultUserAgent,
                                onSetFollowRedirects = viewModel::setFollowRedirects,
                                onSetSaveSensitiveOptIn = viewModel::setSaveSensitiveOptIn,
                                onClearHistory = viewModel::clearAllHistory,
                                onExportSettingsJson = { viewModel.settingsRepository.exportSettingsJson() }
                            )
                        }

                        composable(NexbarRoutes.URL_TOOLKIT) {
                            UrlToolkitScreen(
                                isFavorite = "url_toolkit" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("url_toolkit") },
                                onBack = { navController.popBackStack() },
                                onSendToHttpLab = { url ->
                                    viewModel.updateHttpConfig { it.copy(url = url) }
                                    navigateTopLevel(NexbarRoutes.HTTP_LAB)
                                }
                            )
                        }

                        composable(NexbarRoutes.ENCODING_LAB) {
                            EncodingLabScreen(
                                isFavorite = "encoding_lab" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("encoding_lab") },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(NexbarRoutes.HASHING_LAB) {
                            HashingLabScreen(
                                isFavorite = "hashing_lab" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("hashing_lab") },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(NexbarRoutes.JWT_INSPECTOR) {
                            JwtInspectorScreen(
                                isFavorite = "jwt_inspector" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("jwt_inspector") },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(NexbarRoutes.VIEWER_LAB) {
                            StructuredViewerScreen(
                                isFavorite = "viewer_lab" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("viewer_lab") },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(NexbarRoutes.REGEX_LAB) {
                            RegexLabScreen(
                                isFavorite = "regex_lab" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("regex_lab") },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(NexbarRoutes.DNS_LOOKUP) {
                            DnsLookupScreen(
                                isFavorite = "dns_lookup" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("dns_lookup") },
                                onBack = { navController.popBackStack() },
                                onRecordHistory = { host, summary, duration ->
                                    viewModel.recordToolHistory("dns_lookup", "DNS Lookup", host, summary, duration)
                                }
                            )
                        }

                        composable(NexbarRoutes.TLS_INSPECTOR) {
                            TlsInspectorScreen(
                                isFavorite = "tls_inspector" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("tls_inspector") },
                                onBack = { navController.popBackStack() },
                                onRecordHistory = { host, summary, duration ->
                                    viewModel.recordToolHistory("tls_inspector", "TLS Inspector", host, summary, duration)
                                }
                            )
                        }

                        composable(NexbarRoutes.SECURITY_HEADERS) {
                            SecurityHeadersScreen(
                                defaultUserAgent = settings.defaultUserAgent,
                                isFavorite = "security_headers" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("security_headers") },
                                onBack = { navController.popBackStack() },
                                onRecordHistory = { host, summary, status, duration ->
                                    viewModel.recordToolHistory("security_headers", "Header Analyzer", host, summary, duration, status)
                                }
                            )
                        }

                        composable(NexbarRoutes.REDIRECT_INSPECTOR) {
                            RedirectInspectorScreen(
                                defaultUserAgent = settings.defaultUserAgent,
                                isFavorite = "redirect_inspector" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("redirect_inspector") },
                                onBack = { navController.popBackStack() },
                                onRecordHistory = { host, summary, duration ->
                                    viewModel.recordToolHistory("redirect_inspector", "Redirect Inspector", host, summary, duration)
                                }
                            )
                        }

                        composable(NexbarRoutes.COOKIE_INSPECTOR) {
                            CookieInspectorScreen(
                                initialCookieText = pendingCookieInput,
                                lastResponseCookies = viewModel.extractSetCookieHeadersFromLastResponse(),
                                isFavorite = "cookie_inspector" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("cookie_inspector") },
                                onBack = {
                                    pendingCookieInput = ""
                                    navController.popBackStack()
                                }
                            )
                        }

                        composable(NexbarRoutes.IP_DOMAIN_INFO) {
                            IpDomainInfoScreen(
                                isFavorite = "ip_domain_info" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("ip_domain_info") },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(NexbarRoutes.CURL_IMPORTER) {
                            CurlImporterScreen(
                                isFavorite = "curl_importer" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("curl_importer") },
                                onBack = { navController.popBackStack() },
                                onImportToHttpLab = { importedConfig ->
                                    viewModel.loadConfigIntoHttpLab(
                                        importedConfig.copy(
                                            timeoutSeconds = settings.requestTimeoutSeconds
                                        ),
                                        banner = "Imported cURL command into HTTP Lab"
                                    )
                                    navigateTopLevel(NexbarRoutes.HTTP_LAB)
                                }
                            )
                        }

                        composable(NexbarRoutes.SNIPPETS) {
                            SnippetsScreen(
                                snippets = snippets,
                                activeWorkspaceId = settings.activeWorkspaceId,
                                isFavorite = "snippets" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("snippets") },
                                onSaveSnippet = viewModel::saveSnippet,
                                onDeleteSnippet = viewModel::deleteSnippet,
                                onToggleSnippetFavorite = viewModel::toggleSnippetFavorite,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable(NexbarRoutes.WORKSPACES) {
                            WorkspacesScreen(
                                workspaces = workspaces,
                                activeWorkspaceId = settings.activeWorkspaceId,
                                savedRequests = savedRequests,
                                snippets = snippets,
                                isFavorite = "workspaces" in settings.favoriteToolIds,
                                onToggleFavorite = { viewModel.toggleFavoriteTool("workspaces") },
                                onSelectWorkspace = viewModel::setActiveWorkspace,
                                onSaveWorkspace = viewModel::saveWorkspace,
                                onDeleteWorkspace = viewModel::deleteWorkspace,
                                onLoadSavedRequest = { req ->
                                    viewModel.loadSavedRequest(req)
                                    navigateTopLevel(NexbarRoutes.HTTP_LAB)
                                },
                                onDeleteSavedRequest = viewModel::deleteSavedRequest,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
