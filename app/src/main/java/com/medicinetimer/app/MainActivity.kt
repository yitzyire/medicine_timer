package com.medicinetimer.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.YearMonth
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    private var today by mutableStateOf(LocalDate.now())

    // TIME_TICK arrives every minute, including at midnight.
    private val clockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            today = LocalDate.now()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = MedicineStore(getSharedPreferences(medicinePrefsName, MODE_PRIVATE))
        setContent {
            MedicineTimerTheme {
                MedicineTimerApp(today = today, store = store)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        today = LocalDate.now()
        ContextCompat.registerReceiver(
            this,
            clockReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStop() {
        unregisterReceiver(clockReceiver)
        super.onStop()
    }
}

private val completedTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")
private val completedDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
private val expiryDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val calendarMonthFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
private val reminderTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")

private enum class ExpiryOption {
    SevenDays,
    FourteenDays,
    CustomDate,
}

@Composable
internal fun MedicineTimerApp(today: LocalDate, store: MedicineStore) {
    val loaded = remember { store.load() }
    var showLoading by remember { mutableStateOf(true) }
    var page by remember { mutableIntStateOf(0) }
    var selectedMedicineId by remember { mutableStateOf<Int?>(null) }
    var medicines by remember { mutableStateOf(loaded.medicines) }
    var medicineBeingEdited by remember { mutableStateOf<MedicineUi?>(null) }
    var medicineAddingReminderId by remember { mutableStateOf<Int?>(null) }
    var showAddMedicineDialog by remember { mutableStateOf(false) }
    var medicinePendingDelete by remember { mutableStateOf<MedicineUi?>(null) }
    var showUnreadableDataDialog by remember { mutableStateOf(loaded.hasUnreadableData) }
    var tabSwipeOffset by remember { mutableStateOf(0f) }

    val selectedMedicine = medicines.firstOrNull { it.id == selectedMedicineId }

    BackHandler(enabled = selectedMedicine != null) { selectedMedicineId = null }

    LaunchedEffect(Unit) {
        delay(650)
        showLoading = false
    }

    LaunchedEffect(medicines) {
        store.save(medicines)
    }

    if (showLoading) {
        AppLoadingScreen()
        return
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        color = Color(0xFFF7FAF8),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            Header(
                title = selectedMedicine?.name ?: "Medicine Timer",
                page = page,
                showBack = selectedMedicine != null,
                onBack = { selectedMedicineId = null },
                onPageChange = {
                    selectedMedicineId = null
                    page = it
                },
            )
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (selectedMedicine == null) {
                            Modifier.pointerInput(page) {
                                detectHorizontalDragGestures(
                                    onDragStart = { tabSwipeOffset = 0f },
                                    onHorizontalDrag = { _, dragAmount ->
                                        tabSwipeOffset += dragAmount
                                    },
                                    onDragEnd = {
                                        when {
                                            tabSwipeOffset <= -80f -> page = (page + 1).coerceAtMost(2)
                                            tabSwipeOffset >= 80f -> page = (page - 1).coerceAtLeast(0)
                                        }
                                        tabSwipeOffset = 0f
                                    },
                                    onDragCancel = { tabSwipeOffset = 0f },
                                )
                            }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                when {
                    selectedMedicine != null -> MedicineDetailPage(
                        medicine = selectedMedicine,
                        today = today,
                        onEditMedicine = { medicineBeingEdited = selectedMedicine },
                        onDeleteMedicine = { medicinePendingDelete = selectedMedicine },
                        onAddReminder = { medicineAddingReminderId = selectedMedicine.id },
                        onMarkTaken = { time ->
                            medicines = medicines.markTakenDose(
                                medicineId = selectedMedicine.id,
                                time = time,
                                completedAt = LocalDateTime.now(),
                            )
                        },
                        onUndoTaken = { time ->
                            medicines = medicines.undoTakenDose(selectedMedicine.id, time, today)
                        },
                    )

                    page == 0 -> MedicinesPage(
                        medicines = medicines,
                        today = today,
                        onMedicineClick = { selectedMedicineId = it.id },
                        onAddMedicine = { showAddMedicineDialog = true },
                        onEditMedicine = { medicineBeingEdited = it },
                        onDeleteMedicine = { medicinePendingDelete = it },
                        onMarkTaken = { medicineId, time ->
                            medicines = medicines.markTakenDose(
                                medicineId = medicineId,
                                time = time,
                                completedAt = LocalDateTime.now(),
                            )
                        },
                    )

                    page == 1 -> CompletedPage(
                        medicines = medicines,
                        today = today,
                        onUndoTaken = { medicineId, time ->
                            medicines = medicines.undoTakenDose(medicineId, time, today)
                        },
                    )

                    else -> CalendarPage(
                        medicines = medicines,
                    )
                }
            }
        }
    }

    if (showUnreadableDataDialog) {
        UnreadableDataDialog(onDismiss = { showUnreadableDataDialog = false })
    }

    medicineAddingReminderId?.let { medicineId ->
        val medicine = medicines.firstOrNull { it.id == medicineId }
        if (medicine == null) {
            medicineAddingReminderId = null
        } else {
            AddReminderDialog(
                medicine = medicine,
                onDismiss = { medicineAddingReminderId = null },
                onConfirm = { time ->
                    medicines = medicines.map { medicine ->
                        if (medicine.id == medicineId) {
                            medicine.copy(reminders = medicine.reminders.addReminder(time))
                        } else {
                            medicine
                        }
                    }
                    medicineAddingReminderId = null
                },
            )
        }
    }

    if (showAddMedicineDialog) {
        val newId = (medicines.maxOfOrNull { it.id } ?: 0) + 1
        MedicineEditorDialog(
            title = "Add medicine",
            initialName = "",
            initialExpiryDate = LocalDate.now().plusDays(7),
            accentColor = medicineColors[(newId - 1) % medicineColors.size],
            containerColor = medicineBackgroundColors[(newId - 1) % medicineBackgroundColors.size],
            confirmLabel = "Add",
            onDismiss = { showAddMedicineDialog = false },
            onConfirm = { name, expiryDate ->
                medicines = medicines + MedicineUi(
                    id = newId,
                    name = name,
                    expiry = expiryDate,
                    color = medicineColors[(newId - 1) % medicineColors.size],
                    backgroundColor = medicineBackgroundColors[(newId - 1) % medicineBackgroundColors.size],
                    surfaceColor = medicineSurfaceColors[(newId - 1) % medicineSurfaceColors.size],
                    reminders = emptyList(),
                )
                showAddMedicineDialog = false
            },
        )
    }

    medicineBeingEdited?.let { editingMedicine ->
        MedicineEditorDialog(
            title = "Edit medicine",
            initialName = editingMedicine.name,
            initialExpiryDate = editingMedicine.expiry,
            accentColor = editingMedicine.color,
            containerColor = editingMedicine.backgroundColor,
            confirmLabel = "Save",
            onDismiss = { medicineBeingEdited = null },
            onConfirm = { name, expiryDate ->
                medicines = medicines.map { medicine ->
                    if (medicine.id == editingMedicine.id) {
                        medicine.copy(name = name, expiry = expiryDate)
                    } else {
                        medicine
                    }
                }
                medicineBeingEdited = null
            },
        )
    }

    medicinePendingDelete?.let { deletingMedicine ->
        DeleteMedicineDialog(
            medicine = deletingMedicine,
            onDismiss = { medicinePendingDelete = null },
            onConfirm = {
                medicines = medicines.filterNot { it.id == deletingMedicine.id }
                if (selectedMedicineId == deletingMedicine.id) {
                    selectedMedicineId = null
                }
                medicinePendingDelete = null
            },
        )
    }
}

@Composable
private fun UnreadableDataDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Some saved data could not be read") },
        text = {
            Text(
                "Check that your medicines, times, expiry dates and today's doses are correct. " +
                    "A copy of the original data has been kept on this device.",
            )
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("OK")
            }
        },
    )
}

