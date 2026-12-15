package id.krl.serpong.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import id.krl.serpong.MainActivity
import id.krl.serpong.data.ScheduleCalculator
import id.krl.serpong.data.ScheduleRepository
import id.krl.serpong.data.SettingsStore
import id.krl.serpong.data.model.Direction
import id.krl.serpong.data.model.ScheduleItemState
import id.krl.serpong.data.model.StationScheduleGroup
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class SerpongWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SerpongWidget()
}

private val KEY_STATION_CODE = stringPreferencesKey("widget_station_code")
private val KEY_DIRECTION = stringPreferencesKey("widget_direction")
private val KEY_REFRESH_TICK = longPreferencesKey("widget_refresh_tick")

class SerpongWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = ScheduleRepository(context)
        val settings = SettingsStore(context)
        val document = repository.loadSchedules()
        val stations = document.availableStations()
        val fallbackStation = settings.widgetStationCode
        val fallbackDirection = settings.widgetDirection

        provideContent {
            val prefs = currentState<Preferences>()
            val stationCode = prefs[KEY_STATION_CODE] ?: fallbackStation
            val directionName = prefs[KEY_DIRECTION] ?: fallbackDirection.name
            val direction = runCatching { Direction.valueOf(directionName) }
                .getOrDefault(fallbackDirection)

            // Read tick so refresh action forces recomputation
            @Suppress("UNUSED_VARIABLE")
            val tick = prefs[KEY_REFRESH_TICK] ?: 0L

            val activeStation = document.stationGroup(stationCode)
            val upcoming = ScheduleCalculator.nextDepartures(
                document = document,
                direction = direction,
                stationCode = activeStation.stationCode,
                limit = 20
            )
            val isWeekend = ScheduleCalculator.isWeekend()
            val refreshedAt = LocalTime.now(ZoneId.of("Asia/Jakarta"))
                .format(DateTimeFormatter.ofPattern("HH:mm"))

            GlanceTheme {
                WidgetContent(
                    stations = stations,
                    activeStation = activeStation,
                    direction = direction,
                    upcoming = upcoming,
                    isWeekend = isWeekend,
                    refreshedAt = refreshedAt
                )
            }
        }
    }

    companion object {
        suspend fun syncAll(context: Context, stationCode: String? = null) {
            val manager = GlanceAppWidgetManager(context)
            val ids = manager.getGlanceIds(SerpongWidget::class.java)
            ids.forEach { glanceId ->
                updateAppWidgetState(context, glanceId) { prefs ->
                    if (stationCode != null) {
                        prefs[KEY_STATION_CODE] = stationCode
                    }
                    prefs[KEY_REFRESH_TICK] = System.currentTimeMillis()
                }
                SerpongWidget().update(context, glanceId)
            }
        }
    }
}

private val DirectionParamKey = ActionParameters.Key<String>("direction")
private val StationParamKey = ActionParameters.Key<String>("station_code")

class SetDirectionAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val raw = parameters[DirectionParamKey] ?: return
        val newDirection = runCatching { Direction.valueOf(raw) }.getOrNull() ?: return
        SettingsStore(context).widgetDirection = newDirection
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[KEY_DIRECTION] = newDirection.name
            prefs[KEY_REFRESH_TICK] = System.currentTimeMillis()
        }
        SerpongWidget().update(context, glanceId)
    }
}

class SetStationAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val code = parameters[StationParamKey] ?: return
        val settings = SettingsStore(context)
        settings.widgetStationCode = code
        settings.selectedStationCode = code
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[KEY_STATION_CODE] = code
            prefs[KEY_REFRESH_TICK] = System.currentTimeMillis()
        }
        SerpongWidget().update(context, glanceId)
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[KEY_REFRESH_TICK] = System.currentTimeMillis()
        }
        SerpongWidget().update(context, glanceId)
    }
}

