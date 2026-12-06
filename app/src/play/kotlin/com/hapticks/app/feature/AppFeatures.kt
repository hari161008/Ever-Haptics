package com.hapticks.app.feature

import androidx.compose.runtime.Composable
import com.hapticks.app.ui.screens.ExploreAppsWebViewScreen

object AppFeatures {
    val isPlayStore: Boolean = true
    val isUpdaterAvailable: Boolean = false
    val isExploreAppsAvailable: Boolean = true
    val isDonationAvailable: Boolean = false
    val isPhoneStatePermissionEnabled: Boolean = false
    val installedBuildName: String = "Play"

    @Composable
    fun AutoUpdateLaunchEffect(
        isSettingsLoaded: Boolean,
        autoCheckUpdatesEnabled: Boolean,
        onUpdateAvailable: (latestVersion: String) -> Unit,
    ) {}

    @Composable
    fun UpdateAvailableDialog(
        currentVersion: String,
        latestVersion: String,
        onViewUpdate: () -> Unit,
        onDismiss: () -> Unit,
    ) {}

    @Composable
    fun UpdatesRouteScreen(
        currentVersion: String,
        autoCheckUpdatesEnabled: Boolean,
        onAutoCheckUpdatesChange: (Boolean) -> Unit,
        onBack: () -> Unit,
    ) {}

    @Composable
    fun ExploreAppsRouteScreen(onBack: () -> Unit) {
        ExploreAppsWebViewScreen(onBack = onBack)
    }
}
