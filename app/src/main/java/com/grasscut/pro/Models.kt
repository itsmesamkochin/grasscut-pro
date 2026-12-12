package com.grasscut.pro

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

data class WorkLog(
    val id: Long,
    val clientName: String,
    val phone: String = "",
    val date: String,           // YYYY-MM-DD
    val startTime: String,      // HH:mm (24h)
    val endTime: String,        // HH:mm (24h)
    val pauseMinutes: Int = 0,
    val durationMinutes: Int,
    val ratePerHour: Double,
    val baseAmount: Double,
    val extraLabel: String = "",
    val extraAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val totalAmount: Double,
    val isPaid: Boolean = false,
    val notes: String = ""
)

data class ScheduledWork(
    val id: Long,
    val clientName: String,
    val location: String = "",
    val phone: String = "",
    val date: String,
    val time: String,           // HH:mm (24h)
    val estimatedHours: Double = 1.0,
    val ratePerHour: Double = 500.0,
    val notes: String = "",
    val isCompleted: Boolean = false
)

data class ExpenseItem(
    val id: Long,
    val category: String,
    val amount: Double,
    val liters: Double = 0.0,
    val date: String,
    val notes: String = ""
)

data class TimerState(
    val isRunning: Boolean = false,
    val startEpochMs: Long = 0L,
    val accumSec: Long = 0L,
    val firstStartHHMM: String = "",
    val pausedAtMs: Long = 0L,
    val totalPauseSec: Long = 0L,
    val client: String = ""
)

data class AppSettings(
    val bizName: String = "GrassCut Pro",
    val phone: String = "",
    val footer: String = "Thank you for your business!",
    val upiId: String = "",
    val defaultRate: Double = 500.0,
    val minCharge: Double = 0.0,
    val rounding: Int = 1,          // 1, 5, 15
    val fuelPrice: Double = 105.0,
    val wakeLock: Boolean = true,
    val countryCode: String = "91",
    val autoWa: Boolean = true,
    val waWebhook: String = "",
    val themeId: String = "glass"   // glass, red, bw, green
)

fun formatRs(amount: Double): String = "₹" + amount.roundToInt().toString()

fun formatDur(totalMinutes: Int): String {
    val safe = max(0, totalMinutes)
    return "${safe / 60}h ${safe % 60}m"
}

