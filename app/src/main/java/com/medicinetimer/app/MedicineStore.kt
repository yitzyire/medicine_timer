package com.medicinetimer.app

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.TemporalAccessor
import java.time.temporal.TemporalQuery
import java.util.Locale

internal const val medicinePrefsName = "medicine_timer"
internal const val medicinesJsonKey = "medicines_json"
internal const val unreadableBackupKey = "medicines_json_unreadable_backup"

/** [hasUnreadableData] is true when some of the saved data had to be left out. */
internal data class LoadedMedicines(
    val medicines: List<MedicineUi>,
    val hasUnreadableData: Boolean = false,
)

internal class MedicineStore(private val prefs: SharedPreferences) {
    fun load(): LoadedMedicines {
        val json = prefs.getString(medicinesJsonKey, null) ?: return LoadedMedicines(starterMedicines)
        val loaded = decodeMedicines(json)
        if (loaded.hasUnreadableData) {
            // The next save replaces the original, so keep a copy of it.
            prefs.edit().putString(unreadableBackupKey, json).apply()
        }
        return loaded
    }

    fun save(medicines: List<MedicineUi>) {
        prefs.edit().putString(medicinesJsonKey, encodeMedicines(medicines)).apply()
    }
}

/** Dates and times are stored in ISO format, so they do not depend on the phone's language. */
internal fun encodeMedicines(medicines: List<MedicineUi>): String {
    val medicinesJson = JSONArray()
    medicines.forEach { medicine ->
        val remindersJson = JSONArray()
        medicine.reminders.forEach { reminder ->
            val historyJson = JSONArray()
            reminder.fullCompletionHistory().sorted().forEach { historyJson.put(it.toString()) }
            remindersJson.put(
                JSONObject()
                    .put("time", reminder.time.toString())
                    .put("takenAt", reminder.takenAt?.toString().orEmpty())
                    .put("completionHistory", historyJson),
            )
        }
        medicinesJson.put(
            JSONObject()
                .put("id", medicine.id)
                .put("name", medicine.name)
                .put("expiry", medicine.expiry?.toString().orEmpty())
                .put("colorIndex", medicine.colorIndex())
                .put("reminders", remindersJson),
        )
    }
    return medicinesJson.toString()
}

/** Reads everything it can. One bad value never discards the medicines around it. */
internal fun decodeMedicines(json: String, locale: Locale = Locale.getDefault()): LoadedMedicines {
    var unreadable = false

    fun <T : Any> read(block: () -> T?): T? =
        runCatching(block).getOrNull().also { if (it == null) unreadable = true }

    fun readTimestamp(text: String): LocalDateTime? = read { LocalDateTime.parse(text) }

    fun readReminder(json: JSONObject): DoseReminder? {
        val time = read { parseSavedTime(json.getString("time"), locale) } ?: return null
        val takenAt = json.optString("takenAt").takeIf { it.isNotBlank() }?.let(::readTimestamp)
        val historyJson = json.optJSONArray("completionHistory") ?: JSONArray()
        val history = (0 until historyJson.length()).mapNotNull { readTimestamp(historyJson.optString(it)) }
        val fullHistory = (history + listOfNotNull(takenAt)).distinct()
        return DoseReminder(time, takenAt ?: fullHistory.maxOrNull(), fullHistory)
    }

    fun readMedicine(json: JSONObject): MedicineUi {
        val id = json.getInt("id")
        val colorIndex = positiveMod(json.optInt("colorIndex", id - 1), medicineColors.size)
        val remindersJson = json.optJSONArray("reminders") ?: JSONArray()
        return MedicineUi(
            id = id,
            name = json.getString("name"),
            expiry = json.optString("expiry").takeIf { it.isNotBlank() }
                ?.let { text -> read { parseSavedExpiry(text, locale) } },
            color = medicineColors[colorIndex],
            backgroundColor = medicineBackgroundColors[colorIndex],
            surfaceColor = medicineSurfaceColors[colorIndex],
            reminders = (0 until remindersJson.length())
                .mapNotNull { index -> read { remindersJson.getJSONObject(index) }?.let(::readReminder) }
                .mergeSameTimes(),
        )
    }

    val medicinesJson = read { JSONArray(json) } ?: JSONArray()
    val medicines = (0 until medicinesJson.length()).mapNotNull { index ->
        read { readMedicine(medicinesJson.getJSONObject(index)) }
    }
    return LoadedMedicines(medicines, unreadable)
}

/** Older versions could save one time twice, as "8:00 AM" and "8:00 am". */
private fun List<DoseReminder>.mergeSameTimes(): List<DoseReminder> =
    groupBy { it.time }
        .map { (time, reminders) ->
            DoseReminder(
                time = time,
                takenAt = reminders.mapNotNull { it.takenAt }.maxOrNull(),
                completionHistory = reminders.flatMap { it.completionHistory }.distinct(),
            )
        }
        .sortedBy { it.time }

private fun parseSavedTime(text: String, locale: Locale): LocalTime? =
    runCatching { LocalTime.parse(text) }.getOrNull()
        ?: parseLegacyText(text, "h:mm a", locale, LocalTime::from)

private fun parseSavedExpiry(text: String, locale: Locale): LocalDate? =
    runCatching { LocalDate.parse(text) }.getOrNull()
        ?: parseLegacyText(text.removePrefix("Expires").trim(), "d MMM yyyy", locale, LocalDate::from)

/**
 * Versions up to 0.1.1 saved display text in whatever language the phone used then. Try the
 * current language and English first. For any other language, accept the result only if every
 * language that understands the text agrees: "lis" is October in Croatian but November in Polish.
 */
private fun <T : TemporalAccessor> parseLegacyText(
    text: String,
    pattern: String,
    locale: Locale,
    query: TemporalQuery<T>,
): T? {
    fun parseIn(candidate: Locale): T? = runCatching {
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern(pattern)
            .toFormatter(candidate)
            .parse(text, query)
    }.getOrNull()

    return listOf(locale, Locale.US, Locale.UK).firstNotNullOfOrNull(::parseIn)
        ?: Locale.getAvailableLocales().mapNotNull(::parseIn).distinct().singleOrNull()
}

private fun MedicineUi.colorIndex(): Int {
    val colorIndex = medicineColors.indexOf(color)
    return if (colorIndex >= 0) colorIndex else positiveMod(id - 1, medicineColors.size)
}

private fun positiveMod(value: Int, divisor: Int): Int = ((value % divisor) + divisor) % divisor
