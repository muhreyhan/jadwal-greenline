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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import id.krl.serpong.data.TripItem
import id.krl.serpong.data.TripMode
import id.krl.serpong.data.model.StationScheduleGroup
import id.krl.serpong.ui.theme.GlassBackdrop
import id.krl.serpong.ui.theme.KrlColors
import id.krl.serpong.ui.theme.LocalGlass
import id.krl.serpong.ui.theme.glassBorder
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalTime

@Composable
fun MainScreen(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showDestinationDialog by remember { mutableStateOf(false) }
    val glass = LocalGlass.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Widget meminta pemilih stasiun kerja langsung terbuka.
    LaunchedEffect(state.openPickerRequest) {
        if (state.openPickerRequest) {
            showDestinationDialog = true
            viewModel.consumePickerRequest()
        }
    }

    val isDeparture = state.mode == TripMode.BERANGKAT
    val homeName = state.selectedStationName.toTitleCase()
    val workName = GreenLineRoute.findStation(state.selectedDestinationCode)?.name ?: "Tanah Abang"
    // Berangkat: rumah -> kerja. Pulang: kerja -> rumah.
    val originName = if (isDeparture) homeName else workName
    val destinationName = if (isDeparture) workName else homeName

    Box(modifier = Modifier.fillMaxSize()) {
        if (glass) GlassBackdrop()
        Scaffold(
            containerColor = if (glass) Color.Transparent else MaterialTheme.colorScheme.background,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
                TripHeader(
                    mode = state.mode,
                    stations = state.stations,
                    homeCode = state.selectedStationCode,
                    homeName = homeName,
                    workCode = state.selectedDestinationCode,
                    workName = workName,
                    routePlan = state.routePlan,
                    currentTimeText = state.currentTimeText,
                    isWeekend = state.isWeekend,
                    onSelectStation = { viewModel.selectStation(it) },
                    onPickWorkStation = { showDestinationDialog = true },
                    onRefreshClick = { viewModel.refreshNow() },
                    onSettingsClick = { showUrlDialog = true }
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 14.dp, bottom = 4.dp)
                ) {
                    TripModeTabs(
                        selected = state.mode,
                        onSelect = { viewModel.selectMode(it) }
                    )
                }

                TripContent(
                    state = state,
                    homeName = homeName,
                    originName = originName,
                    destinationName = destinationName,
                    onPickWorkStation = { showDestinationDialog = true },
                    onSelectWorkStation = { viewModel.selectDestination(it) },
                    onSelectTargetArrival = { viewModel.selectTargetArrival(it) },
                    onSelectReturnWindow = { viewModel.selectReturnWindow(it) },
                    onToggleShowPassed = { viewModel.toggleShowPassed() },
                    onSyncClick = { viewModel.syncFromGitHub() },
                    onAutoSyncToggle = { viewModel.toggleAutoSync(it) }
                )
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
            title = if (isDeparture) "Pilih Stasiun Tujuan" else "Pilih Stasiun Awal Pulang",
            pickedLabel = if (isDeparture) "Tujuan" else "Naik",
            reversed = !isDeparture,
            onDismiss = { showDestinationDialog = false },
            onSelect = {
                viewModel.selectDestination(it)
                showDestinationDialog = false
            }
        )
    }
}

private fun String.toTitleCase(): String =
    lowercase().split(" ").joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

