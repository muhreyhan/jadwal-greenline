package id.krl.serpong.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.ImageProvider
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import id.krl.serpong.MainActivity
import id.krl.serpong.R
import id.krl.serpong.data.ScheduleRepository
import id.krl.serpong.data.SettingsStore
import id.krl.serpong.data.TripItem
import id.krl.serpong.data.TripMode
import id.krl.serpong.data.TripPlan
import id.krl.serpong.data.TripPlanner
import id.krl.serpong.worker.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Extra intent saat widget membuka aplikasi. */
const val EXTRA_OPEN_PICKER = "open_picker"
const val EXTRA_OPEN_MODE = "open_mode"

private val wibZone: ZoneId = ZoneId.of("Asia/Jakarta")
private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/** Sebelum 12:00 WIB -> Berangkat, selebihnya -> Pulang. */
internal fun autoWidgetMode(now: LocalTime = LocalTime.now(wibZone)): TripMode =
    if (now.hour < 12) TripMode.BERANGKAT else TripMode.PULANG

/**
 * Mode yang tampil di widget: otomatis menurut jam, kecuali pengguna menukarnya manual.
 * Pilihan manual hanya berlaku selama mode otomatisnya tidak berganti (kembali otomatis lewat jam 12).
 */
internal fun effectiveWidgetMode(settings: SettingsStore, now: LocalTime = LocalTime.now(wibZone)): TripMode {
    val auto = autoWidgetMode(now)
    val override = settings.widgetModeOverride
    return if (override != null && settings.widgetModeOverrideAuto == auto) override else auto
}

private val KEY_REFRESH_TICK = longPreferencesKey("widget_refresh_tick")

private val ParamOpenPicker = ActionParameters.Key<String>(EXTRA_OPEN_PICKER)
private val ParamOpenMode = ActionParameters.Key<String>(EXTRA_OPEN_MODE)

class SerpongWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SerpongWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        SyncScheduler.setWidgetRefreshEnabled(context, true)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // Widget lama (sebelum pembaruan aplikasi) tidak memicu onEnabled; pastikan refresh terjadwal.
        SyncScheduler.setWidgetRefreshEnabled(context, true)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        SyncScheduler.setWidgetRefreshEnabled(context, false)
    }
}

/** Ketuk chip mode: tukar Berangkat <-> Pulang (kembali otomatis saat jam 12 terlewati). */
class ToggleModeAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val appContext = context.applicationContext
        val settings = SettingsStore(appContext)
        val auto = autoWidgetMode()
        val next = effectiveWidgetMode(settings).toggle()
        if (next == auto) {
            settings.widgetModeOverride = null
            settings.widgetModeOverrideAuto = null
        } else {
            settings.widgetModeOverride = next
            settings.widgetModeOverrideAuto = auto
        }
        SerpongWidget.syncAll(appContext)
    }
}

/** Ketuk stasiun rumah: ganti ke stasiun rumah berikutnya (Serpong <-> Jurangmangu). */
class CycleHomeStationAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val appContext = context.applicationContext
        val settings = SettingsStore(appContext)
        val stations = ScheduleRepository(appContext).loadSchedules().availableStations()
        if (stations.size > 1) {
            val current = stations.indexOfFirst {
                it.stationCode.equals(settings.selectedStationCode, ignoreCase = true)
            }.coerceAtLeast(0)
            val next = stations[(current + 1) % stations.size].stationCode
            settings.selectedStationCode = next
            settings.widgetStationCode = next
            if (settings.selectedDestinationCode.equals(next, ignoreCase = true)) {
                settings.selectedDestinationCode = "THB"
            }
        }
        SerpongWidget.syncAll(appContext)
    }
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        SerpongWidget.syncAll(context.applicationContext)
    }
}

/** Semua yang dibutuhkan untuk menggambar widget; dibaca ulang setiap kali widget disegarkan. */
private val SMALL_SIZE = DpSize(180.dp, 90.dp)
private val LARGE_SIZE = DpSize(200.dp, 160.dp)

private data class WidgetData(
    val mode: TripMode,
    val plan: TripPlan?,
    val updatedAt: String,
    val glass: Boolean,
    val canSwitchHome: Boolean
)

private suspend fun loadWidgetData(context: Context): WidgetData = withContext(Dispatchers.IO) {
    val settings = SettingsStore(context)
    val document = ScheduleRepository(context).loadSchedules()
    val mode = effectiveWidgetMode(settings)
    val homeGroup = document.stationGroup(settings.selectedStationCode)
    val workCode = settings.selectedDestinationCode
        .takeUnless { it.equals(homeGroup.stationCode, ignoreCase = true) } ?: "THB"
    WidgetData(
        mode = mode,
        plan = TripPlanner.plan(document, mode, homeGroup.stationCode, workCode),
        updatedAt = LocalTime.now(wibZone).format(timeFormatter),
        glass = settings.glassThemeEnabled,
        canSwitchHome = document.availableStations().size > 1
    )
}

class SerpongWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    /**
     * Kecil (4x2): stasiun awal/tujuan + kereta berikutnya.
     * Besar (tinggi >= ~3 baris): ditambah daftar jadwal berikutnya yang bisa di-scroll.
     */
    override val sizeMode = SizeMode.Responsive(setOf(SMALL_SIZE, LARGE_SIZE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initial = loadWidgetData(context)

        provideContent {
            // update() pada sesi Glance yang masih aktif hanya menyusun ulang komposisi, TIDAK memanggil
            // provideGlance lagi. Karena itu data dimuat ulang di sini setiap kali `tick` berubah.
            val tick = currentState<Preferences>()[KEY_REFRESH_TICK] ?: 0L
            val data by produceState(initialValue = initial, key1 = tick) {
                value = loadWidgetData(context)
            }
            GlanceTheme {
                WidgetContent(
                    mode = data.mode,
                    plan = data.plan,
                    updatedAt = data.updatedAt,
                    glass = data.glass,
                    canSwitchHome = data.canSwitchHome
                )
            }
        }
    }

    companion object {
        suspend fun syncAll(context: Context) {
            val ids = GlanceAppWidgetManager(context).getGlanceIds(SerpongWidget::class.java)
            ids.forEach { glanceId ->
                updateAppWidgetState(context, glanceId) { prefs ->
                    prefs[KEY_REFRESH_TICK] = System.currentTimeMillis()
                }
                SerpongWidget().update(context, glanceId)
            }
        }
    }
}

private fun openAppAction(mode: TripMode, openPicker: Boolean): Action =
    if (openPicker) {
        actionStartActivity<MainActivity>(
            actionParametersOf(ParamOpenMode to mode.name, ParamOpenPicker to "1")
        )
    } else {
        actionStartActivity<MainActivity>(actionParametersOf(ParamOpenMode to mode.name))
    }

