package com.hapticks.app.feature

import androidx.compose.runtime.Composable

object AppFeatures {
    val isPlayStore: Boolean = true
    val isUpdaterAvailable: Boolean = false
    val isExploreAppsAvailable: Boolean = false
    val isPhoneStatePermissionEnabled: Boolean = false
    val installedBuildName: String = "Play"

    @Composable
    fun AutoUpdateLaunchEffect(
        autoCheckUpdatesEnabled: Boolean,
        onUpdateAvailable: (latestVersion: String) -> Unit,
    ) {}

    @Composable
    fun UpdatesRouteScreen(
        currentVersion: String,
        autoCheckUpdatesEnabled: Boolean,
        onAutoCheckUpdatesChange: (Boolean) -> Unit,
        onBack: () -> Unit,
    ) {}

    @Composable
    fun ExploreAppsRouteScreen(onBack: () -> Unit) {}
}
