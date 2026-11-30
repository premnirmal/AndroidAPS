package app.aaps.trio.ui.compose.overview

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.ArrowCircleRight
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.aaps.core.data.model.ActiveSceneState
import app.aaps.core.data.model.RM
import app.aaps.core.data.model.Scene
import app.aaps.core.data.model.TT
import app.aaps.core.data.model.TrendArrow
import app.aaps.core.interfaces.navigation.ElementType
import app.aaps.core.interfaces.notifications.NotificationLevel
import app.aaps.core.interfaces.overview.graph.BgInfoData
import app.aaps.core.interfaces.overview.graph.BgRange
import app.aaps.core.interfaces.overview.graph.TbrState
import app.aaps.core.interfaces.pump.BolusProgressState
import app.aaps.core.interfaces.pump.PumpInsulin
import app.aaps.core.keys.interfaces.TextRef
import app.aaps.core.ui.UiMode
import app.aaps.core.ui.compose.AapsSpacing
import app.aaps.core.ui.compose.AapsTheme
import app.aaps.core.ui.compose.LocalAapsScale
import app.aaps.core.ui.compose.icons.IcLoopClosed
import app.aaps.core.ui.compose.icons.IcLoopDisabled
import app.aaps.core.ui.compose.icons.IcLoopDisconnected
import app.aaps.core.ui.compose.icons.IcLoopLgs
import app.aaps.core.ui.compose.icons.IcLoopOpen
import app.aaps.core.ui.compose.icons.IcLoopPaused
import app.aaps.core.ui.compose.icons.IcLoopPausedDst
import app.aaps.core.ui.compose.icons.IcLoopPausedPump
import app.aaps.core.ui.compose.icons.IcLoopSuperbolus
import app.aaps.core.ui.compose.icons.IcPumpCartridge
import app.aaps.core.ui.compose.icons.IcQuestion
import app.aaps.core.ui.compose.icons.IcTimerSand
import app.aaps.core.ui.compose.loopColor
import app.aaps.core.ui.compose.navigation.NavigationRequest
import app.aaps.core.ui.compose.navigation.icon
import app.aaps.core.ui.compose.pump.PumpActivityDialog
import app.aaps.ui.compose.notificationsSheet.toColor
import app.aaps.ui.R
import app.aaps.ui.compose.main.TempTargetChipState
import app.aaps.ui.compose.main.TempTargetUiState
import app.aaps.ui.compose.main.SensorInfo
import app.aaps.ui.compose.notificationsSheet.NotificationBottomSheet
import app.aaps.ui.compose.overview.BgInfoSection
import app.aaps.ui.compose.overview.OverviewChipsColumn
import app.aaps.ui.compose.overview.TimeInRangeDistributionBar
import app.aaps.ui.compose.overview.TimeInRangeToday
import app.aaps.ui.compose.overview.TrioOverviewModel
import app.aaps.ui.compose.overview.chips.CobUiState
import app.aaps.ui.compose.overview.chips.IobUiState
import app.aaps.ui.compose.overview.chips.SceneBadge
import app.aaps.ui.compose.overview.chips.SensitivityUiState
import app.aaps.ui.compose.scenes.SceneIcons
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import app.aaps.core.ui.R as CoreUiR

