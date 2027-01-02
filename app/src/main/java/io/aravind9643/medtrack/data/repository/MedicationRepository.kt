package io.aravind9643.medtrack.data.repository

import androidx.room.withTransaction
import io.aravind9643.medtrack.data.local.AppDatabase
import io.aravind9643.medtrack.data.local.DoseLogDao
import io.aravind9643.medtrack.data.local.DoseLogEntity
import io.aravind9643.medtrack.data.local.MedicationDao
import io.aravind9643.medtrack.data.local.MedicationEntity
import io.aravind9643.medtrack.data.model.DoseStatus
import io.aravind9643.medtrack.data.model.LowStockAlert
import io.aravind9643.medtrack.data.model.MealTiming
import io.aravind9643.medtrack.util.escapeCsvField
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlinx.coroutines.flow.Flow

class MedicationRepository(
    private val database: AppDatabase
) {
    private val medicationDao = database.medicationDao()
    private val doseLogDao = database.doseLogDao()

    val medications: Flow<List<MedicationEntity>> = medicationDao.observeAll()
    val doseLogs: Flow<List<DoseLogEntity>> = doseLogDao.observeAll()

    suspend fun getActiveMedicationsOnce(): List<MedicationEntity> = medicationDao.getActiveOnce()

    suspend fun getAllMedicationsOnce(): List<MedicationEntity> = medicationDao.getAllOnce()

    suspend fun getAllLogsOnce(): List<DoseLogEntity> = doseLogDao.getAllOnce()

    suspend fun getMedicationById(id: Long): MedicationEntity? = medicationDao.getById(id)

    suspend fun saveMedication(medication: MedicationEntity): Long {
        return if (medication.id == 0L) {
            medicationDao.insert(medication)
        } else {
            medicationDao.update(medication)
            medication.id
        }
    }

    suspend fun deleteMedication(medication: MedicationEntity) {
        medicationDao.delete(medication)
    }

    suspend fun setPaused(medication: MedicationEntity, paused: Boolean) {
        medicationDao.update(medication.copy(isPaused = paused))
    }

    suspend fun adjustStock(medication: MedicationEntity, delta: Int): LowStockAlert? {
        val next = (medication.stockCount + delta).coerceAtLeast(0)
        medicationDao.updateStock(medication.id, next)
        return if (medication.trackInventory &&
            medication.stockCount > medication.refillThreshold &&
            next <= medication.refillThreshold
        ) {
            LowStockAlert(medication.id, medication.name, next)
        } else null
    }

    suspend fun setStock(medicationId: Long, newStock: Int) {
        medicationDao.updateStock(medicationId, newStock.coerceAtLeast(0))
    }

    suspend fun logDose(
        medicationId: Long,
        dateEpochDay: Long,
        timeSlot: String,
        status: DoseStatus,
        note: String? = null,
        loggedAtEpochMillis: Long = System.currentTimeMillis()
    ): LowStockAlert? {
        val med = medicationDao.getById(medicationId) ?: return null
        val existing = doseLogDao.find(medicationId, dateEpochDay, timeSlot)
        val previousStatus = existing?.let {
            runCatching { DoseStatus.valueOf(it.status) }.getOrNull()
        }

        val amount = ceil(med.doseQuantity).toInt().coerceAtLeast(1)
        var newStock = med.stockCount
        if (med.trackInventory && previousStatus != status) {
            when {
                previousStatus != DoseStatus.TAKEN && status == DoseStatus.TAKEN -> {
                    newStock = (med.stockCount - amount).coerceAtLeast(0)
                    medicationDao.updateStock(med.id, newStock)
                }
                previousStatus == DoseStatus.TAKEN && status != DoseStatus.TAKEN -> {
                    newStock = med.stockCount + amount
                    medicationDao.updateStock(med.id, newStock)
                }
            }
        }

        doseLogDao.upsert(
            DoseLogEntity(
                id = existing?.id ?: 0L,
                medicationId = medicationId,
                dateEpochDay = dateEpochDay,
                timeSlot = timeSlot,
                status = status.name,
                loggedAtEpochMillis = loggedAtEpochMillis,
                note = note ?: existing?.note.orEmpty()
            )
        )

        return if (med.trackInventory &&
            previousStatus != DoseStatus.TAKEN &&
            status == DoseStatus.TAKEN &&
            med.stockCount > med.refillThreshold &&
            newStock <= med.refillThreshold
        ) {
            LowStockAlert(med.id, med.name, newStock)
        } else null
    }

    suspend fun logPrnDose(
        medicationId: Long,
        dateEpochDay: Long,
        note: String = "",
        loggedAtEpochMillis: Long = System.currentTimeMillis()
    ): LowStockAlert? {
        val med = medicationDao.getById(medicationId) ?: return null
        val timeLabel = Instant.ofEpochMilli(loggedAtEpochMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
            .let { "PRN %02d:%02d:%02d".format(it.hour, it.minute, it.second) }
        val amount = ceil(med.doseQuantity).toInt().coerceAtLeast(1)
        val newStock = if (med.trackInventory) {
            (med.stockCount - amount).coerceAtLeast(0).also {
                medicationDao.updateStock(med.id, it)
            }
        } else med.stockCount

        doseLogDao.upsert(
            DoseLogEntity(
                medicationId = medicationId,
                dateEpochDay = dateEpochDay,
                timeSlot = timeLabel,
                status = DoseStatus.TAKEN.name,
                loggedAtEpochMillis = loggedAtEpochMillis,
                note = note.trim()
            )
        )

        return if (med.trackInventory &&
            med.stockCount > med.refillThreshold &&
            newStock <= med.refillThreshold
        ) {
            LowStockAlert(med.id, med.name, newStock)
        } else null
    }

    suspend fun undoDose(medicationId: Long, dateEpochDay: Long, timeSlot: String) {
        val med = medicationDao.getById(medicationId)
        val existing = doseLogDao.find(medicationId, dateEpochDay, timeSlot) ?: return
        if (med != null && med.trackInventory && existing.status == DoseStatus.TAKEN.name) {
            val amount = ceil(med.doseQuantity).toInt().coerceAtLeast(1)
            medicationDao.updateStock(med.id, med.stockCount + amount)
        }
        doseLogDao.deleteSlot(medicationId, dateEpochDay, timeSlot)
    }

    suspend fun undoLogEntity(log: DoseLogEntity) {
        val med = medicationDao.getById(log.medicationId)
        if (med != null && med.trackInventory && log.status == DoseStatus.TAKEN.name) {
            val amount = ceil(med.doseQuantity).toInt().coerceAtLeast(1)
            medicationDao.updateStock(med.id, med.stockCount + amount)
        }
        doseLogDao.deleteById(log.id)
    }

    suspend fun clearAllData() {
        doseLogDao.deleteAll()
        medicationDao.deleteAll()
    }

    suspend fun exportBackupJson(): String {
        val meds = medicationDao.getAllOnce()
        val logs = doseLogDao.getAllOnce()
        val root = JSONObject()
        root.put("app", "MedTrack")
        root.put("schemaVersion", 2)
        root.put("exportedAtMillis", System.currentTimeMillis())

        val medsArray = JSONArray()
        meds.forEach { m ->
            medsArray.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("strength", m.strength)
                    put("unit", m.unit)
                    put("form", m.form)
                    put("doseQuantity", m.doseQuantity)
                    put("colorArgb", m.colorArgb)
                    put("mealTiming", m.mealTiming)
                    put("instructions", m.instructions)
                    put("timesCsv", m.timesCsv)
                    put("daysOfWeekCsv", m.daysOfWeekCsv)
                    put("remindersEnabled", m.remindersEnabled)
                    put("trackInventory", m.trackInventory)
                    put("stockCount", m.stockCount)
                    put("refillThreshold", m.refillThreshold)
                    put("isPaused", m.isPaused)
                    put("createdAtEpochDay", m.createdAtEpochDay)
                    put("isPrn", m.isPrn)
                    put("maxDailyDoses", m.maxDailyDoses)
                    put("minHoursBetweenDoses", m.minHoursBetweenDoses)
                    put("expiryDateEpochDay", m.expiryDateEpochDay ?: JSONObject.NULL)
                    put("prescriberNotes", m.prescriberNotes)
                }
            )
        }
        val logsArray = JSONArray()
        logs.forEach { l ->
            logsArray.put(
                JSONObject().apply {
                    put("medicationId", l.medicationId)
                    put("dateEpochDay", l.dateEpochDay)
                    put("timeSlot", l.timeSlot)
                    put("status", l.status)
                    put("loggedAtEpochMillis", l.loggedAtEpochMillis)
                    put("note", l.note)
                }
            )
        }
        root.put("medications", medsArray)
        root.put("doseLogs", logsArray)
        return root.toString(2)
    }

    suspend fun restoreBackupJson(jsonString: String): Int {
        val root = JSONObject(jsonString)
        val medsArray = root.getJSONArray("medications")
        val logsArray = root.optJSONArray("doseLogs") ?: JSONArray()

        var restoredMeds = 0
        database.withTransaction {
            doseLogDao.deleteAll()
            medicationDao.deleteAll()

            val idMap = mutableMapOf<Long, Long>()
            for (i in 0 until medsArray.length()) {
                val obj = medsArray.getJSONObject(i)
                val oldId = obj.optLong("id", 0L)
                val expiryRaw = if (obj.isNull("expiryDateEpochDay")) null else obj.optLong("expiryDateEpochDay")
                val entity = MedicationEntity(
                    id = 0L,
                    name = obj.getString("name"),
                    strength = obj.optString("strength", ""),
                    unit = obj.optString("unit", "mg"),
                    form = obj.optString("form", "TABLET"),
                    doseQuantity = obj.optDouble("doseQuantity", 1.0),
                    colorArgb = obj.optLong("colorArgb", 0xFF006A67L),
                    mealTiming = obj.optString("mealTiming", "ANYTIME"),
                    instructions = obj.optString("instructions", ""),
                    timesCsv = obj.optString("timesCsv", "08:00"),
                    daysOfWeekCsv = obj.optString("daysOfWeekCsv", "1,2,3,4,5,6,7"),
                    remindersEnabled = obj.optBoolean("remindersEnabled", true),
                    trackInventory = obj.optBoolean("trackInventory", true),
                    stockCount = obj.optInt("stockCount", 0),
                    refillThreshold = obj.optInt("refillThreshold", 7),
                    isPaused = obj.optBoolean("isPaused", false),
                    createdAtEpochDay = obj.optLong("createdAtEpochDay", LocalDate.now().toEpochDay()),
                    isPrn = obj.optBoolean("isPrn", false),
                    maxDailyDoses = obj.optInt("maxDailyDoses", 0),
                    minHoursBetweenDoses = obj.optInt("minHoursBetweenDoses", 0),
                    expiryDateEpochDay = expiryRaw,
                    prescriberNotes = obj.optString("prescriberNotes", "")
                )
                val newId = medicationDao.insert(entity)
                if (oldId != 0L) idMap[oldId] = newId
                restoredMeds++
            }

            for (i in 0 until logsArray.length()) {
                val obj = logsArray.getJSONObject(i)
                val oldMedId = obj.getLong("medicationId")
                val newMedId = idMap[oldMedId] ?: continue
                doseLogDao.upsert(
                    DoseLogEntity(
                        id = 0L,
                        medicationId = newMedId,
                        dateEpochDay = obj.getLong("dateEpochDay"),
                        timeSlot = obj.getString("timeSlot"),
                        status = obj.getString("status"),
                        loggedAtEpochMillis = obj.optLong("loggedAtEpochMillis", System.currentTimeMillis()),
                        note = obj.optString("note", "")
                    )
                )
            }
        }
        return restoredMeds
    }

    suspend fun exportClinicalCsv(): String {
        val meds = medicationDao.getAllOnce().associateBy { it.id }
        val logs = doseLogDao.getAllOnce()
        val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE
        val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        val zone = ZoneId.systemDefault()

        val sb = StringBuilder()
        sb.appendLine("Date,ScheduledSlot,LoggedTime,Medication,Strength,Status,Type,Note")
        logs.forEach { log ->
            val med = meds[log.medicationId]
            val dateStr = LocalDate.ofEpochDay(log.dateEpochDay).format(dateFormatter)
            val loggedTimeStr = Instant.ofEpochMilli(log.loggedAtEpochMillis)
                .atZone(zone)
                .toLocalTime()
                .format(timeFormatter)
            val strengthStr = med?.let { "${it.strength} ${it.unit}".trim() } ?: ""
            val typeStr = if (med?.isPrn == true) "As needed" else "Scheduled"
            sb.appendLine(
                listOf(
                    dateStr,
                    log.timeSlot,
                    loggedTimeStr,
                    med?.name ?: "Removed medication",
                    strengthStr,
                    log.status,
                    typeStr,
                    log.note
                ).joinToString(",") { escapeCsvField(it) }
            )
        }
        return sb.toString()
    }
}