@Composable
private fun AppLoadingScreen() {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        color = Color(0xFFF7FAF8),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.icon_pill),
                contentDescription = "Medicine Timer",
                modifier = Modifier.size(112.dp),
            )
        }
    }
}

private fun LocalDate?.toExpiryLabel(): String =
    if (this == null) "Expiry date not set" else "Expires ${format(expiryDateFormatter)}"

private fun LocalDate.toExpiryOption(): ExpiryOption {
    val today = LocalDate.now()
    return when (this) {
        today.plusDays(7) -> ExpiryOption.SevenDays
        today.plusDays(14) -> ExpiryOption.FourteenDays
        else -> ExpiryOption.CustomDate
    }
}

private fun LocalDate.toDatePickerMillis(): Long {
    return atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

private fun Long.toDatePickerLocalDate(): LocalDate {
    return Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
}

@Composable
private fun CompletedLabel(
    completedAt: LocalDateTime,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    compact: Boolean = false,
    statusColor: Color = Color(0xFF2F6B5F),
    statusBackgroundColor: Color = Color(0xFFDDEFE9),
) {
    Column(horizontalAlignment = horizontalAlignment) {
        if (compact) {
            Text(
                text = "\u2713 Taken ${completedAt.format(completedTimeFormatter)}",
                color = statusColor,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
            )
        } else {
            Box(
                modifier = Modifier
                    .background(statusBackgroundColor, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "\u2713 Taken ${completedAt.format(completedTimeFormatter)}",
                    color = statusColor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Text(
            text = completedAt.format(completedDateFormatter),
            color = Color(0xFF687A75),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun Header(
    title: String,
    page: Int,
    showBack: Boolean,
    onBack: () -> Unit,
    onPageChange: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF16352F),
            )
            if (showBack) {
                TextButton(onClick = onBack) {
                    Text("Back")
                }
            }
        }
        if (!showBack) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NavigationTab(
                    label = "Medicines",
                    selected = page == 0,
                    onClick = { onPageChange(0) },
                )
                NavigationTab(
                    label = "Completed",
                    selected = page == 1,
                    onClick = { onPageChange(1) },
                )
                NavigationTab(
                    label = "Calendar",
                    selected = page == 2,
                    onClick = { onPageChange(2) },
                )
            }
        }
    }
}

@Composable
private fun NavigationTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color(0xFF2F6B5F) else Color(0xFFE4E8E6),
            contentColor = if (selected) Color.White else Color(0xFF687A75),
        ),
    ) {
        Text(label)
    }
}