@Composable
fun TrioOverviewScreen(
    model: TrioOverviewModel,
    modifier: Modifier = Modifier
) = with(model) {
    val bgInfoState by graphViewModel.bgInfoState.collectAsStateWithLifecycle()
    val predictions by graphViewModel.predictionsFlow.collectAsStateWithLifecycle()
    val sensitivityUiState by chipsViewModel.sensitivityUiState.collectAsStateWithLifecycle()
    val iobUiState by chipsViewModel.iobUiState.collectAsStateWithLifecycle()
    val cobUiState by chipsViewModel.cobUiState.collectAsStateWithLifecycle()
    val now by graphViewModel.nowTimestamp.collectAsStateWithLifecycle()
    val notifications by notificationsFlow.collectAsStateWithLifecycle()
    val bolusState by bolusStateFlow.collectAsStateWithLifecycle()
    val timeInRangeToday by timeInRangeTodayFlow.collectAsStateWithLifecycle()
    val calcProgress by calcProgressFlow.collectAsStateWithLifecycle()
    val profileCardTempTargetState by profileCardTempTargetStateFlow.collectAsStateWithLifecycle()
    var dismissedNotifications by remember { mutableStateOf(emptySet<Pair<Int, Long>>()) }
    var showNotificationSheet by remember { mutableStateOf(false) }
    var showBolusDialog by remember { mutableStateOf(false) }
    var showSensorSheet by remember { mutableStateOf(false) }
    // The sheet reads the sensor data itself when the screen starts and every time it opens, so it
    // does not depend only on sensorInfo reaching this screen.
    var shownSensorInfo by remember { mutableStateOf(sensorInfo) }
    LaunchedEffect(sensorInfo) {
        shownSensorInfo = sensorInfo
    }
    LaunchedEffect(showSensorSheet) {
        loadSensorInfo()?.let { shownSensorInfo = it }
    }
    val visibleNotifications = notifications.filterNot {
        it.instanceKey to it.date in dismissedNotifications
    }

    LaunchedEffect(notifications) {
        val activeNotifications = notifications.mapTo(mutableSetOf()) { it.instanceKey to it.date }
        dismissedNotifications = dismissedNotifications.intersect(activeNotifications)
    }
    LaunchedEffect(autoShowNotificationSheet) {
        if (autoShowNotificationSheet) {
            showNotificationSheet = true
            onAutoShowConsumed()
        }
    }
    LaunchedEffect(bolusState) {
        if (bolusState == null) showBolusDialog = false
    }
    val pumpTimeRemainingText = pumpEndTimeMillis?.let { endTime ->
        val remainingMillis = (endTime - now).coerceAtLeast(0L)
        if (remainingMillis < 3_600_000L) {
            val remainingMinutes = (remainingMillis + 59_999L) / 60_000L
            stringResource(R.string.trio_pump_time_minutes, remainingMinutes)
        } else if (remainingMillis < 43_200_000L) {
            val hours = remainingMillis / 3_600_000L
            val minutes = remainingMillis / 60_000L % 60
            stringResource(R.string.trio_pump_time_hours_minutes, hours, minutes)
        } else {
            val totalHours = (remainingMillis / 3_600_000L).toInt()
            val days = totalHours / 24
            val hours = totalHours % 24
            if (days >= 1) stringResource(R.string.trio_pump_time_days_hours, days, hours)
            else stringResource(R.string.trio_pump_time_hours, hours)
        }
    }
    val pumpExpiring =  pumpEndTimeMillis?.let { endTime ->
        (endTime - now).coerceAtLeast(0L).milliseconds < 3.hours
    } ?: false
    val predictedText = predictions.lastOrNull()?.value?.let { value ->
        if (value >= 40.0) value.roundToInt().toString()
        else String.format(Locale.getDefault(), "%.1f", value)
    } ?: stringResource(app.aaps.core.ui.R.string.value_unavailable_short)

    TrioOverviewContent(
        profileName = profileName,
        isProfileModified = isProfileModified,
        profileProgress = profileProgress,
        profileSceneManaged = profileSceneManaged,
        profilePercentage = profilePercentage,
        profileTargetRangeText = profileTargetRangeText,
        profileCardTempTargetState = profileCardTempTargetState,
        runningMode = runningMode,
        runningModeText = runningModeText,
        runningModeRemaining = runningModeRemaining,
        runningModeProgress = runningModeProgress,
        runningModeSceneManaged = runningModeSceneManaged,
        lastLoopAgeMillis = lastLoopAgeMillis,
        isLooping = isLooping,
        algorithmReasoning = algorithmReasoning,
        loopStoppedReason = loopStoppedReason,
        smbEnabled = smbEnabled,
        tbrState = tbrState,
        calcProgress = calcProgress,
        bgInfo = bgInfoState.bgInfo,
        bgTimeAgoText = bgInfoState.timeAgoText,
        sensitivityUiState = sensitivityUiState,
        iobUiState = iobUiState,
        cobUiState = cobUiState,
        predictedText = predictedText,
        sensorInfo = sensorInfo,
        onNavigate = onNavigate,
        onTbrChipClick = onTbrChipClick,
        onIobChipClick = onIobChipClick,
        onBgClick = onBgSourceClick,
        onSensorInfoClick = { showSensorSheet = true },
        paddingValues = paddingValues,
        activeSceneState = activeSceneState,
        now = now,
        sceneExpired = sceneExpired,
        onEndScene = onEndScene,
        onDismissScene = onDismissScene,
        endSceneEnabled = endSceneEnabled,
        commandsAllowed = commandsAllowed,
        pumpNeedsSetup = pumpNeedsSetup,
        pumpSuspended = pumpSuspended,
        pumpExpiring = pumpExpiring,
        pumpTimeRemainingText = pumpTimeRemainingText,
        reservoirUnits = reservoirUnits,
        notificationCount = visibleNotifications.size,
        highestNotificationLevel = visibleNotifications.minByOrNull { it.level.ordinal }?.level,
        onNotificationClick = { showNotificationSheet = true },
        bolusState = bolusState,
        onBolusClick = { showBolusDialog = true },
        timeInRangeToday = timeInRangeToday,
        formatDuration = formatDuration,
        modifier = modifier,
        graphContent = { chartHeight ->
            GlucoseChart(
                graphViewModel = graphViewModel,
                height = chartHeight + 20.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }
    )

    if (showNotificationSheet && visibleNotifications.isNotEmpty()) {
        NotificationBottomSheet(
            notifications = visibleNotifications,
            onDismissSheet = { showNotificationSheet = false },
            onDismissNotification = { notification ->
                dismissedNotifications = dismissedNotifications + (notification.instanceKey to notification.date)
                onDismissNotification(notification)
            },
            onNotificationActionClick = onNotificationActionClick
        )
    }

    bolusState?.takeIf { showBolusDialog }?.let { state ->
        PumpActivityDialog(
            bolusState = state,
            pumpStatus = null,
            queueStatus = null,
            isModal = false,
            onStop = onStopBolus,
            onDismiss = { showBolusDialog = false }
        )
    }

    if (showSensorSheet) {
        SensorInfoBottomSheet(
            sensorInfo = shownSensorInfo,
            now = now,
            onDismiss = { showSensorSheet = false },
            onOpenSettings = {
                showSensorSheet = false
                onBgSourceClick()
            }
        )
    }
}

@Composable
private fun TrioOverviewContent(
    profileName: String,
    isProfileModified: Boolean,
    profileProgress: Float,
    profileSceneManaged: Boolean,
    profilePercentage: Int,
    profileTargetRangeText: String,
    profileCardTempTargetState: TempTargetUiState,
    runningMode: RM.Mode?,
    runningModeText: String,
    runningModeRemaining: String,
    runningModeProgress: Float,
    runningModeSceneManaged: Boolean,
    lastLoopAgeMillis: Long?,
    isLooping: Boolean,
    algorithmReasoning: String?,
    loopStoppedReason: String?,
    smbEnabled: Boolean,
    tbrState: TbrState,
    calcProgress: Int,
    bgInfo: BgInfoData?,
    bgTimeAgoText: String,
    sensitivityUiState: SensitivityUiState,
    iobUiState: IobUiState,
    cobUiState: CobUiState,
    predictedText: String,
    sensorInfo: SensorInfo,
    onNavigate: (NavigationRequest) -> Unit,
    onTbrChipClick: () -> Unit,
    onIobChipClick: () -> Unit,
    onBgClick: () -> Unit,
    onSensorInfoClick: () -> Unit,
    paddingValues: PaddingValues,
    activeSceneState: ActiveSceneState?,
    sceneExpired: Boolean,
    onEndScene: () -> Unit,
    onDismissScene: () -> Unit,
    endSceneEnabled: Boolean,
    commandsAllowed: Boolean,
    pumpNeedsSetup: Boolean,
    pumpSuspended: Boolean,
    pumpExpiring: Boolean,
    pumpTimeRemainingText: String?,
    reservoirUnits: Double?,
    notificationCount: Int,
    highestNotificationLevel: NotificationLevel?,
    onNotificationClick: () -> Unit,
    bolusState: BolusProgressState?,
    onBolusClick: () -> Unit,
    timeInRangeToday: TimeInRangeToday?,
    formatDuration: (Long) -> String,
    graphContent: @Composable (Dp) -> Unit,
    modifier: Modifier = Modifier,
    now: Long = Clock.System.now().toEpochMilliseconds()
) {
    var showPredictionInfo by remember { mutableStateOf(false) }
    var bgGlowCenter by remember { mutableStateOf<Offset?>(null) }
    val animatedCalcProgress = remember { Animatable(calcProgress.coerceIn(0, 100) / 100f) }
    val tempTargetSceneManaged = activeSceneState?.scopedRecords?.ttId
        ?.let { it == profileCardTempTargetState.recordId && it > 0 } == true

    LaunchedEffect(calcProgress) {
        val targetProgress = calcProgress.coerceIn(0, 100) / 100f
        if (targetProgress < animatedCalcProgress.value) {
            animatedCalcProgress.snapTo(targetProgress)
        } else {
            animatedCalcProgress.animateTo(
                targetValue = targetProgress,
                animationSpec = tween(durationMillis = 250)
            )
        }
    }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(paddingValues)
    ) {
        val chartHeight = maxHeight * 0.45f
        val bgGlowSize = (AapsSpacing.bgCircleSize.value * LocalAapsScale.current * 1.5).dp

        TrioBgGlow(
            visible = bgInfo != null,
            center = bgGlowCenter,
            modifier = Modifier.size(bgGlowSize)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(AapsSpacing.medium),
            verticalArrangement = Arrangement.spacedBy(AapsSpacing.medium)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(AapsSpacing.medium)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(AapsSpacing.small)
                    ) {
                        val circleSize = AapsSpacing.bgCircleSize * LocalAapsScale.current + AapsSpacing.medium
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = circleSize)
                                .padding(horizontal = AapsSpacing.small),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AapsSpacing.small),
                                verticalAlignment = Alignment.Top
                            ) {
                                PumpEntryPoint(
                                    needsSetup = pumpNeedsSetup,
                                    suspended = pumpSuspended,
                                    pumpExpiring = pumpExpiring,
                                    timeRemainingText = pumpTimeRemainingText,
                                    reservoirUnits = reservoirUnits,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            onNavigate(NavigationRequest.Element(ElementType.PUMP))
                                        }
                                )
                                Spacer(modifier = Modifier.width(circleSize))
                                LoopStatusAndPrediction(
                                    runningMode = runningMode,
                                    runningModeText = runningModeText,
                                    lastLoopAgeMillis = lastLoopAgeMillis,
                                    isLooping = isLooping,
                                    loopStoppedReason = loopStoppedReason,
                                    predictedText = predictedText,
                                    onClick = { showPredictionInfo = true },
                                    sensorInfo = sensorInfo,
                                    onSensorInfoClick = onSensorInfoClick,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(circleSize)
                                    .onGloballyPositioned { coordinates ->
                                        val position = coordinates.positionInRoot()
                                        bgGlowCenter = Offset(
                                            x = position.x + coordinates.size.width / 2f,
                                            y = position.y + coordinates.size.height / 2f
                                        )
                                    }
                            ) {
                                if (calcProgress < 100) {
                                    CircularProgressIndicator(
                                        progress = { animatedCalcProgress.value },
                                        modifier = Modifier.size(
                                            circleSize
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                }
                                val bgInfoSize = AapsSpacing.bgCircleSize * LocalAapsScale.current
                                BgInfoSection(
                                    bgInfo = bgInfo,
                                    timeAgoText = bgTimeAgoText,
                                    size = bgInfoSize,
                                    modifier = Modifier.clickable(onClick = onBgClick),
                                    useGradientRing = true,
                                    elevation = AapsSpacing.small
                                )
                            }

                        }

                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = AapsSpacing.chipHeight),
                        horizontalArrangement = Arrangement.spacedBy(AapsSpacing.medium),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricRow(
                            label = stringResource(app.aaps.core.ui.R.string.iob),
                            value = iobUiState.text,
                            onClick = onIobChipClick,
                            modifier = Modifier.weight(1f)
                        )
                        MetricRow(
                            label = stringResource(app.aaps.core.ui.R.string.cob),
                            value = cobUiState.baseText.ifEmpty { cobUiState.text },
                            modifier = Modifier,
                            trailingContent = {
                                if (cobUiState.carbsReq > 0) {
                                    Badge(
                                        modifier = Modifier.clickable {
                                            onNavigate(NavigationRequest.Element(ElementType.BOLUS_WIZARD))
                                        },
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.trio_carbs_required_badge,
                                                cobUiState.carbsReq
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = AapsSpacing.small)
                                        )
                                    }
                                }
                            }
                        )
                        Box(
                            contentAlignment = Alignment.CenterEnd,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = AapsSpacing.xxLarge)
                        ) {
                            TrioNotificationButton(
                                notificationCount = notificationCount,
                                highestLevel = highestNotificationLevel,
                                onClick = onNotificationClick
                            )
                        }
                    }
                }
            }

            graphContent(chartHeight)

            if (bolusState != null) {
                TrioBolusingCard(
                    state = bolusState,
                    onClick = onBolusClick
                )
            }

            if (activeSceneState != null) {
                TrioSceneCard(
                    state = activeSceneState,
                    expired = sceneExpired,
                    now = now,
                    formatDuration = formatDuration,
                    onClick = { onNavigate(NavigationRequest.Element(ElementType.SCENE_MANAGEMENT)) },
                    onEndClick = if (sceneExpired) onDismissScene else onEndScene,
                    endEnabled = endSceneEnabled && commandsAllowed
                )
            } else if (profileCardTempTargetState.state == TempTargetChipState.Active) {
                TrioAdjustmentCard(
                    tempTarget = profileCardTempTargetState,
                    sceneManaged = tempTargetSceneManaged,
                    onClick = { onNavigate(NavigationRequest.Element(ElementType.TEMP_TARGET_MANAGEMENT)) }
                )
            }
            TrioProfileCard(
                profileName = profileName,
                profilePercentage = profilePercentage,
                profileTargetRangeText = profileTargetRangeText,
                progress = profileProgress,
                sceneManaged = profileSceneManaged,
                onClick = { onNavigate(NavigationRequest.Element(ElementType.PROFILE_MANAGEMENT)) }
            )

            TimeInRangeTodayCard(
                timeInRange = timeInRangeToday,
                onClick = { onNavigate(NavigationRequest.TrioStatistics) }
            )

            Spacer(modifier = Modifier
                .fillMaxWidth()
                .height(height = 8.dp))
        }
    }

    if (showPredictionInfo) {
        PredictionInfoBottomSheet(
            profileName = profileName,
            isProfileModified = isProfileModified,
            profileProgress = profileProgress,
            profileSceneManaged = profileSceneManaged,
            tempTargetText = profileCardTempTargetState.text,
            tempTargetState = profileCardTempTargetState.state,
            tempTargetProgress = profileCardTempTargetState.progress,
            tempTargetReason = profileCardTempTargetState.reason,
            tempTargetSceneManaged = tempTargetSceneManaged,
            runningMode = runningMode,
            runningModeText = runningModeText,
            runningModeRemaining = runningModeRemaining,
            runningModeProgress = runningModeProgress,
            runningModeSceneManaged = runningModeSceneManaged,
            smbEnabled = smbEnabled,
            tbrState = tbrState,
            algorithmReasoning = algorithmReasoning,
            iobUiState = iobUiState,
            cobUiState = cobUiState,
            sensitivityUiState = sensitivityUiState,
            commandsAllowed = commandsAllowed,
            onNavigate = { request ->
                showPredictionInfo = false
                onNavigate(request)
            },
            onTbrChipClick = {
                showPredictionInfo = false
                onTbrChipClick()
            },
            onIobChipClick = {
                showPredictionInfo = false
                onIobChipClick()
            },
            onDismiss = { showPredictionInfo = false }
        )
    }
}

