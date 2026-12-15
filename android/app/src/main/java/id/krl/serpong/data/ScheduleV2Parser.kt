package id.krl.serpong.data

import id.krl.serpong.data.model.Direction
import id.krl.serpong.data.model.ScheduleDocument
import id.krl.serpong.data.model.StationScheduleGroup
import id.krl.serpong.data.model.TrainSchedule
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Format jadwal v2 (ringkas): setiap kereta berupa array
 * `["<no KA>", "<TA|RK>", "<stasiun asal>", "<stasiun terakhir>", "HH:MM"[, "<hari>"]]`.
 *
 * Hari (opsional, elemen ke-6): `"wd"` = Senin–Jumat, `"we"` = akhir pekan; kosong = setiap hari
 * (GAPEKA tidak membedakan hari kerja dan akhir pekan).
 */
internal object ScheduleV2Parser {

    fun parse(root: JsonObject): ScheduleDocument {
        val stations = root.requireArray("stations").map { element ->
            val obj = element.jsonObject
            StationScheduleGroup(
                stationCode = obj.requireString("station_code"),
                stationName = obj.requireString("station_name"),
                travelToTanahAbangMinutes = obj["travel_to_tanah_abang_minutes"]
                    ?.jsonPrimitive?.longOrNull ?: 40L,
                schedules = obj.requireArray("trains").map { parseTrain(it.jsonArray) }
            )
        }
        require(stations.isNotEmpty()) { "stations kosong" }
        val primary = stations.first()
        return ScheduleDocument(
            schemaVersion = 2,
            stationCode = primary.stationCode,
            stationName = primary.stationName,
            lastUpdated = root.requireString("last_updated"),
            schedules = primary.schedules,
            stations = stations,
            validFrom = root["valid_from"]?.jsonPrimitive?.contentOrNull,
            source = root["source"]?.jsonPrimitive?.contentOrNull
        )
    }

    private fun parseTrain(row: JsonArray): TrainSchedule {
        require(row.size >= 5) { "baris kereta harus berisi minimal 5 elemen" }
        fun at(i: Int) = row[i].jsonPrimitive.content
        val direction = when (at(1)) {
            "TA" -> Direction.TANAH_ABANG
            "RK" -> Direction.RANGKASBITUNG
            else -> throw IllegalArgumentException("arah tidak dikenal: ${at(1)}")
        }
        val origin = at(2)
        val terminus = at(3)
        val days = when (row.getOrNull(5)?.jsonPrimitive?.contentOrNull) {
            "wd" -> listOf("weekday")
            "we" -> listOf("weekend")
            null, "" -> listOf("weekday", "weekend")
            else -> throw IllegalArgumentException("kode hari tidak dikenal")
        }
        return TrainSchedule(
            trainId = at(0),
            direction = direction,
            destination = GreenLineRoute.findStation(terminus)?.name?.uppercase() ?: terminus,
            departureTime = at(4),
            days = days,
            startsFromSerpong = origin.equals("SRP", ignoreCase = true),
            origin = origin,
            terminus = terminus
        )
    }

    private fun JsonObject.requireString(key: String): String =
        this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("$key kosong")

    private fun JsonObject.requireArray(key: String): JsonArray =
        this[key]?.jsonArray ?: throw IllegalArgumentException("$key tidak ada")
}
