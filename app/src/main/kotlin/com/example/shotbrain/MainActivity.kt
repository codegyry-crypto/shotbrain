package com.example.shotbrain

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.example.shotbrain.navigation.ArchiveLaunchCommand
import com.example.shotbrain.navigation.ArchiveNavHost
import com.example.shotbrain.ui.theme.ArchiveTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val pendingCommand = MutableStateFlow<ArchiveLaunchCommand?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as ShotBrainApp).container
        handleIncomingIntent(intent, container)

        setContent {
            ArchiveTheme {
                ArchiveNavHost(
                    container = container,
                    pendingCommand = pendingCommand,
                    onConsumeCommand = { pendingCommand.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent, (application as ShotBrainApp).container)
    }

    private fun handleIncomingIntent(intent: Intent?, container: com.example.shotbrain.di.AppContainer) {
        when (intent?.action) {
            ACTION_OPEN_SEARCH -> {
                pendingCommand.value = ArchiveLaunchCommand.FocusSearch(System.nanoTime())
            }

            ACTION_OPEN_CLEANUP -> {
                pendingCommand.value = ArchiveLaunchCommand.OpenCleanup(System.nanoTime())
            }

            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("image/") != true) return
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                } ?: return

                lifecycleScope.launch {
                    val id = container.mediaRepository.importSharedImage(uri)
                    if (id != null) {
                        pendingCommand.value = ArchiveLaunchCommand.OpenScreenshot(id)
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_OPEN_SEARCH = "com.example.shotbrain.action.OPEN_SEARCH"
        const val ACTION_OPEN_CLEANUP = "com.example.shotbrain.action.OPEN_CLEANUP"
    }
}