@Composable
private fun TrioBgGlow(
    visible: Boolean,
    center: Offset?,
    modifier: Modifier = Modifier
) {
    if (!visible || center == null) return

    val transition = rememberInfiniteTransition(label = "trioBgGlow")
    val glowScale by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "trioBgGlowScale"
    )
    val glowOffset by transition.animateFloat(
        initialValue = -0.1f,
        targetValue = 0.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "trioBgGlowOffset"
    )
    val glowColor = AapsTheme.generalColors.trioBgGlow

    Canvas(modifier = modifier) {
        val animatedCenter = Offset(
            x = center.x + size.width * glowOffset,
            y = center.y
        )
        val radius = size.width * 0.72f * glowScale
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowColor,
                    glowColor.copy(alpha = glowColor.alpha * 0.55f),
                    Color.Transparent
                ),
                center = animatedCenter,
                radius = radius
            ),
            radius = radius,
            center = animatedCenter
        )
    }
}

@Preview(showBackground = true, widthDp = 400, heightDp = 750)
@Composable
private fun TrioOverviewScreenPreview() {
    AapsTheme(
        uiMode = UiMode.SYSTEM,
    ) {
        TrioOverviewContent(
            profileName = "Standard",
            isProfileModified = true,
            profileProgress = 0.65f,
            profileSceneManaged = false,
            profilePercentage = 100,
            profileTargetRangeText = "90–110 mg/dL",
            profileCardTempTargetState = TempTargetUiState(
                text = "110 mg/dL",
                rangeText = "110 mg/dL",
                remainingText = "(30 min)",
                state = TempTargetChipState.Active,
                progress = 0.5f,
                reason = TT.Reason.ACTIVITY
            ),
            runningMode = RM.Mode.CLOSED_LOOP,
            runningModeText = "Closed loop",
            runningModeRemaining = "",
            runningModeProgress = 0f,
            runningModeSceneManaged = false,
            lastLoopAgeMillis = 45_000L,
            isLooping = false,
            algorithmReasoning = "Glucose is predicted to stay in range. No temp basal change is needed.",
            loopStoppedReason = null,
            smbEnabled = true,
            tbrState = TbrState.HIGH,
            calcProgress = 65,
            bgInfo = BgInfoData(
                bgValue = 118.0,
                bgText = "118",
                bgRange = BgRange.IN_RANGE,
                isOutdated = false,
                timestamp = 1_780_000_000_000L,
                trendArrow = TrendArrow.FLAT,
                trendDescription = "Flat",
                delta = 2.0,
                deltaText = "+2",
                shortAvgDelta = 1.5,
                shortAvgDeltaText = "+1.5",
                longAvgDelta = 1.0,
                longAvgDeltaText = "+1.0"
            ),
            bgTimeAgoText = "2 min",
            sensitivityUiState = SensitivityUiState(
                asText = "105%",
                isfFrom = "45",
                isfTo = "47",
                ratio = 1.05,
                hasData = true
            ),
            iobUiState = IobUiState(text = "1.25 U", iobTotal = 1.25),
            cobUiState = CobUiState(text = "18g", cobValue = 18.0, carbsReq = 22),
            predictedText = "132",
            sensorInfo = SensorInfo(
                sourceName = "xDrip+",
                startedAt = Clock.System.now().minus(13.days).minus(2.hours).toEpochMilliseconds()
            ),
            onNavigate = {},
            onTbrChipClick = {},
            onIobChipClick = {},
            onBgClick = {},
            onSensorInfoClick = {},
            paddingValues = PaddingValues(),
            activeSceneState = ActiveSceneState(
                scene = Scene(id = "123", name = "Running"),
                activatedAt = Clock.System.now().minus(30.minutes).toEpochMilliseconds(),
                durationMs = 1.hours.inWholeMilliseconds,
            ),
            sceneExpired = false,
            onEndScene = {},
            onDismissScene = {},
            endSceneEnabled = true,
            commandsAllowed = true,
            pumpNeedsSetup = false,
            pumpSuspended = false,
            pumpExpiring = false,
            pumpTimeRemainingText = "2d 6h",
            reservoirUnits = 50.0,
            notificationCount = 2,
            highestNotificationLevel = NotificationLevel.NORMAL,
            onNotificationClick = {},
            bolusState = null,
            onBolusClick = {},
            timeInRangeToday = TimeInRangeToday(
                veryLowPercent = 1.5,
                lowPercent = 4.5,
                inRangePercent = 82.0,
                highPercent = 9.0,
                veryHighPercent = 3.0
            ),
            formatDuration = { "30 min" },
            graphContent = { chartHeight ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(AapsSpacing.chipCornerRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeight)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "Glucose graph",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                }
            }
        )
    }
}

