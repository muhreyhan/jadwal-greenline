package id.krl.serpong.data

import id.krl.serpong.data.model.Direction
import id.krl.serpong.data.model.ScheduleDocument
import id.krl.serpong.data.model.StationScheduleGroup
import id.krl.serpong.data.model.TrainSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class RecommendationCalculatorTest {

    private val sampleDoc = ScheduleDocument(
        schemaVersion = 1,
        stationCode = "SRP",
        stationName = "SERPONG",
        lastUpdated = "2026-12-15T00:00:00+07:00",
        schedules = listOf(
            TrainSchedule("1605", Direction.TANAH_ABANG, "TANAH ABANG", "05:25", listOf("weekday", "weekend")),
            TrainSchedule("1607", Direction.TANAH_ABANG, "TANAH ABANG", "05:50", listOf("weekday")),
            TrainSchedule("1609", Direction.TANAH_ABANG, "TANAH ABANG", "06:15", listOf("weekday", "weekend")),
            TrainSchedule("1611", Direction.TANAH_ABANG, "TANAH ABANG", "06:40", listOf("weekday", "weekend")),
            TrainSchedule("1613", Direction.TANAH_ABANG, "TANAH ABANG", "07:05", listOf("weekday"))
        )
    )

    @Test
    fun `target arrival 07_00 on weekday picks 06_15 as optimal and 06_40 as backup`() {
        val monday = LocalDate.of(2026, 12, 14)
        val recommendations = RecommendationCalculator.recommendMorningDepartures(
            document = sampleDoc,
            targetArrival = LocalTime.of(7, 0),
            now = LocalTime.of(5, 0),
            date = monday
        )

        val optimal = recommendations.first { it.tier == RecommendationTier.OPTIMAL }
        assertEquals("06:15", optimal.schedule.departureTime)
        assertEquals(LocalTime.of(6, 55), optimal.estimatedArrival)
        assertEquals(5L, optimal.bufferMinutes)

        val backup = recommendations.last()
        assertEquals(RecommendationTier.BACKUP, backup.tier)
        assertEquals("06:40", backup.schedule.departureTime)
        assertTrue(backup.bufferMinutes < 0)
    }

    @Test
    fun `target arrival 07_00 on weekend excludes weekday-only 05_50 train`() {
        val sunday = LocalDate.of(2026, 12, 13)
        val recommendations = RecommendationCalculator.recommendMorningDepartures(
            document = sampleDoc,
            targetArrival = LocalTime.of(7, 0),
            now = LocalTime.of(5, 0),
            date = sunday
        )

        assertTrue(recommendations.none { it.schedule.departureTime == "05:50" })
        val optimal = recommendations.first { it.tier == RecommendationTier.OPTIMAL }
        assertEquals("06:15", optimal.schedule.departureTime)
    }

    @Test
    fun `jurangmangu uses 28 minute travel time and preserves startsFromSerpong flag`() {
        val multiStationDoc = sampleDoc.copy(
            stations = listOf(
                StationScheduleGroup("SRP", "SERPONG", 40L, sampleDoc.schedules),
                StationScheduleGroup(
                    stationCode = "JMG",
                    stationName = "JURANGMANGU",
                    travelToTanahAbangMinutes = 28L,
                    schedules = listOf(
                        TrainSchedule("1607", Direction.TANAH_ABANG, "TANAH ABANG", "06:02", listOf("weekday"), startsFromSerpong = true),
                        TrainSchedule("1609", Direction.TANAH_ABANG, "TANAH ABANG", "06:27", listOf("weekday", "weekend"), startsFromSerpong = false),
                        TrainSchedule("1611", Direction.TANAH_ABANG, "TANAH ABANG", "06:52", listOf("weekday", "weekend"), startsFromSerpong = true)
                    )
                )
            )
        )

        val monday = LocalDate.of(2026, 12, 14)
        val recs = RecommendationCalculator.recommendMorningDepartures(
            document = multiStationDoc,
            stationCode = "JMG",
            targetArrival = LocalTime.of(7, 0),
            now = LocalTime.of(5, 0),
            date = monday
        )

        val optimal = recs.first { it.tier == RecommendationTier.OPTIMAL }
        assertEquals("06:27", optimal.schedule.departureTime)
        assertEquals(LocalTime.of(6, 55), optimal.estimatedArrival)
        assertTrue(recs.first { it.schedule.trainId == "1607" }.schedule.startsFromSerpong)
    }
}
