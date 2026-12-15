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
        assertEquals(LocalTime.of(6, 51), optimal.estimatedArrival)
        assertEquals(9L, optimal.bufferMinutes)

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
    fun `jurangmangu uses 23 minute travel time and preserves startsFromSerpong flag`() {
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
        assertEquals(LocalTime.of(6, 50), optimal.estimatedArrival)
        assertTrue(recs.first { it.schedule.trainId == "1607" }.schedule.startsFromSerpong)
    }

    private val towardRkDoc = sampleDoc.copy(
        schedules = listOf(
            TrainSchedule("1600", Direction.RANGKASBITUNG, "PARUNG PANJANG", "06:00", listOf("weekday", "weekend")),
            TrainSchedule("1604", Direction.RANGKASBITUNG, "TIGARAKSA", "06:20", listOf("weekday", "weekend")),
            TrainSchedule("1606", Direction.RANGKASBITUNG, "RANGKASBITUNG", "06:35", listOf("weekday", "weekend")),
            TrainSchedule("1609", Direction.TANAH_ABANG, "TANAH ABANG", "06:15", listOf("weekday", "weekend"))
        )
    )
    private val monday = LocalDate.of(2026, 12, 14)

    @Test
    fun `destination Parung Panjang uses outbound direction and 16 minute travel time`() {
        val recs = RecommendationCalculator.recommendMorningDepartures(
            document = towardRkDoc,
            destinationCode = "PRP",
            targetArrival = LocalTime.of(7, 0),
            now = LocalTime.of(5, 0),
            date = monday
        )

        assertTrue(recs.none { it.schedule.direction == Direction.TANAH_ABANG })
        // 06:35 + 16 = 06:51 -> tiba paling dekat sebelum 07:00
        val optimal = recs.first { it.tier == RecommendationTier.OPTIMAL }
        assertEquals("06:35", optimal.schedule.departureTime)
        assertEquals(LocalTime.of(6, 51), optimal.estimatedArrival)
    }

    @Test
    fun `destination Tigaraksa excludes trains terminating at Parung Panjang`() {
        val recs = RecommendationCalculator.recommendMorningDepartures(
            document = towardRkDoc,
            destinationCode = "TGS",
            targetArrival = LocalTime.of(7, 30),
            now = LocalTime.of(5, 0),
            date = monday
        )

        assertTrue(recs.none { it.schedule.trainId == "1600" })
        assertTrue(recs.any { it.schedule.trainId == "1604" })
        assertTrue(recs.any { it.schedule.trainId == "1606" })
    }

    @Test
    fun `route plan lists every passed station in travel order`() {
        val toTanahAbang = GreenLineRoute.resolveRoute("SRP", "JMG")!!
        assertEquals(Direction.TANAH_ABANG, toTanahAbang.direction)
        assertEquals(listOf("SRP", "RWB", "SDM", "JMG"), toTanahAbang.stationsPassed.map { it.code })
        assertEquals(13L, toTanahAbang.estimatedMinutes)

        val outbound = GreenLineRoute.resolveRoute("SRP", "PRP")!!
        assertEquals(Direction.RANGKASBITUNG, outbound.direction)
        assertEquals(listOf("SRP", "CSK", "CCY", "JTK", "PRP"), outbound.stationsPassed.map { it.code })

        assertEquals(null, GreenLineRoute.resolveRoute("SRP", "SRP"))
    }
}
