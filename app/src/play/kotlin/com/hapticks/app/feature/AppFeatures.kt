package com.hapticks.app.feature

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import com.hapticks.app.billing.PlayProManager
import com.hapticks.app.ui.screens.ExploreAppsWebViewScreen
import com.hapticks.app.ui.screens.UnlockFeaturesPlayScreen
import com.hapticks.app.ui.screens.WhatItUnlocksPlayScreen
import kotlinx.coroutines.flow.StateFlow

object AppFeatures {
    val isPlayStore: Boolean = true
    val isUpdaterAvailable: Boolean = false
    val isExploreAppsAvailable: Boolean = true
    val isDonationAvailable: Boolean = false
    val isPhoneStatePermissionEnabled: Boolean = false
    val installedBuildName: String = "Play"

    fun init(application: Application) {
        runCatching { PlayProManager.init(application) }
    }

    fun observeProUnlocked(context: Context): StateFlow<Boolean> =
        PlayProManager.observeProUnlocked(context)

    fun observeProPurchased(context: Context): StateFlow<Boolean> =
        PlayProManager.observePurchasedPro(context)

    fun isProUnlocked(context: Context): Boolean =
        PlayProManager.isProUnlocked(context)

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
    fun ExploreAppsRouteScreen(
        onBack: () -> Unit,
        url: String = "https://hariprabhu.vercel.app/",
        title: String = "Explore More Apps",
    ) {
        ExploreAppsWebViewScreen(onBack = onBack, url = url, title = title)
    }

    @Composable
    fun UnlockFeaturesRouteScreen(
        onOpenWhatItUnlocks: () -> Unit,
        onBack: () -> Unit,
    ) {
        UnlockFeaturesPlayScreen(
            onOpenWhatItUnlocks = onOpenWhatItUnlocks,
            onBack = onBack,
        )
    }

    @Composable
    fun WhatItUnlocksRouteScreen(
        onOpenFeature: (String) -> Unit,
        onBack: () -> Unit,
    ) {
        WhatItUnlocksPlayScreen(
            onOpenFeature = onOpenFeature,
            onBack = onBack,
        )
    }
}
