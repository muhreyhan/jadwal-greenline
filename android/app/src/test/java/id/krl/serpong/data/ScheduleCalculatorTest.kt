package id.krl.serpong.data

import id.krl.serpong.data.model.Direction
import id.krl.serpong.data.model.ScheduleDocument
import id.krl.serpong.data.model.TrainSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ScheduleCalculatorTest {

    private val sampleDoc = ScheduleDocument(
        schemaVersion = 1,
        stationCode = "SRP",
        stationName = "SERPONG",
        lastUpdated = "2026-12-15T00:00:00+07:00",
        schedules = listOf(
            TrainSchedule("1601", Direction.TANAH_ABANG, "TANAH ABANG", "05:00", listOf("weekday", "weekend")),
            TrainSchedule("1603", Direction.TANAH_ABANG, "TANAH ABANG", "05:30", listOf("weekday")),
            TrainSchedule("1605", Direction.TANAH_ABANG, "TANAH ABANG", "06:10", listOf("weekday", "weekend")),
            TrainSchedule("1602", Direction.RANGKASBITUNG, "PARUNG PANJANG", "05:15", listOf("weekday", "weekend"))
        )
    )

    @Test
    fun `weekday filters include weekday-only trains and mark next train`() {
        val monday = LocalDate.of(2026, 12, 14) // Monday
        val now = LocalTime.of(5, 22)

        val result = ScheduleCalculator.computeDaySchedules(
            document = sampleDoc,
            direction = Direction.TANAH_ABANG,
            now = now,
            date = monday
        )

        assertEquals(3, result.size)
        assertTrue(result[0].isPassed)
        assertFalse(result[1].isPassed)
        assertTrue(result[1].isNext)
        assertEquals("8 mnt lagi", result[1].countdownText)
        assertEquals("48 mnt lagi", result[2].countdownText)
    }

    @Test
    fun `weekend filters exclude weekday-only trains`() {
        val sunday = LocalDate.of(2026, 12, 13) // Sunday
        val now = LocalTime.of(5, 10)

        val upcoming = ScheduleCalculator.nextDepartures(
            document = sampleDoc,
            direction = Direction.TANAH_ABANG,
            now = now,
            date = sunday,
            limit = 3
        )

        assertEquals(1, upcoming.size)
        assertEquals("06:10", upcoming[0].schedule.departureTime)
        assertEquals("1 j lagi", upcoming[0].countdownText)
    }
}