@Composable
private fun MedicinesPage(
    medicines: List<MedicineUi>,
    today: LocalDate,
    onMedicineClick: (MedicineUi) -> Unit,
    onAddMedicine: () -> Unit,
    onEditMedicine: (MedicineUi) -> Unit,
    onDeleteMedicine: (MedicineUi) -> Unit,
    onMarkTaken: (Int, LocalTime) -> Unit,
) {
    val activeMedicines = medicines.filterNot { it.isCompletedOn(today) }
    val completedMedicines = medicines.filter { it.isCompletedOn(today) }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                text = "Today",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF23443D),
            )
        }
        items(activeMedicines) { medicine ->
            MedicineCard(
                medicine = medicine,
                today = today,
                onClick = { onMedicineClick(medicine) },
                onEdit = { onEditMedicine(medicine) },
                onDelete = { onDeleteMedicine(medicine) },
                onMarkTaken = { time -> onMarkTaken(medicine.id, time) },
            )
        }
        if (completedMedicines.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HorizontalDivider(color = Color(0xFFD7E4E0))
                    Text(
                        text = "Completed for the day",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF2F6B5F),
                    )
                }
            }
            items(completedMedicines) { medicine ->
                MedicineCard(
                    medicine = medicine,
                    today = today,
                    onClick = { onMedicineClick(medicine) },
                    onEdit = { onEditMedicine(medicine) },
                    onDelete = { onDeleteMedicine(medicine) },
                    onMarkTaken = { time -> onMarkTaken(medicine.id, time) },
                )
            }
        }
        item {
            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = onAddMedicine,
            ) {
                Text("Add medicine")
            }
        }
    }
}

@Composable
private fun MedicineCard(
    medicine: MedicineUi,
    today: LocalDate,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMarkTaken: (LocalTime) -> Unit,
) {
    val takenCount = medicine.reminders.count { it.completedAtOn(today) != null }
    val completedForDay = medicine.isCompletedOn(today)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = medicine.backgroundColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ColorDot(color = medicine.color)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = medicine.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                MedicineCardStatus(
                    takenCount = takenCount,
                    completedForDay = completedForDay,
                    color = medicine.color,
                    backgroundColor = medicine.surfaceColor,
                )
            }
            MedicineReminderTasks(
                reminders = medicine.reminders,
                today = today,
                color = medicine.color,
                rowColor = medicine.surfaceColor,
                completedRowColor = medicine.surfaceColor,
                onMarkTaken = onMarkTaken,
            )
            Text(
                text = medicine.expiry.toExpiryLabel(),
                color = Color(0xFF687A75),
                style = MaterialTheme.typography.bodySmall,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onEdit) {
                    Text("Edit")
                }
                TextButton(onClick = onDelete) {
                    Text("Delete", color = Color(0xFF9A3412))
                }
            }
        }
    }
}

