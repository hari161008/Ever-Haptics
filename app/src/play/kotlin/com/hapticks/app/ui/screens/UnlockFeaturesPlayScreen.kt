package com.hapticks.app.ui.screens

import android.app.Activity
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.AllInclusive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.hapticks.app.billing.PlayProManager
import com.hapticks.app.ui.components.PetalCollapsingTopAppBar
import com.hapticks.app.ui.components.PetalContainmentDefaults
import com.hapticks.app.ui.components.rememberPetalHeaderScrollBehavior
import com.hapticks.app.ui.theme.ExpressiveShapeHolder
import com.hapticks.app.ui.theme.PetalMaterialShapes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun UnlockFeaturesPlayScreen(
    onOpenWhatItUnlocks: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val listState = rememberLazyListState()
    val scrollBehavior = rememberPetalHeaderScrollBehavior()

    val proState by PlayProManager.state.collectAsState()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val cardShape = PetalContainmentDefaults.shape
    val pillShape = RoundedCornerShape(999.dp)

    LaunchedEffect(Unit) {
        PlayProManager.refreshState(context)
    }

    LaunchedEffect(proState.trialExpiryEpochMs) {
        if (proState.trialExpiryEpochMs > 0L) {
            while (true) {
                val current = System.currentTimeMillis()
                nowMs = current
                if (current >= proState.trialExpiryEpochMs) {
                    PlayProManager.refreshState(context)
                    break
                }
                delay(1000L)
            }
        } else {
            nowMs = System.currentTimeMillis()
        }
    }

    LaunchedEffect(proState.statusMessage) {
        val msg = proState.statusMessage
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            PlayProManager.clearStatusMessage()
        }
    }

    val isTrialActive = proState.isTrialActive(nowMs)
    val trialRemaining = if (isTrialActive) {
        PlayProManager.formatRemainingTime(proState.trialExpiryEpochMs, nowMs)
    } else {
        null
    }
    val displayMinutes = proState.currentDisplayMinutes(nowMs)
    val trialHeadline = when (displayMinutes) {
        60 -> "Unlock All for 1 hr"
        30 -> "Unlock All for 30 min"
        else -> "Unlock All for 10 min"
    }
    val trialSupporting = when {
        isTrialActive && trialRemaining != null -> "Active · $trialRemaining remaining"
        proState.isPurchasedPro -> "All features are unlocked and ready on this account."
        displayMinutes == 60 -> "Off · Try every feature free for 1 hr"
        displayMinutes == 30 -> "Off · Try every feature free for 30 min"
        else -> "Off · Try every feature free for 10 min"
    }
    val isTrialSwitchEnabled = isTrialActive || proState.canStartTrial

    val unlockedPlanLabel = remember(
        proState.isPurchasedPro,
        proState.unlockedProductId,
        proState.unlockedBasePlanId,
        proState.monthlyPrices,
        proState.foreverPrices,
        configuration,
    ) {
        if (!proState.isPurchasedPro) {
            null
        } else {
            val productId = proState.unlockedProductId
            val foreverTier = productId?.let { id ->
                PlayProManager.FOREVER_TIERS.firstOrNull { it.productId == id }
            }
            when {
                foreverTier != null -> {
                    val price = proState.foreverPrices[foreverTier.productId]
                        ?: PlayProManager.formatFallbackPrice(foreverTier.inrAmount, context)
                    "${stripTrailingDotZeroZero(price)} · Forever"
                }
                productId == PlayProManager.SUBS_PRODUCT_ID -> {
                    val monthlyTier = proState.unlockedBasePlanId?.let { bp ->
                        PlayProManager.MONTHLY_TIERS.firstOrNull { it.basePlanId == bp }
                    }
                    if (monthlyTier != null) {
                        val price = proState.monthlyPrices[monthlyTier.basePlanId]
                            ?: PlayProManager.formatFallbackPrice(monthlyTier.inrAmount, context)
                        "${stripTrailingDotZeroZero(price)}/month"
                    } else {
                        "Monthly Plan"
                    }
                }
                else -> null
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PetalCollapsingTopAppBar(
                title = "Unlock Features",
                onNavigateBack = onBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val navBarBottom = maxOf(
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            padding.calculateBottomPadding(),
        )
        val monthlyRows = remember { buildPriceBentoRows(PlayProManager.MONTHLY_TIERS.size) }
        val foreverRows = remember { buildPriceBentoRows(PlayProManager.FOREVER_TIERS.size) }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = 24.dp + navBarBottom,
            ),
        ) {
            if (proState.isPurchasedPro) {
                item(key = "unlocked_active_banner") {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        UnlockedActiveBannerCard(
                            cardShape = cardShape,
                            unlockedPlanLabel = unlockedPlanLabel,
                        )
                    }
                }
            }

            // ── 1 & 2. Bento 2-column row: What it unlocks? + Free Trial ──
            item(key = "bento_top_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    WhatItUnlocksBentoCard(
                        cardShape = cardShape,
                        pillShape = pillShape,
                        onClick = onOpenWhatItUnlocks,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    FreeTrialBentoCard(
                        headline = trialHeadline,
                        supporting = trialSupporting,
                        checked = isTrialActive,
                        enabled = isTrialSwitchEnabled,
                        cardShape = cardShape,
                        onCheckedChange = { enabled ->
                            PlayProManager.setTrialEnabled(context, enabled)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }

            // ── 3. Pill tabs (Monthly default, Forever) ────────────────────
            item(key = "plan_pills") {
                val outerRadius = 26.dp
                val innerPadding = 5.dp
                val outerCapsule = RoundedCornerShape(outerRadius)
                val innerCapsule = RoundedCornerShape(outerRadius - innerPadding)
                val tabs = listOf(
                    "Monthly" to Icons.Outlined.CalendarMonth,
                    "Forever" to Icons.Outlined.AllInclusive,
                )
                val pagerProgress = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                val screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }.coerceAtLeast(1f)
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(outerRadius * 2)
                        .clip(outerCapsule)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(innerPadding),
                ) {
                    val tabWidth = (maxWidth - innerPadding) / 2f
                    val travelDistancePx = with(density) { (tabWidth + innerPadding).toPx() }.coerceAtLeast(1f)
                    val indicatorOffset = (tabWidth + innerPadding) * pagerProgress
                    val midMotion = (1f - kotlin.math.abs(pagerProgress * 2f - 1f)).coerceIn(0f, 1f)
                    val stretchX = 1f + midMotion * 0.14f
                    val squashY = 1f - midMotion * 0.08f
                    val primaryCol = MaterialTheme.colorScheme.primary

                    // Sliding & draggable jelly pill indicator
                    Box(
                        modifier = Modifier
                            .offset(x = indicatorOffset)
                            .width(tabWidth)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = stretchX
                                scaleY = squashY
                            }
                            .clip(innerCapsule)
                            .background(primaryCol),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(travelDistancePx, screenWidthPx) {
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        val deltaRatio = dragAmount / travelDistancePx
                                        coroutineScope.launch {
                                            pagerState.scrollBy(deltaRatio * screenWidthPx)
                                        }
                                    },
                                    onDragEnd = {
                                        val current = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                                        val target = if (current >= 0.5f) 1 else 0
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(
                                                page = target,
                                                animationSpec = spring(
                                                    dampingRatio = 0.72f,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                            )
                                        }
                                    },
                                    onDragCancel = {
                                        val current = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                                        val target = if (current >= 0.5f) 1 else 0
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(
                                                page = target,
                                                animationSpec = spring(
                                                    dampingRatio = 0.72f,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                            )
                                        }
                                    },
                                )
                            },
                        horizontalArrangement = Arrangement.spacedBy(innerPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        tabs.forEachIndexed { index, (label, icon) ->
                            val selectionWeight = if (index == 0) (1f - pagerProgress) else pagerProgress
                            val fgColor = lerp(
                                MaterialTheme.colorScheme.onSurfaceVariant,
                                MaterialTheme.colorScheme.onPrimary,
                                selectionWeight,
                            )
                            val iconScale = 0.94f + selectionWeight * 0.20f
                            val iconRotation = if (index == 1) selectionWeight * 180f else -12f * (1f - selectionWeight)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(innerCapsule)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(
                                                page = index,
                                                animationSpec = spring(
                                                    dampingRatio = 0.72f,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = null,
                                        tint = fgColor,
                                        modifier = Modifier
                                            .size(17.dp)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                                rotationZ = iconRotation
                                            },
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selectionWeight >= 0.5f) FontWeight.Bold else FontWeight.Medium,
                                        color = fgColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── 4. Expressive bento money containers (2-col + 1-wide) ──────
            item(key = "plan_pricing_pages") {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    userScrollEnabled = false,
                    beyondViewportPageCount = 1,
                    verticalAlignment = Alignment.Top,
                ) { tab ->
                    val rows = if (tab == 0) monthlyRows else foreverRows
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rows.forEach { row ->
                            when (row) {
                                is PriceBentoRow.Pair -> {
                                    val firstPrice = if (tab == 0) {
                                        val firstTier = PlayProManager.MONTHLY_TIERS[row.firstIdx]
                                        proState.monthlyPrices[firstTier.basePlanId]
                                            ?: remember(firstTier.inrAmount, configuration) {
                                                PlayProManager.formatFallbackPrice(firstTier.inrAmount, context)
                                            }
                                    } else {
                                        val firstTier = PlayProManager.FOREVER_TIERS[row.firstIdx]
                                        proState.foreverPrices[firstTier.productId]
                                            ?: remember(firstTier.inrAmount, configuration) {
                                                PlayProManager.formatFallbackPrice(firstTier.inrAmount, context)
                                            }
                                    }
                                    val secondPrice = if (tab == 0) {
                                        val secondTier = PlayProManager.MONTHLY_TIERS[row.secondIdx]
                                        proState.monthlyPrices[secondTier.basePlanId]
                                            ?: remember(secondTier.inrAmount, configuration) {
                                                PlayProManager.formatFallbackPrice(secondTier.inrAmount, context)
                                            }
                                    } else {
                                        val secondTier = PlayProManager.FOREVER_TIERS[row.secondIdx]
                                        proState.foreverPrices[secondTier.productId]
                                            ?: remember(secondTier.inrAmount, configuration) {
                                                PlayProManager.formatFallbackPrice(secondTier.inrAmount, context)
                                            }
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Max),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        CompactPriceBentoCard(
                                            index = row.firstIdx,
                                            amountLabel = firstPrice,
                                            isUnlocked = proState.isPurchasedPro,
                                            cardShape = cardShape,
                                            pillShape = pillShape,
                                            onClick = {
                                                (context as? Activity)?.let { activity ->
                                                    if (tab == 0) {
                                                        PlayProManager.launchMonthlyPurchase(
                                                            activity,
                                                            PlayProManager.MONTHLY_TIERS[row.firstIdx].basePlanId,
                                                        )
                                                    } else {
                                                        PlayProManager.launchForeverPurchase(
                                                            activity,
                                                            PlayProManager.FOREVER_TIERS[row.firstIdx].productId,
                                                        )
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                        CompactPriceBentoCard(
                                            index = row.secondIdx,
                                            amountLabel = secondPrice,
                                            isUnlocked = proState.isPurchasedPro,
                                            cardShape = cardShape,
                                            pillShape = pillShape,
                                            onClick = {
                                                (context as? Activity)?.let { activity ->
                                                    if (tab == 0) {
                                                        PlayProManager.launchMonthlyPurchase(
                                                            activity,
                                                            PlayProManager.MONTHLY_TIERS[row.secondIdx].basePlanId,
                                                        )
                                                    } else {
                                                        PlayProManager.launchForeverPurchase(
                                                            activity,
                                                            PlayProManager.FOREVER_TIERS[row.secondIdx].productId,
                                                        )
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight(),
                                        )
                                    }
                                }
                                is PriceBentoRow.Wide -> {
                                    val displayPrice = if (tab == 0) {
                                        val tier = PlayProManager.MONTHLY_TIERS[row.idx]
                                        proState.monthlyPrices[tier.basePlanId]
                                            ?: remember(tier.inrAmount, configuration) {
                                                PlayProManager.formatFallbackPrice(tier.inrAmount, context)
                                            }
                                    } else {
                                        val tier = PlayProManager.FOREVER_TIERS[row.idx]
                                        proState.foreverPrices[tier.productId]
                                            ?: remember(tier.inrAmount, configuration) {
                                                PlayProManager.formatFallbackPrice(tier.inrAmount, context)
                                            }
                                    }
                                    WidePriceBentoCard(
                                        index = row.idx,
                                        amountLabel = displayPrice,
                                        isUnlocked = proState.isPurchasedPro,
                                        cardShape = cardShape,
                                        pillShape = pillShape,
                                        onClick = {
                                            (context as? Activity)?.let { activity ->
                                                if (tab == 0) {
                                                    PlayProManager.launchMonthlyPurchase(
                                                        activity,
                                                        PlayProManager.MONTHLY_TIERS[row.idx].basePlanId,
                                                    )
                                                } else {
                                                    PlayProManager.launchForeverPurchase(
                                                        activity,
                                                        PlayProManager.FOREVER_TIERS[row.idx].productId,
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface PriceBentoRow {
    data class Pair(val firstIdx: Int, val secondIdx: Int) : PriceBentoRow
    data class Wide(val idx: Int) : PriceBentoRow
}

private fun buildPriceBentoRows(count: Int): List<PriceBentoRow> {
    val rows = mutableListOf<PriceBentoRow>()
    var i = 0
    while (i < count) {
        if (i + 1 < count) {
            rows += PriceBentoRow.Pair(i, i + 1)
            i += 2
            if (i < count) {
                rows += PriceBentoRow.Wide(i)
                i += 1
            }
        } else {
            rows += PriceBentoRow.Wide(i)
            i += 1
        }
    }
    return rows
}

@Composable
private fun LivelyCardBackdrop(
    icon: ImageVector,
    shapeA: ExpressiveShapeHolder,
    shapeB: ExpressiveShapeHolder,
    tint: Color,
    seed: Int,
    iconSize: Dp = 104.dp,
    iconAlignment: Alignment = Alignment.BottomEnd,
    iconOffsetX: Dp = 14.dp,
    iconOffsetY: Dp = 14.dp,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "livelyCardBg_$seed")
    val spinSlow by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000 + (seed % 4) * 1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "livelySpin_$seed",
    )
    val rotSwing by infiniteTransition.animateFloat(
        initialValue = -18f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200 + (seed % 3) * 500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "livelyRot_$seed",
    )
    val scalePulse by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600 + (seed % 4) * 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "livelyScale_$seed",
    )
    val driftY by infiniteTransition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2900 + (seed % 3) * 400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "livelyDriftY_$seed",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 18.dp, y = (-18).dp)
                .size(66.dp)
                .graphicsLayer {
                    rotationZ = spinSlow
                    scaleX = scalePulse
                    scaleY = scalePulse
                    translationY = driftY * 0.6f * density
                }
                .clip(shapeA.toShape())
                .background(tint.copy(alpha = 0.065f)),
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-14).dp, y = 16.dp)
                .size(54.dp)
                .graphicsLayer {
                    rotationZ = -spinSlow * 0.8f
                    scaleX = 2.02f - scalePulse
                    scaleY = 2.02f - scalePulse
                    translationX = driftY * 0.7f * density
                }
                .clip(shapeB.toShape())
                .background(tint.copy(alpha = 0.055f)),
        )

        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint.copy(alpha = 0.11f),
            modifier = Modifier
                .align(iconAlignment)
                .offset(x = iconOffsetX, y = iconOffsetY)
                .size(iconSize)
                .graphicsLayer {
                    rotationZ = rotSwing
                    scaleX = scalePulse
                    scaleY = scalePulse
                    translationY = driftY * density
                },
        )
    }
}

@Composable
private fun UnlockedActiveBannerCard(
    cardShape: RoundedCornerShape,
    unlockedPlanLabel: String? = null,
) {
    val isDark = ColorUtils.calculateLuminance(MaterialTheme.colorScheme.surface.toArgb()) < 0.5
    val bgColor = if (isDark) Color(0xFF1B332A) else Color(0xFFE4F2EA)
    val fgColor = if (isDark) Color(0xFFD5EDE1) else Color(0xFF173D2D)
    val badgeBg = if (isDark) Color(0xFF5FB08F) else Color(0xFF3E8E6E)
    val badgeIconTint = if (isDark) Color(0xFF0E241C) else Color.White

    val sparkleTransition = rememberInfiniteTransition(label = "unlockedSparkle")
    val sparkleScale by sparkleTransition.animateFloat(
        initialValue = 0.82f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "unlockedSparkleScale",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(bgColor),
    ) {
        LivelyCardBackdrop(
            icon = Icons.Outlined.Verified,
            shapeA = PetalMaterialShapes.Circle,
            shapeB = PetalMaterialShapes.SoftBurst,
            tint = fgColor,
            seed = 101,
            iconSize = 112.dp,
            iconAlignment = Alignment.CenterEnd,
            iconOffsetX = 18.dp,
            iconOffsetY = 12.dp,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(PetalMaterialShapes.Cookie9Sided.toShape())
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = badgeIconTint,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = badgeBg,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(16.dp)
                        .graphicsLayer {
                            scaleX = sparkleScale
                            scaleY = sparkleScale
                        },
                )
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = badgeBg,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .size(13.dp)
                        .graphicsLayer {
                            scaleX = 2.0f - sparkleScale
                            scaleY = 2.0f - sparkleScale
                        },
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "All Features Unlocked",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = fgColor,
                )

                Text(
                    text = "All features are unlocked and ready on this account.",
                    style = MaterialTheme.typography.bodySmall,
                    color = fgColor.copy(alpha = 0.84f),
                )

                if (!unlockedPlanLabel.isNullOrBlank()) {
                    Text(
                        text = "Unlocked using: $unlockedPlanLabel",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                        ),
                        color = fgColor.copy(alpha = 0.95f),
                    )
                }
            }
        }
    }
}

@Composable
private fun WhatItUnlocksBentoCard(
    cardShape: RoundedCornerShape,
    pillShape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = ColorUtils.calculateLuminance(MaterialTheme.colorScheme.surface.toArgb()) < 0.5
    val bgColor = if (isDark) Color(0xFF292336) else Color(0xFFECE6F5)
    val fgColor = if (isDark) Color(0xFFE7DDF7) else Color(0xFF33224D)
    val badgeBg = if (isDark) Color(0xFF9575CD) else Color(0xFF7E57C2)
    val badgeIconTint = if (isDark) Color(0xFF1A1424) else Color.White
    val pillBg = if (isDark) Color(0xFF3E3452) else Color(0xFFDAD0EE)

    Box(
        modifier = modifier
            .clip(cardShape)
            .background(bgColor)
            .clickable(onClick = onClick),
    ) {
        LivelyCardBackdrop(
            icon = Icons.Outlined.AutoAwesome,
            shapeA = PetalMaterialShapes.Cookie7Sided,
            shapeB = PetalMaterialShapes.Clover4Leaf,
            tint = fgColor,
            seed = 102,
            iconSize = 86.dp,
            iconAlignment = Alignment.BottomEnd,
            iconOffsetX = 14.dp,
            iconOffsetY = 12.dp,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(PetalMaterialShapes.Cookie9Sided.toShape())
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = badgeIconTint,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "What it unlocks?",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = fgColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "View All The Unlockable Features",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = fgColor.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Surface(
                shape = pillShape,
                color = pillBg,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = fgColor,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = fgColor,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FreeTrialBentoCard(
    headline: String,
    supporting: String,
    checked: Boolean,
    enabled: Boolean,
    cardShape: RoundedCornerShape,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = ColorUtils.calculateLuminance(MaterialTheme.colorScheme.surface.toArgb()) < 0.5
    val bgColor = if (isDark) Color(0xFF1D302B) else Color(0xFFE2EFEA)
    val fgColor = if (isDark) Color(0xFFD2ECE5) else Color(0xFF163D35)
    val badgeBg = if (isDark) Color(0xFF52A898) else Color(0xFF2E8B7A)
    val badgeIconTint = if (isDark) Color(0xFF0E231E) else Color.White

    Box(
        modifier = modifier
            .clip(cardShape)
            .background(bgColor)
            .then(if (!enabled) Modifier.alpha(0.45f) else Modifier)
            .clickable(enabled = enabled) {
                onCheckedChange(!checked)
            },
    ) {
        LivelyCardBackdrop(
            icon = Icons.Outlined.Timer,
            shapeA = PetalMaterialShapes.Cookie10Sided,
            shapeB = PetalMaterialShapes.Clover4Leaf,
            tint = fgColor,
            seed = 104,
            iconSize = 84.dp,
            iconAlignment = Alignment.TopEnd,
            iconOffsetX = 16.dp,
            iconOffsetY = (-10).dp,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(PetalMaterialShapes.Cookie10Sided.toShape())
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = badgeIconTint,
                        modifier = Modifier.size(23.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = fgColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = supporting,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = fgColor.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Switch(
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = if (isDark) Color(0xFF102420) else Color.White,
                        checkedTrackColor = badgeBg,
                        checkedBorderColor = Color.Transparent,
                        uncheckedThumbColor = if (isDark) Color(0xFFB0B8B6) else Color(0xFF6B7280),
                        uncheckedTrackColor = if (isDark) Color(0xFF2A3B36) else Color(0xFFCDE0D9),
                        uncheckedBorderColor = Color.Transparent,
                    ),
                )
            }
        }
    }
}

private data class ExpressiveCardTheme(
    val lightBg: Color,
    val lightFg: Color,
    val lightPillBg: Color,
    val darkBg: Color,
    val darkFg: Color,
    val darkPillBg: Color,
    val icon: ImageVector,
    val badgeShape: ExpressiveShapeHolder,
)

private val EXPRESSIVE_CARD_STYLES by lazy {
    listOf(
        ExpressiveCardTheme(
            lightBg = Color(0xFFF3E2CE),
            lightFg = Color(0xFF573818),
            lightPillBg = Color(0xFFE3CCB0),
            darkBg = Color(0xFF3B2C1E),
            darkFg = Color(0xFFF2DFC9),
            darkPillBg = Color(0xFF4F3C2B),
            icon = Icons.Outlined.WorkspacePremium,
            badgeShape = PetalMaterialShapes.Cookie9Sided,
        ),
        ExpressiveCardTheme(
            lightBg = Color(0xFFF2DCE2),
            lightFg = Color(0xFF572434),
            lightPillBg = Color(0xFFE2C3CC),
            darkBg = Color(0xFF3B242B),
            darkFg = Color(0xFFF2D9E0),
            darkPillBg = Color(0xFF4F333C),
            icon = Icons.Outlined.Payments,
            badgeShape = PetalMaterialShapes.Sunny,
        ),
        ExpressiveCardTheme(
            lightBg = Color(0xFFE3F1E8),
            lightFg = Color(0xFF1F452E),
            lightPillBg = Color(0xFFCAE2D3),
            darkBg = Color(0xFF1F3629),
            darkFg = Color(0xFFD4EBDD),
            darkPillBg = Color(0xFF2D4A3A),
            icon = Icons.Outlined.AutoAwesome,
            badgeShape = PetalMaterialShapes.Cookie7Sided,
        ),
        ExpressiveCardTheme(
            lightBg = Color(0xFFE2EDF7),
            lightFg = Color(0xFF1E3B54),
            lightPillBg = Color(0xFFC8DCEE),
            darkBg = Color(0xFF1F3040),
            darkFg = Color(0xFFD4E4F2),
            darkPillBg = Color(0xFF2C4257),
            icon = Icons.Outlined.Diamond,
            badgeShape = PetalMaterialShapes.Cookie6Sided,
        ),
        ExpressiveCardTheme(
            lightBg = Color(0xFFEAE4F5),
            lightFg = Color(0xFF39295C),
            lightPillBg = Color(0xFFD6CBEB),
            darkBg = Color(0xFF2E2640),
            darkFg = Color(0xFFE4DCF2),
            darkPillBg = Color(0xFF403657),
            icon = Icons.Outlined.Verified,
            badgeShape = PetalMaterialShapes.Cookie10Sided,
        ),
        ExpressiveCardTheme(
            lightBg = Color(0xFFE0F1F0),
            lightFg = Color(0xFF194241),
            lightPillBg = Color(0xFFC6E2E0),
            darkBg = Color(0xFF1D3535),
            darkFg = Color(0xFFD2EAE9),
            darkPillBg = Color(0xFF2A4A4A),
            icon = Icons.Outlined.StarOutline,
            badgeShape = PetalMaterialShapes.VerySunny,
        ),
    )
}

private val TRAILING_DOT_ZERO_ZERO_REGEX = Regex("""(\d)\.00(?![\d,])""")

private fun stripTrailingDotZeroZero(price: String): String =
    price.replace(TRAILING_DOT_ZERO_ZERO_REGEX, "$1")

@Composable
private fun AutoFitPriceText(
    text: String,
    color: Color,
    maxFontSize: TextUnit,
    minFontSize: TextUnit = 10.sp,
    modifier: Modifier = Modifier,
) {
    val cleanText = remember(text) { stripTrailingDotZeroZero(text) }
    val configuration = LocalConfiguration.current
    var fittedFontSize by remember(cleanText, maxFontSize, configuration.fontScale, configuration.screenWidthDp) {
        mutableStateOf(maxFontSize)
    }
    var readyToDraw by remember(cleanText, maxFontSize, configuration.fontScale, configuration.screenWidthDp) {
        mutableStateOf(false)
    }

    Text(
        text = cleanText,
        style = MaterialTheme.typography.headlineMedium.copy(
            fontSize = fittedFontSize,
            lineHeight = (fittedFontSize.value * 1.12f).sp,
            fontWeight = FontWeight.ExtraBold,
        ),
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Visible,
        onTextLayout = { result ->
            if (result.didOverflowWidth && fittedFontSize > minFontSize) {
                val nextSize = (fittedFontSize.value * 0.9f).coerceAtLeast(minFontSize.value).sp
                if (nextSize < fittedFontSize) {
                    fittedFontSize = nextSize
                } else {
                    readyToDraw = true
                }
            } else {
                readyToDraw = true
            }
        },
        modifier = modifier.drawWithContent {
            if (readyToDraw) drawContent()
        },
    )
}

@Composable
private fun CompactPriceBentoCard(
    index: Int,
    amountLabel: String,
    isUnlocked: Boolean,
    cardShape: RoundedCornerShape,
    pillShape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = ColorUtils.calculateLuminance(MaterialTheme.colorScheme.surface.toArgb()) < 0.5
    val style = EXPRESSIVE_CARD_STYLES[index % EXPRESSIVE_CARD_STYLES.size]

    val containerBg = if (isDark) style.darkBg else style.lightBg
    val fgColor = if (isDark) style.darkFg else style.lightFg
    val pillBg = if (isDark) style.darkPillBg else style.lightPillBg

    Box(
        modifier = modifier
            .clip(cardShape)
            .background(containerBg)
            .clickable(onClick = onClick),
    ) {
        LivelyCardBackdrop(
            icon = style.icon,
            shapeA = style.badgeShape,
            shapeB = EXPRESSIVE_CARD_STYLES[(index + 2) % EXPRESSIVE_CARD_STYLES.size].badgeShape,
            tint = fgColor,
            seed = index + 200,
            iconSize = 86.dp,
            iconAlignment = Alignment.CenterEnd,
            iconOffsetX = 16.dp,
            iconOffsetY = 6.dp,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AutoFitPriceText(
                    text = amountLabel,
                    color = fgColor,
                    maxFontSize = 34.sp,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = fgColor.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp),
                )
            }

            Spacer(Modifier.height(18.dp))

            Surface(
                shape = pillShape,
                color = pillBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = if (isUnlocked) "Unlocked" else "Unlock",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = fgColor,
                        maxLines = 1,
                    )
                    if (!isUnlocked) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WidePriceBentoCard(
    index: Int,
    amountLabel: String,
    isUnlocked: Boolean,
    cardShape: RoundedCornerShape,
    pillShape: RoundedCornerShape,
    onClick: () -> Unit,
) {
    val isDark = ColorUtils.calculateLuminance(MaterialTheme.colorScheme.surface.toArgb()) < 0.5
    val style = EXPRESSIVE_CARD_STYLES[index % EXPRESSIVE_CARD_STYLES.size]

    val containerBg = if (isDark) style.darkBg else style.lightBg
    val fgColor = if (isDark) style.darkFg else style.lightFg
    val pillBg = if (isDark) style.darkPillBg else style.lightPillBg

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(containerBg)
            .clickable(onClick = onClick),
    ) {
        LivelyCardBackdrop(
            icon = style.icon,
            shapeA = style.badgeShape,
            shapeB = EXPRESSIVE_CARD_STYLES[(index + 3) % EXPRESSIVE_CARD_STYLES.size].badgeShape,
            tint = fgColor,
            seed = index + 300,
            iconSize = 112.dp,
            iconAlignment = Alignment.CenterStart,
            iconOffsetX = 40.dp,
            iconOffsetY = 12.dp,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AutoFitPriceText(
                text = amountLabel,
                color = fgColor,
                maxFontSize = 38.sp,
                modifier = Modifier.weight(1f),
            )

            Spacer(Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(style.badgeShape.toShape())
                    .background(pillBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(21.dp),
                )
            }

            Spacer(Modifier.width(12.dp))

            Surface(
                shape = pillShape,
                color = pillBg,
                modifier = Modifier.height(40.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = if (isUnlocked) "Unlocked" else "Unlock",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = fgColor,
                        maxLines = 1,
                    )
                    if (!isUnlocked) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

private data class UnlockableFeatureItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val iconColor: Color,
    val shape: ExpressiveShapeHolder,
)

@Composable
fun WhatItUnlocksPlayScreen(
    onOpenFeature: (String) -> Unit,
    onBack: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = rememberPetalHeaderScrollBehavior()
    val cardShape = PetalContainmentDefaults.shape

    val unlockableItems = remember {
        listOf(
            UnlockableFeatureItem(
                key = "dynamic_color",
                title = "Dynamic Color",
                subtitle = "Material You wallpaper-based dynamic color theming",
                icon = Icons.Outlined.ColorLens,
                iconColor = Color(0xFF009688),
                shape = PetalMaterialShapes.Flower,
            ),
            UnlockableFeatureItem(
                key = "amoled_mode",
                title = "AMOLED Mode",
                subtitle = "Pure true-black surfaces for OLED displays",
                icon = Icons.Outlined.DarkMode,
                iconColor = Color(0xFF673AB7),
                shape = PetalMaterialShapes.Cookie4Sided,
            ),
            UnlockableFeatureItem(
                key = "external_fonts",
                title = "External .ttf Fonts",
                subtitle = "Pick and apply custom TrueType (.ttf) fonts",
                icon = Icons.Outlined.FontDownload,
                iconColor = Color(0xFF3F51B5),
                shape = PetalMaterialShapes.Cookie9Sided,
            ),
            UnlockableFeatureItem(
                key = "music_qs_tile",
                title = "Music Haptics Quick Settings",
                subtitle = "Toggle Music Haptics directly from Quick Settings",
                icon = Icons.Outlined.GridView,
                iconColor = Color(0xFFE91E63),
                shape = PetalMaterialShapes.Clover4Leaf,
            ),
        )
    }

    val isDarkTheme = ColorUtils.calculateLuminance(MaterialTheme.colorScheme.surface.toArgb()) < 0.5
    val surfaceBaseArgb = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceContainerLow.toArgb()
    } else {
        MaterialTheme.colorScheme.surface.toArgb()
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            PetalCollapsingTopAppBar(
                title = "What it unlocks?",
                onNavigateBack = onBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val navBarBottom = maxOf(
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
            padding.calculateBottomPadding(),
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(
                top = 12.dp,
                bottom = 24.dp + navBarBottom,
            ),
        ) {
            item(key = "header") {
                Column(modifier = Modifier.padding(start = 12.dp, bottom = 2.dp)) {
                    Text(
                        text = "Unlockable Features",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Tap any feature to open its setting",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            itemsIndexed(
                items = unlockableItems,
                key = { _, item -> item.key },
            ) { _, item ->
                val solidTint = Color(
                    ColorUtils.blendARGB(
                        surfaceBaseArgb,
                        item.iconColor.toArgb(),
                        if (isDarkTheme) 0.11f else 0.06f,
                    ),
                )
                Surface(
                    shape = cardShape,
                    color = solidTint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .clickable { onOpenFeature(item.key) },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(item.shape.toShape())
                                .background(item.iconColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = item.iconColor,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