@Composable
private fun TrioProfileCard(
    profileName: String,
    profilePercentage: Int,
    profileTargetRangeText: String,
    progress: Float,
    sceneManaged: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (profileName.isEmpty()) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val subtitle = if (profileName.isEmpty()) {
        stringResource(app.aaps.core.ui.R.string.no_profile_set)
    } else {
        stringResource(
            R.string.trio_profile_summary,
            profilePercentage,
            profileTargetRangeText
        )
    }
    TrioStatusCard(
        title = profileName,
        subtitle = subtitle,
        elementType = ElementType.PROFILE_MANAGEMENT,
        progress = progress,
        sceneManaged = sceneManaged,
        contentColor = contentColor,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun TrioAdjustmentCard(
    tempTarget: TempTargetUiState,
    sceneManaged: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TrioStatusCard(
        title = stringResource(
            R.string.trio_active_adjustment,
            tempTarget.reason?.text ?: stringResource(app.aaps.core.ui.R.string.temporary_target),
            tempTarget.rangeText
        ),
        subtitle = tempTarget.remainingText,
        elementType = ElementType.TEMP_TARGET_MANAGEMENT,
        // Temp target progress is elapsed time; the card shows the time still remaining.
        progress = (1f - tempTarget.progress).coerceIn(0f, 1f),
        sceneManaged = sceneManaged,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = onClick,
        modifier = modifier
    )
}

@Composable
private fun TrioSceneCard(
    state: ActiveSceneState,
    expired: Boolean,
    now: Long,
    formatDuration: (Long) -> String,
    onClick: () -> Unit,
    onEndClick: () -> Unit,
    endEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val remainingMs = state.remainingMs(now)
    TrioStatusCard(
        title = state.scene.name,
        subtitle = when {
            expired -> stringResource(CoreUiR.string.scene_ended)
            remainingMs != null -> formatDuration(remainingMs)
            else -> stringResource(CoreUiR.string.scene_active)
        },
        elementType = ElementType.SCENE,
        progress = if (!expired && remainingMs != null && state.durationMs > 0) {
            (remainingMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
        } else 0f,
        sceneManaged = false,
        contentColor = if (expired) MaterialTheme.colorScheme.onSurfaceVariant else AapsTheme.elementColors.scene,
        onClick = onClick,
        modifier = modifier,
        icon = SceneIcons.fromKey(state.scene.icon).icon,
        trailingContent = {
            IconButton(onClick = onEndClick, enabled = endEnabled) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(
                        if (expired) CoreUiR.string.close else CoreUiR.string.scene_deactivate
                    )
                )
            }
        }
    )
}

@Composable
private fun TrioStatusCard(
    title: String,
    subtitle: String,
    elementType: ElementType,
    progress: Float,
    sceneManaged: Boolean,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = elementType.icon(),
    trailingContent: @Composable () -> Unit = {}
) {
    OutlinedCard(
        onClick = onClick,
        colors = CardDefaults.elevatedCardColors().copy(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.elevatedCardElevation(),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = AapsSpacing.large,
                vertical = AapsSpacing.medium
            ),
            verticalArrangement = Arrangement.spacedBy(AapsSpacing.small)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(AapsSpacing.large),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(AapsSpacing.chipHeight),
                    color = contentColor.copy(alpha = 0.12f),
                    modifier = Modifier.size(AapsSpacing.chipHeight)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.padding(AapsSpacing.medium)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
                if (sceneManaged) {
                    SceneBadge()
                }
                trailingContent()
            }
            if (progress > 0f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(AapsSpacing.small),
                    trackColor = MaterialTheme.colorScheme.surface,
                )
            }
        }
    }
}