@Composable
private fun WidgetContent(
    mode: TripMode,
    plan: TripPlan?,
    updatedAt: String,
    glass: Boolean,
    canSwitchHome: Boolean
) {
    val bgColor = ColorProvider(Color(0xFF082C1E))
    val surfaceColor = ColorProvider(if (glass) Color(0x1AFFFFFF) else Color(0xFF113F2C))
    val nextCardColor = ColorProvider(if (glass) Color(0x4D10B981) else Color(0xFF18563C))
    val accent = ColorProvider(Color(0xFF34D399))
    val textPrimary = ColorProvider(Color(0xFFFFFFFF))
    val textOnAccent = ColorProvider(Color(0xFF042F1E))
    val textSecondary = ColorProvider(Color(0xFFA7D7BE))

    val isDeparture = mode == TripMode.BERANGKAT
    val upcomingTrips = plan?.trips?.filter { !it.isPassed }.orEmpty()
    val next = upcomingTrips.firstOrNull()
    val after = upcomingTrips.getOrNull(1)
    val showList = LocalSize.current.height >= LARGE_SIZE.height

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(
                if (glass) {
                    GlanceModifier.background(ImageProvider(R.drawable.widget_glass_bg))
                } else {
                    GlanceModifier.background(bgColor)
                }
            )
            .padding(10.dp)
            .cornerRadius(20.dp)
    ) {
        // Baris 1: chip mode (ketuk untuk menukar), info, refresh.
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = GlanceModifier
                    .background(accent)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .clickable(actionRunCallback<ToggleModeAction>()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isDeparture) "☀ Berangkat" else "☾ Pulang",
                    maxLines = 1,
                    style = TextStyle(color = textOnAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                )
            }
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = "Diperbarui $updatedAt",
                maxLines = 1,
                style = TextStyle(color = textSecondary, fontSize = 10.sp),
                modifier = GlanceModifier.defaultWeight()
            )
            Box(
                modifier = GlanceModifier
                    .background(surfaceColor)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 9.dp, vertical = 3.dp)
                    .clickable(actionRunCallback<RefreshAction>()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "↻",
                    style = TextStyle(color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (plan == null) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .background(surfaceColor)
                    .cornerRadius(12.dp)
                    .padding(10.dp)
                    .clickable(openAppAction(mode, openPicker = true)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Pilih stasiun tujuan di aplikasi",
                    style = TextStyle(color = textSecondary, fontSize = 12.sp)
                )
            }
            return@Column
        }

        // Baris 2: stasiun awal -> stasiun tujuan.
        // Stasiun rumah (Serpong/Jurangmangu) bisa diganti langsung; stasiun kerja dipilih di aplikasi.
        val homeAction: Action = if (canSwitchHome) {
            actionRunCallback<CycleHomeStationAction>()
        } else {
            openAppAction(mode, openPicker = false)
        }
        val workAction = openAppAction(mode, openPicker = true)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StationBlock(
                label = "AWAL",
                name = plan.route.origin.name + if (isDeparture && canSwitchHome) " ⇄" else "",
                nameColor = textPrimary,
                labelColor = accent,
                background = surfaceColor,
                onClick = if (isDeparture) homeAction else workAction,
                modifier = GlanceModifier.defaultWeight()
            )
            Text(
                text = "→",
                modifier = GlanceModifier.padding(horizontal = 6.dp),
                style = TextStyle(color = accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            )
            StationBlock(
                label = "TUJUAN",
                name = plan.route.destination.name + if (!isDeparture && canSwitchHome) " ⇄" else "",
                nameColor = textPrimary,
                labelColor = accent,
                background = surfaceColor,
                onClick = if (isDeparture) workAction else homeAction,
                modifier = GlanceModifier.defaultWeight()
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Baris 3: kereta berikutnya.
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .then(if (showList) GlanceModifier else GlanceModifier.defaultWeight())
                .background(nextCardColor)
                .cornerRadius(12.dp)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clickable(openAppAction(mode, openPicker = false)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (next == null) {
                Text(
                    text = "Operasional ${mode.label.lowercase()} hari ini selesai",
                    maxLines = 2,
                    style = TextStyle(color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                )
            } else {
                NextTrainRow(
                    next = next,
                    after = after,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    textOnAccent = textOnAccent,
                    accent = accent
                )
            }
        }

        if (showList) {
            Spacer(modifier = GlanceModifier.height(8.dp))
            Text(
                text = "JADWAL BERIKUTNYA",
                style = TextStyle(color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            val rest = upcomingTrips.drop(1).take(12)
            if (rest.isEmpty()) {
                Text(
                    text = "Tidak ada kereta lagi setelah ini.",
                    style = TextStyle(color = textSecondary, fontSize = 11.sp)
                )
            } else {
                LazyColumn(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                ) {
                    items(rest) { trip ->
                        TripListRow(
                            trip = trip,
                            mode = mode,
                            background = surfaceColor,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            accent = accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StationBlock(
    label: String,
    name: String,
    nameColor: ColorProvider,
    labelColor: ColorProvider,
    background: ColorProvider,
    onClick: Action,
    modifier: GlanceModifier
) {
    Column(
        modifier = modifier
            .background(background)
            .cornerRadius(10.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clickable(onClick)
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = TextStyle(color = labelColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        )
        Text(
            text = name,
            maxLines = 1,
            style = TextStyle(color = nameColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun RowScope.NextTrainRow(
    next: TripItem,
    after: TripItem?,
    textPrimary: ColorProvider,
    textSecondary: ColorProvider,
    textOnAccent: ColorProvider,
    accent: ColorProvider
) {
    val travel = Duration.between(next.boardingTime, next.arrivalTime).toMinutes()
    Text(
        text = next.boardingTime.format(timeFormatter),
        maxLines = 1,
        style = TextStyle(color = accent, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    )
    Spacer(modifier = GlanceModifier.width(10.dp))
    Column(modifier = GlanceModifier.defaultWeight()) {
        Text(
            text = "Tiba ~${next.arrivalTime.format(timeFormatter)} • ±$travel mnt",
            maxLines = 1,
            style = TextStyle(color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        )
        Text(
            text = buildString {
                append("KA ${next.schedule.trainId}")
                if (after != null) append(" • lalu ${after.boardingTime.format(timeFormatter)}")
            },
            maxLines = 1,
            style = TextStyle(color = textSecondary, fontSize = 10.sp)
        )
    }
    Spacer(modifier = GlanceModifier.width(6.dp))
    Box(
        modifier = GlanceModifier
            .background(accent)
            .cornerRadius(8.dp)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = next.countdownText,
            maxLines = 1,
            style = TextStyle(
                color = textOnAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        )
    }
}

private fun shortCountdown(minutes: Long): String = when {
    minutes <= 0L -> "sekarang"
    minutes < 60L -> "$minutes mnt"
    minutes % 60L == 0L -> "${minutes / 60} j"
    else -> "${minutes / 60}j ${minutes % 60}m"
}

@Composable
private fun TripListRow(
    trip: TripItem,
    mode: TripMode,
    background: ColorProvider,
    textPrimary: ColorProvider,
    textSecondary: ColorProvider,
    accent: ColorProvider
) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(background)
                .cornerRadius(10.dp)
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .clickable(openAppAction(mode, openPicker = false)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = trip.boardingTime.format(timeFormatter),
                maxLines = 1,
                style = TextStyle(color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            Text(
                text = "Tiba ${trip.arrivalTime.format(timeFormatter)} • KA ${trip.schedule.trainId}",
                maxLines = 1,
                style = TextStyle(color = textPrimary, fontSize = 11.sp),
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = shortCountdown(trip.minutesUntil),
                maxLines = 1,
                style = TextStyle(color = textSecondary, fontSize = 11.sp)
            )
        }
        Spacer(modifier = GlanceModifier.height(4.dp))
    }
}
