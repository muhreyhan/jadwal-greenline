package id.krl.serpong.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.krl.serpong.data.DepartureRecommendation
import id.krl.serpong.data.GreenLineRoute
import id.krl.serpong.data.RecommendationCalculator
import id.krl.serpong.data.RecommendationTier
import id.krl.serpong.data.ReturnWindow
import id.krl.serpong.data.RoutePlan
import id.krl.serpong.data.model.Direction
import id.krl.serpong.data.model.ScheduleItemState
import id.krl.serpong.data.model.StationScheduleGroup
import id.krl.serpong.ui.theme.GlassBackdrop
import id.krl.serpong.ui.theme.KrlColors
import id.krl.serpong.ui.theme.LocalGlass
import id.krl.serpong.ui.theme.glassBorder
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showUrlDialog by remember { mutableStateOf(false) }
    var showDestinationDialog by remember { mutableStateOf(false) }

    val destinationName = state.activeRoutePlan?.destination?.name
        ?: GreenLineRoute.findStation(state.selectedDestinationCode)?.name
        ?: "Tanah Abang"

    val showScrollToNext by remember(state.nextTrainIndex, state.selectedTab) {
        derivedStateOf {
            state.selectedTab != MainTab.REKOMENDASI &&
                state.nextTrainIndex >= 0 &&
                listState.firstVisibleItemIndex > state.nextTrainIndex + 1
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(state.selectedTab, state.nextTrainIndex, state.schedules.size) {
        if (state.selectedTab != MainTab.REKOMENDASI && state.nextTrainIndex >= 0) {
            listState.animateScrollToItem(index = state.nextTrainIndex)
        }
    }

    val glass = LocalGlass.current
    Box(modifier = Modifier.fillMaxSize()) {
    if (glass) GlassBackdrop()
    Scaffold(
        containerColor = if (glass) Color.Transparent else MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding()
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = showScrollToNext,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                SmallFloatingActionButton(
                    onClick = {
                        if (state.nextTrainIndex >= 0) {
                            scope.launch {
                                listState.animateScrollToItem(state.nextTrainIndex)
                            }
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = "Ke kereta terdekat"
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            HeroStationHeader(
                stations = state.stations,
                selectedStationCode = state.selectedStationCode,
                selectedStationName = state.selectedStationName,
                currentTimeText = state.currentTimeText,
                isWeekend = state.isWeekend,
                nextTrain = state.nextTrain,
                selectedDirection = state.selectedDirection,
                destinationName = destinationName,
                onDestinationClick = { showDestinationDialog = true },
                onSelectStation = { viewModel.selectStation(it) },
                onRefreshClick = { viewModel.refreshNow() },
                onSettingsClick = { showUrlDialog = true }
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 14.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MainTabSegmentedControl(
                    selected = state.selectedTab,
                    onSelect = { viewModel.selectTab(it) }
                )

                SyncStatusBar(
                    lastUpdatedText = state.lastUpdatedText,
                    isSyncing = state.isSyncing,
                    autoSyncEnabled = state.autoSyncEnabled,
                    onSyncClick = { viewModel.syncFromGitHub() },
                    onAutoSyncToggle = { viewModel.toggleAutoSync(it) }
                )
            }

            Crossfade(
                targetState = state.selectedTab == MainTab.REKOMENDASI,
                label = "tabContent",
                modifier = Modifier.fillMaxSize()
            ) { isRecommendation ->
            if (isRecommendation) {
                RecommendationContent(
                    stationCode = state.selectedStationCode,
                    stationName = state.selectedStationName,
                    destinationName = destinationName,
                    routePlan = state.activeRoutePlan,
                    travelMinutes = state.travelToTanahAbangMinutes,
                    targetArrival = state.targetArrivalTime,
                    recommendations = state.morningRecommendations,
                    selectedReturnWindow = state.selectedReturnWindow,
                    onPickDestinationClick = { showDestinationDialog = true },
                    onSelectDestination = { viewModel.selectDestination(it) },
                    onSelectTargetArrival = { viewModel.selectTargetArrival(it) },
                    onSelectReturnWindow = { viewModel.selectReturnWindow(it) }
                )
            } else if (state.schedules.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada jadwal untuk arah ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = state.schedules,
                        key = { "${it.schedule.trainId}-${it.schedule.departureTime}" }
                    ) { item ->
                        val plan = state.activeRoutePlan
                        val missesDestination = plan != null &&
                            item.schedule.direction == plan.direction &&
                            !GreenLineRoute.doesTrainReachDestination(item.schedule, plan.destination.code)
                        ScheduleTimelineCard(
                            item = item,
                            missesDestinationName = if (missesDestination) plan?.destination?.name else null,
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
            }
        }
    }
    }

    if (showUrlDialog) {
        RemoteUrlDialog(
            glassTheme = state.glassTheme,
            onGlassThemeChange = { viewModel.toggleGlassTheme(it) },
            currentUrl = state.remoteUrl,
            onDismiss = { showUrlDialog = false },
            onSave = {
                viewModel.updateRemoteUrl(it)
                showUrlDialog = false
            },
            onReset = {
                viewModel.resetRemoteUrl()
                showUrlDialog = false
            }
        )
    }

    if (showDestinationDialog) {
        DestinationPickerSheet(
            originCode = state.selectedStationCode,
            currentDestinationCode = state.selectedDestinationCode,
            onDismiss = { showDestinationDialog = false },
            onSelect = {
                viewModel.selectDestination(it)
                showDestinationDialog = false
            }
        )
    }
}

@Composable
private fun HeroStationHeader(
    stations: List<StationScheduleGroup>,
    selectedStationCode: String,
    selectedStationName: String,
    currentTimeText: String,
    isWeekend: Boolean,
    nextTrain: ScheduleItemState?,
    selectedDirection: Direction,
    destinationName: String,
    onDestinationClick: () -> Unit,
    onSelectStation: (String) -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val glass = LocalGlass.current
    val headerBrush = if (glass) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.06f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF073B26),
                Color(0xFF0D5C3C),
                Color(0xFF12724B)
            )
        )
    }
    val displayStation = selectedStationName.lowercase().replaceFirstChar { it.uppercase() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = headerBrush,
                shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
            )
            .then(
                if (glass) {
                    Modifier.border(
                        border = glassBorder(),
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                    )
                } else {
                    Modifier
                }
            )
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "$selectedStationCode • GREEN LINE",
                                color = KrlColors.EmeraldBright,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Stasiun $displayStation",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (currentTimeText.isNotEmpty()) {
                        Text(
                            text = "$currentTimeText • ${if (isWeekend) "Akhir Pekan" else "Hari Kerja"}",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onDestinationClick)
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = KrlColors.EmeraldBright,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Tujuan: $destinationName",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "Ubah stasiun tujuan",
                                tint = Color.White.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.padding(start = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HeaderIconButton(
                        onClick = onRefreshClick,
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Hitung ulang waktu"
                    )
                    HeaderIconButton(
                        onClick = onSettingsClick,
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Pengaturan URL GitHub"
                    )
                }
            }

            if (stations.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    stations.forEach { station ->
                        val isSelected = station.stationCode.equals(selectedStationCode, ignoreCase = true)
                        val label = station.stationName.lowercase().replaceFirstChar { it.uppercase() }
                        val chipColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                KrlColors.EmeraldBright
                            } else {
                                Color.White.copy(alpha = 0.14f)
                            },
                            label = "stationChip"
                        )
                        Surface(
                            color = chipColor,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectStation(station.stationCode) }
                        ) {
                            Text(
                                text = "$label (${station.stationCode})",
                                color = if (isSelected) Color(0xFF042F1E) else Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            NextTrainSpotlightCard(
                nextTrain = nextTrain,
                selectedDirection = selectedDirection
            )
        }
    }
}

