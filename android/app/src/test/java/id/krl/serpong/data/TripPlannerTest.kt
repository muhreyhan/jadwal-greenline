package id.krl.serpong.data

import id.krl.serpong.data.model.Direction
import id.krl.serpong.data.model.ScheduleDocument
import id.krl.serpong.data.model.TrainSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class TripPlannerTest {

    private val both = listOf("weekday", "weekend")
    private val doc = ScheduleDocument(
        schemaVersion = 1,
        stationCode = "SRP",
        stationName = "SERPONG",
        lastUpdated = "2026-12-15T00:00:00+07:00",
        schedules = listOf(
            // Arah Tanah Abang (berangkat dari Serpong)
            TrainSchedule("1601", Direction.TANAH_ABANG, "TANAH ABANG", "06:15", both, startsFromSerpong = true),
            TrainSchedule("1603", Direction.TANAH_ABANG, "TANAH ABANG", "06:40", both),
            // Arah Rangkasbitung (kereta yang tiba di Serpong dari Tanah Abang)
            TrainSchedule("1600", Direction.RANGKASBITUNG, "PARUNG PANJANG", "17:50", both),
            TrainSchedule("1602", Direction.RANGKASBITUNG, "RANGKASBITUNG", "18:15", both),
            TrainSchedule("1604", Direction.RANGKASBITUNG, "TIGARAKSA", "19:05", listOf("weekday"))
        )
    )
    private val monday = LocalDate.of(2026, 12, 14)
    private val sunday = LocalDate.of(2026, 12, 13)

    @Test
    fun `berangkat boards at home station and arrives after travel time`() {
        val plan = TripPlanner.plan(doc, TripMode.BERANGKAT, "SRP", "THB", LocalTime.of(5, 0), monday)!!
        assertEquals(Direction.TANAH_ABANG, plan.route.direction)
        assertEquals(36L, plan.route.estimatedMinutes)
        val first = plan.trips.first()
        assertEquals(LocalTime.of(6, 15), first.boardingTime)
        assertEquals(LocalTime.of(6, 51), first.arrivalTime)
        assertTrue(first.isNext)
    }

    @Test
    fun `pulang goes opposite direction and boards at work station earlier than home time`() {
        val plan = TripPlanner.plan(doc, TripMode.PULANG, "SRP", "THB", LocalTime.of(17, 0), monday)!!
        assertEquals(Direction.RANGKASBITUNG, plan.route.direction)
        assertEquals("THB", plan.route.origin.code)
        assertEquals("SRP", plan.route.destination.code)
        // KA 1600 melintas Serpong 17:50 => naik di Tanah Abang 17:14 (36 mnt), tiba Serpong 17:50
        val first = plan.trips.first()
        assertEquals("1600", first.schedule.trainId)
        assertEquals(LocalTime.of(17, 14), first.boardingTime)
        assertEquals(LocalTime.of(17, 50), first.arrivalTime)
        assertTrue(first.isNext)
    }

    @Test
    fun `pulang respects weekday-only trains`() {
        val plan = TripPlanner.plan(doc, TripMode.PULANG, "SRP", "THB", LocalTime.of(17, 0), sunday)!!
        assertTrue(plan.trips.none { it.schedule.trainId == "1604" })
    }

    @Test
    fun `pulang from a station beyond Serpong skips trains that start from Serpong`() {
        val docToTa = doc.copy(
            schedules = listOf(
                TrainSchedule("1601", Direction.TANAH_ABANG, "TANAH ABANG", "06:15", both, startsFromSerpong = true),
                TrainSchedule("1603", Direction.TANAH_ABANG, "TANAH ABANG", "06:40", both)
            )
        )
        // Rumah Serpong, naik dari Parung Panjang (lebih jauh dari Serpong) menuju Serpong.
        val plan = TripPlanner.plan(docToTa, TripMode.PULANG, "SRP", "PRP", LocalTime.of(5, 0), monday)!!
        assertEquals(listOf("1603"), plan.trips.map { it.schedule.trainId })
    }

    @Test
    fun `same home and work station yields no plan`() {
        assertNull(TripPlanner.plan(doc, TripMode.BERANGKAT, "SRP", "SRP", LocalTime.of(5, 0), monday))
    }

    @Test
    fun `return recommendation picks first train after chosen time as optimal`() {
        val recs = RecommendationCalculator.recommendReturnDepartures(
            document = doc,
            homeCode = "SRP",
            workCode = "THB",
            earliestDeparture = LocalTime.of(17, 30),
            now = LocalTime.of(9, 0),
            date = monday
        )
        // 1600 naik 17:14 (sebelum 17:30) tidak ikut; 1602 naik 17:39; 1604 naik 18:29
        assertEquals(listOf("1602", "1604"), recs.map { it.schedule.trainId })
        val optimal = recs.first()
        assertEquals(RecommendationTier.OPTIMAL, optimal.tier)
        assertEquals(LocalTime.of(17, 39), optimal.boardingTime)
        assertEquals(LocalTime.of(18, 15), optimal.estimatedArrival)
        assertEquals(9L, optimal.bufferMinutes)
        assertNotNull(recs.last().tier)
        assertEquals(RecommendationTier.BACKUP, recs.last().tier)
    }

    @Test
    fun `pulang uses train origin to drop trains that never passed the work station`() {
        // Kereta ke Rangkasbitung: satu berawal dari Tanah Abang, satu berawal dari Serpong.
        val docOrigin = doc.copy(
            schedules = listOf(
                TrainSchedule("1700", Direction.RANGKASBITUNG, "RANGKASBITUNG", "18:00", both, origin = "THB", terminus = "RK"),
                TrainSchedule("1702", Direction.RANGKASBITUNG, "RANGKASBITUNG", "18:20", both, origin = "SRP", terminus = "RK")
            )
        )
        // Pulang dari Kebayoran (sebelum Serpong) ke Serpong: hanya KA 1700 yang melewati Kebayoran.
        val plan = TripPlanner.plan(docOrigin, TripMode.PULANG, "SRP", "KBY", LocalTime.of(17, 0), monday)!!
        assertEquals(listOf("1700"), plan.trips.map { it.schedule.trainId })
    }

    @Test
    fun `berangkat excludes trains whose terminus is before the work station`() {
        val docTerminus = doc.copy(
            schedules = listOf(
                TrainSchedule("1800", Direction.RANGKASBITUNG, "PARUNG PANJANG", "06:00", both, origin = "THB", terminus = "PRP"),
                TrainSchedule("1802", Direction.RANGKASBITUNG, "RANGKASBITUNG", "06:20", both, origin = "THB", terminus = "RK")
            )
        )
        // Kerja di Tigaraksa (setelah Parung Panjang): KA 1800 berhenti di PRP.
        val plan = TripPlanner.plan(docTerminus, TripMode.BERANGKAT, "SRP", "TGS", LocalTime.of(5, 0), monday)!!
        assertEquals(listOf("1802"), plan.trips.map { it.schedule.trainId })
    }
}
