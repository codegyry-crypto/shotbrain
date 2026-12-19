package com.example.shotbrain.navigation

import android.app.Activity
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.shotbrain.R
import com.example.shotbrain.data.update.AppUpdateState
import com.example.shotbrain.di.AppContainer
import com.example.shotbrain.ui.cleanup.CleanupScreen
import com.example.shotbrain.ui.cleanup.CleanupViewModel
import com.example.shotbrain.ui.detail.DetailScreen
import com.example.shotbrain.ui.feed.FeedScreen
import com.example.shotbrain.ui.feed.FeedViewModel
import com.example.shotbrain.ui.permissions.MediaAccessLevel
import com.example.shotbrain.ui.permissions.MediaPermissions
import com.example.shotbrain.ui.settings.SettingsScreen
import com.example.shotbrain.ui.settings.SettingsViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private data class TopLevelTab(
    val route: NavKey,
    val labelRes: Int,
    val outlinedIcon: ImageVector,
    val filledIcon: ImageVector,
)

private val topLevelTabs = listOf(
    TopLevelTab(FeedRoute, R.string.nav_feed, Icons.Outlined.PhotoLibrary, Icons.Filled.PhotoLibrary),
    TopLevelTab(CleanupRoute, R.string.nav_cleanup, Icons.Outlined.DeleteSweep, Icons.Filled.DeleteSweep),
    TopLevelTab(SettingsRoute, R.string.nav_settings, Icons.Outlined.Settings, Icons.Filled.Settings),
)

private data class PendingTrashAction(
    val screenshotIds: List<Long>,
    val toTrash: Boolean,
    val popDetailOnSuccess: Boolean,
)

