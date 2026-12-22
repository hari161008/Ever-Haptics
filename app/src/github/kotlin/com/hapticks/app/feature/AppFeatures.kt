package com.hapticks.app.feature

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hapticks.app.ui.components.PetalShapedIcon
import com.hapticks.app.ui.screens.ExploreAppsWebViewScreen
import com.hapticks.app.ui.screens.GITHUB_API_RELEASES
import com.hapticks.app.ui.screens.UpdateReleaseInfo
import com.hapticks.app.ui.screens.UpdatesScreen
import com.hapticks.app.ui.screens.fetchLatestRelease
import com.hapticks.app.ui.screens.isNewerVersion
import com.hapticks.app.ui.theme.PetalMaterialShapes
import com.hapticks.app.util.AppVersion
import com.hapticks.app.util.UpdateChecker

object AppFeatures {
    val isPlayStore: Boolean = false
    val isUpdaterAvailable: Boolean = true
    val isExploreAppsAvailable: Boolean = true
    val isDonationAvailable: Boolean = true
    val isPhoneStatePermissionEnabled: Boolean = true
    val installedBuildName: String = "GitHub"

    private val unlockedFlow = MutableStateFlow(true)
    private val purchasedFlow = MutableStateFlow(false)

    fun init(application: Application) {}

    fun observeProUnlocked(context: Context): StateFlow<Boolean> = unlockedFlow

    fun observeProPurchased(context: Context): StateFlow<Boolean> = purchasedFlow

    fun isProUnlocked(context: Context): Boolean = true

    suspend fun checkForLatestUpdate(
        context: Context,
        currentVersion: String,
    ): Pair<UpdateReleaseInfo, Boolean>? {
        val release = fetchLatestRelease(GITHUB_API_RELEASES) ?: return null
        return release to isNewerVersion(release.tagName, currentVersion)
    }

    fun startPlayInAppUpdate(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        onFallbackOpenStore: () -> Unit,
    ) {}

    fun openPlayStoreListing(context: Context) {}

    @Composable
    fun AutoUpdateLaunchEffect(
        isSettingsLoaded: Boolean,
        autoCheckUpdatesEnabled: Boolean,
        onUpdateAvailable: (latestVersion: String) -> Unit,
    ) {
        val context = LocalContext.current
        var hasAutoChecked by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(isSettingsLoaded, autoCheckUpdatesEnabled) {
            if (isSettingsLoaded && autoCheckUpdatesEnabled && !hasAutoChecked) {
                hasAutoChecked = true
                UpdateChecker.checkForUpdate(AppVersion.get(context)).onSuccess { info ->
                    if (info.isUpdateAvailable) {
                        onUpdateAvailable(info.latestVersion)
                    }
                }
            }
        }
    }

    /** Expressive floating popup shown on launch when a newer GitHub release is available. */
    @Composable
    fun UpdateAvailableDialog(
        currentVersion: String,
        latestVersion: String,
        onViewUpdate: () -> Unit,
        onDismiss: () -> Unit,
    ) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }

        val scale by animateFloatAsState(
            targetValue = if (visible) 1f else 0.82f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "updateDialogScale",
        )
        val alpha by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(220, easing = FastOutSlowInEasing),
            label = "updateDialogAlpha",
        )

        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false),
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(scale)
                    .alpha(alpha),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    PetalShapedIcon(
                        icon = Icons.Rounded.AutoAwesome,
                        shape = PetalMaterialShapes.Cookie9Sided,
                        size = 64.dp,
                        iconSize = 32.dp,
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Update Available",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "A newer build of Ever Haptics is ready to download & install.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        UpdateVersionChip(
                            label = "Installed",
                            version = "v$currentVersion",
                            highlighted = false,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .size(20.dp),
                        )
                        val formattedLatest = if (latestVersion.firstOrNull()?.isDigit() == true) "v$latestVersion" else latestVersion
                        UpdateVersionChip(
                            label = "Latest",
                            version = formattedLatest,
                            highlighted = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onViewUpdate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Text("View Update", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            Text("Later", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun UpdateVersionChip(
        label: String,
        version: String,
        highlighted: Boolean,
        modifier: Modifier = Modifier,
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.surfaceContainer,
            modifier = modifier,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = version,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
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
    ) {}

    @Composable
    fun WhatItUnlocksRouteScreen(
        onOpenFeature: (String) -> Unit,
        onBack: () -> Unit,
    ) {}
}
