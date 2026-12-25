package com.medicinetimer.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class MedicineTest {
    private val monday = LocalDate.of(2026, 12, 21)
    private val tuesday = monday.plusDays(1)
    private val eight = LocalTime.of(8, 0)
    private val medicines = listOf(starterMedicines[0])

    @Test
    fun doseTakenYesterdayIsDueAgainToday() {
        val taken = medicines.markTakenDose(1, eight, monday.atTime(21, 0)).single()

        assertTrue(taken.isCompletedOn(monday))
        assertFalse(taken.isCompletedOn(tuesday))
    }

    @Test
    fun takingADoseKeepsEarlierDays() {
        val reminder = medicines
            .markTakenDose(1, eight, monday.atTime(8, 5))
            .markTakenDose(1, eight, tuesday.atTime(8, 10))
            .single().reminders.single()

        assertEquals(monday.atTime(8, 5), reminder.completedAtOn(monday))
        assertEquals(tuesday.atTime(8, 10), reminder.completedAtOn(tuesday))
    }

    @Test
    fun undoOnlyRemovesTheGivenDay() {
        val reminder = medicines
            .markTakenDose(1, eight, monday.atTime(8, 5))
            .markTakenDose(1, eight, tuesday.atTime(8, 10))
            .undoTakenDose(1, eight, tuesday)
            .single().reminders.single()

        assertNotNull(reminder.completedAtOn(monday))
        assertNull(reminder.completedAtOn(tuesday))
    }

    @Test
    fun remindersAreOrderedByTimeWithoutDuplicates() {
        val times = listOf(DoseReminder(eight))
            .addReminder(LocalTime.NOON)
            .addReminder(LocalTime.of(1, 0))
            .addReminder(eight)
            .map { it.time }

        assertEquals(listOf(LocalTime.of(1, 0), eight, LocalTime.NOON), times)
    }
}
