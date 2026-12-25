package com.medicinetimer.app

import android.content.Context
import android.content.SharedPreferences
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class MedicineTimerAppTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private var today by mutableStateOf(LocalDate.now())
    private lateinit var prefs: SharedPreferences

    // A separate file, so the app's own data is not used or changed.
    @Before
    fun setUp() {
        prefs = compose.activity.getSharedPreferences("medicine_timer_test", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
    }

    @After
    fun tearDown() {
        prefs.edit().clear().commit()
    }

    private fun startApp(json: String) {
        prefs.edit().putString(medicinesJsonKey, json).commit()
        compose.setContent { MedicineTimerApp(today = today, store = MedicineStore(prefs)) }
        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("Today")).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private val oneMedicine = encodeMedicines(listOf(starterMedicines[0]))

    @Test
    fun doseIsDueAgainWhenTheDayChangesWhileTheAppIsOpen() {
        startApp(oneMedicine)
        compose.onNodeWithText("Taken").performClick()
        compose.onNodeWithText("Dose complete").assertIsDisplayed()

        today = today.plusDays(1)

        compose.onNodeWithText("Dose complete").assertDoesNotExist()
        compose.onNodeWithText("Taken").assertIsDisplayed()
    }

    @Test
    fun systemBackReturnsFromDetailsToTheList() {
        startApp(oneMedicine)
        compose.onNodeWithText("Vitamin D").performClick()
        compose.onNodeWithText("Set reminders").assertIsDisplayed()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }

        compose.onNodeWithText("Today").assertIsDisplayed()
        compose.onNodeWithText("Set reminders").assertDoesNotExist()
    }

    @Test
    fun unreadableDataIsReportedAndTheOriginalIsKept() {
        startApp("not json")

        compose.onNodeWithText("Some saved data could not be read").assertIsDisplayed()
        compose.onNodeWithText("Vitamin D").assertDoesNotExist()
        assertEquals("not json", prefs.getString(unreadableBackupKey, null))
    }
}