sealed interface ArchiveLaunchCommand {
    data class FocusSearch(val nonce: Long) : ArchiveLaunchCommand
    data class OpenCleanup(val nonce: Long) : ArchiveLaunchCommand
    data class OpenScreenshot(val screenshotId: Long) : ArchiveLaunchCommand
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ArchiveNavHost(
    container: AppContainer,
    pendingCommand: StateFlow<ArchiveLaunchCommand?> = remember { MutableStateFlow(null) },
    onConsumeCommand: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStack = rememberNavBackStack(FeedRoute)
    val currentRoute = backStack.lastOrNull() ?: FeedRoute
    val showBottomBar = currentRoute is FeedRoute || currentRoute is CleanupRoute || currentRoute is SettingsRoute

    val movedToTrashText = stringResource(R.string.snackbar_moved_to_trash)
    val restoredText = stringResource(R.string.snackbar_restored)
    val undoLabel = stringResource(R.string.action_undo)
    val backupFailedText = stringResource(R.string.snackbar_backup_failed)

    var pendingTrash by remember { mutableStateOf<PendingTrashAction?>(null) }
    var searchFocusNonce by remember { mutableIntStateOf(0) }

    val updateState by container.updateCoordinator.state.collectAsStateWithLifecycle()
    val updateBannerDismissed by container.updateCoordinator.bannerDismissed.collectAsStateWithLifecycle()
    val availableUpdateVersion = if (!updateBannerDismissed) {
        (updateState as? AppUpdateState.Available)?.release?.version
    } else {
        null
    }

    LaunchedEffect(Unit) {
        if (container.preferences.currentSettings().autoCheckUpdates) {
            container.updateCoordinator.checkOnceSilently()
        }
    }

    val launchCmd by pendingCommand.collectAsStateWithLifecycle()
    LaunchedEffect(launchCmd) {
        when (val cmd = launchCmd) {
            is ArchiveLaunchCommand.FocusSearch -> {
                backStack.clear()
                backStack.add(FeedRoute)
                searchFocusNonce++
                onConsumeCommand()
            }

            is ArchiveLaunchCommand.OpenCleanup -> {
                backStack.clear()
                backStack.add(FeedRoute)
                backStack.add(CleanupRoute)
                onConsumeCommand()
            }

            is ArchiveLaunchCommand.OpenScreenshot -> {
                backStack.add(DetailRoute(cmd.screenshotId))
                onConsumeCommand()
            }

            null -> Unit
        }
    }

    lateinit var launchTrashRequest: (List<Long>, Boolean, Boolean) -> Unit

    val trashIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        val action = pendingTrash ?: return@rememberLauncherForActivityResult
        pendingTrash = null
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                container.trashManager.confirmTrashStateFromMediaStore(
                    screenshotIds = action.screenshotIds,
                    expectedTrashed = action.toTrash,
                )
                if (action.popDetailOnSuccess && backStack.lastOrNull() is DetailRoute) {
                    backStack.removeLastOrNull()
                }
                if (action.toTrash) {
                    val outcome = snackbarHostState.showSnackbar(
                        message = movedToTrashText,
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Long,
                    )
                    if (outcome == SnackbarResult.ActionPerformed) {
                        launchTrashRequest(action.screenshotIds, false, false)
                    }
                } else {
                    snackbarHostState.showSnackbar(restoredText)
                }
            }
        }
    }

    launchTrashRequest = { ids, toTrash, popDetail ->
        if (ids.isNotEmpty()) {
            scope.launch {
                val prepared = container.trashManager.prepareTrashRequest(ids, trash = toTrash)
                if (prepared.intentSender != null) {
                    pendingTrash = PendingTrashAction(
                        screenshotIds = prepared.mediaStoreScreenshotIds,
                        toTrash = toTrash,
                        popDetailOnSuccess = popDetail,
                    )
                    trashIntentLauncher.launch(IntentSenderRequest.Builder(prepared.intentSender).build())
                } else {
                    if (popDetail && backStack.lastOrNull() is DetailRoute) {
                        backStack.removeLastOrNull()
                    }
                    if (toTrash) {
                        val outcome = snackbarHostState.showSnackbar(
                            message = movedToTrashText,
                            actionLabel = undoLabel,
                            duration = SnackbarDuration.Long,
                        )
                        if (outcome == SnackbarResult.ActionPerformed) {
                            launchTrashRequest(ids, false, false)
                        }
                    } else {
                        snackbarHostState.showSnackbar(restoredText)
                    }
                }
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val msg = runCatching {
                    val count = container.backupManager.exportToUri(uri)
                    context.getString(R.string.snackbar_backup_exported, count)
                }.getOrElse { backupFailedText }
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val msg = runCatching {
                    val count = container.backupManager.importFromUri(uri)
                    context.getString(R.string.snackbar_backup_imported, count)
                }.getOrElse { backupFailedText }
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp,
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    if (!selected) {
                                        backStack.clear()
                                        backStack.add(FeedRoute)
                                        if (tab.route != FeedRoute) {
                                            backStack.add(tab.route)
                                        }
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.filledIcon else tab.outlinedIcon,
                                        contentDescription = null,
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.removeLastOrNull() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                entryProvider = entryProvider {
                    entry<FeedRoute> {
                        val lifecycleOwner = LocalLifecycleOwner.current
                        var deniedAttempts by remember { mutableIntStateOf(0) }
                        val viewModel: FeedViewModel = viewModel(
                            factory = FeedViewModel.factory(
                                repository = container.mediaRepository,
                                indexingCoordinator = container.indexingCoordinator,
                                indexScheduler = container.indexScheduler,
                            ),
                        )
                        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                        val permissionLauncher = rememberLauncherForActivityResult(
                            contract = ActivityResultContracts.RequestMultiplePermissions(),
                        ) {
                            val level = MediaPermissions.checkAccess(context)
                            if (level == MediaAccessLevel.NONE) {
                                deniedAttempts++
                            } else {
                                deniedAttempts = 0
                            }
                            viewModel.onAccessUpdated(level)
                        }

                        DisposableEffect(lifecycleOwner, context) {
                            val observer = LifecycleEventObserver { _, event ->
                                if (event == Lifecycle.Event.ON_RESUME) {
                                    viewModel.onAccessUpdated(MediaPermissions.checkAccess(context))
                                }
                            }
                            lifecycleOwner.lifecycle.addObserver(observer)
                            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                        }

                        FeedScreen(
                            state = uiState,
                            onQueryChange = viewModel::onQueryChange,
                            onFilterChange = viewModel::onFilterChange,
                            onDateFilterChange = viewModel::onDateFilterChange,
                            onResetFilters = viewModel::onResetFilters,
                            onScreenshotClick = { id -> backStack.add(DetailRoute(id)) },
                            onRequestPermission = {
                                if (deniedAttempts >= 2) {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        "package:${context.packageName}".toUri(),
                                    )
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: android.content.ActivityNotFoundException) {
                                        // Ignore if system settings activity is unavailable.
                                    }
                                } else {
                                    permissionLauncher.launch(MediaPermissions.requiredPermissions())
                                }
                            },
                            onSelectMorePhotos = {
                                permissionLauncher.launch(MediaPermissions.requiredPermissions())
                            },
                            onToggleIndexingPause = viewModel::onToggleIndexingPause,
                            onRetry = viewModel::syncGallery,
                            availableUpdateVersion = availableUpdateVersion,
                            onOpenUpdate = {
                                backStack.clear()
                                backStack.add(FeedRoute)
                                backStack.add(SettingsRoute)
                            },
                            onDismissUpdate = container.updateCoordinator::dismissBanner,
                            autoFocusSearchNonce = searchFocusNonce,
                        )
                    }

                    entry<DetailRoute> { route ->
                        val screenshot by container.mediaRepository
                            .observeScreenshot(route.screenshotId)
                            .collectAsStateWithLifecycle(initialValue = null)

                        DetailScreen(
                            screenshot = screenshot,
                            onBack = { backStack.removeLastOrNull() },
                            onTogglePin = { pinned ->
                                scope.launch { container.mediaRepository.togglePin(route.screenshotId, pinned) }
                            },
                            onChangeCategory = { category ->
                                scope.launch { container.mediaRepository.setManualCategory(route.screenshotId, category) }
                            },
                            onNoteChange = { note ->
                                scope.launch { container.mediaRepository.updateUserNote(route.screenshotId, note) }
                            },
                            onAddTag = { tagName ->
                                scope.launch { container.mediaRepository.addTag(route.screenshotId, tagName) }
                            },
                            onRemoveTag = { tagId ->
                                scope.launch { container.mediaRepository.removeTag(route.screenshotId, tagId) }
                            },
                            onRescan = {
                                scope.launch { container.mediaRepository.requestReindex(route.screenshotId) }
                            },
                            onMoveToTrash = {
                                launchTrashRequest(listOf(route.screenshotId), true, true)
                            },
                        )
                    }

                    entry<CleanupRoute> {
                        val viewModel: CleanupViewModel = viewModel(
                            factory = CleanupViewModel.factory(
                                screenshotDao = container.database.screenshotDao(),
                                preferences = container.preferences,
                            ),
                        )
                        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                        CleanupScreen(
                            state = uiState,
                            onModeChange = viewModel::onModeChange,
                            onReasonChange = viewModel::onReasonChange,
                            onTrashIds = { ids ->
                                viewModel.clearSelection()
                                launchTrashRequest(ids, true, false)
                            },
                            onSkip = viewModel::onSkip,
                            onPinAndKeep = viewModel::onPinAndKeep,
                            onToggleSelect = viewModel::onToggleSelect,
                            onSelectAllVisible = viewModel::onSelectAllVisible,
                            onOpenScreenshot = { id -> backStack.add(DetailRoute(id)) },
                        )
                    }

                    entry<SettingsRoute> {
                        val lifecycleOwner = LocalLifecycleOwner.current
                        val viewModel: SettingsViewModel = viewModel(
                            factory = SettingsViewModel.factory(
                                screenshotDao = container.database.screenshotDao(),
                                preferences = container.preferences,
                                scanner = container.mediaStoreScanner,
                                indexScheduler = container.indexScheduler,
                                indexingCoordinator = container.indexingCoordinator,
                                updateCoordinator = container.updateCoordinator,
                                databaseSizeProvider = container::databaseSizeBytes,
                            ),
                        )
                        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                        DisposableEffect(lifecycleOwner) {
                            val observer = LifecycleEventObserver { _, event ->
                                if (event == Lifecycle.Event.ON_RESUME) {
                                    viewModel.refreshFolders()
                                }
                            }
                            lifecycleOwner.lifecycle.addObserver(observer)
                            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                        }

                        SettingsScreen(
                            state = uiState,
                            onToggleChargingOnly = viewModel::onToggleChargingOnly,
                            onToggleSemanticSearch = viewModel::onToggleSemanticSearch,
                            onToggleAutoCheckUpdates = viewModel::onToggleAutoCheckUpdates,
                            onCheckUpdates = viewModel::onCheckUpdates,
                            onDownloadUpdate = viewModel::onDownloadUpdate,
                            onCancelDownload = viewModel::onCancelDownload,
                            onInstallUpdate = viewModel::onInstallUpdate,
                            onToggleExtraFolder = viewModel::onToggleExtraFolder,
                            onSetOtpRetention = viewModel::onSetOtpRetention,
                            onSetReceiptRetention = viewModel::onSetReceiptRetention,
                            onSetNoTextRetention = viewModel::onSetNoTextRetention,
                            onToggleIndexingPause = viewModel::onToggleIndexingPause,
                            onRunSyncNow = {
                                viewModel.onRunSyncNow { pending ->
                                    scope.launch {
                                        val msg = if (pending == 0) {
                                            context.getString(R.string.snackbar_no_new_screenshots)
                                        } else {
                                            context.resources.getQuantityString(
                                                R.plurals.snackbar_new_screenshots_queued,
                                                pending,
                                                pending,
                                            )
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            },
                            onReindexAll = viewModel::onReindexAll,
                            onExportBackup = {
                                exportBackupLauncher.launch("screenshot_archive_backup.json")
                            },
                            onImportBackup = {
                                importBackupLauncher.launch(arrayOf("application/json"))
                            },
                            onResetIndex = viewModel::onResetIndex,
                        )
                    }
                },
            )
        }
    }
}
