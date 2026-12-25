package com.medicinetimer.app

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal data class MedicineUi(
    val id: Int,
    val name: String,
    /** Null only when a saved date could not be read. */
    val expiry: LocalDate?,
    val color: Color,
    val backgroundColor: Color,
    val surfaceColor: Color,
    val reminders: List<DoseReminder>,
)

internal data class DoseReminder(
    val time: LocalTime,
    val takenAt: LocalDateTime? = null,
    val completionHistory: List<LocalDateTime> = emptyList(),
)

internal val medicineColors = listOf(
    Color(0xFFF2B84B),
    Color(0xFF2F6B5F),
    Color(0xFF7B61FF),
    Color(0xFF3D8BFF),
    Color(0xFFE56B6F),
)

internal val medicineBackgroundColors = listOf(
    Color(0xFFFFF4DD),
    Color(0xFFEAF5F1),
    Color(0xFFF0ECFF),
    Color(0xFFEAF3FF),
    Color(0xFFFFEEEE),
)

internal val medicineSurfaceColors = listOf(
    Color(0xFFFFFAF0),
    Color(0xFFF6FBF9),
    Color(0xFFF8F6FF),
    Color(0xFFF5FAFF),
    Color(0xFFFFF8F8),
)

internal val starterMedicines = listOf(
    MedicineUi(
        id = 1,
        name = "Vitamin D",
        expiry = LocalDate.of(2026, 8, 12),
        color = medicineColors[0],
        backgroundColor = medicineBackgroundColors[0],
        surfaceColor = medicineSurfaceColors[0],
        reminders = listOf(DoseReminder(LocalTime.of(8, 0))),
    ),
    MedicineUi(
        id = 2,
        name = "Blood Pressure",
        expiry = LocalDate.of(2026, 11, 4),
        color = medicineColors[1],
        backgroundColor = medicineBackgroundColors[1],
        surfaceColor = medicineSurfaceColors[1],
        reminders = listOf(
            DoseReminder(LocalTime.of(8, 0), takenAt = LocalDateTime.of(2026, 7, 12, 8, 7)),
            DoseReminder(LocalTime.of(20, 0)),
        ),
    ),
    MedicineUi(
        id = 3,
        name = "Evening Tablet",
        expiry = LocalDate.of(2027, 1, 18),
        color = medicineColors[2],
        backgroundColor = medicineBackgroundColors[2],
        surfaceColor = medicineSurfaceColors[2],
        reminders = listOf(DoseReminder(LocalTime.of(16, 0)), DoseReminder(LocalTime.MIDNIGHT)),
    ),
)

internal fun List<DoseReminder>.addReminder(time: LocalTime): List<DoseReminder> {
    if (any { it.time == time }) return this
    return (this + DoseReminder(time)).sortedBy { it.time }
}

internal fun List<MedicineUi>.markTakenDose(
    medicineId: Int,
    time: LocalTime,
    completedAt: LocalDateTime,
): List<MedicineUi> {
    val completedDate = completedAt.toLocalDate()
    return updateReminder(medicineId, time) { reminder ->
        if (reminder.completedAtOn(completedDate) == null) {
            reminder.copy(
                takenAt = completedAt,
                completionHistory = (reminder.fullCompletionHistory() + completedAt).distinct(),
            )
        } else {
            reminder
        }
    }
}

internal fun List<MedicineUi>.undoTakenDose(
    medicineId: Int,
    time: LocalTime,
    date: LocalDate,
): List<MedicineUi> = updateReminder(medicineId, time) { reminder ->
    val updatedHistory = reminder.fullCompletionHistory().filterNot { it.toLocalDate() == date }
    reminder.copy(takenAt = updatedHistory.maxOrNull(), completionHistory = updatedHistory)
}

private fun List<MedicineUi>.updateReminder(
    medicineId: Int,
    time: LocalTime,
    update: (DoseReminder) -> DoseReminder,
): List<MedicineUi> = map { medicine ->
    if (medicine.id == medicineId) {
        medicine.copy(reminders = medicine.reminders.map { if (it.time == time) update(it) else it })
    } else {
        medicine
    }
}

// The date is always passed in, never read from the clock here, so that the UI
// redraws when the day changes.
internal fun MedicineUi.isCompletedOn(date: LocalDate): Boolean {
    return reminders.isNotEmpty() && reminders.all { it.completedAtOn(date) != null }
}

internal fun DoseReminder.completedAtOn(date: LocalDate): LocalDateTime? {
    return fullCompletionHistory()
        .filter { it.toLocalDate() == date }
        .maxOrNull()
}

internal fun DoseReminder.fullCompletionHistory(): List<LocalDateTime> {
    return (completionHistory + listOfNotNull(takenAt)).distinct()
}
