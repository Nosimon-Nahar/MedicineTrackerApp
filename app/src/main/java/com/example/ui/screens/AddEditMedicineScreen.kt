package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.DoseScheduleEngine
import com.example.domain.LocalDay
import com.example.domain.MedicineForm
import com.example.domain.MedicineItem
import com.example.domain.TimeOfDay
import com.example.ui.DoseKeeperUiState
import com.example.ui.components.AlertBannerCard
import com.example.ui.components.DoseKeeperCard
import com.example.ui.components.PageHeader
import com.example.ui.theme.DoseKeeperTheme
import java.io.File
import java.util.Locale

private enum class ActiveDatePickerTarget {
    START,
    END,
    EXPIRY,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditMedicineScreen(
    uiState: DoseKeeperUiState,
    editingMedicine: MedicineItem?,
    defaultProfileId: String,
    onPickPhoto: (android.net.Uri) -> String?,
    onSave: (MedicineItem, String?) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val today = uiState.today
    var name by remember(editingMedicine?.id) { mutableStateOf(editingMedicine?.name.orEmpty()) }
    var dose by remember(editingMedicine?.id) { mutableStateOf(editingMedicine?.dose.orEmpty()) }
    var form by remember(editingMedicine?.id) { mutableStateOf(editingMedicine?.form ?: MedicineForm.TABLET) }
    var selectedProfileId by remember(editingMedicine?.id, defaultProfileId) {
        mutableStateOf(
            editingMedicine?.profileId
                ?: defaultProfileId.takeIf { id -> uiState.profiles.any { it.id == id } }
                ?: uiState.profiles.firstOrNull()?.id.orEmpty()
        )
    }

    var timesPerDay by remember(editingMedicine?.id) {
        mutableIntStateOf((editingMedicine?.times?.size ?: 1).coerceIn(1, 6))
    }
    var reminderTimes by remember(editingMedicine?.id) {
        mutableStateOf(
            editingMedicine?.times?.takeIf { it.isNotEmpty() }
                ?: DoseScheduleEngine.defaultTimesForCount(1)
        )
    }
    var remindersEnabled by remember(editingMedicine?.id) {
        mutableStateOf(editingMedicine?.remindersEnabled ?: true)
    }
    var startDay by remember(editingMedicine?.id) { mutableStateOf(editingMedicine?.startDay ?: today) }
    var endDay by remember(editingMedicine?.id) { mutableStateOf(editingMedicine?.endDay) }
    var instructions by remember(editingMedicine?.id) { mutableStateOf(editingMedicine?.instructions.orEmpty()) }
    var expiryDay by remember(editingMedicine?.id) {
        mutableStateOf(editingMedicine?.expiryDay ?: today.plusDays(365))
    }
    var totalQtyText by remember(editingMedicine?.id) {
        mutableStateOf((editingMedicine?.total ?: 30).toString())
    }
    var remainingQtyText by remember(editingMedicine?.id) {
        mutableStateOf((editingMedicine?.stock ?: 30).toString())
    }
    var photoPath by remember(editingMedicine?.id) { mutableStateOf(editingMedicine?.photoPath) }
    var validationErrors by remember { mutableStateOf<List<String>>(emptyList()) }

    var formExpanded by remember { mutableStateOf(false) }
    var memberExpanded by remember { mutableStateOf(false) }
    var editingTimeIndex by remember { mutableStateOf<Int?>(null) }
    var datePickerTarget by remember { mutableStateOf<ActiveDatePickerTarget?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                photoPath = onPickPhoto(uri)
            }
        },
    )

    val totalInt = totalQtyText.toIntOrNull() ?: 0
    val remainingInt = remainingQtyText.toIntOrNull() ?: 0
    val selectedProfile = uiState.profiles.firstOrNull { it.id == selectedProfileId }
    val colors = DoseKeeperTheme.colors

    val sortedTimes = reminderTimes.take(timesPerDay).sorted()
    val nextTimeToday = sortedTimes.firstOrNull { TimeOfDay.fromHhMm(it) > uiState.nowTime }
    val nextPreviewText = if (!remindersEnabled) {
        "Reminders off"
    } else if (nextTimeToday != null) {
        "Today, ${TimeOfDay.fromHhMm(nextTimeToday).format12h()}"
    } else {
        "Tomorrow, ${TimeOfDay.fromHhMm(sortedTimes.firstOrNull() ?: "08:00").format12h()}"
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = colors.cardBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("med_cancel_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val trimmedTimes = reminderTimes.take(timesPerDay)
                                val errors = DoseScheduleEngine.validateMedicineInput(
                                    name = name,
                                    dose = dose,
                                    times = trimmedTimes,
                                    startDay = startDay,
                                    endDay = endDay,
                                    total = totalInt,
                                    remaining = remainingInt,
                                )
                                if (errors.isNotEmpty()) {
                                    validationErrors = errors
                                } else {
                                    validationErrors = emptyList()
                                    val item = MedicineItem(
                                        id = editingMedicine?.id.orEmpty(),
                                        profileId = selectedProfileId,
                                        name = name.trim(),
                                        dose = dose.trim(),
                                        form = form,
                                        times = trimmedTimes.sorted(),
                                        stock = remainingInt,
                                        total = totalInt,
                                        expiryDay = expiryDay,
                                        startDay = startDay,
                                        endDay = endDay,
                                        paused = false,
                                        remindersEnabled = remindersEnabled,
                                        instructions = instructions.trim(),
                                        photoPath = photoPath,
                                    )
                                    onSave(item, editingMedicine?.profileId)
                                }
                            },
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .testTag("med_save_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.save_medicine))
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                TextButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("add_medicine_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Back to My Medicines")
                }
            PageHeader(
                dateText = today.formatFullHeader(),
                title = if (editingMedicine != null) stringResource(R.string.edit_medicine) else stringResource(R.string.add_medicine),
                subtitle = "Set up the details once. DoseKeeper will handle reminders and stock alerts offline.",
            )
        }

        if (validationErrors.isNotEmpty()) {
            item {
                AlertBannerCard(
                    title = "Please check the details",
                    detail = validationErrors.joinToString("\n• ", prefix = "• "),
                    actionLabel = null,
                    isUrgent = true,
                )
            }
        }

        item {
            DoseKeeperCard {
                Text("Medicine details", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Medicine name *") },
                    placeholder = { Text("e.g. Omega-3") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("med_name_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = dose,
                    onValueChange = { dose = it },
                    label = { Text("Dosage *") },
                    placeholder = { Text("e.g. 500 mg") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("med_dose_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExposedDropdownMenuBox(
                        expanded = formExpanded,
                        onExpandedChange = { formExpanded = !formExpanded },
                        modifier = Modifier.weight(1f),
                    ) {
                        OutlinedTextField(
                            value = form.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Form *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = formExpanded) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = formExpanded,
                            onDismissRequest = { formExpanded = false },
                        ) {
                            MedicineForm.entries.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item.label) },
                                    onClick = {
                                        form = item
                                        formExpanded = false
                                    },
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = memberExpanded,
                        onExpandedChange = { memberExpanded = !memberExpanded },
                        modifier = Modifier.weight(1f),
                    ) {
                        OutlinedTextField(
                            value = selectedProfile?.shortName ?: "Select",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Family member *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberExpanded) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = memberExpanded,
                            onDismissRequest = { memberExpanded = false },
                        ) {
                            uiState.profiles.forEach { prof ->
                                DropdownMenuItem(
                                    text = { Text("${prof.shortName} (${prof.displayRelation})") },
                                    onClick = {
                                        selectedProfileId = prof.id
                                        memberExpanded = false
                                    },
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Optional Strip / Prescription Photo (Android Photo Picker - Zero Permissions)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Strip or prescription photo (optional)",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = "Helps caregivers identify the exact medicine strip.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("med_pick_photo_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (photoPath == null) "Add photo" else "Change")
                    }
                }

                val existingFile = photoPath?.let { File(it) }?.takeIf { it.exists() }
                if (existingFile != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    ) {
                        AsyncImage(
                            model = existingFile,
                            contentDescription = "Selected medicine strip photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        IconButton(
                            onClick = { photoPath = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove photo")
                        }
                    }
                }
            }
        }

        item {
            DoseKeeperCard {
                Text("Schedule & reminders", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))

                Text("Times per day *", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    (1..6).forEach { count ->
                        FilterChip(
                            selected = timesPerDay == count,
                            onClick = {
                                timesPerDay = count
                                val defaults = DoseScheduleEngine.defaultTimesForCount(count)
                                reminderTimes = List(count) { idx ->
                                    reminderTimes.getOrNull(idx) ?: defaults[idx]
                                }
                            },
                            label = { Text("${count}×") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("med_times_per_day_$count"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Reminder times *", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (idx in 0 until timesPerDay) {
                        val tStr = reminderTimes.getOrElse(idx) { "08:00" }
                        OutlinedButton(
                            onClick = { editingTimeIndex = idx },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("med_time_slot_$idx"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Dose ${idx + 1}: ${TimeOfDay.fromHhMm(tStr).format12h()}")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reminders on", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Deliver notifications at each scheduled dose time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                        )
                    }
                    Switch(
                        checked = remindersEnabled,
                        onCheckedChange = { remindersEnabled = it },
                        modifier = Modifier.testTag("med_reminders_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DateFieldButton(
                        label = "Start date *",
                        value = startDay.formatDisplay(),
                        onClick = { datePickerTarget = ActiveDatePickerTarget.START },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("med_start_date_button"),
                    )
                    DateFieldButton(
                        label = "End date",
                        value = endDay?.formatDisplay() ?: "Ongoing",
                        onClick = { datePickerTarget = ActiveDatePickerTarget.END },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("med_end_date_button"),
                    )
                }
                if (endDay != null) {
                    TextButton(onClick = { endDay = null }) {
                        Text("Clear end date (make ongoing)", color = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Instructions (optional)") },
                    placeholder = { Text("e.g. Take one capsule with breakfast.") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("med_instructions_input"),
                )
            }
        }

        item {
            DoseKeeperCard {
                Text("Expiry & inventory", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(10.dp))

                DateFieldButton(
                    label = "Expiry date *",
                    value = expiryDay.formatDisplay(),
                    onClick = { datePickerTarget = ActiveDatePickerTarget.EXPIRY },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("med_expiry_date_button"),
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QuantityStepperField(
                        label = "Total quantity *",
                        valueText = totalQtyText,
                        onValueChange = { totalQtyText = it },
                        onDecrement = {
                            val v = (totalQtyText.toIntOrNull() ?: 1) - 1
                            totalQtyText = maxOf(1, v).toString()
                        },
                        onIncrement = {
                            val v = (totalQtyText.toIntOrNull() ?: 0) + 1
                            totalQtyText = v.toString()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("med_total_qty_input"),
                    )
                    QuantityStepperField(
                        label = "Remaining *",
                        valueText = remainingQtyText,
                        onValueChange = { remainingQtyText = it },
                        onDecrement = {
                            val v = (remainingQtyText.toIntOrNull() ?: 0) - 1
                            remainingQtyText = maxOf(0, v).toString()
                        },
                        onIncrement = {
                            val v = (remainingQtyText.toIntOrNull() ?: 0) + 1
                            remainingQtyText = v.toString()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("med_remaining_qty_input"),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "We’ll alert you when fewer than 7 doses (or 3 days) remain, or expiry is within 30 days.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
            }
        }

        item {
            DoseKeeperCard {
                Text("Your medicine preview", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Medication,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Column {
                        Text(
                            text = name.ifBlank { "Medicine name" },
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "${dose.ifBlank { "Dosage" }} · ${form.label} · ${if (editingMedicine != null) "Editing" else "Draft"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                PreviewRow("Assigned to", selectedProfile?.fullName ?: "Select profile")
                PreviewRow("Next reminder", nextPreviewText)
                PreviewRow("Daily routine", instructions.ifBlank { "$timesPerDay time(s) per day" })
                PreviewRow("Available supply", "${remainingInt / maxOf(1, timesPerDay)} day(s)")
            }
        }

        item {
            Text(
                text = "* Required fields",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )
        }
        }
    }

    editingTimeIndex?.let { slotIdx ->
        val current = TimeOfDay.fromHhMm(reminderTimes.getOrElse(slotIdx) { "08:00" })
        val timePickerState = androidx.compose.runtime.key(slotIdx, current) {
            rememberTimePickerState(
                initialHour = current.hour,
                initialMinute = current.minute,
                is24Hour = false,
            )
        }
        AlertDialog(
            onDismissRequest = { editingTimeIndex = null },
            title = { Text("Select Dose ${slotIdx + 1} Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val updated = String.format(Locale.US, "%02d:%02d", timePickerState.hour, timePickerState.minute)
                        reminderTimes = reminderTimes.toMutableList().also { list ->
                            while (list.size <= slotIdx) list.add("08:00")
                            list[slotIdx] = updated
                        }
                        editingTimeIndex = null
                    },
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTimeIndex = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    datePickerTarget?.let { target ->
        val initialDay = when (target) {
            ActiveDatePickerTarget.START -> startDay
            ActiveDatePickerTarget.END -> endDay ?: startDay
            ActiveDatePickerTarget.EXPIRY -> expiryDay
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialDay.toCalendarMillis(12, 0),
        )
        DatePickerDialog(
            onDismissRequest = { datePickerTarget = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val picked = LocalDay.fromMillis(millis)
                            when (target) {
                                ActiveDatePickerTarget.START -> startDay = picked
                                ActiveDatePickerTarget.END -> endDay = picked
                                ActiveDatePickerTarget.EXPIRY -> expiryDay = picked
                            }
                        }
                        datePickerTarget = null
                    },
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { datePickerTarget = null }) {
                    Text("Cancel")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun DateFieldButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DoseKeeperTheme.colors.mutedText,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun QuantityStepperField(
    label: String,
    valueText: String,
    onValueChange: (String) -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DoseKeeperTheme.colors.mutedText,
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = valueText,
            onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() }) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            leadingIcon = {
                IconButton(onClick = onDecrement) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                }
            },
            trailingIcon = {
                IconButton(onClick = onIncrement) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase")
                }
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DoseKeeperTheme.colors.mutedText,
            textAlign = TextAlign.Start,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.alignByBaseline(),
        )
    }
}