@Composable
private fun MedicineCardStatus(
    takenCount: Int,
    completedForDay: Boolean,
    color: Color,
    backgroundColor: Color,
) {
    when {
        completedForDay -> Text(
            text = "Completed for the day",
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold,
        )

        else -> Box(
            modifier = Modifier
                .background(backgroundColor, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = "$takenCount taken",
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun MedicineReminderTasks(
    reminders: List<DoseReminder>,
    today: LocalDate,
    color: Color,
    rowColor: Color,
    completedRowColor: Color,
    onMarkTaken: (LocalTime) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        reminders.forEach { reminder ->
            val completedAt = reminder.completedAtOn(today)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = if (completedAt != null) completedRowColor else rowColor,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ColorDot(color = color)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = reminder.time.format(reminderTimeFormatter),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF16352F),
                        )
                        Text(
                            text = if (completedAt != null) "Dose complete" else "Tap when taken",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF687A75),
                        )
                    }
                }
                if (completedAt != null) {
                    CompletedLabel(
                        completedAt = completedAt,
                        horizontalAlignment = Alignment.End,
                        compact = true,
                        statusColor = color,
                    )
                } else {
                    Button(
                        onClick = { onMarkTaken(reminder.time) },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = color),
                    ) {
                        Text("Taken")
                    }
                }
            }
        }
    }
}

private data class CompletedReminder(
    val medicine: MedicineUi,
    val reminder: DoseReminder,
)

private data class CompletedMedicineGroup(
    val medicine: MedicineUi,
    val reminders: List<DoseReminder>,
)

@Composable
private fun CompletedPage(
    medicines: List<MedicineUi>,
    today: LocalDate,
    onUndoTaken: (Int, LocalTime) -> Unit,
) {
    val completedReminders = medicines.flatMap { medicine ->
        medicine.reminders
            .mapNotNull { reminder ->
                reminder.completedAtOn(today)?.let { completedAt ->
                    CompletedReminder(medicine, reminder.copy(takenAt = completedAt))
                }
            }
    }.sortedByDescending { it.reminder.takenAt }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(
                text = "Completed",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF23443D),
            )
        }
        if (completedReminders.isNotEmpty()) {
            item {
                CompletedTodaySection(
                    completedReminders = completedReminders,
                    onUndoTaken = onUndoTaken,
                )
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                ) {
                    Text(
                        modifier = Modifier.padding(16.dp),
                        text = "No completed doses yet.",
                        color = Color(0xFF687A75),
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletedTodaySection(
    completedReminders: List<CompletedReminder>,
    onUndoTaken: (Int, LocalTime) -> Unit,
) {
    val completedGroups = completedReminders
        .groupBy { it.medicine.id }
        .map { (_, completedItems) ->
            CompletedMedicineGroup(
                medicine = completedItems.first().medicine,
                reminders = completedItems
                    .map { it.reminder }
                    .sortedBy { it.time },
            )
        }
        .sortedByDescending { group ->
            group.reminders.mapNotNull { it.takenAt }.maxOrNull()
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Completed today",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF23443D),
            )
            completedGroups.forEach { completedGroup ->
                CompletedMedicineGroupCard(
                    completedGroup = completedGroup,
                    onUndoTaken = { time -> onUndoTaken(completedGroup.medicine.id, time) },
                )
            }
        }
    }
}

@Composable
private fun CompletedMedicineGroupCard(
    completedGroup: CompletedMedicineGroup,
    onUndoTaken: (LocalTime) -> Unit,
) {
    val medicine = completedGroup.medicine

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(medicine.backgroundColor, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ColorDot(color = medicine.color)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = medicine.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF16352F),
                )
            }
            Box(
                modifier = Modifier
                    .background(medicine.surfaceColor, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "${completedGroup.reminders.size} taken",
                    style = MaterialTheme.typography.labelMedium,
                    color = medicine.color,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        completedGroup.reminders.forEach { reminder ->
            CompletedDoseTaskRow(
                medicine = medicine,
                reminder = reminder,
                onUndoTaken = { onUndoTaken(reminder.time) },
            )
        }
    }
}

