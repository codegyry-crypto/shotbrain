package com.example.shotbrain.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object FeedRoute : NavKey

@Serializable
data class DetailRoute(val screenshotId: Long) : NavKey

@Serializable
data object CleanupRoute : NavKey

@Serializable
data object SettingsRoute : NavKey
