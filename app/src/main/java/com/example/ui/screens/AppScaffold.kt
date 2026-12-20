package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppLanguage
import com.example.core.AppStrings
import com.example.core.TtsSpeakerManager
import com.example.ui.components.SkillGramTopBar
import com.example.viewmodel.BusinessViewModel
import com.example.viewmodel.ExchangeViewModel
import com.example.viewmodel.FormsViewModel
import kotlinx.coroutines.launch

enum class SkillGramTab(val testTag: String) {
    HOME("nav_home"),
    BUSINESS("nav_business"),
    FORMS("nav_forms"),
    EXCHANGE("nav_exchange")
}

private data class NavItem(
    val tab: SkillGramTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun SkillGramAppScaffold(
    currentUserId: String,
    userDisplayName: String,
    language: AppLanguage,
    strings: AppStrings,
    businessViewModel: BusinessViewModel,
    formsViewModel: FormsViewModel,
    exchangeViewModel: ExchangeViewModel,
    onLanguageSelected: (AppLanguage) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val ttsManager = remember(context) { TtsSpeakerManager(context) }
    val activeTtsKey by ttsManager.activeKey.collectAsStateWithLifecycle()
    val metrics by exchangeViewModel.metricsState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(SkillGramTab.HOME) }

    DisposableEffect(ttsManager) {
        onDispose { ttsManager.release() }
    }

    // Stop active speech cleanly when switching tabs
    val selectTab: (SkillGramTab) -> Unit = { target ->
        if (target != currentTab) {
            ttsManager.stop()
            currentTab = target
        }
    }

    // Back press on secondary tabs returns to Home
    BackHandler(enabled = currentTab != SkillGramTab.HOME) {
        selectTab(SkillGramTab.HOME)
    }

    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.showSnackbar(message)
        }
    }

    val toggleSpeak: (String, String) -> Unit = { key, text ->
        val ok = ttsManager.toggleSpeak(key, text, language)
        if (!ok) {
            showMessage(strings.ttsUnavailable)
        }
    }

    val navItems = remember(strings) {
        listOf(
            NavItem(SkillGramTab.HOME, strings.navHome, Icons.Rounded.Home, Icons.Outlined.Home),
            NavItem(SkillGramTab.BUSINESS, strings.navBusiness, Icons.Rounded.Storefront, Icons.Outlined.Storefront),
            NavItem(SkillGramTab.FORMS, strings.navForms, Icons.Rounded.Description, Icons.Outlined.Description),
            NavItem(SkillGramTab.EXCHANGE, strings.navExchange, Icons.Rounded.Groups, Icons.Outlined.Groups)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                SkillGramTopBar(
                    language = language,
                    strings = strings,
                    userDisplayName = userDisplayName,
                    onLanguageSelected = { newLang ->
                        ttsManager.stop()
                        onLanguageSelected(newLang)
                    },
                    onSignOut = {
                        ttsManager.stop()
                        onSignOut()
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        tonalElevation = 3.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { item ->
                            val selected = currentTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(item.tab.testTag)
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navItems.forEach { item ->
                            val selected = currentTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(item.tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(targetState = currentTab, label = "main_tab") { tab ->
                        when (tab) {
                            SkillGramTab.HOME -> HomeScreen(
                                strings = strings,
                                metrics = metrics,
                                onOpenBusiness = { selectTab(SkillGramTab.BUSINESS) },
                                onOpenForms = { selectTab(SkillGramTab.FORMS) },
                                onOpenExchange = { selectTab(SkillGramTab.EXCHANGE) }
                            )
                            SkillGramTab.BUSINESS -> BusinessScreen(
                                viewModel = businessViewModel,
                                language = language,
                                strings = strings,
                                activeTtsKey = activeTtsKey,
                                onToggleSpeak = toggleSpeak,
                                onShowMessage = showMessage
                            )
                            SkillGramTab.FORMS -> FormsScreen(
                                viewModel = formsViewModel,
                                language = language,
                                strings = strings,
                                activeTtsKey = activeTtsKey,
                                onToggleSpeak = toggleSpeak,
                                onShowMessage = showMessage
                            )
                            SkillGramTab.EXCHANGE -> ExchangeScreen(
                                viewModel = exchangeViewModel,
                                currentUserId = currentUserId,
                                language = language,
                                strings = strings,
                                activeTtsKey = activeTtsKey,
                                onToggleSpeak = toggleSpeak,
                                onShowMessage = showMessage
                            )
                        }
                    }
                }
            }
        }
    }
}