fun parseHHMMToMins(hhmm: String): Int? {
    val parts = hhmm.trim().split(":")
    if (parts.size != 2) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

fun minsToHHMM(totalMins: Int): String {
    val norm = ((totalMins % 1440) + 1440) % 1440
    return String.format(Locale.US, "%02d:%02d", norm / 60, norm % 60)
}

fun applyBillingRules(rawMins: Int, rate: Double, settings: AppSettings): Pair<Int, Double> {
    if (rawMins <= 0 || rate <= 0.0) return 0 to 0.0
    val r = max(1, settings.rounding)
    val billedMins = if (r > 1) {
        max(r, ((rawMins.toDouble() / r).roundToInt() * r))
    } else {
        rawMins
    }
    var amt = ((billedMins / 60.0) * rate).roundToInt().toDouble()
    if (settings.minCharge > 0.0 && amt < settings.minCharge) {
        amt = settings.minCharge
    }
    return billedMins to amt
}

class LocalRepository(context: Context) {
    private val prefs = context.getSharedPreferences("grasscut_pro_native_v2", Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        val raw = prefs.getString("settings", null) ?: return AppSettings()
        return try {
            val o = JSONObject(raw)
            AppSettings(
                bizName = o.optString("bizName", "GrassCut Pro"),
                phone = o.optString("phone", ""),
                footer = o.optString("footer", "Thank you for your business!"),
                upiId = o.optString("upiId", ""),
                defaultRate = o.optDouble("defaultRate", 500.0),
                minCharge = o.optDouble("minCharge", 0.0),
                rounding = o.optInt("rounding", 1),
                fuelPrice = o.optDouble("fuelPrice", 105.0),
                wakeLock = o.optBoolean("wakeLock", true),
                countryCode = o.optString("countryCode", "91"),
                autoWa = o.optBoolean("autoWa", true),
                waWebhook = o.optString("waWebhook", ""),
                themeId = o.optString("themeId", "glass")
            )
        } catch (_: Exception) {
            AppSettings()
        }
    }

    fun saveSettings(s: AppSettings) {
        val o = JSONObject().apply {
            put("bizName", s.bizName)
            put("phone", s.phone)
            put("footer", s.footer)
            put("upiId", s.upiId)
            put("defaultRate", s.defaultRate)
            put("minCharge", s.minCharge)
            put("rounding", s.rounding)
            put("fuelPrice", s.fuelPrice)
            put("wakeLock", s.wakeLock)
            put("countryCode", s.countryCode)
            put("autoWa", s.autoWa)
            put("waWebhook", s.waWebhook)
            put("themeId", s.themeId)
        }
        prefs.edit().putString("settings", o.toString()).apply()
    }

    fun loadTimer(): TimerState {
        return TimerState(
            isRunning = prefs.getBoolean("tm_run", false),
            startEpochMs = prefs.getLong("tm_start", 0L),
            accumSec = prefs.getLong("tm_acc", 0L),
            firstStartHHMM = prefs.getString("tm_first", "") ?: "",
            pausedAtMs = prefs.getLong("tm_pAt", 0L),
            totalPauseSec = prefs.getLong("tm_pSec", 0L),
            client = prefs.getString("tm_cli", "") ?: ""
        )
    }

    fun saveTimer(t: TimerState) {
        prefs.edit()
            .putBoolean("tm_run", t.isRunning)
            .putLong("tm_start", t.startEpochMs)
            .putLong("tm_acc", t.accumSec)
            .putString("tm_first", t.firstStartHHMM)
            .putLong("tm_pAt", t.pausedAtMs)
            .putLong("tm_pSec", t.totalPauseSec)
            .putString("tm_cli", t.client)
            .apply()
    }

    fun loadWorkLogs(): List<WorkLog> {
        val raw = prefs.getString("work_logs", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val list = mutableListOf<WorkLog>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val tot = o.optDouble("totalAmount", 0.0)
            list.add(
                WorkLog(
                    id = o.optLong("id", System.currentTimeMillis() + i),
                    clientName = o.optString("clientName", "Grass Cutting"),
                    phone = o.optString("phone", ""),
                    date = o.optString("date", ""),
                    startTime = o.optString("startTime", ""),
                    endTime = o.optString("endTime", ""),
                    pauseMinutes = o.optInt("pauseMinutes", 0),
                    durationMinutes = o.optInt("durationMinutes", 0),
                    ratePerHour = o.optDouble("ratePerHour", 500.0),
                    baseAmount = o.optDouble("baseAmount", tot),
                    extraLabel = o.optString("extraLabel", ""),
                    extraAmount = o.optDouble("extraAmount", 0.0),
                    discountAmount = o.optDouble("discountAmount", 0.0),
                    totalAmount = tot,
                    isPaid = o.optBoolean("isPaid", false),
                    notes = o.optString("notes", "")
                )
            )
        }
        return list.sortedByDescending { it.id }
    }

    fun saveWorkLogs(logs: List<WorkLog>) {
        val arr = JSONArray()
        logs.forEach { w ->
            arr.put(JSONObject().apply {
                put("id", w.id)
                put("clientName", w.clientName)
                put("phone", w.phone)
                put("date", w.date)
                put("startTime", w.startTime)
                put("endTime", w.endTime)
                put("pauseMinutes", w.pauseMinutes)
                put("durationMinutes", w.durationMinutes)
                put("ratePerHour", w.ratePerHour)
                put("baseAmount", w.baseAmount)
                put("extraLabel", w.extraLabel)
                put("extraAmount", w.extraAmount)
                put("discountAmount", w.discountAmount)
                put("totalAmount", w.totalAmount)
                put("isPaid", w.isPaid)
                put("notes", w.notes)
            })
        }
        prefs.edit().putString("work_logs", arr.toString()).apply()
    }

    fun loadSchedules(): List<ScheduledWork> {
        val raw = prefs.getString("schedules", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val list = mutableListOf<ScheduledWork>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                ScheduledWork(
                    id = o.optLong("id", System.currentTimeMillis() + i),
                    clientName = o.optString("clientName", ""),
                    location = o.optString("location", ""),
                    phone = o.optString("phone", ""),
                    date = o.optString("date", ""),
                    time = o.optString("time", "08:00"),
                    estimatedHours = o.optDouble("estimatedHours", 1.0),
                    ratePerHour = o.optDouble("ratePerHour", 500.0),
                    notes = o.optString("notes", ""),
                    isCompleted = o.optBoolean("isCompleted", false)
                )
            )
        }
        return list.sortedWith(compareBy<ScheduledWork> { it.isCompleted }.thenBy { it.date }.thenBy { it.time })
    }

    fun saveSchedules(items: List<ScheduledWork>) {
        val arr = JSONArray()
        items.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("clientName", s.clientName)
                put("location", s.location)
                put("phone", s.phone)
                put("date", s.date)
                put("time", s.time)
                put("estimatedHours", s.estimatedHours)
                put("ratePerHour", s.ratePerHour)
                put("notes", s.notes)
                put("isCompleted", s.isCompleted)
            })
        }
        prefs.edit().putString("schedules", arr.toString()).apply()
    }

    fun loadExpenses(): List<ExpenseItem> {
        val raw = prefs.getString("expenses", "[]") ?: "[]"
        val arr = JSONArray(raw)
        val list = mutableListOf<ExpenseItem>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            list.add(
                ExpenseItem(
                    id = o.optLong("id", System.currentTimeMillis() + i),
                    category = o.optString("category", "Petrol"),
                    amount = o.optDouble("amount", 0.0),
                    liters = o.optDouble("liters", 0.0),
                    date = o.optString("date", ""),
                    notes = o.optString("notes", "")
                )
            )
        }
        return list.sortedByDescending { it.id }
    }

    fun saveExpenses(items: List<ExpenseItem>) {
        val arr = JSONArray()
        items.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("category", e.category)
                put("amount", e.amount)
                put("liters", e.liters)
                put("date", e.date)
                put("notes", e.notes)
            })
        }
        prefs.edit().putString("expenses", arr.toString()).apply()
    }

    fun exportAllJson(): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("settings", JSONObject(prefs.getString("settings", "{}") ?: "{}"))
        root.put("workLogs", JSONArray(prefs.getString("work_logs", "[]") ?: "[]"))
        root.put("schedules", JSONArray(prefs.getString("schedules", "[]") ?: "[]"))
        root.put("expenses", JSONArray(prefs.getString("expenses", "[]") ?: "[]"))
        return root.toString(2)
    }

    fun exportLogsCsv(logs: List<WorkLog>): String {
        val sb = StringBuilder("Date,Client,Phone,Start,End,Pause_Mins,Net_Mins,Rate_Hr,Total_INR,Status,Notes\n")
        logs.forEach { w ->
            val cli = w.clientName.replace("\"", "\"\"")
            val n = w.notes.replace("\"", "\"\"")
            sb.append("${w.date},\"$cli\",${w.phone},${w.startTime},${w.endTime},${w.pauseMinutes},${w.durationMinutes},${w.ratePerHour},${w.totalAmount},${if (w.isPaid) "Paid" else "Pending"},\"$n\"\n")
        }
        return sb.toString()
    }
}
