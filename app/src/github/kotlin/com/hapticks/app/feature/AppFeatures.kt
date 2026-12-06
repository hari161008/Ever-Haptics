package com.hapticks.app.feature

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.hapticks.app.ui.screens.ExploreAppsWebViewScreen
import com.hapticks.app.ui.screens.UpdatesScreen
import com.hapticks.app.util.AppVersion
import com.hapticks.app.util.UpdateChecker

object AppFeatures {
    val isPlayStore: Boolean = false
    val isUpdaterAvailable: Boolean = true
    val isExploreAppsAvailable: Boolean = true
    val isPhoneStatePermissionEnabled: Boolean = true
    val installedBuildName: String = "GitHub"

    @Composable
    fun AutoUpdateLaunchEffect(
        autoCheckUpdatesEnabled: Boolean,
        onUpdateAvailable: (latestVersion: String) -> Unit,
    ) {
        val context = LocalContext.current
        var hasAutoChecked by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(autoCheckUpdatesEnabled) {
            if (autoCheckUpdatesEnabled && !hasAutoChecked) {
                hasAutoChecked = true
                UpdateChecker.checkForUpdate(AppVersion.get(context)).onSuccess { info ->
                    if (info.isUpdateAvailable) {
                        onUpdateAvailable(info.latestVersion)
                    }
                }
            }
        }
    }

    @Composable
    fun UpdatesRouteScreen(
        currentVersion: String,
        autoCheckUpdatesEnabled: Boolean,
        onAutoCheckUpdatesChange: (Boolean) -> Unit,
        onBack: () -> Unit,
    ) {
        UpdatesScreen(
            currentVersion = currentVersion,
            autoCheckUpdatesEnabled = autoCheckUpdatesEnabled,
            onAutoCheckUpdatesChange = onAutoCheckUpdatesChange,
            onBack = onBack,
        )
    }

    @Composable
    fun ExploreAppsRouteScreen(onBack: () -> Unit) {
        ExploreAppsWebViewScreen(onBack = onBack)
    }
}