@Composable
private fun TrioBolusingCard(
    state: BolusProgressState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        colors = CardDefaults.elevatedCardColors().copy(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.trio_open_bolus_progress),
                onClick = onClick
            ),
        elevation = CardDefaults.elevatedCardElevation(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = AapsSpacing.large,
                    vertical = AapsSpacing.medium
                ),
            verticalArrangement = Arrangement.spacedBy(AapsSpacing.small)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AapsSpacing.medium),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.percent == 0 && state.delivered.cU == 0.0) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(AapsSpacing.xxLarge),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Vaccines,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(AapsSpacing.xxLarge)
                    )
                }
                Column(modifier = Modifier.weight(1.0f)) {
                    Text(
                        text = stringResource(
                            if (state.isSMB) R.string.trio_bolusing_title_smb
                            else R.string.trio_bolusing_title
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = stringResource(
                            R.string.trio_bolusing_progress,
                            state.delivered.cU,
                            state.insulin
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (state.stopDeliveryEnabled && !state.stopPressed && state.percent < 100) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(app.aaps.core.ui.R.string.cancel),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AapsSpacing.small)
            ) {
                if (state.percent > 0) {
                    LinearProgressIndicator(
                        progress = { state.percent.coerceIn(0, 100) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(AapsSpacing.small),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeInRangeTodayCard(
    timeInRange: TimeInRangeToday?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedCard(
        onClick = onClick,
        colors = CardDefaults.elevatedCardColors().copy(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.elevatedCardElevation(),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = AapsSpacing.large,
                vertical = AapsSpacing.medium
            ),
            verticalArrangement = Arrangement.spacedBy(AapsSpacing.small)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AapsSpacing.small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = timeInRange?.let {
                        stringResource(R.string.trio_time_in_range_percent, it.inRangePercent.roundToInt())
                    } ?: stringResource(app.aaps.core.ui.R.string.value_unavailable_short),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.trio_time_in_range_today),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
            TimeInRangeDistributionBar(timeInRange = timeInRange)
        }
    }
}

@Composable
private fun LoopStatusAndPrediction(
    runningMode: RM.Mode?,
    runningModeText: String,
    lastLoopAgeMillis: Long?,
    isLooping: Boolean,
    loopStoppedReason: String?,
    predictedText: String,
    sensorInfo: SensorInfo?,
    onClick: () -> Unit,
    onSensorInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(AapsSpacing.small)
    ) {
        TrioLoopStatusPill(
            mode = runningMode,
            modeDescription = runningModeText,
            lastLoopAgeMillis = lastLoopAgeMillis,
            isLooping = isLooping,
            loopStoppedReason = loopStoppedReason,
            modifier = Modifier.clickable(
                onClick = onClick
            ),
        )
        PredictionText(
            predictedText = predictedText,
            modifier = Modifier.clickable(
                onClick = onClick
            ),
        )
        sensorInfo?.let {
            SensorAgeText(
                sensorInfo = it,
                modifier = Modifier.clickable(
                    onClick = onSensorInfoClick
                ),
            )
        }
    }
}

@Composable
private fun TrioLoopStatusPill(
    mode: RM.Mode?,
    modeDescription: String,
    lastLoopAgeMillis: Long?,
    isLooping: Boolean,
    loopStoppedReason: String?,
    modifier: Modifier = Modifier
) {
    val colors = AapsTheme.generalColors
    val ageMinutes = lastLoopAgeMillis?.milliseconds?.inWholeMinutes
    // A loop that stopped early is a warning even while the age is still small, because the age
    // will keep growing until the reason is cleared.
    // While a run is in progress the reason from the previous run is not shown: the new run may
    // clear it.
    val stoppedReason = loopStoppedReason?.takeIf { it.isNotBlank() && !isLooping }
    val color = when {
        mode == null                                         -> MaterialTheme.colorScheme.onSurfaceVariant
        !mode.isClosedLoopOrLgs() && mode != RM.Mode.RESUME -> mode.loopColor(colors)
        isLooping                                            -> colors.statusNormal
        stoppedReason != null                                -> colors.statusWarning
        ageMinutes == null                                    -> MaterialTheme.colorScheme.onSurfaceVariant
        ageMinutes < 5L                                      -> colors.statusNormal
        ageMinutes < 10L                                     -> colors.statusWarning
        else                                                 -> colors.statusCritical
    }
    val ageText = when {
        ageMinutes == null || ageMinutes > 1_440L -> "--"
        ageMinutes < 1L                           -> stringResource(R.string.trio_loop_less_than_one_minute)
        else                                      -> stringResource(R.string.trio_loop_minutes, ageMinutes)
    }

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Surface(
            modifier = modifier.height(AapsSpacing.chipHeight),
            shape = RoundedCornerShape(AapsSpacing.chipHeight),
            color = Color.Transparent,
            border = BorderStroke(
                width = AapsSpacing.extraSmall,
                color = color.copy(alpha = 0.4f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = AapsSpacing.medium),
                horizontalArrangement = Arrangement.spacedBy(AapsSpacing.small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (stoppedReason != null) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        // The pill has room for a short label only, so the full reason is read out
                        // here and spelled out in the loop reasoning sheet behind the pill.
                        contentDescription = stoppedReason,
                        tint = color,
                        modifier = Modifier.size(AapsSpacing.chipIconSize)
                    )
                    Text(
                        text = stringResource(R.string.trio_loop_stopped),
                        color = color,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (isLooping) {
                    CircularProgressIndicator(
                        color = color,
                        strokeWidth = AapsSpacing.extraSmall,
                        modifier = Modifier.size(AapsSpacing.chipIconSize)
                    )
                    Text(
                        text = stringResource(R.string.trio_loop_looping),
                        color = color,
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = mode?.toLoopStatusIcon() ?: IcQuestion,
                        contentDescription = modeDescription,
                        tint = color,
                        modifier = Modifier.size(AapsSpacing.chipIconSize)
                    )
                    Text(
                        text = ageText,
                        color = color,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private fun RM.Mode.toLoopStatusIcon() = when (this) {
    RM.Mode.CLOSED_LOOP       -> IcLoopClosed
    RM.Mode.CLOSED_LOOP_LGS   -> IcLoopLgs
    RM.Mode.OPEN_LOOP         -> IcLoopOpen
    RM.Mode.DISABLED_LOOP     -> IcLoopDisabled
    RM.Mode.SUPER_BOLUS       -> IcLoopSuperbolus
    RM.Mode.DISCONNECTED_PUMP -> IcLoopDisconnected
    RM.Mode.SUSPENDED_BY_PUMP -> IcLoopPausedPump
    RM.Mode.SUSPENDED_BY_DST  -> IcLoopPausedDst
    RM.Mode.SUSPENDED_BY_USER -> IcLoopPaused
    RM.Mode.RESUME            -> IcLoopClosed
}

@Composable
private fun PumpEntryPoint(
    needsSetup: Boolean,
    suspended: Boolean,
    pumpExpiring: Boolean,
    timeRemainingText: String?,
    reservoirUnits: Double?,
    modifier: Modifier = Modifier
) {
    val reservoirColor = when {
        reservoirUnits == null || needsSetup -> MaterialTheme.colorScheme.onSurfaceVariant
        reservoirUnits <= 10.0               -> AapsTheme.generalColors.statusCritical
        reservoirUnits <= 30.0               -> AapsTheme.generalColors.statusWarning
        else                                 -> AapsTheme.generalColors.activeInsulinText
    }
    val reservoirText = when {
        needsSetup || reservoirUnits == null -> "--"
        reservoirUnits >= 50.0               -> stringResource(R.string.trio_reservoir_over_50)
        else                                 -> stringResource(
            R.string.trio_reservoir_units,
            reservoirUnits.roundToInt()
        )
    }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(AapsSpacing.small)
    ) {
        Surface(
            modifier = Modifier.height(AapsSpacing.chipHeight),
            shape = RoundedCornerShape(AapsSpacing.chipHeight),
            color = Color.Transparent,
            border = BorderStroke(
                width = AapsSpacing.extraSmall,
                color = reservoirColor.copy(alpha = 0.4f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = AapsSpacing.medium),
                horizontalArrangement = Arrangement.spacedBy(AapsSpacing.small),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (needsSetup) Icons.Default.Warning else IcPumpCartridge,
                    contentDescription = null,
                    tint = if (needsSetup) MaterialTheme.colorScheme.error else reservoirColor,
                    modifier = Modifier.size(AapsSpacing.chipIconSize)
                )
                Text(
                    text = reservoirText,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (needsSetup) MaterialTheme.colorScheme.error else reservoirColor
                )
            }
        }
        Row(
            modifier = Modifier
                .height(AapsSpacing.chipHeight)
                .padding(horizontal = AapsSpacing.medium),
            horizontalArrangement = Arrangement.spacedBy(AapsSpacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (suspended) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = AapsTheme.generalColors.statusCritical,
                    modifier = Modifier.size(AapsSpacing.pumpStatusIconSize)
                )
            } else if (timeRemainingText != null) {
                Icon(
                    imageVector = IcTimerSand,
                    contentDescription = null,
                    tint = if (pumpExpiring) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(AapsSpacing.pumpStatusIconSize)
                )
            }
            Text(
                text = when {
                    suspended                 -> stringResource(R.string.widget_rm_suspended)
                    needsSetup                -> stringResource(R.string.trio_no_pump)
                    timeRemainingText != null -> timeRemainingText
                    else                      -> "--"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (suspended) {
                    AapsTheme.generalColors.statusCritical
                } else if (pumpExpiring) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun PredictionText(
    predictedText: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(AapsSpacing.chipHeight)
            .padding(horizontal = AapsSpacing.medium),
        horizontalArrangement = Arrangement.spacedBy(AapsSpacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.ArrowCircleRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(AapsSpacing.chipIconSize)
        )
        Text(
            text = predictedText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SensorAgeText(
    sensorInfo: SensorInfo,
    modifier: Modifier = Modifier
) {
    val now = Clock.System.now().toEpochMilliseconds()
    val age = sensorInfo.startedAt?.let {
        (now - it).coerceAtLeast(0L)
    }
    val ageText = age?.let {
        stringResource(R.string.trio_sensor_age, it / 86_400_000L, (age / 3_600_000L) % 24)
    } ?: stringResource(R.string.trio_sensor_age_unavailable)
    val sensorOldOrUnavailable = age?.let {
        it.milliseconds >= 13.days
    } ?: true
    Row(
        modifier = modifier
            .padding(horizontal = AapsSpacing.medium),
        horizontalArrangement = Arrangement.spacedBy(AapsSpacing.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Sensors,
            contentDescription = null,
            tint = if (sensorOldOrUnavailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(AapsSpacing.chipIconSize)
        )
        Text(
            text = ageText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (sensorOldOrUnavailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PredictionInfoBottomSheet(
    profileName: String,
    isProfileModified: Boolean,
    profileProgress: Float,
    profileSceneManaged: Boolean,
    tempTargetText: String,
    tempTargetState: TempTargetChipState,
    tempTargetProgress: Float,
    tempTargetReason: TT.Reason?,
    tempTargetSceneManaged: Boolean,
    runningMode: RM.Mode?,
    runningModeText: String,
    runningModeRemaining: String,
    runningModeProgress: Float,
    runningModeSceneManaged: Boolean,
    smbEnabled: Boolean,
    tbrState: TbrState,
    algorithmReasoning: String?,
    iobUiState: IobUiState,
    cobUiState: CobUiState,
    sensitivityUiState: SensitivityUiState,
    commandsAllowed: Boolean,
    onNavigate: (NavigationRequest) -> Unit,
    onTbrChipClick: () -> Unit,
    onIobChipClick: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(AapsSpacing.extraLarge),
            verticalArrangement = Arrangement.spacedBy(AapsSpacing.medium)
        ) {
            OverviewChipsColumn(
                runningMode = runningMode,
                runningModeText = runningModeText,
                runningModeRemaining = runningModeRemaining,
                runningModeProgress = runningModeProgress,
                runningModeSceneManaged = runningModeSceneManaged,
                smbEnabled = smbEnabled,
                profileName = profileName,
                isProfileModified = isProfileModified,
                profileProgress = profileProgress,
                profileSceneManaged = profileSceneManaged,
                tempTargetText = tempTargetText,
                tempTargetState = tempTargetState,
                tempTargetProgress = tempTargetProgress,
                tempTargetReason = tempTargetReason,
                tempTargetSceneManaged = tempTargetSceneManaged,
                tbrState = tbrState,
                iobUiState = iobUiState,
                cobUiState = cobUiState,
                sensitivityUiState = sensitivityUiState,
                onNavigate = onNavigate,
                onTbrChipClick = onTbrChipClick,
                onIobChipClick = onIobChipClick,
                commandsAllowed = commandsAllowed,
                modifier = Modifier.fillMaxWidth()
            )
            algorithmReasoning
                ?.takeIf { it.isNotBlank() }
                ?.let { reasoning ->
                    Text(
                        modifier = Modifier.padding(top = 4.dp),
                        text = stringResource(R.string.trio_loop_reasoning),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = reasoning,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
        }
    }
}

@Composable
private fun TrioNotificationButton(
    notificationCount: Int,
    highestLevel: NotificationLevel?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = notificationCount > 0
    Surface(
        onClick = onClick,
        enabled = visible,
        shape = RoundedCornerShape(AapsSpacing.chipCornerRadius),
        color = highestLevel?.toColor() ?: MaterialTheme.colorScheme.primary,
        modifier = modifier.alpha(if (visible) 1f else 0f)
    ) {
        BadgedBox(
            badge = {
                Badge {
                    Text(text = notificationCount.toString())
                }
            },
            modifier = Modifier.padding(AapsSpacing.small)
        ) {
            IconButton(
                onClick = onClick,
                enabled = visible,
                modifier = Modifier.size(AapsSpacing.xxLarge)
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = AapsTheme.generalColors.onNotification
                )
            }
        }
    }
}

@Composable
private fun MetricRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailingContent: @Composable RowScope.() -> Unit = {}
) {
    Box(
        modifier = modifier.clickable(enabled = onClick != null, onClick = onClick ?: {}),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AapsSpacing.medium, vertical = AapsSpacing.small),
            horizontalArrangement = Arrangement.spacedBy(AapsSpacing.small),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = MaterialTheme.typography.bodySmall.lineHeight
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            trailingContent()
        }
    }
}

@Preview(showBackground = true, widthDp = 400)
@Composable
private fun TrioBolusingCardPreview() {
    AapsTheme(
        uiMode = UiMode.SYSTEM,
    ) {
        Column {
            TrioBolusingCard(
                state = BolusProgressState(
                    2.0, false, false, 20, TextRef.Literal(""), TextRef.Literal(""),
                    PumpInsulin(0.5), false, true, false,
                ),
                onClick = {},
            )
            TrioBolusingCard(
                state = BolusProgressState(
                    2.0, false, false, 0, TextRef.Literal(""), TextRef.Literal(""),
                    PumpInsulin(0.0), false, true, false,
                ),
                onClick = {},
            )
        }
    }
}