@Composable
private fun WidgetContent(
    stations: List<StationScheduleGroup>,
    activeStation: StationScheduleGroup,
    direction: Direction,
    upcoming: List<ScheduleItemState>,
    isWeekend: Boolean,
    refreshedAt: String
) {
    val bgColor = ColorProvider(Color(0xFF082C1E))
    val surfaceColor = ColorProvider(Color(0xFF113F2C))
    val nextCardColor = ColorProvider(Color(0xFF18563C))
    val activeChipColor = ColorProvider(Color(0xFF34D399))
    val inactiveChipColor = ColorProvider(Color(0xFF0E3525))
    val textPrimary = ColorProvider(Color(0xFFFFFFFF))
    val textOnAccent = ColorProvider(Color(0xFF042F1E))
    val textSecondary = ColorProvider(Color(0xFFA7D7BE))
    val accentColor = ColorProvider(Color(0xFF34D399))

    val displayStation = activeStation.stationName.lowercase().replaceFirstChar { it.uppercase() }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(bgColor)
            .padding(12.dp)
            .cornerRadius(20.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity<MainActivity>())
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = activeStation.stationCode,
                        style = TextStyle(
                            color = accentColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = "Stasiun $displayStation",
                        style = TextStyle(
                            color = textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Text(
                    text = "${if (isWeekend) "Akhir Pekan" else "Hari Kerja"} • $refreshedAt WIB",
                    style = TextStyle(
                        color = textSecondary,
                        fontSize = 11.sp
                    )
                )
            }

            Box(
                modifier = GlanceModifier
                    .background(surfaceColor)
                    .cornerRadius(10.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .clickable(actionRunCallback<RefreshWidgetAction>()),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "↻",
                    style = TextStyle(
                        color = textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        if (stations.size > 1) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(inactiveChipColor)
                    .cornerRadius(10.dp)
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stations.forEachIndexed { idx, station ->
                    val isSelected = station.stationCode.equals(activeStation.stationCode, ignoreCase = true)
                    val label = station.stationName.lowercase().replaceFirstChar { it.uppercase() }
                    WidgetChip(
                        label = "$label (${station.stationCode})",
                        selected = isSelected,
                        activeColor = activeChipColor,
                        inactiveColor = inactiveChipColor,
                        textOnActive = textOnAccent,
                        textInactive = textSecondary,
                        onClick = actionRunCallback<SetStationAction>(
                            actionParametersOf(StationParamKey to station.stationCode)
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    if (idx < stations.lastIndex) {
                        Spacer(modifier = GlanceModifier.width(4.dp))
                    }
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(inactiveChipColor)
                .cornerRadius(12.dp)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetChip(
                label = "Tanah Abang",
                selected = direction == Direction.TANAH_ABANG,
                activeColor = activeChipColor,
                inactiveColor = inactiveChipColor,
                textOnActive = textOnAccent,
                textInactive = textSecondary,
                onClick = actionRunCallback<SetDirectionAction>(
                    actionParametersOf(DirectionParamKey to Direction.TANAH_ABANG.name)
                ),
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            WidgetChip(
                label = "Rangkasbitung",
                selected = direction == Direction.RANGKASBITUNG,
                activeColor = activeChipColor,
                inactiveColor = inactiveChipColor,
                textOnActive = textOnAccent,
                textInactive = textSecondary,
                onClick = actionRunCallback<SetDirectionAction>(
                    actionParametersOf(DirectionParamKey to Direction.RANGKASBITUNG.name)
                ),
                modifier = GlanceModifier.defaultWeight()
            )
        }

        Spacer(modifier = GlanceModifier.height(8.dp))

        if (upcoming.isEmpty()) {
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
                    .background(surfaceColor)
                    .cornerRadius(12.dp)
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Operasional hari ini selesai",
                    style = TextStyle(color = textSecondary, fontSize = 12.sp)
                )
            }
        } else {
            LazyColumn(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .defaultWeight()
            ) {
                itemsIndexed(upcoming) { index, item ->
                    val isFirst = index == 0
                    val startTag = if (item.schedule.startsFromSerpong) " • Start SRP" else ""
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .background(if (isFirst) nextCardColor else surfaceColor)
                                .cornerRadius(12.dp)
                                .padding(horizontal = 10.dp, vertical = if (isFirst) 8.dp else 6.dp)
                                .clickable(actionStartActivity<MainActivity>()),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.schedule.departureTime,
                                style = TextStyle(
                                    color = if (isFirst) accentColor else textPrimary,
                                    fontSize = if (isFirst) 16.sp else 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Text(
                                text = "${item.schedule.destination}$startTag",
                                maxLines = 1,
                                style = TextStyle(
                                    color = textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isFirst) FontWeight.Bold else FontWeight.Normal
                                ),
                                modifier = GlanceModifier.defaultWeight()
                            )
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            if (isFirst) {
                                Box(
                                    modifier = GlanceModifier
                                        .background(activeChipColor)
                                        .cornerRadius(8.dp)
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = item.countdownText,
                                        style = TextStyle(
                                            color = textOnAccent,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            } else {
                                Text(
                                    text = item.countdownText,
                                    style = TextStyle(
                                        color = textSecondary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                        if (index < upcoming.lastIndex) {
                            Spacer(modifier = GlanceModifier.height(5.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetChip(
    label: String,
    selected: Boolean,
    activeColor: ColorProvider,
    inactiveColor: ColorProvider,
    textOnActive: ColorProvider,
    textInactive: ColorProvider,
    onClick: Action,
    modifier: GlanceModifier = GlanceModifier
) {
    Box(
        modifier = modifier
            .background(if (selected) activeColor else inactiveColor)
            .cornerRadius(9.dp)
            .padding(vertical = 6.dp, horizontal = 8.dp)
            .clickable(onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            maxLines = 1,
            style = TextStyle(
                color = if (selected) textOnActive else textInactive,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}
