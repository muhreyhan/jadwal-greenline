package id.krl.serpong.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.format.DateTimeParseException

class ScheduleRepositoryValidationTest {

    private val validJson = """
        {
          "schema_version": 1,
          "station_code": "SRP",
          "station_name": "SERPONG",
          "last_updated": "2026-12-15T00:00:00+07:00",
          "schedules": [
            {
              "train_id": "1601",
              "direction": "TANAH_ABANG",
              "destination": "TANAH ABANG",
              "departure_time": "05:00",
              "days": ["weekday", "weekend"]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `parseAndValidate succeeds for valid schema`() {
        val doc = ScheduleRepository.parseAndValidate(validJson)
        assertEquals("SRP", doc.stationCode)
        assertEquals(1, doc.schedules.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `parseAndValidate rejects wrong station code`() {
        val invalid = validJson.replace("\"SRP\"", "\"THB\"")
        ScheduleRepository.parseAndValidate(invalid)
    }

    @Test(expected = DateTimeParseException::class)
    fun `parseAndValidate rejects invalid time format`() {
        val invalid = validJson.replace("\"05:00\"", "\"25:99\"")
        ScheduleRepository.parseAndValidate(invalid)
    }

    private val validJsonV2 = """
        {
          "schema_version": 2,
          "last_updated": "2026-12-15T10:00:00+07:00",
          "valid_from": "2026-12-01",
          "source": "uji",
          "stations": [
            {
              "station_code": "SRP", "station_name": "SERPONG", "travel_to_tanah_abang_minutes": 36,
              "trains": [
                ["1609", "TA", "SRP", "THB", "04:21"],
                ["1600", "RK", "THB", "PRP", "05:10", "wd"]
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `parseAndValidate reads compact v2 format`() {
        val doc = ScheduleRepository.parseAndValidate(validJsonV2)
        assertEquals(2, doc.schemaVersion)
        assertEquals("SRP", doc.stationCode)
        assertEquals("2026-12-01", doc.validFrom)
        val ta = doc.schedules[0]
        assertEquals(id.krl.serpong.data.model.Direction.TANAH_ABANG, ta.direction)
        assertEquals("TANAH ABANG", ta.destination)
        assertTrue(ta.startsFromSerpong)
        assertEquals("THB", ta.terminus)
        assertEquals(listOf("weekday", "weekend"), ta.days)
        val rk = doc.schedules[1]
        assertEquals("PARUNG PANJANG", rk.destination)
        assertEquals(listOf("weekday"), rk.days)
        assertEquals(36L, doc.stations.first().travelToTanahAbangMinutes)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `parseAndValidate rejects unknown schema version`() {
        ScheduleRepository.parseAndValidate(validJsonV2.replace("\"schema_version\": 2", "\"schema_version\": 9"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `parseAndValidate rejects malformed v2 train row`() {
        ScheduleRepository.parseAndValidate(validJsonV2.replace("\"TA\"", "\"XX\""))
    }

    @Test
    fun `shipped seed asset is valid and covers both home stations`() {
        val file = java.io.File("src/main/assets/jadwal_serpong.json")
        val doc = ScheduleRepository.parseAndValidate(file.readText())
        assertEquals(listOf("SRP", "JMG"), doc.stations.map { it.stationCode })
        doc.stations.forEach { station ->
            assertTrue("${station.stationCode} terlalu sedikit kereta", station.schedules.size > 100)
            assertTrue(station.schedules.all { it.origin != null && it.terminus != null })
        }
    }

    @Test
    fun `shipped seed gives plausible commute plans for Serpong to Tanah Abang`() {
        val doc = ScheduleRepository.parseAndValidate(
            java.io.File("src/main/assets/jadwal_serpong.json").readText()
        )
        val monday = java.time.LocalDate.of(2026, 12, 14)
        val early = java.time.LocalTime.of(5, 0)
        val departure = TripPlanner.plan(doc, TripMode.BERANGKAT, "SRP", "THB", early, monday)!!
        val ret = TripPlanner.plan(doc, TripMode.PULANG, "SRP", "THB", early, monday)!!
        assertEquals(36L, departure.route.estimatedMinutes)
        assertTrue(departure.trips.size > 80)
        assertTrue(ret.trips.size > 80)
        // Jam sibuk sore: kereta pulang dari Tanah Abang tiap <= 20 menit antara 17:00 dan 19:00.
        val evening = ret.trips.map { it.boardingTime }
            .filter { !it.isBefore(java.time.LocalTime.of(17, 0)) && it.isBefore(java.time.LocalTime.of(19, 0)) }
        assertTrue(evening.size >= 8)
        evening.zipWithNext().forEach { (a, b) ->
            assertTrue("jarak $a-$b terlalu lebar", java.time.Duration.between(a, b).toMinutes() <= 20)
        }
    }

    @Test
    fun `bundled v2 seed replaces an old v1 local file after app upgrade`() {
        val oldLocal = ScheduleRepository.parseAndValidate(validJson)
        val seed = ScheduleRepository.parseAndValidate(
            java.io.File("src/main/assets/jadwal_serpong.json").readText()
        )
        assertTrue(ScheduleRepository.isRemoteNewer(seed, oldLocal))
        // Data hasil sync yang lebih baru daripada aset tidak boleh ditimpa aset.
        assertFalse(ScheduleRepository.isRemoteNewer(oldLocal, seed))
    }

    @Test
    fun `isRemoteNewer compares ISO timestamps accurately`() {
        val older = ScheduleRepository.parseAndValidate(validJson)
        val newer = ScheduleRepository.parseAndValidate(
            validJson.replace("2026-12-15T00:00:00+07:00", "2026-12-22T00:00:00+07:00")
        )
        assertTrue(ScheduleRepository.isRemoteNewer(newer, older))
        assertFalse(ScheduleRepository.isRemoteNewer(older, newer))
        assertFalse(ScheduleRepository.isRemoteNewer(older, older))
    }

    @Test
    fun `isValidRemoteUrl rejects placeholder and non-http urls`() {
        assertFalse(
            ScheduleRepository.isValidRemoteUrl(
                "https://raw.githubusercontent.com/<username>/<repo>/main/data/jadwal_serpong.json"
            )
        )
        assertTrue(
            ScheduleRepository.isValidRemoteUrl(
                "https://raw.githubusercontent.com/rey/krl-schedule/main/data/jadwal_serpong.json"
            )
        )
    }
}
