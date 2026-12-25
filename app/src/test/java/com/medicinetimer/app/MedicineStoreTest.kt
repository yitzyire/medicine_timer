package com.medicinetimer.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class MedicineStoreTest {
    private val originalLocale = Locale.getDefault()

    @After
    fun restoreLocale() = Locale.setDefault(originalLocale)

    private fun medicine(expiry: String = "Expires 4 Nov 2026", reminders: String = "", id: String = "1") =
        """{"id":$id,"name":"Real Med","expiry":"$expiry","colorIndex":1,"reminders":[$reminders]}"""

    private fun reminder(time: String = "8:00 AM", takenAt: String = "", history: String = "") =
        """{"time":"$time","takenAt":"$takenAt","completionHistory":[$history]}"""

    @Test
    fun savedDataSurvivesALanguageChange() {
        val saved = listOf(starterMedicines[1])
        for (savedIn in listOf(Locale.US, Locale.GERMANY, Locale.JAPAN, Locale("ar", "EG"))) {
            Locale.setDefault(savedIn)
            val json = encodeMedicines(saved)
            Locale.setDefault(Locale.FRANCE)
            val loaded = decodeMedicines(json)

            assertFalse(loaded.hasUnreadableData)
            assertEquals(saved.single().expiry, loaded.medicines.single().expiry)
            assertEquals(saved.single().reminders.map { it.time }, loaded.medicines.single().reminders.map { it.time })
        }
    }

    @Test
    fun readsVersion011DataAfterSwitchingToGerman() {
        val loaded = decodeMedicines("[${medicine(reminders = reminder("8:00 PM"))}]", Locale.GERMANY)

        assertFalse(loaded.hasUnreadableData)
        assertEquals(LocalDate.of(2026, 11, 4), loaded.medicines.single().expiry)
        assertEquals(LocalTime.of(20, 0), loaded.medicines.single().reminders.single().time)
    }

    @Test
    fun readsVersion011DataSavedInAnotherLanguage() {
        val date = LocalDate.of(2026, 12, 4)
        val text = date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.GERMANY))

        assertEquals(date, decodeMedicines("[${medicine("Expires $text")}]", Locale.US).medicines.single().expiry)
    }

    @Test
    fun ambiguousMonthIsReportedInsteadOfGuessed() {
        val loaded = decodeMedicines("[${medicine("Expires 4 lis 2026")}]", Locale.US)

        assertNull(loaded.medicines.single().expiry)
        assertTrue(loaded.hasUnreadableData)
    }

    @Test
    fun oneBadTimestampOnlyLosesThatTimestamp() {
        val history = "\"2026-07-11T08:01\",\"garbage\""
        val loaded = decodeMedicines("[${medicine(reminders = reminder(takenAt = "garbage", history = history))}]")
        val reminder = loaded.medicines.single().reminders.single()

        assertTrue(loaded.hasUnreadableData)
        assertEquals("Real Med", loaded.medicines.single().name)
        assertEquals(listOf(LocalDateTime.of(2026, 7, 11, 8, 1)), reminder.completionHistory)
    }

    @Test
    fun oneBadMedicineDoesNotAffectTheOthers() {
        val loaded = decodeMedicines("[${medicine(id = "\"x\"")},${medicine(id = "2")}]")

        assertTrue(loaded.hasUnreadableData)
        assertEquals(listOf(2), loaded.medicines.map { it.id })
    }

    @Test
    fun unreadableFileNeverTurnsIntoSampleMedicines() {
        assertEquals(LoadedMedicines(emptyList(), hasUnreadableData = true), decodeMedicines("not json"))
    }

    @Test
    fun sameTimeSavedTwiceIsMergedWithBothHistories() {
        val upper = reminder("8:00 AM", history = "\"2026-07-11T08:01\"")
        val lower = reminder("8:00 am", history = "\"2026-07-12T08:02\"")
        val reminder = decodeMedicines("[${medicine(reminders = "$upper,$lower")}]", Locale.US)
            .medicines.single().reminders.single()

        assertEquals(LocalTime.of(8, 0), reminder.time)
        assertEquals(2, reminder.completionHistory.size)
    }
}
