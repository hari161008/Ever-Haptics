package com.hapticks.app.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.hapticks.app.feature.AppFeatures
import com.hapticks.app.ui.components.PetalButton
import com.hapticks.app.ui.components.PetalContainedLoadingIndicator

private val REVIEWS_URL = if (AppFeatures.isPlayStore) {
    "https://hariprabhu.com/playstore/ever-haptics/"
} else {
    "https://hariprabhu.com/Ever-Haptics/"
}

private const val PRIVACY_POLICY_URL =
    "https://hariprabhu.com/playstore/ever-haptics/privacy-policy/"

@Composable
fun ReviewsWebViewScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InAppWebViewScreen(
        url = REVIEWS_URL,
        errorLabel = "Unable to load reviews",
        shareSubject = "Ever Haptics Reviews",
        shareChooserTitle = "Share Reviews",
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
fun PrivacyPolicyWebViewScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InAppWebViewScreen(
        url = PRIVACY_POLICY_URL,
        errorLabel = "Unable to load privacy policy",
        shareSubject = "Ever Haptics Privacy Policy",
        shareChooserTitle = "Share Privacy Policy",
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
fun DonateWebViewScreen(
    url: String,
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InAppWebViewScreen(
        url = url,
        errorLabel = "Unable to load $title",
        shareSubject = "Ever Haptics — $title",
        shareChooserTitle = "Share $title",
        onBack = onBack,
        modifier = modifier,
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun InAppWebViewScreen(
    url: String,
    errorLabel: String,
    shareSubject: String,
    shareChooserTitle: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var pageLoaded by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val contentAlpha by animateFloatAsState(
        targetValue = if (pageLoaded && !hasError) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "webViewFade",
    )

    val surfaceColor = MaterialTheme.colorScheme.surface
    val surfaceArgb = surfaceColor.toArgb()

    BackHandler(enabled = canGoBack) {
        webViewRef?.goBack()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        if (!hasError) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(contentAlpha),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        setBackgroundColor(surfaceArgb)
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            loadWithOverviewMode = true
                            useWideViewPort = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean = false

                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                                canGoBack = view.canGoBack()
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                canGoBack = view.canGoBack()
                                pageLoaded = true
                            }

                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest?,
                                error: WebResourceError?,
                            ) {
                                if (request?.isForMainFrame == true) {
                                    hasError = true
                                    pageLoaded = false
                                }
                            }
                        }
                        webChromeClient = WebChromeClient()
                        loadUrl(url)
                        webViewRef = this
                    }
                },
                update = { view -> webViewRef = view },
            )
        }

        // Loading indicator
        if (!pageLoaded && !hasError) {
            PetalContainedLoadingIndicator(
                size = 64.dp,
                modifier = Modifier.align(Alignment.Center),
            )
        }

        // Error display
        if (hasError) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(56.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = errorLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Please check your network connection.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PetalButton(
                        onClick = {
                            hasError = false
                            pageLoaded = false
                            webViewRef?.reload()
                        },
                    ) {
                        Text("Retry")
                    }
                    PetalButton(
                        onClick = {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        },
                    ) {
                        Text("Open in Browser")
                    }
                }
            }
        }

        // Floating circular back and share buttons at the bottom
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FloatingActionButton(
                onClick = {
                    if (canGoBack) webViewRef?.goBack() else onBack()
                },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                elevation = FloatingActionButtonDefaults.elevation(6.dp),
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    modifier = Modifier.size(24.dp),
                )
            }

            FloatingActionButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                        putExtra(Intent.EXTRA_TEXT, url)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, shareChooserTitle))
                },
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                elevation = FloatingActionButtonDefaults.elevation(6.dp),
                modifier = Modifier.size(56.dp),
            ) {
                Icon(
                    Icons.Rounded.Share,
                    contentDescription = "Share",
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
