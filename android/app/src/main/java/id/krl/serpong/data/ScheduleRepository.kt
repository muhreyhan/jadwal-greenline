package id.krl.serpong.data

import android.content.Context
import id.krl.serpong.data.model.ScheduleDocument
import id.krl.serpong.data.model.SyncResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class ScheduleRepository(
    private val context: Context,
    private val client: OkHttpClient = defaultHttpClient()
) {
    private val appContext = context.applicationContext
    private val targetFile: File
        get() = File(appContext.filesDir, SCHEDULE_FILE_NAME)

    suspend fun ensureSeedData(): File = withContext(Dispatchers.IO) {
        if (!targetFile.exists() || targetFile.length() == 0L) {
            val seedBytes = appContext.assets.open(SCHEDULE_FILE_NAME).use { it.readBytes() }
            writeAtomically(seedBytes)
        }
        targetFile
    }

    suspend fun loadSchedules(): ScheduleDocument = withContext(Dispatchers.IO) {
        ensureSeedData()
        runCatching {
            val parsed = parseAndValidate(targetFile.readText(Charsets.UTF_8))
            // Setelah aplikasi di-update, aset bawaan bisa lebih baru daripada file lokal (mis. skema
            // atau Gapeka baru). Pakai aset bila lebih baru; data hasil sync yang lebih baru tetap dipertahankan.
            val seedRaw = readSeedRaw()
            val seedDoc = runCatching { parseAndValidate(seedRaw) }.getOrNull()
            if (seedDoc != null && isRemoteNewer(seedDoc, parsed)) {
                writeAtomically(seedRaw.toByteArray(Charsets.UTF_8))
                return@runCatching seedDoc
            }
            parsed
        }.getOrElse {
            // Fallback ke aset bawaan jika file lokal korup.
            val seedRaw = readSeedRaw()
            writeAtomically(seedRaw.toByteArray(Charsets.UTF_8))
            parseAndValidate(seedRaw)
        }
    }

    private fun readSeedRaw(): String =
        appContext.assets.open(SCHEDULE_FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }

    suspend fun syncFromRemote(remoteUrl: String): SyncResult = withContext(Dispatchers.IO) {
        val trimmedUrl = remoteUrl.trim()
        if (!isValidRemoteUrl(trimmedUrl)) {
            return@withContext SyncResult.Error(
                "URL GitHub Raw belum dikonfigurasi dengan benar."
            )
        }

        val currentDoc = runCatching { loadSchedules() }.getOrNull()

        val request = Request.Builder()
            .url(trimmedUrl)
            .header("Accept", "application/json")
            .build()

        val bodyString = try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext SyncResult.Error(
                        "Gagal mengunduh jadwal (HTTP ${response.code})."
                    )
                }
                response.body?.string()
                    ?: return@withContext SyncResult.Error("Respons server kosong.")
            }
        } catch (e: IOException) {
            return@withContext SyncResult.Error(
                "Koneksi gagal: ${e.localizedMessage ?: "periksa internet Anda"}"
            )
        }

        val remoteDoc = try {
            parseAndValidate(bodyString)
        } catch (e: Exception) {
            return@withContext SyncResult.Error(
                "Format JSON tidak valid: ${e.localizedMessage ?: "struktur rusak"}"
            )
        }

        if (currentDoc != null && !isRemoteNewer(remoteDoc, currentDoc)) {
            return@withContext SyncResult.AlreadyUpToDate(currentDoc.lastUpdated)
        }

        try {
            writeAtomically(bodyString.toByteArray(Charsets.UTF_8))
        } catch (e: IOException) {
            return@withContext SyncResult.Error(
                "Gagal menyimpan jadwal ke penyimpanan lokal."
            )
        }

        SyncResult.Updated(
            lastUpdated = remoteDoc.lastUpdated,
            totalSchedules = remoteDoc.schedules.size
        )
    }

    private fun writeAtomically(bytes: ByteArray) {
        val tempFile = File(appContext.filesDir, "$SCHEDULE_FILE_NAME.tmp")
        tempFile.outputStream().use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        try {
            Files.move(
                tempFile.toPath(),
                targetFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: IOException) {
            Files.move(
                tempFile.toPath(),
                targetFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING
            )
        }
    }

    companion object {
        const val SCHEDULE_FILE_NAME = "jadwal_serpong.json"
        private val SUPPORTED_SCHEMA_VERSIONS = setOf(1, 2)
        private const val STATION_CODE_SERPONG = "SRP"

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = false
        }

        private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        fun isValidRemoteUrl(url: String): Boolean {
            if (!url.startsWith("https://") && !url.startsWith("http://")) return false
            if (url.contains("<username>") || url.contains("<repo>")) return false
            return true
        }

        fun parseAndValidate(rawJson: String): ScheduleDocument {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val version = root["schema_version"]?.jsonPrimitive?.intOrNull
            require(version in SUPPORTED_SCHEMA_VERSIONS) {
                "schema_version harus salah satu dari $SUPPORTED_SCHEMA_VERSIONS"
            }
            val doc = if (version == 2) {
                ScheduleV2Parser.parse(root)
            } else {
                json.decodeFromJsonElement(ScheduleDocument.serializer(), root)
            }
            require(doc.stationCode == STATION_CODE_SERPONG) {
                "station_code harus $STATION_CODE_SERPONG"
            }
            require(doc.schedules.isNotEmpty()) {
                "Daftar schedules kosong"
            }
            OffsetDateTime.parse(doc.lastUpdated)

            validateScheduleList(doc.schedules)
            doc.stations.forEach { station ->
                require(station.stationCode.isNotBlank()) { "station_code stasiun kosong" }
                require(station.stationName.isNotBlank()) { "station_name stasiun kosong" }
                validateScheduleList(station.schedules)
            }
            return doc
        }

        private fun validateScheduleList(schedules: List<id.krl.serpong.data.model.TrainSchedule>) {
            require(schedules.isNotEmpty()) { "Daftar schedules kosong" }
            schedules.forEach { item ->
                require(item.trainId.isNotBlank()) { "train_id kosong" }
                require(item.destination.isNotBlank()) { "destination kosong" }
                LocalTime.parse(item.departureTime, timeFormatter)
                require(item.days.isNotEmpty() && item.days.all { it == "weekday" || it == "weekend" }) {
                    "days tidak valid"
                }
            }
        }

        fun isRemoteNewer(remote: ScheduleDocument, local: ScheduleDocument): Boolean {
            if (remote.schemaVersion > local.schemaVersion) return true
            val remoteTime = OffsetDateTime.parse(remote.lastUpdated)
            val localTime = OffsetDateTime.parse(local.lastUpdated)
            return remoteTime.isAfter(localTime)
        }
    }
}