@Composable
private fun CompletedDoseTaskRow(
    medicine: MedicineUi,
    reminder: DoseReminder,
    onUndoTaken: () -> Unit,
) {
    val completedAt = reminder.takenAt ?: return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(medicine.surfaceColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ColorDot(color = medicine.color)
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = reminder.time.format(reminderTimeFormatter),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF16352F),
                )
                Text(
                    text = "Dose complete",
                    color = Color(0xFF687A75),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            CompletedLabel(
                completedAt = completedAt,
                horizontalAlignment = Alignment.End,
                statusColor = medicine.color,
                statusBackgroundColor = medicine.backgroundColor,
                compact = true,
            )
            TextButton(onClick = onUndoTaken) {
                Text("Undo")
            }
        }
    }
}

@Composable
private fun MedicineDetailPage(
    medicine: MedicineUi,
    today: LocalDate,
    onEditMedicine: () -> Unit,
    onDeleteMedicine: () -> Unit,
    onAddReminder: () -> Unit,
    onMarkTaken: (LocalTime) -> Unit,
    onUndoTaken: (LocalTime) -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = medicine.backgroundColor),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ColorDot(color = medicine.color)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = medicine.expiry.toExpiryLabel(),
                            color = Color(0xFF687A75),
                        )
                    }
                    Text(
                        text = "Set reminders",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Add reminder slots for the times this medicine should be taken today.",
                        color = Color(0xFF52645F),
                    )
                    Button(
                        onClick = onAddReminder,
                    ) {
                        Text("Add time")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = onEditMedicine,
                        ) {
                            Text("Edit medicine")
                        }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = onDeleteMedicine,
                        ) {
                            Text("Delete", color = Color(0xFF9A3412))
                        }
                    }
                }
            }
        }
        items(medicine.reminders) { reminder ->
            ReminderRow(
                reminder = reminder,
                today = today,
                color = medicine.color,
                backgroundColor = medicine.backgroundColor,
                surfaceColor = medicine.surfaceColor,
                onMarkTaken = { onMarkTaken(reminder.time) },
                onUndoTaken = { onUndoTaken(reminder.time) },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddReminderDialog(
    medicine: MedicineUi,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val defaultTime = remember {
        LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0)
    }
    val timePickerState = rememberTimePickerState(
        initialHour = defaultTime.hour,
        initialMinute = defaultTime.minute,
        is24Hour = false,
    )
    val selectedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
    val alreadyExists = medicine.reminders.any { it.time == selectedTime }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = medicine.backgroundColor,
        title = { Text("Add reminder") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TimeInput(state = timePickerState)
                Text(
                    text = if (alreadyExists) "This time is already set." else "Selected: ${selectedTime.format(reminderTimeFormatter)}",
                    color = if (alreadyExists) Color(0xFF9A3412) else Color(0xFF52645F),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedTime) },
                enabled = !alreadyExists,
                colors = ButtonDefaults.buttonColors(containerColor = medicine.color),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun ExpiryOptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = if (selected) {
        ButtonDefaults.buttonColors(
            containerColor = Color(0xFF2F6B5F),
            contentColor = Color.White,
        )
    } else {
        ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = Color(0xFF2F6B5F),
        )
    }

    OutlinedButton(
        modifier = modifier,
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        colors = colors,
    ) {
        Text(label)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicineEditorDialog(
    title: String,
    initialName: String,
    initialExpiryDate: LocalDate?,
    accentColor: Color,
    containerColor: Color,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, LocalDate?) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var expiryDate by remember(initialExpiryDate) {
        mutableStateOf(initialExpiryDate)
    }
    var showExpiryPicker by remember { mutableStateOf(false) }
    var expiryOption by remember(initialExpiryDate) {
        mutableStateOf(expiryDate?.toExpiryOption())
    }
    val canSave = name.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = containerColor,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Medicine name") },
                    singleLine = true,
                )
                Text(
                    text = "Course length",
                    color = Color(0xFF60716B),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExpiryOptionButton(
                        modifier = Modifier.weight(1f),
                        label = "7 days",
                        selected = expiryOption == ExpiryOption.SevenDays,
                        onClick = {
                            expiryOption = ExpiryOption.SevenDays
                            expiryDate = LocalDate.now().plusDays(7)
                        },
                    )
                    ExpiryOptionButton(
                        modifier = Modifier.weight(1f),
                        label = "14 days",
                        selected = expiryOption == ExpiryOption.FourteenDays,
                        onClick = {
                            expiryOption = ExpiryOption.FourteenDays
                            expiryDate = LocalDate.now().plusDays(14)
                        },
                    )
                }
                ExpiryOptionButton(
                    modifier = Modifier.fillMaxWidth(),
                    label = "Set date",
                    selected = expiryOption == ExpiryOption.CustomDate,
                    onClick = {
                        showExpiryPicker = true
                    },
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Ends",
                            color = Color(0xFF60716B),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = expiryDate?.format(expiryDateFormatter) ?: "Not set",
                            color = Color(0xFF143D35),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), expiryDate) },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )

    if (showExpiryPicker) {
        val today = LocalDate.now()
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = (expiryDate ?: today).coerceAtLeast(today).toDatePickerMillis(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return utcTimeMillis.toDatePickerLocalDate() >= today
                }
            },
        )

        DatePickerDialog(
            onDismissRequest = { showExpiryPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedMillis ->
                            val pickedDate = selectedMillis.toDatePickerLocalDate()
                            expiryDate = pickedDate
                            expiryOption = pickedDate.toExpiryOption()
                        }
                        showExpiryPicker = false
                    },
                ) {
                    Text("Done")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExpiryPicker = false }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun DeleteMedicineDialog(
    medicine: MedicineUi,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Are you sure?") },
        text = {
            Text("Delete ${medicine.name}? This will delete its reminders and history from this device.")
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("Yes, delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun ReminderRow(
    reminder: DoseReminder,
    today: LocalDate,
    color: Color,
    backgroundColor: Color,
    surfaceColor: Color,
    onMarkTaken: () -> Unit,
    onUndoTaken: () -> Unit,
) {
    val completedAt = reminder.completedAtOn(today)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ColorDot(color = color)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(reminder.time.format(reminderTimeFormatter), fontWeight = FontWeight.SemiBold)
                    if (completedAt != null) {
                        CompletedLabel(
                            completedAt = completedAt,
                            statusColor = color,
                            statusBackgroundColor = backgroundColor,
                        )
                    } else {
                        Text(
                            text = "Left today",
                            color = Color(0xFF8A5E00),
                        )
                    }
                }
            }
            if (completedAt != null) {
                OutlinedButton(onClick = onUndoTaken) {
                    Text("Undo")
                }
            } else {
                OutlinedButton(onClick = onMarkTaken) {
                    Text("Taken")
                }
            }
        }
    }
}

