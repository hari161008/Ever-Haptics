package com.hapticks.app.feature

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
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
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.hapticks.app.billing.PlayProManager
import com.hapticks.app.ui.components.PetalShapedIcon
import com.hapticks.app.ui.screens.ExploreAppsWebViewScreen
import com.hapticks.app.ui.screens.UnlockFeaturesPlayScreen
import com.hapticks.app.ui.screens.UpdateReleaseInfo
import com.hapticks.app.ui.screens.UpdatesScreen
import com.hapticks.app.ui.screens.WhatItUnlocksPlayScreen
import com.hapticks.app.ui.screens.isNewerVersion
import com.hapticks.app.ui.theme.PetalMaterialShapes
import com.hapticks.app.util.AppVersion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private const val PLAYSTORE_APP_DETAILS_URL =
    "https://play.google.com/store/apps/details?id=com.everlasting.projects.ever.haptics.by.svhp"

object AppFeatures {
    val isPlayStore: Boolean = true
    val isUpdaterAvailable: Boolean = true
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

    private suspend fun fetchPlayStoreLatestRelease(
        playStoreUrl: String = PLAYSTORE_APP_DETAILS_URL,
    ): UpdateReleaseInfo? = withContext(Dispatchers.IO) {
        try {
            val separator = if ("?" in playStoreUrl) "&" else "?"
            val queryUrl = "$playStoreUrl${separator}hl=en&gl=US"
            val connection = URL(queryUrl).openConnection() as HttpURLConnection
            connection.apply {
                requestMethod = "GET"
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
                )
                setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            if (connection.responseCode != 200) return@withContext null
            val html = connection.inputStream.bufferedReader().readText()

            val version = Regex(""""141":\[\[\["(\d+(?:\.\d+)+)"\]\]""")
                .find(html)?.groupValues?.getOrNull(1)
                ?: Regex("""\[\[\["(\d+\.\d+(?:\.\d+)+)"\]\],\[\[\[\d+\]\]""")
                    .find(html)?.groupValues?.getOrNull(1)
                ?: Regex("""Current Version.*?(\d+\.\d+(?:\.\d+)+)""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(html)?.groupValues?.getOrNull(1)
                ?: return@withContext null

            val publishedAt = Regex(""""146":\[\["([^"]+)"""")
                .find(html)?.groupValues?.getOrNull(1)

            UpdateReleaseInfo(
                tagName = version.trimStart('v', 'V'),
                apkUrl = null,
                releaseNotes = null,
                publishedAt = publishedAt,
            )
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun checkPlayInAppUpdateAvailable(context: Context): Int? =
        suspendCancellableCoroutine { cont ->
            try {
                val manager = AppUpdateManagerFactory.create(context.applicationContext)
                manager.appUpdateInfo
                    .addOnSuccessListener { info ->
                        val available = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                        if (cont.isActive) {
                            cont.resumeWith(Result.success(if (available) info.availableVersionCode() else null))
                        }
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resumeWith(Result.success(null))
                    }
            } catch (_: Throwable) {
                if (cont.isActive) cont.resumeWith(Result.success(null))
            }
        }

    suspend fun checkForLatestUpdate(
        context: Context,
        currentVersion: String,
    ): Pair<UpdateReleaseInfo, Boolean>? {
        val storeRelease = fetchPlayStoreLatestRelease()
        val inAppVersionCode = checkPlayInAppUpdateAvailable(context)
        return when {
            storeRelease != null && (isNewerVersion(storeRelease.tagName, currentVersion) || inAppVersionCode != null) ->
                storeRelease to true
            storeRelease != null ->
                storeRelease to false
            inAppVersionCode != null ->
                UpdateReleaseInfo(
                    tagName = "Build $inAppVersionCode",
                    apkUrl = PLAYSTORE_APP_DETAILS_URL,
                ) to true
            else -> null
        }
    }

    fun startPlayInAppUpdate(
        activity: Activity,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        onFallbackOpenStore: () -> Unit,
    ) {
        try {
            val manager = AppUpdateManagerFactory.create(activity.applicationContext)
            manager.appUpdateInfo
                .addOnSuccessListener { info ->
                    val isAvailable = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE ||
                        info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                    val updateType = when {
                        info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
                        info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
                        else -> null
                    }
                    if (isAvailable && updateType != null) {
                        val started = try {
                            manager.startUpdateFlowForResult(
                                info,
                                launcher,
                                AppUpdateOptions.newBuilder(updateType).build(),
                            )
                        } catch (_: Throwable) {
                            false
                        }
                        if (!started) {
                            onFallbackOpenStore()
                        }
                    } else {
                        onFallbackOpenStore()
                    }
                }
                .addOnFailureListener {
                    onFallbackOpenStore()
                }
        } catch (_: Throwable) {
            onFallbackOpenStore()
        }
    }

    fun openPlayStoreListing(context: Context) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PLAYSTORE_APP_DETAILS_URL)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open Play Store: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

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
                val result = checkForLatestUpdate(context, AppVersion.get(context))
                if (result != null && result.second) {
                    onUpdateAvailable(result.first.tagName)
                }
            }
        }
    }

    @Composable
    fun UpdateAvailableDialog(
        currentVersion: String,
        latestVersion: String,
        onViewUpdate: () -> Unit,
        onDismiss: () -> Unit,
    ) {
        val context = LocalContext.current
        val activity = context as? Activity
        val playUpdateLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartIntentSenderForResult(),
        ) { }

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
                            text = "A newer version of Ever Haptics is available on Google Play.",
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
                            onClick = {
                                onDismiss()
                                if (activity != null) {
                                    startPlayInAppUpdate(activity, playUpdateLauncher) {
                                        openPlayStoreListing(context)
                                    }
                                } else {
                                    openPlayStoreListing(context)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Text("Open Playstore", fontWeight = FontWeight.Bold)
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
