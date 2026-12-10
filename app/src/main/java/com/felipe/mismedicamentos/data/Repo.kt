package com.felipe.mismedicamentos.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

data class Medication(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val dose: String = "",
    val form: String = "Pastilla",
    val instructions: String = "",
    /** Horas en formato "HH:mm", ordenadas. */
    val times: List<String> = emptyList(),
    /** Días de la semana (1 = lunes … 7 = domingo). Vacío = todos los días. */
    val days: Set<Int> = emptySet(),
    val startDate: String = LocalDate.now().toString(),
    val endDate: String? = null,
    val unitsPerDose: Double = 1.0,
    /** null = no se lleva control de inventario. */
    val stock: Double? = null,
    val refillThreshold: Double = 5.0,
    val active: Boolean = true,
    val colorIndex: Int = 0,
    /** Repetir el aviso cada cierto tiempo hasta que se marque como tomado u omitido. */
    val repeatReminders: Boolean = true,
) {
    val isLowStock: Boolean get() = stock != null && stock <= refillThreshold

    /** Días aproximados que alcanza el inventario actual. */
    fun daysOfSupply(): Int? {
        val s = stock ?: return null
        val dosesPerWeek = times.size * (if (days.isEmpty()) 7 else days.size)
        if (dosesPerWeek == 0 || unitsPerDose <= 0.0) return null
        val perDay = unitsPerDose * dosesPerWeek / 7.0
        return (s / perDay).toInt()
    }
}

enum class DoseStatus { PENDING, TAKEN, SKIPPED }

data class DoseLog(
    val medId: String,
    val date: String,
    val time: String,
    val status: DoseStatus,
    val recordedAt: Long,
)

data class Dose(
    val med: Medication,
    val date: LocalDate,
    val time: String,
    val status: DoseStatus,
    val recordedAt: Long?,
) {
    val key: String get() = Repo.key(med.id, date.toString(), time)
    val localTime: LocalTime get() = LocalTime.parse(time)
}

/** Almacenamiento local sencillo (SharedPreferences + JSON). Todo queda en el teléfono. */
object Repo {
    private const val PREFS = "mis_medicamentos"
    private const val KEY_MEDS = "meds"
    private const val KEY_LOGS = "logs"
    private const val LOG_RETENTION_DAYS = 400L

    private lateinit var prefs: SharedPreferences
    private var meds: MutableList<Medication> = mutableListOf()
    private var logs: MutableMap<String, DoseLog> = mutableMapOf()

