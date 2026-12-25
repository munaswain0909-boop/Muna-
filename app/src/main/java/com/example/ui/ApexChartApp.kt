package com.example.ui

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.DrawerModule
import com.example.data.model.SubPaneType
import com.example.ui.auth.signOutUser
import com.example.ui.components.AiCopilotSheet
import com.example.ui.components.AlertsSheet
import com.example.ui.components.ApiSettingsModal
import com.example.ui.components.ChartTypeSheet
import com.example.ui.components.ColorCustomizerSheet
import com.example.ui.components.DomLadder
import com.example.ui.components.DrawingToolsSheet
import com.example.ui.components.EconomicCalendarSheet
import com.example.ui.components.IndicatorsSheet
import com.example.ui.components.LiveNewsSheet
import com.example.ui.components.MultiChartSheet
import com.example.ui.components.PaperTradingSheet
import com.example.ui.components.ScriptEditorSheet
import com.example.ui.components.SearchFormulaDialog
import com.example.ui.components.TimeframePickerSheet
import com.example.ui.screens.ChartScreen
import com.example.ui.screens.HeatmapScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ScreenerIdeasScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.ApexChartTheme
import com.example.ui.theme.LocalApexPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApexChartApp(currentUserId: String) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val vm: MainTerminalViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer { MainTerminalViewModel(app, currentUserId) }
        }
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHost = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHost.showSnackbar(msg)
            vm.clearToast()
        }
    }

    ApexChartTheme(
        preset = state.themePreset,
        customChartBgColor = state.candleStyle.customChartBgColor
    ) {
        val palette = LocalApexPalette.current

        // Right-side slide-over drawer triggered by top-right 3-dots menu (⋮)
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = drawerState.isOpen,
                drawerContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        ModalDrawerSheet(
                            drawerContainerColor = palette.panelSurface,
                            modifier = Modifier.width(304.dp).fillMaxHeight()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Institutional Modules", style = MaterialTheme.typography.titleMedium, color = palette.textPrimary)
                                    Text("ApexChart Pro Terminal", style = MaterialTheme.typography.labelSmall, color = palette.accentCyan)
                                }
                                IconButton(onClick = { scope.launch { drawerState.close() } }) {
                                    Icon(Icons.Rounded.Close, "Close drawer", tint = palette.textPrimary)
                                }
                            }
                            LazyColumn(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(DrawerModule.entries) { module ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = palette.cardSurface,
                                        border = BorderStroke(0.5.dp, palette.borderColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                scope.launch { drawerState.close() }
                                                if (module == DrawerModule.BAR_REPLAY) {
                                                    vm.selectTab(TerminalTab.CHART)
                                                    vm.toggleBarReplay()
                                                } else {
                                                    vm.openModal(module)
                                                }
                                            }
                                            .testTag("drawer_module_${module.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(iconForModule(module), null, tint = palette.accentCyan, modifier = Modifier.size(22.dp))
                                            Spacer(Modifier.width(12.dp))
                                            Column {
                                                Text(module.title, style = MaterialTheme.typography.titleSmall, color = palette.textPrimary)
                                                Text(module.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                                            }
                                        }
                                    }
                                }
                                item { Spacer(Modifier.height(16.dp)) }
                            }
                        }
                    }
                }
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Scaffold(
                        containerColor = palette.chartBackground,
                        snackbarHost = { SnackbarHost(snackbarHost) },
                        topBar = {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = palette.panelSurface,
                                    titleContentColor = palette.textPrimary
                                ),
                                title = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("ApexChart", style = MaterialTheme.typography.titleMedium)
                                        Surface(
                                            color = palette.bullColor.copy(alpha = 0.16f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                if (state.isUsingCoinGlassPro) "CG PRO" else "LIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.bullColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { vm.setShowSearchDialog(true) },
                                        modifier = Modifier.testTag("top_search_btn")
                                    ) {
                                        Icon(Icons.Rounded.Search, contentDescription = "Search pairs & formulas", tint = palette.textPrimary)
                                    }
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("top_more_menu_btn")
                                    ) {
                                        Icon(Icons.Rounded.MoreVert, contentDescription = "Institutional modules menu", tint = palette.textPrimary)
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            NavigationBar(
                                containerColor = palette.panelSurface,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                TerminalTab.entries.forEach { tab ->
                                    val sel = tab == state.activeTab
                                    NavigationBarItem(
                                        selected = sel,
                                        onClick = { vm.selectTab(tab) },
                                        icon = { Icon(iconForTab(tab), contentDescription = tab.label) },
                                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = palette.accentCyan,
                                            selectedTextColor = palette.accentCyan,
                                            indicatorColor = palette.accentCyan.copy(alpha = 0.16f),
                                            unselectedIconColor = palette.textMuted,
                                            unselectedTextColor = palette.textMuted
                                        ),
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            when (state.activeTab) {
                                TerminalTab.WATCHLIST -> WatchlistScreen(
                                    state = state,
                                    onSelectInstrument = { vm.selectInstrument(it, switchTab = true) },
                                    onPlotFormula = { vm.addCustomFormula(it) }
                                )
                                TerminalTab.CHART -> ChartScreen(
                                    state = state,
                                    onSelectTimeframe = vm::selectTimeframe,
                                    onOpenTimeframeSheet = { vm.setShowTimeframeSheet(true) },
                                    onOpenChartTypeSheet = { vm.setShowChartTypeSheet(true) },
                                    onOpenIndicatorsSheet = { vm.setShowIndicatorsSheet(true) },
                                    onOpenDrawingSheet = { vm.setShowDrawingSheet(true) },
                                    onToggleOverlay = vm::toggleOverlay,
                                    onCycleSubPane = {
                                        val all = SubPaneType.entries
                                        val next = all[(all.indexOf(state.subPane) + 1) % all.size]
                                        vm.setSubPane(next)
                                    },
                                    onSelectTool = vm::selectDrawingTool,
                                    onAddDrawing = vm::addDrawing,
                                    onQuickTrade = { side -> vm.placePaperOrder(side, 1000.0, 10.0, 1.5, 3.0) },
                                    onToggleReplay = vm::toggleBarReplay,
                                    onStepReplay = vm::stepBarReplay,
                                    onOpenAi = { vm.openModal(DrawerModule.AI_COPILOT) },
                                    onOpenSearch = { vm.setShowSearchDialog(true) }
                                )
                                TerminalTab.HEATMAP -> HeatmapScreen(
                                    state = state,
                                    onOpenApiSettings = { vm.openModal(DrawerModule.API_SETTINGS) }
                                )
                                TerminalTab.SCREENER -> ScreenerIdeasScreen(
                                    state = state,
                                    onSelectInstrument = { vm.selectInstrument(it, switchTab = true) },
                                    onPublishIdea = vm::publishIdea,
                                    onLikeIdea = vm::likeIdea
                                )
                                TerminalTab.PROFILE -> ProfileScreen(
                                    state = state,
                                    copyTraders = vm.copyTraders,
                                    onToggleFollow = vm::toggleFollowTrader,
                                    onSignOut = { signOutUser(credentialManager, scope) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- Sheets & Modals ---
        if (state.showDrawingSheet) {
            DrawingToolsSheet(
                activeTool = state.activeDrawingTool,
                favorites = state.favoriteToolNames,
                drawings = state.drawings,
                magnetMode = state.magnetMode,
                stayInDrawing = state.stayInDrawingMode,
                lockAll = state.lockAllDrawings,
                hideAll = state.hideAllDrawings,
                onDismiss = { vm.setShowDrawingSheet(false) },
                onSelectTool = vm::selectDrawingTool,
                onToggleFavorite = vm::toggleFavoriteTool,
                onCycleMagnet = vm::cycleMagnetMode,
                onToggleStay = vm::toggleStayInDrawing,
                onToggleLockAll = vm::toggleLockAllDrawings,
                onToggleHideAll = vm::toggleHideAllDrawings,
                onUndo = vm::undoDrawing,
                onRedo = vm::redoDrawing,
                onToggleDrawingVisible = vm::toggleDrawingVisibility,
                onToggleDrawingLock = vm::toggleDrawingLock,
                onDeleteDrawing = vm::deleteDrawing
            )
        }
        if (state.showTimeframeSheet) {
            TimeframePickerSheet(state.selectedTimeframe, vm::selectTimeframe) { vm.setShowTimeframeSheet(false) }
        }
        if (state.showChartTypeSheet) {
            ChartTypeSheet(state.selectedChartType, vm::selectChartType) { vm.setShowChartTypeSheet(false) }
        }
        if (state.showIndicatorsSheet) {
            IndicatorsSheet(state.enabledIndicators, vm::toggleIndicator) { vm.setShowIndicatorsSheet(false) }
        }
        if (state.showSearchDialog) {
            SearchFormulaDialog(
                markets = state.markets,
                onSelect = { vm.selectInstrument(it, switchTab = true) },
                onPlotFormula = vm::addCustomFormula,
                onDismiss = { vm.setShowSearchDialog(false) }
            )
        }

        when (state.activeModal) {
            DrawerModule.DOM -> androidx.compose.material3.ModalBottomSheet(
                onDismissRequest = { vm.openModal(null) },
                containerColor = palette.panelSurface
            ) {
                Box(Modifier.height(500.dp).padding(12.dp)) {
                    DomLadder(state.orderBook, state.selectedInstrument.priceDecimals, compact = false)
                }
            }
            DrawerModule.API_SETTINGS -> ApiSettingsModal(
                currentKey = state.coinGlassApiKey,
                statusText = state.coinGlassStatus,
                onSave = vm::saveCoinGlassApiKey,
                onDismiss = { vm.openModal(null) }
            )
            DrawerModule.COLOR_CUSTOMIZER -> ColorCustomizerSheet(
                preset = state.themePreset,
                candleStyle = state.candleStyle,
                onSelectPreset = vm::setThemePreset,
                onUpdateStyle = vm::updateCandleStyle,
                onDismiss = { vm.openModal(null) }
            )
            DrawerModule.AI_COPILOT -> AiCopilotSheet(
                symbol = state.selectedInstrument.symbol,
                timeframe = state.selectedTimeframe.label,
                aiState = state.aiState,
                onRunScan = vm::runAiChartScan,
                onApplyToChart = vm::applyAiLevelsToChart,
                onDismiss = { vm.openModal(null) }
            )
            DrawerModule.PAPER_TRADING -> PaperTradingSheet(
                symbol = state.selectedInstrument.symbol,
                price = state.selectedInstrument.price,
                balance = state.profile?.virtualBalance ?: 100000.0,
                trades = state.paperTrades,
                onPlaceOrder = vm::placePaperOrder,
                onCloseTrade = vm::closePaperTrade,
                onDismiss = { vm.openModal(null) }
            )
            DrawerModule.ALERTS -> AlertsSheet(
                symbol = state.selectedInstrument.symbol,
                currentPrice = state.selectedInstrument.price,
                alerts = state.alerts,
                onCreate = vm::createAlert,
                onDelete = vm::deleteAlert,
                onDismiss = { vm.openModal(null) }
            )
            DrawerModule.SCRIPT_EDITOR -> ScriptEditorSheet(
                script = state.customScript,
                onSaveAndApply = vm::saveCustomScript,
                onDismiss = { vm.openModal(null) }
            )
            DrawerModule.MULTI_CHART -> MultiChartSheet(
                current = state.multiChartPanes,
                onSelect = vm::setMultiChartPanes,
                onDismiss = { vm.openModal(null) }
            )
            DrawerModule.ECONOMIC_CALENDAR -> EconomicCalendarSheet(vm.economicEvents) { vm.openModal(null) }
            DrawerModule.NEWS_FEED -> LiveNewsSheet(vm.newsFeed) { vm.openModal(null) }
            else -> Unit
        }
    }
}

private fun iconForTab(tab: TerminalTab): ImageVector = when (tab) {
    TerminalTab.WATCHLIST -> Icons.Rounded.ShowChart
    TerminalTab.CHART -> Icons.Rounded.CandlestickChart
    TerminalTab.HEATMAP -> Icons.Rounded.Whatshot
    TerminalTab.SCREENER -> Icons.Rounded.Layers
    TerminalTab.PROFILE -> Icons.Rounded.AccountCircle
}

private fun iconForModule(m: DrawerModule): ImageVector = when (m) {
    DrawerModule.DOM -> Icons.Rounded.TableRows
    DrawerModule.ECONOMIC_CALENDAR -> Icons.Rounded.CalendarMonth
    DrawerModule.NEWS_FEED -> Icons.Rounded.Newspaper
    DrawerModule.SCRIPT_EDITOR -> Icons.Rounded.Code
    DrawerModule.MULTI_CHART -> Icons.Rounded.GridView
    DrawerModule.BAR_REPLAY -> Icons.Rounded.PlayCircle
    DrawerModule.PAPER_TRADING -> Icons.Rounded.ShowChart
    DrawerModule.AI_COPILOT -> Icons.Rounded.AutoAwesome
    DrawerModule.ALERTS -> Icons.Rounded.NotificationsActive
    DrawerModule.COLOR_CUSTOMIZER -> Icons.Rounded.Palette
    DrawerModule.API_SETTINGS -> Icons.Rounded.Key
}
