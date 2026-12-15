package id.krl.serpong.data

import android.content.Context
import id.krl.serpong.BuildConfig
import id.krl.serpong.data.model.Direction
import java.time.LocalTime

class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var autoSyncEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_SYNC, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_SYNC, value).apply()

    var remoteUrl: String
        get() = prefs.getString(KEY_REMOTE_URL, null)
            ?.takeIf { it.isNotBlank() }
            ?: BuildConfig.SCHEDULE_REMOTE_URL
        set(value) {
            val cleaned = value.trim()
            if (cleaned.isEmpty()) {
                prefs.edit().remove(KEY_REMOTE_URL).apply()
            } else {
                prefs.edit().putString(KEY_REMOTE_URL, cleaned).apply()
            }
        }

    var selectedStationCode: String
        get() = prefs.getString(KEY_SELECTED_STATION, DEFAULT_STATION) ?: DEFAULT_STATION
        set(value) = prefs.edit().putString(KEY_SELECTED_STATION, value.uppercase()).apply()

    var selectedDestinationCode: String
        get() = prefs.getString(KEY_SELECTED_DESTINATION, DEFAULT_DESTINATION) ?: DEFAULT_DESTINATION
        set(value) = prefs.edit().putString(KEY_SELECTED_DESTINATION, value.uppercase()).apply()

    var widgetStationCode: String
        get() = prefs.getString(KEY_WIDGET_STATION, selectedStationCode) ?: selectedStationCode
        set(value) = prefs.edit().putString(KEY_WIDGET_STATION, value.uppercase()).apply()

    var widgetDirection: Direction
        get() {
            val raw = prefs.getString(KEY_WIDGET_DIRECTION, Direction.TANAH_ABANG.name)
            return runCatching { Direction.valueOf(raw ?: Direction.TANAH_ABANG.name) }
                .getOrDefault(Direction.TANAH_ABANG)
        }
        set(value) = prefs.edit().putString(KEY_WIDGET_DIRECTION, value.name).apply()

    var targetArrivalTime: LocalTime
        get() {
            val minutes = prefs.getInt(KEY_TARGET_ARRIVAL_MINUTES, 7 * 60)
            return LocalTime.of((minutes / 60).coerceIn(0, 23), (minutes % 60).coerceIn(0, 59))
        }
        set(value) {
            prefs.edit().putInt(KEY_TARGET_ARRIVAL_MINUTES, value.hour * 60 + value.minute).apply()
        }

    var returnWindow: ReturnWindow
        get() {
            val raw = prefs.getString(KEY_RETURN_WINDOW, ReturnWindow.PEAK_EVENING.name)
            return runCatching { ReturnWindow.valueOf(raw ?: ReturnWindow.PEAK_EVENING.name) }
                .getOrDefault(ReturnWindow.PEAK_EVENING)
        }
        set(value) = prefs.edit().putString(KEY_RETURN_WINDOW, value.name).apply()

    var glassThemeEnabled: Boolean
        get() = prefs.getBoolean(KEY_GLASS_THEME, true)
        set(value) = prefs.edit().putBoolean(KEY_GLASS_THEME, value).apply()

    /** Pilihan manual mode widget (null = otomatis menurut jam). */
    var widgetModeOverride: TripMode?
        get() = prefs.getString(KEY_WIDGET_MODE_OVERRIDE, null)
            ?.let { runCatching { TripMode.valueOf(it) }.getOrNull() }
        set(value) {
            if (value == null) prefs.edit().remove(KEY_WIDGET_MODE_OVERRIDE).apply()
            else prefs.edit().putString(KEY_WIDGET_MODE_OVERRIDE, value.name).apply()
        }

    /** Mode otomatis saat pilihan manual dibuat; pilihan manual gugur jika mode otomatis berganti. */
    var widgetModeOverrideAuto: TripMode?
        get() = prefs.getString(KEY_WIDGET_MODE_OVERRIDE_AUTO, null)
            ?.let { runCatching { TripMode.valueOf(it) }.getOrNull() }
        set(value) {
            if (value == null) prefs.edit().remove(KEY_WIDGET_MODE_OVERRIDE_AUTO).apply()
            else prefs.edit().putString(KEY_WIDGET_MODE_OVERRIDE_AUTO, value.name).apply()
        }

    fun resetRemoteUrl() {
        prefs.edit().remove(KEY_REMOTE_URL).apply()
    }

    companion object {
        private const val PREFS_NAME = "krl_serpong_settings"
        private const val DEFAULT_STATION = "SRP"
        private const val DEFAULT_DESTINATION = "THB"
        private const val KEY_AUTO_SYNC = "auto_sync_enabled"
        private const val KEY_REMOTE_URL = "remote_json_url"
        private const val KEY_SELECTED_STATION = "selected_station_code"
        private const val KEY_SELECTED_DESTINATION = "selected_destination_code"
        private const val KEY_WIDGET_STATION = "widget_station_code"
        private const val KEY_WIDGET_DIRECTION = "widget_direction"
        private const val KEY_TARGET_ARRIVAL_MINUTES = "target_arrival_minutes"
        private const val KEY_RETURN_WINDOW = "return_window"
        private const val KEY_GLASS_THEME = "glass_theme_enabled"
        private const val KEY_WIDGET_MODE_OVERRIDE = "widget_mode_override"
        private const val KEY_WIDGET_MODE_OVERRIDE_AUTO = "widget_mode_override_auto"
    }
}