    private val _version = MutableStateFlow(0L)
    /** Cambia cada vez que algo se modifica, para refrescar la pantalla. */
    val version: StateFlow<Long> = _version

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        load()
    }

    fun key(medId: String, date: String, time: String) = "$medId|$date|$time"

    fun bump() {
        _version.value = _version.value + 1
    }

    // ---------- Medicamentos ----------

    @Synchronized
    fun medications(): List<Medication> = meds.sortedBy { it.name.lowercase() }

    @Synchronized
    fun getMed(id: String): Medication? = meds.firstOrNull { it.id == id }

    @Synchronized
    fun upsertMed(med: Medication) {
        val clean = med.copy(times = med.times.distinct().sorted())
        val i = meds.indexOfFirst { it.id == clean.id }
        if (i >= 0) meds[i] = clean else meds.add(clean)
        save()
    }

    @Synchronized
    fun deleteMed(id: String) {
        meds.removeAll { it.id == id }
        logs.entries.removeAll { it.value.medId == id }
        save()
    }

    @Synchronized
    fun refill(id: String, amount: Double) {
        val i = meds.indexOfFirst { it.id == id }
        if (i < 0) return
        val m = meds[i]
        meds[i] = m.copy(stock = (m.stock ?: 0.0) + amount)
        save()
    }

    // ---------- Tomas ----------

    fun isScheduledOn(med: Medication, date: LocalDate): Boolean {
        if (!med.active) return false
        val start = runCatching { LocalDate.parse(med.startDate) }.getOrNull()
        if (start != null && date.isBefore(start)) return false
        val end = med.endDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (end != null && date.isAfter(end)) return false
        return med.days.isEmpty() || med.days.contains(date.dayOfWeek.value)
    }

    @Synchronized
    fun dosesFor(date: LocalDate): List<Dose> {
        val d = date.toString()
        return meds.filter { isScheduledOn(it, date) }
            .flatMap { med ->
                med.times.map { t ->
                    val log = logs[key(med.id, d, t)]
                    Dose(med, date, t, log?.status ?: DoseStatus.PENDING, log?.recordedAt)
                }
            }
            .sortedWith(compareBy({ it.time }, { it.med.name.lowercase() }))
    }

    @Synchronized
    fun statusOf(medId: String, date: String, time: String): DoseStatus =
        logs[key(medId, date, time)]?.status ?: DoseStatus.PENDING

    /**
     * Registra el estado de una toma. Ajusta el inventario si se marca o desmarca como tomada.
     * Devuelve el medicamento actualizado (o null si no existe).
     */
    @Synchronized
    fun setStatus(medId: String, date: String, time: String, status: DoseStatus): Medication? {
        val i = meds.indexOfFirst { it.id == medId }
        if (i < 0) return null
        val k = key(medId, date, time)
        val previous = logs[k]?.status ?: DoseStatus.PENDING
        if (previous == status) return meds[i]

        var med = meds[i]
        if (med.stock != null) {
            if (status == DoseStatus.TAKEN && previous != DoseStatus.TAKEN) {
                med = med.copy(stock = maxOf(0.0, med.stock!! - med.unitsPerDose))
            } else if (previous == DoseStatus.TAKEN && status != DoseStatus.TAKEN) {
                med = med.copy(stock = med.stock!! + med.unitsPerDose)
            }
            meds[i] = med
        }

        if (status == DoseStatus.PENDING) {
            logs.remove(k)
        } else {
            logs[k] = DoseLog(medId, date, time, status, System.currentTimeMillis())
        }
        save()
        return med
    }

    // ---------- Persistencia ----------

    private fun load() {
        meds = mutableListOf()
        logs = mutableMapOf()
        runCatching {
            val arr = JSONArray(prefs.getString(KEY_MEDS, "[]"))
            for (i in 0 until arr.length()) meds.add(medFromJson(arr.getJSONObject(i)))
        }
        runCatching {
            val arr = JSONArray(prefs.getString(KEY_LOGS, "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val log = DoseLog(
                    medId = o.getString("medId"),
                    date = o.getString("date"),
                    time = o.getString("time"),
                    status = runCatching { DoseStatus.valueOf(o.getString("status")) }
                        .getOrDefault(DoseStatus.TAKEN),
                    recordedAt = o.optLong("at", 0L),
                )
                logs[key(log.medId, log.date, log.time)] = log
            }
        }
    }

    private fun save() {
        // Borra registros muy antiguos para que el archivo no crezca sin límite.
        val cutoff = LocalDate.now().minusDays(LOG_RETENTION_DAYS).toString()
        logs.entries.removeAll { it.value.date < cutoff }

        val medsArr = JSONArray()
        meds.forEach { medsArr.put(medToJson(it)) }
        val logsArr = JSONArray()
        logs.values.forEach {
            logsArr.put(
                JSONObject()
                    .put("medId", it.medId)
                    .put("date", it.date)
                    .put("time", it.time)
                    .put("status", it.status.name)
                    .put("at", it.recordedAt)
            )
        }
        prefs.edit()
            .putString(KEY_MEDS, medsArr.toString())
            .putString(KEY_LOGS, logsArr.toString())
            .commit()
        bump()
    }

    private fun medToJson(m: Medication): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("name", m.name)
        put("dose", m.dose)
        put("form", m.form)
        put("instructions", m.instructions)
        put("times", JSONArray(m.times))
        put("days", JSONArray(m.days.sorted()))
        put("startDate", m.startDate)
        put("endDate", m.endDate ?: JSONObject.NULL)
        put("unitsPerDose", m.unitsPerDose)
        put("stock", m.stock ?: JSONObject.NULL)
        put("refillThreshold", m.refillThreshold)
        put("active", m.active)
        put("colorIndex", m.colorIndex)
        put("repeatReminders", m.repeatReminders)
    }

    private fun medFromJson(o: JSONObject): Medication {
        val timesArr = o.optJSONArray("times") ?: JSONArray()
        val daysArr = o.optJSONArray("days") ?: JSONArray()
        return Medication(
            id = o.getString("id"),
            name = o.optString("name"),
            dose = o.optString("dose"),
            form = o.optString("form", "Pastilla"),
            instructions = o.optString("instructions"),
            times = (0 until timesArr.length()).map { timesArr.getString(it) },
            days = (0 until daysArr.length()).map { daysArr.getInt(it) }.toSet(),
            startDate = o.optString("startDate", LocalDate.now().toString()),
            endDate = if (o.isNull("endDate")) null else o.optString("endDate"),
            unitsPerDose = o.optDouble("unitsPerDose", 1.0),
            stock = if (o.isNull("stock")) null else o.optDouble("stock"),
            refillThreshold = o.optDouble("refillThreshold", 5.0),
            active = o.optBoolean("active", true),
            colorIndex = o.optInt("colorIndex", 0),
            repeatReminders = o.optBoolean("repeatReminders", true),
        )
    }
}
