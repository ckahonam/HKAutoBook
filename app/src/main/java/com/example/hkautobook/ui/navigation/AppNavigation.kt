package com.example.hkautobook.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.hkautobook.data.local.TransactionEntity
import com.example.hkautobook.ui.MainViewModel
import com.example.hkautobook.ui.screens.AddEditSheet
import com.example.hkautobook.ui.screens.DebugLogScreen
import com.example.hkautobook.ui.screens.HomeScreen
import com.example.hkautobook.ui.screens.OnboardingScreen
import com.example.hkautobook.ui.screens.SettingsScreen
import kotlinx.coroutines.launch

enum class AppTab(val label: String, val icon: ImageVector) {
    HOME("首頁", Icons.Rounded.Home),
    LOGS("日誌", Icons.Rounded.BugReport),
    SETTINGS("設定", Icons.Rounded.Settings)
}

@Composable
fun AppNavigation(
    viewModel: MainViewModel,
    quickAddRequestId: Int = 0,
    onQuickAddHandled: () -> Unit = {},
    openUpdateRequestId: Int = 0,
    onOpenUpdateHandled: () -> Unit = {},
    onExportCsvClick: () -> Unit
) {
    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var sheetTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var skippedOnboardingThisSession by rememberSaveable { mutableStateOf(false) }
    var forceShowOnboarding by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val selectedMonth by viewModel.selectedMonth.collectAsState()
    val summary by viewModel.monthlySummary.collectAsState()
    val transactions by viewModel.filteredTransactions.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val rawNotifications by viewModel.rawNotifications.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()
    val isListeningEnabled by viewModel.isListeningEnabled.collectAsState()
    val isKeepAliveEnabled by viewModel.isKeepAliveEnabled.collectAsState()
    val keepAliveRestoreHours by viewModel.keepAliveRestoreHours.collectAsState()
    val treatTopUpAsTransfer by viewModel.treatTopUpAsTransfer.collectAsState()
    val isAllowAllApps by viewModel.isAllowAllApps.collectAsState()
    val blacklistedPackages by viewModel.blacklistedPackages.collectAsState()
    val customExclusionKeywords by viewModel.customExclusionKeywords.collectAsState()
    val transactionRetentionYears by viewModel.transactionRetentionYears.collectAsState()
    val isLogOnlyTransactionLike by viewModel.isLogOnlyTransactionLike.collectAsState()
    val isAutoUpdateFxRates by viewModel.isAutoUpdateFxRates.collectAsState()
    val cachedFxRates by viewModel.cachedFxRates.collectAsState()
    val lastFxUpdateMs by viewModel.lastFxUpdateMs.collectAsState()
    val isRefreshingFx by viewModel.isRefreshingFx.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val updateDownloadProgress by viewModel.updateDownloadProgress.collectAsState()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
    val isNotifyAppUpdates by viewModel.isNotifyAppUpdates.collectAsState()
    val lastUpdateCheckMs by viewModel.lastUpdateCheckMs.collectAsState()
    val enabledPackages by viewModel.enabledPackages.collectAsState()
    val message by viewModel.message.collectAsState()

    val recentSeenApps = remember(rawNotifications) {
        rawNotifications
            .distinctBy { it.packageName }
            .map { it.packageName to it.appName }
            .sortedBy { it.second.lowercase() }
    }

    LaunchedEffect(quickAddRequestId) {
        if (quickAddRequestId > 0) {
            skippedOnboardingThisSession = true
            forceShowOnboarding = false
            currentTab = AppTab.HOME
            sheetTransaction = null
            showSheet = true
            onQuickAddHandled()
        }
    }

    LaunchedEffect(openUpdateRequestId) {
        if (openUpdateRequestId > 0) {
            skippedOnboardingThisSession = true
            forceShowOnboarding = false
            currentTab = AppTab.HOME
            onOpenUpdateHandled()
        }
    }

    LaunchedEffect(message) {
        val currentMsg = message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(currentMsg, duration = SnackbarDuration.Short)
        viewModel.clearMessage()
    }

    val shouldShowOnboarding = forceShowOnboarding ||
        (!permissionStatus.notificationListenerGranted && !skippedOnboardingThisSession)

    if (shouldShowOnboarding) {
        OnboardingScreen(
            permissionStatus = permissionStatus,
            onRefreshPermissions = viewModel::refreshPermissions,
            onSkipThisTime = {
                skippedOnboardingThisSession = true
                forceShowOnboarding = false
            },
            onFinish = {
                skippedOnboardingThisSession = true
                forceShowOnboarding = false
            }
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        when (currentTab) {
            AppTab.HOME -> {
                androidx.compose.foundation.layout.Box(modifier = contentModifier) {
                    HomeScreen(
                        selectedMonth = selectedMonth,
                        summary = summary,
                        transactions = transactions,
                        searchQuery = searchQuery,
                        isNotificationListenerEnabled = permissionStatus.notificationListenerGranted,
                        availableUpdate = availableUpdate,
                        updateDownloadProgress = updateDownloadProgress,
                        onInstallUpdateClick = viewModel::downloadAndInstallUpdate,
                        onPreviousMonth = viewModel::previousMonth,
                        onNextMonth = viewModel::nextMonth,
                        onSearchQueryChange = viewModel::setSearchQuery,
                        onOpenSettingsForPermission = { currentTab = AppTab.SETTINGS },
                        onAddClick = {
                            sheetTransaction = null
                            showSheet = true
                        },
                        onEditTransaction = { tx ->
                            sheetTransaction = tx
                            showSheet = true
                        },
                        onDeleteTransaction = { tx ->
                            viewModel.deleteTransaction(tx)
                            scope.launch {
                                val res = snackbarHostState.showSnackbar(
                                    message = "已刪除「${tx.merchant}」",
                                    actionLabel = "復原",
                                    duration = SnackbarDuration.Short
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.undoDelete()
                                } else {
                                    viewModel.clearLastDeleted()
                                }
                            }
                        }
                    )
                }
            }

            AppTab.LOGS -> {
                androidx.compose.foundation.layout.Box(modifier = contentModifier) {
                    DebugLogScreen(
                        rawNotifications = rawNotifications,
                        blacklistedPackages = blacklistedPackages,
                        onSimulateSample = viewModel::simulateNotification,
                        onConvertToTransaction = { log ->
                            sheetTransaction = viewModel.buildPrefillFromRawLog(log)
                            showSheet = true
                        },
                        onToggleBlacklist = viewModel::togglePackageBlacklisted,
                        onCopiedNotice = {
                            viewModel.postMessage("已複製通知文字，方便新增規則")
                        }
                    )
                }
            }

            AppTab.SETTINGS -> {
                androidx.compose.foundation.layout.Box(modifier = contentModifier) {
                    SettingsScreen(
                        permissionStatus = permissionStatus,
                        isListeningEnabled = isListeningEnabled,
                        isKeepAliveEnabled = isKeepAliveEnabled,
                        keepAliveRestoreHours = keepAliveRestoreHours,
                        treatTopUpAsTransfer = treatTopUpAsTransfer,
                        isAllowAllApps = isAllowAllApps,
                        blacklistedPackages = blacklistedPackages,
                        recentSeenApps = recentSeenApps,
                        customExclusionKeywords = customExclusionKeywords,
                        transactionRetentionYears = transactionRetentionYears,
                        isLogOnlyTransactionLike = isLogOnlyTransactionLike,
                        isAutoUpdateFxRates = isAutoUpdateFxRates,
                        cachedFxRates = cachedFxRates,
                        lastFxUpdateMs = lastFxUpdateMs,
                        isRefreshingFx = isRefreshingFx,
                        currentVersionName = viewModel.currentVersionName,
                        availableUpdate = availableUpdate,
                        updateDownloadProgress = updateDownloadProgress,
                        isCheckingUpdate = isCheckingUpdate,
                        isNotifyAppUpdates = isNotifyAppUpdates,
                        lastUpdateCheckMs = lastUpdateCheckMs,
                        enabledPackages = enabledPackages,
                        onToggleListening = viewModel::toggleListening,
                        onToggleKeepAlive = viewModel::toggleKeepAlive,
                        onSelectKeepAliveRestoreHours = viewModel::setKeepAliveRestoreHours,
                        onToggleTreatTopUpAsTransfer = viewModel::setTreatTopUpAsTransfer,
                        onToggleAllowAllApps = viewModel::toggleAllowAllApps,
                        onTogglePackageBlacklisted = viewModel::togglePackageBlacklisted,
                        onAddCustomExclusionKeywords = viewModel::addCustomExclusionKeywords,
                        onRemoveCustomExclusionKeyword = viewModel::removeCustomExclusionKeyword,
                        onSelectTransactionRetentionYears = viewModel::setTransactionRetentionYears,
                        onToggleLogOnlyTransactionLike = viewModel::toggleLogOnlyTransactionLike,
                        onToggleAutoUpdateFxRates = viewModel::toggleAutoUpdateFxRates,
                        onRefreshFxRatesNow = viewModel::refreshFxRatesNow,
                        onCheckForUpdatesNow = viewModel::checkForUpdatesNow,
                        onToggleNotifyAppUpdates = viewModel::toggleNotifyAppUpdates,
                        onInstallUpdateClick = viewModel::downloadAndInstallUpdate,
                        onTogglePackage = viewModel::togglePackage,
                        onResetWhitelist = viewModel::resetWhitelist,
                        onReopenOnboarding = { forceShowOnboarding = true },
                        onExportCsvClick = onExportCsvClick,
                        onClearAllData = viewModel::clearAllData,
                        onRefreshPermissions = viewModel::refreshPermissions
                    )
                }
            }
        }
    }

    if (showSheet) {
        AddEditSheet(
            initial = sheetTransaction,
            onDismiss = { showSheet = false },
            onSave = { tx ->
                viewModel.saveTransaction(tx)
                showSheet = false
            },
            onDelete = if (sheetTransaction != null && sheetTransaction?.id != 0L) { tx ->
                viewModel.deleteTransaction(tx)
                showSheet = false
                scope.launch {
                    val res = snackbarHostState.showSnackbar(
                        message = "已刪除「${tx.merchant}」",
                        actionLabel = "復原",
                        duration = SnackbarDuration.Short
                    )
                    if (res == SnackbarResult.ActionPerformed) {
                        viewModel.undoDelete()
                    } else {
                        viewModel.clearLastDeleted()
                    }
                }
            } else null
        )
    }
}
