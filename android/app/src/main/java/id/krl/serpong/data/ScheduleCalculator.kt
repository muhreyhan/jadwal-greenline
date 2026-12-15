package id.krl.serpong.data

import id.krl.serpong.data.model.Direction
import id.krl.serpong.data.model.ScheduleDocument
import id.krl.serpong.data.model.ScheduleItemState
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object ScheduleCalculator {

    private val wibZone: ZoneId = ZoneId.of("Asia/Jakarta")
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val displayDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale("id", "ID"))

    fun currentDayKey(date: LocalDate = LocalDate.now(wibZone)): String {
        return when (date.dayOfWeek) {
            DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> "weekend"
            else -> "weekday"
        }
    }

    fun isWeekend(date: LocalDate = LocalDate.now(wibZone)): Boolean =
        currentDayKey(date) == "weekend"

    fun computeDaySchedules(
        document: ScheduleDocument,
        direction: Direction,
        stationCode: String = "SRP",
        now: LocalTime = LocalTime.now(wibZone),
        date: LocalDate = LocalDate.now(wibZone)
    ): List<ScheduleItemState> {
        val dayKey = currentDayKey(date)
        val stationSchedules = document.stationGroup(stationCode).schedules
        val filtered = stationSchedules
            .asSequence()
            .filter { it.direction == direction && dayKey in it.days }
            .mapNotNull { schedule ->
                runCatching {
                    LocalTime.parse(schedule.departureTime, timeFormatter) to schedule
                }.getOrNull()
            }
            .sortedBy { it.first }
            .toList()

        val nowTruncated = now.withSecond(0).withNano(0)
        var foundNext = false

        return filtered.map { (departure, schedule) ->
            val isPassed = departure.isBefore(nowTruncated)
            val minutesUntil = if (isPassed) {
                -1L
            } else {
                Duration.between(nowTruncated, departure).toMinutes()
            }
            val isNext = !isPassed && !foundNext
            if (isNext) {
                foundNext = true
            }

            ScheduleItemState(
                schedule = schedule,
                isPassed = isPassed,
                isNext = isNext,
                minutesUntil = minutesUntil,
                countdownText = formatCountdown(minutesUntil, isPassed)
            )
        }
    }

    fun nextDepartures(
        document: ScheduleDocument,
        direction: Direction,
        stationCode: String = "SRP",
        now: LocalTime = LocalTime.now(wibZone),
        date: LocalDate = LocalDate.now(wibZone),
        limit: Int = 3
    ): List<ScheduleItemState> {
        return computeDaySchedules(document, direction, stationCode, now, date)
            .filter { !it.isPassed }
            .take(limit)
    }

    fun formatCountdown(minutesUntil: Long, isPassed: Boolean): String {
        if (isPassed) return "Sudah berangkat"
        if (minutesUntil <= 0L) return "Berangkat sekarang"
        val hours = minutesUntil / 60
        val mins = minutesUntil % 60
        return when {
            hours > 0 && mins > 0 -> "$hours j $mins mnt lagi"
            hours > 0 -> "$hours j lagi"
            else -> "$mins mnt lagi"
        }
    }

    fun formatLastUpdated(isoTimestamp: String): String {
        return runCatching {
            val parsed = OffsetDateTime.parse(isoTimestamp)
            val wibTime = parsed.atZoneSameInstant(wibZone)
            "${wibTime.format(displayDateFormatter)} WIB"
        }.getOrDefault(isoTimestamp)
    }
}
