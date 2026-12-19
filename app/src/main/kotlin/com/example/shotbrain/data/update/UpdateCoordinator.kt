package com.example.shotbrain.data.update

import android.content.Context
import com.example.shotbrain.R
import com.example.shotbrain.domain.update.GitHubReleaseInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data object UpToDate : AppUpdateState
    data class Available(val release: GitHubReleaseInfo) : AppUpdateState
    data class Downloading(
        val release: GitHubReleaseInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : AppUpdateState

    data class ReadyToInstall(
        val release: GitHubReleaseInfo,
        val apkFile: File,
        val needsInstallPermission: Boolean = false,
    ) : AppUpdateState

    data class Error(val message: String) : AppUpdateState
}

class UpdateCoordinator(
    private val context: Context,
    private val updater: GitHubUpdater,
    private val installer: AppUpdateInstaller,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private val _bannerDismissed = MutableStateFlow(false)
    val bannerDismissed: StateFlow<Boolean> = _bannerDismissed.asStateFlow()

    private var hasAutoChecked = false
    private var activeJob: Job? = null

    init {
        scope.launch(Dispatchers.IO) {
            cleanupStaleUpdateCache()
        }
    }

    fun checkOnceSilently() {
        if (hasAutoChecked) return
        hasAutoChecked = true
        checkForUpdates(silent = true)
    }

    private fun cleanupStaleUpdateCache() {
        val updatesDir = File(context.cacheDir, "updates")
        if (!updatesDir.exists()) return
        updatesDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".apk") || file.name.endsWith(".tmp")) {
                file.delete()
            }
        }
    }

    fun checkForUpdates(silent: Boolean = false) {
        if (_state.value is AppUpdateState.Downloading) return
        activeJob?.cancel()
        if (!silent) {
            _state.value = AppUpdateState.Checking
        }
        activeJob = scope.launch {
            when (val result = updater.checkLatestRelease()) {
                is UpdateCheckResult.UpToDate -> {
                    if (!silent) _state.value = AppUpdateState.UpToDate
                }

                is UpdateCheckResult.UpdateAvailable -> {
                    _bannerDismissed.value = false
                    _state.value = AppUpdateState.Available(result.release)
                }

                is UpdateCheckResult.Error -> {
                    if (!silent) _state.value = AppUpdateState.Error(result.message)
                }
            }
        }
    }

    fun startDownloadAndInstall() {
        val current = _state.value
        val release = when (current) {
            is AppUpdateState.Available -> current.release
            is AppUpdateState.ReadyToInstall -> {
                if (current.apkFile.exists()) {
                    launchInstaller(current.release, current.apkFile)
                    return
                }
                current.release
            }

            else -> return
        }

        if (release.apkAsset == null) {
            _state.value = AppUpdateState.Error(
                context.getString(R.string.update_no_apk_asset, release.version),
            )
            return
        }

        activeJob?.cancel()
        _state.value = AppUpdateState.Downloading(
            release = release,
            downloadedBytes = 0L,
            totalBytes = release.apkAsset.sizeBytes,
        )
        activeJob = scope.launch {
            try {
                val apkFile = updater.downloadApk(release) { downloaded, total ->
                    _state.value = AppUpdateState.Downloading(
                        release = release,
                        downloadedBytes = downloaded,
                        totalBytes = total,
                    )
                }
                launchInstaller(release, apkFile)
            } catch (_: CancellationException) {
                _state.value = AppUpdateState.Available(release)
            } catch (t: Throwable) {
                _state.value = AppUpdateState.Error(t.message?.take(100) ?: "Ошибка загрузки")
            }
        }
    }

    fun cancelDownload() {
        val current = _state.value as? AppUpdateState.Downloading ?: return
        activeJob?.cancel()
        _state.value = AppUpdateState.Available(current.release)
    }

    fun retryInstallIfReady() {
        val ready = _state.value as? AppUpdateState.ReadyToInstall ?: return
        if (ready.apkFile.exists()) {
            launchInstaller(ready.release, ready.apkFile)
        } else {
            _state.value = AppUpdateState.Available(ready.release)
        }
    }

    fun dismissBanner() {
        _bannerDismissed.value = true
    }

    private fun launchInstaller(release: GitHubReleaseInfo, apkFile: File) {
        if (!installer.canInstallPackages()) {
            _state.value = AppUpdateState.ReadyToInstall(
                release = release,
                apkFile = apkFile,
                needsInstallPermission = true,
            )
            try {
                context.startActivity(installer.createUnknownSourcesIntent())
            } catch (_: Throwable) {
                // Settings activity unavailable on this device.
            }
            return
        }
        _state.value = AppUpdateState.ReadyToInstall(
            release = release,
            apkFile = apkFile,
            needsInstallPermission = false,
        )
        try {
            context.startActivity(installer.createInstallIntent(apkFile))
        } catch (err: Throwable) {
            _state.value = AppUpdateState.Error(err.message?.take(100) ?: "Не удалось открыть установщик")
        }
    }
}
