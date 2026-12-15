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