@Composable
private fun CalendarPage(
    medicines: List<MedicineUi>,
) {
    var visibleMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    val completedForSelectedDay = medicines.flatMap { medicine ->
        medicine.reminders
            .flatMap { reminder ->
                reminder.fullCompletionHistory()
                    .filter { completedAt -> completedAt.toLocalDate() == selectedDate }
                    .map { completedAt ->
                        CompletedReminder(medicine, reminder.copy(takenAt = completedAt))
                    }
            }
    }.sortedBy { it.reminder.takenAt }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Text(
                text = "Calendar",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF23443D),
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = {
                                val previousMonth = visibleMonth.minusMonths(1)
                                visibleMonth = previousMonth
                                selectedDate = selectedDate.coerceInto(previousMonth)
                            },
                        ) {
                            Text("Previous")
                        }
                        Text(
                            text = visibleMonth.format(calendarMonthFormatter),
                            fontWeight = FontWeight.SemiBold,
                        )
                        TextButton(
                            onClick = {
                                val nextMonth = visibleMonth.plusMonths(1)
                                visibleMonth = nextMonth
                                selectedDate = selectedDate.coerceInto(nextMonth)
                            },
                        ) {
                            Text("Next")
                        }
                    }
                    CalendarGrid(
                        visibleMonth = visibleMonth,
                        selectedDate = selectedDate,
                        medicines = medicines,
                        onDateSelected = { selectedDate = it },
                    )
                    Text(
                        text = "Selected: ${selectedDate.format(expiryDateFormatter)}",
                        color = Color(0xFF687A75),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (completedForSelectedDay.isNotEmpty()) {
                        completedForSelectedDay.forEach { completed ->
                            CalendarTakenRow(
                                medicine = completed.medicine,
                                reminder = completed.reminder,
                            )
                        }
                    } else {
                        Text("No medicines taken on this date.", color = Color(0xFF687A75))
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarGrid(
    visibleMonth: YearMonth,
    selectedDate: LocalDate,
    medicines: List<MedicineUi>,
    onDateSelected: (LocalDate) -> Unit,
) {
    val firstDayOfMonth = visibleMonth.atDay(1)
    val leadingBlankDays = firstDayOfMonth.dayOfWeek.value - 1
    val daysInMonth = visibleMonth.lengthOfMonth()
    val calendarCells = List(42) { cellIndex ->
        val dayNumber = cellIndex - leadingBlankDays + 1
        if (dayNumber in 1..daysInMonth) visibleMonth.atDay(dayNumber) else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFE9F2EF), RoundedCornerShape(8.dp))
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }
        }
        calendarCells.chunked(7).forEach { weekDates ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                weekDates.forEach { date ->
                    CalendarDayCell(
                        date = date,
                        selected = date == selectedDate,
                        markerColors = date?.let { markerColorsForDate(it, medicines) }.orEmpty(),
                        markerBackgroundColor = date?.let { markerBackgroundForDate(it, medicines) },
                        onClick = {
                            date?.let(onDateSelected)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate?,
    selected: Boolean,
    markerColors: List<Color>,
    markerBackgroundColor: Color?,
    onClick: () -> Unit,
) {
    val backgroundColor = when {
        selected -> Color(0xFFE0EFEA)
        markerBackgroundColor != null -> markerBackgroundColor
        else -> Color.Transparent
    }

    Column(
        modifier = Modifier
            .width(38.dp)
            .height(54.dp)
            .background(
                color = backgroundColor,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(enabled = date != null, onClick = onClick)
            .padding(top = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = date?.dayOfMonth?.toString().orEmpty(),
            style = MaterialTheme.typography.bodyMedium,
            color = if (date == null) Color.Transparent else Color.Unspecified,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            markerColors.take(4).forEach { color ->
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(color, CircleShape),
                )
            }
        }
    }
}

private fun markerColorsForDate(date: LocalDate, medicines: List<MedicineUi>): List<Color> {
    return medicines.mapNotNull { medicine ->
        if (medicine.reminders.any { reminder -> reminder.completedAtOn(date) != null }) {
            medicine.color
        } else {
            null
        }
    }
}

private fun markerBackgroundForDate(date: LocalDate, medicines: List<MedicineUi>): Color? {
    val matchingMedicines = medicines.filter { medicine ->
        medicine.reminders.any { reminder -> reminder.completedAtOn(date) != null }
    }
    return when (matchingMedicines.size) {
        0 -> null
        1 -> matchingMedicines.first().backgroundColor
        else -> Color(0xFFF2F7F5)
    }
}

private fun LocalDate.coerceInto(month: YearMonth): LocalDate {
    return month.atDay(dayOfMonth.coerceAtMost(month.lengthOfMonth()))
}

@Composable
private fun CalendarTakenRow(
    medicine: MedicineUi,
    reminder: DoseReminder,
) {
    val completedAt = reminder.takenAt ?: return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(medicine.backgroundColor, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ColorDot(color = medicine.color)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(medicine.name, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${reminder.time.format(reminderTimeFormatter)} dose",
                        color = Color(0xFF687A75),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            CompletedLabel(
                completedAt = completedAt,
                horizontalAlignment = Alignment.End,
                statusColor = medicine.color,
                statusBackgroundColor = medicine.surfaceColor,
            )
        }
    }
}

@Composable
private fun ColorDot(color: Color) {
    Box(
        modifier = Modifier
            .size(12.dp)
            .background(color, CircleShape),
    )
}

@Composable
private fun MedicineTimerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF2F6B5F),
            secondary = Color(0xFF7A5C2E),
            background = Color(0xFFF7FAF8),
            surface = Color.White,
        ),
        content = content,
    )
}

@Preview(showBackground = true)
@Composable
private fun MedicineTimerPreview() {
    MedicineTimerTheme {
        MedicineTimerApp(
            today = LocalDate.now(),
            store = MedicineStore(
                LocalContext.current.getSharedPreferences(medicinePrefsName, Context.MODE_PRIVATE),
            ),
        )
    }
}