@Composable
private fun HeaderIconButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = CircleShape,
        modifier = Modifier.size(38.dp)
    ) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun NextTrainSpotlightCard(
    nextTrain: ScheduleItemState?,
    selectedDirection: Direction
) {
    Surface(
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(20.dp),
        border = if (LocalGlass.current) glassBorder() else BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (nextTrain == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f)
                )
                Column {
                    Text(
                        text = "Operasional Hari Ini Selesai",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Tidak ada kereta tersisa arah ${selectedDirection.shortLabel}.",
                        color = Color.White.copy(alpha = 0.78f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "BERIKUTNYA • ARAH ${selectedDirection.shortLabel.uppercase()}",
                    color = KrlColors.EmeraldBright,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = nextTrain.schedule.departureTime,
                        color = Color.White,
                        style = TextStyle(
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nextTrain.schedule.destination,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "KA ${nextTrain.schedule.trainId}",
                            color = Color.White.copy(alpha = 0.76f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    Surface(
                        color = KrlColors.EmeraldBright,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = nextTrain.countdownText,
                            color = Color(0xFF042F1E),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTabSegmentedControl(
    selected: MainTab,
    onSelect: (MainTab) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val tabs = MainTab.entries
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
        ) {
            val tabWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = tabWidth * tabs.indexOf(selected),
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "tabIndicator"
            )
            Surface(
                color = if (LocalGlass.current) Color.White.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                shadowElevation = if (LocalGlass.current) 0.dp else 2.dp,
                border = if (LocalGlass.current) glassBorder() else null,
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .height(40.dp)
            ) {}

            Row(modifier = Modifier.fillMaxWidth()) {
                tabs.forEach { tab ->
                    val isSelected = tab == selected
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        label = "tabContent"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(tab)
                                }
                            }
                            .padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tab.label,
                            color = contentColor,
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationContent(
    stationCode: String,
    stationName: String,
    destinationName: String,
    routePlan: RoutePlan?,
    travelMinutes: Long,
    targetArrival: LocalTime,
    recommendations: List<DepartureRecommendation>,
    selectedReturnWindow: ReturnWindow,
    onPickDestinationClick: () -> Unit,
    onSelectDestination: (String) -> Unit,
    onSelectTargetArrival: (LocalTime) -> Unit,
    onSelectReturnWindow: (ReturnWindow) -> Unit
) {
    val targetOptions = remember {
        listOf(
            LocalTime.of(6, 30),
            LocalTime.of(7, 0),
            LocalTime.of(7, 30),
            LocalTime.of(8, 0)
        )
    }
    val displayStation = stationName.lowercase().replaceFirstChar { it.uppercase() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 28.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RouteCard(
                originName = displayStation,
                destinationName = destinationName,
                routePlan = routePlan,
                onPickDestinationClick = onPickDestinationClick,
                onSelectDestination = onSelectDestination
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = glassBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "BERANGKAT • ${stationName.uppercase()} → ${destinationName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Target tiba di $destinationName ≤ ${RecommendationCalculator.formatTime(targetArrival)} WIB",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Naik dari Stasiun $displayStation ($stationCode) ke $destinationName, estimasi waktu tempuh ±$travelMinutes menit.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        targetOptions.forEach { option ->
                            val isSelected = option == targetArrival
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectTargetArrival(option) }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = RecommendationCalculator.formatTime(option),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (recommendations.isEmpty()) {
                        Text(
                            text = "Tidak ada kereta menuju $destinationName di jendela waktu ini. Coba ubah target jam atau stasiun tujuan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(
                            modifier = Modifier.animateContentSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recommendations.forEach { rec ->
                                DepartureRecommendationCard(rec = rec, targetArrival = targetArrival)
                            }
                        }
                    }
                }
            }
        }

        item {
            val estReturnArrival = selectedReturnWindow.sampleDeparture
                .plusMinutes(travelMinutes)

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                border = glassBorder(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "PULANG FLEKSIBEL • ${destinationName.uppercase()} → ${stationName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Pilih jendela jam pulang yang nyaman",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Dari $destinationName ke $displayStation, Green Line melintas tiap ±15–25 menit (±$travelMinutes menit perjalanan).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReturnWindow.entries.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { window ->
                                    val isSelected = window == selectedReturnWindow
                                    Surface(
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        border = if (isSelected) {
                                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                                        } else {
                                            null
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onSelectReturnWindow(window) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = window.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Text(
                                                text = window.rangeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Simulasi: naik ~${RecommendationCalculator.formatTime(selectedReturnWindow.sampleDeparture)} WIB",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = selectedReturnWindow.crowdLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Estimasi tiba di $displayStation: ~${RecommendationCalculator.formatTime(estReturnArrival)} WIB",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = selectedReturnWindow.tip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RouteCard(
    originName: String,
    destinationName: String,
    routePlan: RoutePlan?,
    onPickDestinationClick: () -> Unit,
    onSelectDestination: (String) -> Unit
) {
    var showStops by remember { mutableStateOf(true) }
    val stopsCount = ((routePlan?.stationsPassed?.size ?: 0) - 1).coerceAtLeast(0)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
        border = glassBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RUTE PERJALANAN",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onPickDestinationClick,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Ubah tujuan",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = originName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowForward,
                    contentDescription = "menuju",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = destinationName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            if (routePlan == null) {
                Text(
                    text = "Pilih stasiun tujuan untuk melihat daftar stasiun yang dilewati.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoChip("$stopsCount perhentian")
                    InfoChip("±${routePlan.estimatedMinutes} menit")
                    InfoChip("Arah ${routePlan.direction.shortLabel}")
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showStops = !showStops },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Stasiun yang dilewati",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (showStops) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(
                    visible = showStops,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    RouteStrip(routePlan = routePlan, onSelectStation = onSelectDestination)
                }
            }
        }
    }
}

@Composable
private fun InfoChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

/** Garis stasiun horizontal; ketuk stasiun perantara untuk menjadikannya tujuan. */
@Composable
private fun RouteStrip(
    routePlan: RoutePlan,
    onSelectStation: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val stops = routePlan.stationsPassed
    val scrollState = rememberScrollState()
    val primary = MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
    ) {
        stops.forEachIndexed { index, station ->
            val isOrigin = index == 0
            val isDestination = index == stops.lastIndex
            val dotSize by animateDpAsState(
                targetValue = if (isOrigin || isDestination) 18.dp else 12.dp,
                animationSpec = spring(dampingRatio = 0.6f),
                label = "routeDot"
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(76.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !isOrigin) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectStation(station.code)
                    }
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(if (isOrigin) Color.Transparent else primary)
                    )
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .clip(CircleShape)
                            .background(if (isOrigin || isDestination) primary else MaterialTheme.colorScheme.surface)
                            .border(
                                width = 2.5.dp,
                                color = if (isOrigin || isDestination) primary else primary.copy(alpha = 0.7f),
                                shape = CircleShape
                            )
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(if (isDestination) Color.Transparent else primary)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = station.name,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isOrigin || isDestination) FontWeight.Bold else FontWeight.Medium,
                    color = if (isOrigin || isDestination) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                Text(
                    text = if (isOrigin) "Asal" else "+${kotlin.math.abs(station.minutesFromTanahAbang - routePlan.origin.minutesFromTanahAbang)}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOrigin) primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DestinationPickerSheet(
    originCode: String,
    currentDestinationCode: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var pending by remember { mutableStateOf(currentDestinationCode) }
    var query by remember { mutableStateOf("") }

    val originIdx = GreenLineRoute.indexOf(originCode)
    val pendingIdx = GreenLineRoute.indexOf(pending)
    val lo = minOf(originIdx, pendingIdx)
    val hi = maxOf(originIdx, pendingIdx)
    val plan = GreenLineRoute.resolveRoute(originCode, pending)
    val origin = GreenLineRoute.findStation(originCode)

    val visible = remember(query) {
        GreenLineRoute.stations.withIndex().filter {
            query.isBlank() ||
                it.value.name.contains(query.trim(), ignoreCase = true) ||
                it.value.code.contains(query.trim(), ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Pilih Stasiun Tujuan",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (plan != null) {
                            "${origin?.name} → ${plan.destination.name}"
                        } else {
                            "Pilih stasiun di daftar"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (plan != null) {
                        Text(
                            text = "${plan.stationsPassed.size - 1} perhentian • ±${plan.estimatedMinutes} menit • Arah ${plan.direction.shortLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Cari stasiun…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("THB" to "Tanah Abang", "PRP" to "Parung Panjang", "TGS" to "Tigaraksa", "RK" to "Rangkasbitung")
                    .filter { !it.first.equals(originCode, ignoreCase = true) }
                    .forEach { (code, label) ->
                        val selected = pending.equals(code, ignoreCase = true)
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    pending = code
                                }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
            ) {
                items(visible, key = { it.value.code }) { (idx, station) ->
                    StationPickerRow(
                        station = station,
                        index = idx,
                        lastIndex = GreenLineRoute.stations.lastIndex,
                        originIdx = originIdx,
                        pendingIdx = pendingIdx,
                        lo = lo,
                        hi = hi,
                        minutesFromOrigin = origin?.let {
                            kotlin.math.abs(station.minutesFromTanahAbang - it.minutesFromTanahAbang)
                        } ?: 0L,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            pending = station.code
                        }
                    )
                }
            }

            Button(
                onClick = {
                    scope.launch { sheetState.hide() }.invokeOnCompletion { onSelect(pending) }
                },
                enabled = plan != null,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = if (plan != null) "Pilih ${plan.destination.name}" else "Pilih tujuan",
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StationPickerRow(
    station: id.krl.serpong.data.GreenLineStation,
    index: Int,
    lastIndex: Int,
    originIdx: Int,
    pendingIdx: Int,
    lo: Int,
    hi: Int,
    minutesFromOrigin: Long,
    onClick: () -> Unit
) {
    val isOrigin = index == originIdx
    val isDestination = index == pendingIdx
    val inRoute = index in lo..hi
    val primary = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.outlineVariant

    val topColor by animateColorAsState(if (index > lo && index <= hi) primary else inactive, label = "lineTop")
    val bottomColor by animateColorAsState(if (index >= lo && index < hi) primary else inactive, label = "lineBottom")
    val dotSize by animateDpAsState(
        targetValue = if (isOrigin || isDestination) 20.dp else if (inRoute) 12.dp else 10.dp,
        animationSpec = spring(dampingRatio = 0.55f),
        label = "pickerDot"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !isOrigin, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .width(32.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .weight(1f)
                    .background(if (index == 0) Color.Transparent else topColor)
            )
            Box(
                modifier = Modifier
                    .size(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(if (isOrigin || isDestination) primary else if (inRoute) MaterialTheme.colorScheme.surface else inactive)
                        .border(
                            width = if (inRoute) 2.5.dp else 0.dp,
                            color = primary,
                            shape = CircleShape
                        )
                )
                if (isDestination && !isOrigin) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .weight(1f)
                    .background(if (index == lastIndex) Color.Transparent else bottomColor)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 10.dp)
        ) {
            Text(
                text = station.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (isOrigin || isDestination) FontWeight.Bold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = station.code,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        when {
            isOrigin -> InfoChip("Asal")
            isDestination -> InfoChip("Tujuan • ±${minutesFromOrigin}m")
            else -> Text(
                text = "±${minutesFromOrigin}m",
                style = MaterialTheme.typography.labelMedium,
                color = if (inRoute) primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
    }
}

@Composable
private fun DepartureRecommendationCard(
    rec: DepartureRecommendation,
    targetArrival: LocalTime
) {
    val isOptimal = rec.tier == RecommendationTier.OPTIMAL
    val containerColor = if (isOptimal) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val border = if (isOptimal) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        glassBorder()
    }

    val bufferText = when {
        rec.bufferMinutes > 0 -> "${rec.bufferMinutes} mnt sebelum ${RecommendationCalculator.formatTime(targetArrival)}"
        rec.bufferMinutes == 0L -> "Tepat pukul ${RecommendationCalculator.formatTime(targetArrival)}"
        else -> "Lewat ${-rec.bufferMinutes} mnt dari target"
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (rec.isPassedToday) 0.65f else 1f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = rec.schedule.departureTime,
                style = TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isOptimal) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (isOptimal) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = rec.tier.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isOptimal) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "KA ${rec.schedule.trainId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (rec.schedule.startsFromSerpong) {
                        Surface(
                            color = KrlColors.EmeraldSoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Start Serpong",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = KrlColors.EmeraldMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Est. tiba ~${RecommendationCalculator.formatTime(rec.estimatedArrival)} WIB • $bufferText",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (rec.isPassedToday) {
                    Text(
                        text = "Sudah berangkat hari ini (opsi untuk besok)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncStatusBar(
    lastUpdatedText: String,
    isSyncing: Boolean,
    autoSyncEnabled: Boolean,
    onSyncClick: () -> Unit,
    onAutoSyncToggle: (Boolean) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = glassBorder(),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMedium))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pembaruan Jadwal",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = lastUpdatedText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = onSyncClick,
                    enabled = !isSyncing,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSyncing) "Sync..." else "Update",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Sembunyikan opsi" else "Tampilkan opsi",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(20.dp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Auto-sync mingguan saat ada internet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(
                        checked = autoSyncEnabled,
                        onCheckedChange = onAutoSyncToggle,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ScheduleTimelineCard(
    item: ScheduleItemState,
    missesDestinationName: String?,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        item.isNext -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val borderStroke = when {
        item.isNext -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        else -> glassBorder()
    }
    val rowAlpha = if (item.isPassed) 0.45f else 1f
    val dotColor = when {
        item.isNext -> MaterialTheme.colorScheme.primary
        item.isPassed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        else -> KrlColors.EmeraldAccent
    }
    val weekdayOnly = "weekend" !in item.schedule.days

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        border = borderStroke,
        modifier = modifier
            .fillMaxWidth()
            .alpha(rowAlpha)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.schedule.departureTime,
                style = TextStyle(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (item.isNext) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )

            Spacer(modifier = Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(if (item.isNext) 10.dp else 8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.schedule.destination,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (item.isNext) FontWeight.Bold else FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "KA ${item.schedule.trainId}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (item.schedule.startsFromSerpong) {
                        Surface(
                            color = KrlColors.EmeraldSoft,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Start Serpong",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = KrlColors.EmeraldMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (missesDestinationName != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Tidak sampai $missesDestinationName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (weekdayOnly) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "Senin–Jumat",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (item.isNext) {
                Surface(
                    color = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = item.countdownText,
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Text(
                    text = if (item.isPassed) "Lewat" else item.countdownText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RemoteUrlDialog(
    glassTheme: Boolean,
    onGlassThemeChange: (Boolean) -> Unit,
    currentUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onReset: () -> Unit
) {
    var text by remember(currentUrl) { mutableStateOf(currentUrl) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = {
            Text(
                text = "Pengaturan",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Tema Tampilan",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "Standar", true to "Liquid Glass").forEach { (isGlass, label) ->
                        val selected = glassTheme == isGlass
                        Surface(
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onGlassThemeChange(isGlass) }
                        ) {
                            Text(
                                text = label,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "Tema juga diterapkan pada widget layar utama.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Masukkan URL raw jadwal_serpong.json dari repository GitHub Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Reset ke Default BuildConfig")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