@Composable
private fun TripContent(
    state: MainUiState,
    homeName: String,
    originName: String,
    destinationName: String,
    onPickWorkStation: () -> Unit,
    onSelectWorkStation: (String) -> Unit,
    onSelectTargetArrival: (LocalTime) -> Unit,
    onSelectReturnWindow: (ReturnWindow) -> Unit,
    onToggleShowPassed: () -> Unit,
    onSyncClick: () -> Unit,
    onAutoSyncToggle: (Boolean) -> Unit
) {
    val isDeparture = state.mode == TripMode.BERANGKAT
    val travelMinutes = state.routePlan?.estimatedMinutes ?: 0L
    val visibleTrips = remember(state.trips, state.showPassedTrips) {
        if (state.showPassedTrips) state.trips else state.trips.filter { !it.isPassed }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "next") {
            NextTripCard(
                trip = state.nextTrip,
                mode = state.mode,
                originName = originName,
                destinationName = destinationName
            )
        }

        item(key = "recommendation") {
            RecommendationCard(
                mode = state.mode,
                originName = originName,
                destinationName = destinationName,
                travelMinutes = travelMinutes,
                targetArrival = state.targetArrivalTime,
                selectedReturnWindow = state.selectedReturnWindow,
                recommendations = state.recommendations,
                onSelectTargetArrival = onSelectTargetArrival,
                onSelectReturnWindow = onSelectReturnWindow
            )
        }

        item(key = "route") {
            RouteCard(
                title = if (isDeparture) "RUTE BERANGKAT" else "RUTE PULANG",
                pickLabel = if (isDeparture) "Ubah tujuan" else "Ubah stasiun awal",
                originName = originName,
                destinationName = destinationName,
                routePlan = state.routePlan,
                lockedAtStart = isDeparture,
                onPickDestinationClick = onPickWorkStation,
                onSelectDestination = onSelectWorkStation
            )
        }

        item(key = "scheduleHeader") {
            ScheduleSectionHeader(
                mode = state.mode,
                originName = originName,
                destinationName = destinationName,
                homeName = homeName,
                showPassed = state.showPassedTrips,
                onToggle = onToggleShowPassed
            )
        }

        if (visibleTrips.isEmpty()) {
            item(key = "emptySchedule") {
                Text(
                    text = if (state.trips.isEmpty()) {
                        "Tidak ada jadwal untuk rute ini."
                    } else {
                        "Tidak ada kereta tersisa hari ini."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            items(
                items = visibleTrips,
                key = { "${state.mode}-${it.schedule.trainId}-${it.boardingTime}" }
            ) { item ->
                ScheduleTimelineCard(item = item, modifier = Modifier.animateItem())
            }
        }

        item(key = "sync") {
            SyncStatusBar(
                lastUpdatedText = state.lastUpdatedText,
                isSyncing = state.isSyncing,
                autoSyncEnabled = state.autoSyncEnabled,
                onSyncClick = onSyncClick,
                onAutoSyncToggle = onAutoSyncToggle
            )
        }
    }
}

@Composable
private fun TripHeader(
    mode: TripMode,
    stations: List<StationScheduleGroup>,
    homeCode: String,
    homeName: String,
    workCode: String,
    workName: String,
    routePlan: RoutePlan?,
    currentTimeText: String,
    isWeekend: Boolean,
    onSelectStation: (String) -> Unit,
    onPickWorkStation: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val glass = LocalGlass.current
    val shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
    val headerBrush = if (glass) {
        Brush.verticalGradient(
            colors = listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.06f))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF073B26), Color(0xFF0D5C3C), Color(0xFF12724B))
        )
    }
    val stops = ((routePlan?.stationsPassed?.size ?: 0) - 1).coerceAtLeast(0)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(brush = headerBrush, shape = shape)
            .then(if (glass) Modifier.border(border = glassBorder(), shape = shape) else Modifier)
            .statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "GREEN LINE • ${if (isWeekend) "AKHIR PEKAN" else "HARI KERJA"}",
                            color = KrlColors.EmeraldBright,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (mode == TripMode.BERANGKAT) "Berangkat Kerja" else "Pulang Kerja",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (currentTimeText.isNotEmpty()) {
                        Text(
                            text = "Sekarang $currentTimeText",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp),
                            maxLines = 1
                        )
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
                        contentDescription = "Pengaturan"
                    )
                }
            }

            // Stasiun awal & tujuan bertukar posisi mengikuti mode Berangkat / Pulang.
            Crossfade(targetState = mode, label = "routeSlots") { m ->
                val homeSlot: @Composable (Modifier) -> Unit = { mod ->
                    HomeStationSlot(
                        label = if (m == TripMode.BERANGKAT) "STASIUN AWAL" else "STASIUN TUJUAN",
                        stations = stations,
                        homeCode = homeCode,
                        homeName = homeName,
                        onSelectStation = onSelectStation,
                        modifier = mod
                    )
                }
                val workSlot: @Composable (Modifier) -> Unit = { mod ->
                    RouteSlot(
                        label = if (m == TripMode.BERANGKAT) "STASIUN TUJUAN" else "STASIUN AWAL",
                        name = workName,
                        caption = "$workCode • Tempat kerja",
                        showChevron = true,
                        onClick = onPickWorkStation,
                        modifier = mod
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (m == TripMode.BERANGKAT) homeSlot(Modifier.weight(1f)) else workSlot(Modifier.weight(1f))
                    Surface(color = Color.White.copy(alpha = 0.18f), shape = CircleShape) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowForward,
                            contentDescription = "menuju",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp)
                        )
                    }
                    if (m == TripMode.BERANGKAT) workSlot(Modifier.weight(1f)) else homeSlot(Modifier.weight(1f))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = KrlColors.EmeraldBright,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (routePlan != null) {
                        "Estimasi perjalanan ±${routePlan.estimatedMinutes} menit • $stops perhentian"
                    } else {
                        "Pilih stasiun kerja untuk melihat estimasi"
                    },
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RouteSlot(
    label: String,
    name: String,
    caption: String,
    showChevron: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = KrlColors.EmeraldBright,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = caption,
                    color = Color.White.copy(alpha = 0.72f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Slot stasiun rumah (Serpong / Jurangmangu) dengan menu pilihan. */
@Composable
private fun HomeStationSlot(
    label: String,
    stations: List<StationScheduleGroup>,
    homeCode: String,
    homeName: String,
    onSelectStation: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        RouteSlot(
            label = label,
            name = homeName,
            caption = "$homeCode • Rumah",
            showChevron = stations.size > 1,
            onClick = { if (stations.size > 1) expanded = true },
            modifier = Modifier.fillMaxWidth()
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            stations.forEach { station ->
                val selected = station.stationCode.equals(homeCode, ignoreCase = true)
                DropdownMenuItem(
                    text = {
                        Text(
                            text = "${station.stationName.toTitleCase()} (${station.stationCode})",
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    trailingIcon = {
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectStation(station.stationCode)
                    }
                )
            }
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
private fun NextTripCard(
    trip: TripItem?,
    mode: TripMode,
    originName: String,
    destinationName: String
) {
    val glass = LocalGlass.current
    val shape = RoundedCornerShape(22.dp)
    val brush = if (glass) {
        Brush.linearGradient(listOf(KrlColors.EmeraldAccent.copy(alpha = 0.34f), KrlColors.EmeraldAccent.copy(alpha = 0.12f)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF0D5C3C), Color(0xFF12724B)))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(brush)
            .then(if (glass) Modifier.border(glassBorder(), shape) else Modifier)
            .padding(16.dp)
    ) {
        if (trip == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = Color.White.copy(alpha = 0.85f))
                Column {
                    Text(
                        text = "Operasional Hari Ini Selesai",
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Tidak ada kereta ${mode.label.lowercase()} tersisa dari $originName.",
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            val travel = Duration.between(trip.boardingTime, trip.arrivalTime).toMinutes()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "KERETA BERIKUTNYA • ${mode.label.uppercase()}",
                    color = KrlColors.EmeraldBright,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    maxLines = 1
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = RecommendationCalculator.formatTime(trip.boardingTime),
                        color = Color.White,
                        style = TextStyle(
                            fontSize = 34.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        maxLines = 1
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Naik di $originName",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "KA ${trip.schedule.trainId} • ke ${trip.schedule.destination.toTitleCase()}",
                            color = Color.White.copy(alpha = 0.78f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(color = KrlColors.EmeraldBright, shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = trip.countdownText,
                            color = Color(0xFF042F1E),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
                Surface(
                    color = Color.White.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = KrlColors.EmeraldBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Tiba di $destinationName ~${RecommendationCalculator.formatTime(trip.arrivalTime)} WIB • ±$travel menit",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.sp),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TripModeTabs(
    selected: TripMode,
    onSelect: (TripMode) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val tabs = TripMode.entries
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
                    .height(44.dp)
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
                            .height(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(tab)
                                }
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (tab == TripMode.BERANGKAT) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            color = contentColor,
                            style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 0.sp),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    mode: TripMode,
    originName: String,
    destinationName: String,
    travelMinutes: Long,
    targetArrival: LocalTime,
    selectedReturnWindow: ReturnWindow,
    recommendations: List<DepartureRecommendation>,
    onSelectTargetArrival: (LocalTime) -> Unit,
    onSelectReturnWindow: (ReturnWindow) -> Unit
) {
    val isDeparture = mode == TripMode.BERANGKAT
    val haptic = LocalHapticFeedback.current
    val targetOptions = remember {
        listOf(LocalTime.of(6, 30), LocalTime.of(7, 0), LocalTime.of(7, 30), LocalTime.of(8, 0))
    }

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
                    text = "REKOMENDASI ${mode.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isDeparture) {
                        "Target tiba di $destinationName ≤ ${RecommendationCalculator.formatTime(targetArrival)} WIB"
                    } else {
                        "Pulang dari $originName mulai ${RecommendationCalculator.formatTime(selectedReturnWindow.startTime)} WIB"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$originName → $destinationName • estimasi perjalanan ±$travelMinutes menit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isDeparture) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    targetOptions.forEach { option ->
                        val isSelected = option == targetArrival
                        Surface(
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTargetArrival(option)
                                }
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = RecommendationCalculator.formatTime(option),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ReturnWindow.entries.chunked(2).forEach { rowItems ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowItems.forEach { window ->
                                val isSelected = window == selectedReturnWindow
                                Surface(
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectReturnWindow(window)
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                        Text(
                                            text = window.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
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
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InfoChip(selectedReturnWindow.crowdLabel)
                        Text(
                            text = selectedReturnWindow.tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (recommendations.isEmpty()) {
                Text(
                    text = if (isDeparture) {
                        "Tidak ada kereta menuju $destinationName di jendela waktu ini. Coba ubah target jam atau stasiun tujuan."
                    } else {
                        "Tidak ada kereta dari $originName setelah jam ini. Coba pilih jendela waktu lebih awal."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(
                    modifier = Modifier.animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    recommendations.forEach { rec ->
                        val bufferText = if (isDeparture) {
                            when {
                                rec.bufferMinutes > 0 -> "${rec.bufferMinutes} mnt sebelum ${RecommendationCalculator.formatTime(targetArrival)}"
                                rec.bufferMinutes == 0L -> "Tepat pukul ${RecommendationCalculator.formatTime(targetArrival)}"
                                else -> "Lewat ${-rec.bufferMinutes} mnt dari target"
                            }
                        } else {
                            if (rec.bufferMinutes <= 0L) {
                                "Tepat ${RecommendationCalculator.formatTime(selectedReturnWindow.startTime)}"
                            } else {
                                "Tunggu ${rec.bufferMinutes} mnt dari ${RecommendationCalculator.formatTime(selectedReturnWindow.startTime)}"
                            }
                        }
                        DepartureRecommendationCard(
                            rec = rec,
                            bufferText = bufferText,
                            travelMinutes = travelMinutes
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleSectionHeader(
    mode: TripMode,
    originName: String,
    destinationName: String,
    homeName: String,
    showPassed: Boolean,
    onToggle: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "JADWAL ${mode.label.uppercase()} • $originName → $destinationName",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = if (showPassed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onToggle)
            ) {
                Text(
                    text = if (showPassed) "Sembunyikan yang lewat" else "Tampilkan yang lewat",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
        if (mode == TripMode.PULANG) {
            Text(
                text = "Jam naik di $originName adalah estimasi dari jadwal Stasiun $homeName dikurangi waktu tempuh.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RouteCard(
    title: String,
    pickLabel: String,
    lockedAtStart: Boolean,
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
                    text = title,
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
                        text = pickLabel,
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
                    RouteStrip(
                        routePlan = routePlan,
                        lockedAtStart = lockedAtStart,
                        onSelectStation = onSelectDestination
                    )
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
    lockedAtStart: Boolean,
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
                    .clickable(enabled = if (lockedAtStart) !isOrigin else !isDestination) {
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
                    text = if (isOrigin) "Awal" else "+${kotlin.math.abs(station.minutesFromTanahAbang - routePlan.origin.minutesFromTanahAbang)}m",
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
    title: String,
    pickedLabel: String,
    reversed: Boolean,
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
                text = title,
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
                            if (reversed) "${plan.destination.name} → ${origin?.name}" else "${origin?.name} → ${plan.destination.name}"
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
                        pickedLabel = pickedLabel,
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
    pickedLabel: String,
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
            isOrigin -> InfoChip("Rumah")
            isDestination -> InfoChip("$pickedLabel • ±${minutesFromOrigin}m")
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
    bufferText: String,
    travelMinutes: Long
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
                text = RecommendationCalculator.formatTime(rec.boardingTime),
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
                    text = "Tiba ~${RecommendationCalculator.formatTime(rec.estimatedArrival)} WIB • ±$travelMinutes mnt perjalanan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = bufferText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isOptimal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (rec.isPassedToday) {
                    Text(
                        text = "Sudah lewat hari ini (opsi untuk besok)",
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
    item: TripItem,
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
                text = RecommendationCalculator.formatTime(item.boardingTime),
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
                        text = "KA ${item.schedule.trainId} • tiba ~${RecommendationCalculator.formatTime(item.arrivalTime)}",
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
                    text = "Tema juga diterapkan pada widget. Stasiun awal & tujuan widget mengikuti pilihan Anda di layar utama; di widget, ketuk stasiun rumah untuk mengganti (Serpong ⇄ Jurangmangu) dan ketuk stasiun kerja untuk memilih ulang.",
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
