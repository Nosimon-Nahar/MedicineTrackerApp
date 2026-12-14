package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.DoseScheduleEngine
import com.example.domain.DoseStatus
import com.example.domain.ExpiryState
import com.example.domain.FamilyProfile
import com.example.domain.FamilyRelation
import com.example.domain.StockState
import com.example.domain.TimeOfDay
import com.example.notifications.AlarmRingtone
import com.example.ui.DoseKeeperUiState
import com.example.ui.components.CalloutCard
import com.example.ui.components.DoseKeeperCard
import com.example.ui.components.PageHeader
import com.example.ui.theme.DoseKeeperTheme
import java.util.Locale

@Composable
fun FamilyProfilesScreen(
    uiState: DoseKeeperUiState,
    showAddDialog: Boolean,
    onDismissAddDialog: () -> Unit,
    onViewProfile: (String) -> Unit,
    onManageMedicines: (String) -> Unit,
    onAddMember: (fullName: String, relation: String, age: Int, sex: String, conditions: String, allergies: String, phone: String) -> Unit,
    onUpdateProfile: (FamilyProfile) -> Unit,
    onDeleteProfile: (FamilyProfile) -> Unit,
    onSelectRingtone: (AlarmRingtone) -> Unit,
    onPreviewRingtone: (AlarmRingtone) -> Unit,
    onStopRingtonePreview: () -> Unit,
    onTestAlarm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingProfile by remember { mutableStateOf<FamilyProfile?>(null) }
    var deletingProfile by remember { mutableStateOf<FamilyProfile?>(null) }

    val colors = DoseKeeperTheme.colors
    val ownerName = uiState.ownerProfile?.fullName ?: "Caregiver"

    DisposableEffect(Unit) {
        onDispose { onStopRingtonePreview() }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            PageHeader(
                dateText = uiState.today.formatFullHeader(),
                title = "Family Profiles",
                subtitle = "One calm place to look after the people you love.",
            )
        }

        item {
            Text(
                text = "${uiState.profiles.size} family members · ${uiState.medicines.size} medicines · Managed by $ownerName",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )
        }

        items(uiState.profiles, key = { it.id }) { profile ->
            FamilyMemberCard(
                profile = profile,
                uiState = uiState,
                onViewProfile = { onViewProfile(profile.id) },
                onManageMedicines = { onManageMedicines(profile.id) },
                onEdit = { editingProfile = profile },
                onDelete = { deletingProfile = profile },
            )
        }

        item {
            CalloutCard(
                title = "Care is better together",
                body = "Keep each person’s medicines separate, review their reminders, and check in when a dose needs attention.",
            )
        }

        item {
            DoseKeeperCard(modifier = Modifier.testTag("family_ringtone_settings_card")) {
                AlarmRingtoneSection(
                    selectedRingtone = uiState.selectedRingtone,
                    previewingRingtone = uiState.previewingRingtone,
                    onSelectRingtone = onSelectRingtone,
                    onPreviewRingtone = onPreviewRingtone,
                    onTestAlarm = {
                        onStopRingtonePreview()
                        onTestAlarm()
                    },
                    useMutedItemBackground = true,
                )
            }
        }
    }

    if (showAddDialog) {
        AddEditFamilyMemberDialog(
            existingProfile = null,
            onDismiss = onDismissAddDialog,
            onSaveNew = { fullName, relation, age, sex, conditions, allergies, phone ->
                onAddMember(fullName, relation, age, sex, conditions, allergies, phone)
                onDismissAddDialog()
            },
            onSaveEdit = {},
        )
    }

    editingProfile?.let { target ->
        AddEditFamilyMemberDialog(
            existingProfile = target,
            onDismiss = { editingProfile = null },
            onSaveNew = { _, _, _, _, _, _, _ -> },
            onSaveEdit = { updated ->
                onUpdateProfile(updated)
                editingProfile = null
            },
        )
    }

    deletingProfile?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingProfile = null },
            title = { Text("Delete ${target.fullName}?") },
            text = {
                Text(
                    if (target.isOwner) "Your own primary caregiver profile cannot be deleted."
                    else "Delete ${target.fullName} and all of their medicines? This cannot be undone."
                )
            },
            confirmButton = {
                if (!target.isOwner) {
                    TextButton(
                        onClick = {
                            onDeleteProfile(target)
                            deletingProfile = null
                        },
                    ) {
                        Text("Yes, delete", color = colors.missedText)
                    }
                } else {
                    TextButton(onClick = { deletingProfile = null }) {
                        Text("OK")
                    }
                }
            },
            dismissButton = {
                if (!target.isOwner) {
                    TextButton(onClick = { deletingProfile = null }) {
                        Text("Cancel")
                    }
                }
            },
        )
    }
}

@Composable
private fun FamilyMemberCard(
    profile: FamilyProfile,
    uiState: DoseKeeperUiState,
    onViewProfile: () -> Unit,
    onManageMedicines: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = DoseKeeperTheme.colors
    val memberMeds = uiState.medicines.filter { it.profileId == profile.id }
    val todaySlots = uiState.dosesFor(uiState.today, profile.id)
    val upcomingCount = todaySlots.count { it.status == DoseStatus.DUE || it.status == DoseStatus.UPCOMING }
    val nextDoseText = uiState.nextDoseSummaryFor(profile.id)

    val expiredOrOutMed = memberMeds.firstOrNull {
        DoseScheduleEngine.computeExpiryState(it, uiState.today) == ExpiryState.EXPIRED ||
            DoseScheduleEngine.computeStockState(it) == StockState.OUT
    }
    val missedSlot = todaySlots.firstOrNull { it.status == DoseStatus.MISSED }
    val takenCount = todaySlots.count { it.status == DoseStatus.TAKEN }

    val (statusColor, statusLine) = when {
        expiredOrOutMed != null -> colors.skippedFill to "${expiredOrOutMed.name} needs a fresh refill"
        missedSlot != null -> colors.missedFill to "Today’s ${TimeOfDay.fromHhMm(missedSlot.scheduledTime).format12h()} dose was missed"
        todaySlots.isNotEmpty() -> colors.takenFill to "$takenCount of ${todaySlots.size} doses taken today"
        else -> colors.takenFill to "No doses scheduled today"
    }

    DoseKeeperCard(modifier = Modifier.testTag("family_card_${profile.id}")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = profile.initials,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }
            Column {
                Text(
                    text = profile.fullName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${profile.displayRelation} · ${profile.age} years old",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = String.format(Locale.US, "%02d", memberMeds.size),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Medicines",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                }
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = String.format(Locale.US, "%02d", upcomingCount),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Upcoming reminders",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = colors.mutedText,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = nextDoseText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor),
            )
            Text(
                text = statusLine,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onViewProfile,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("view_profile_${profile.id}"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("View Profile")
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onManageMedicines,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Medicines")
            }
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("edit_profile_${profile.id}"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Edit")
            }
            if (!profile.isOwner) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_profile_${profile.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Delete ${profile.shortName}",
                        tint = colors.missedText,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditFamilyMemberDialog(
    existingProfile: FamilyProfile?,
    onDismiss: () -> Unit,
    onSaveNew: (fullName: String, relation: String, age: Int, sex: String, conditions: String, allergies: String, phone: String) -> Unit,
    onSaveEdit: (FamilyProfile) -> Unit,
) {
    var fullName by remember(existingProfile?.id) { mutableStateOf(existingProfile?.fullName.orEmpty()) }
    var relation by remember(existingProfile?.id) {
        mutableStateOf(
            existingProfile?.relation?.takeIf { it in FamilyRelation.selectableLabels }
                ?: FamilyRelation.FATHER.label
        )
    }
    var ageText by remember(existingProfile?.id) { mutableStateOf((existingProfile?.age ?: 40).toString()) }
    var sex by remember(existingProfile?.id) { mutableStateOf(existingProfile?.sex ?: "Female") }
    var conditions by remember(existingProfile?.id) { mutableStateOf(existingProfile?.conditions.orEmpty()) }
    var allergies by remember(existingProfile?.id) { mutableStateOf(existingProfile?.allergies.orEmpty()) }
    var phone by remember(existingProfile?.id) { mutableStateOf(existingProfile?.contactPhone.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var relExpanded by remember { mutableStateOf(false) }
    var sexExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (existingProfile != null) "Edit Profile" else "Add Family Member")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full name *") },
                    placeholder = { Text("e.g. Grandmother Rose") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("member_dialog_name"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (existingProfile == null || !existingProfile.isOwner) {
                        ExposedDropdownMenuBox(
                            expanded = relExpanded,
                            onExpandedChange = { relExpanded = !relExpanded },
                            modifier = Modifier.weight(1.2f),
                        ) {
                            OutlinedTextField(
                                value = relation,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Relationship") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = relExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = relExpanded,
                                onDismissRequest = { relExpanded = false },
                            ) {
                                FamilyRelation.selectableLabels.forEach { relLabel ->
                                    DropdownMenuItem(
                                        text = { Text(relLabel) },
                                        onClick = {
                                            relation = relLabel
                                            relExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { raw -> ageText = raw.filter { it.isDigit() } },
                        label = { Text("Age") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f),
                    )
                }

                ExposedDropdownMenuBox(
                    expanded = sexExpanded,
                    onExpandedChange = { sexExpanded = !sexExpanded },
                ) {
                    OutlinedTextField(
                        value = sex,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Sex") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sexExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = sexExpanded,
                        onDismissRequest = { sexExpanded = false },
                    ) {
                        listOf("Female", "Male", "Other").forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    sex = option
                                    sexExpanded = false
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = conditions,
                    onValueChange = { conditions = it },
                    label = { Text("Health conditions") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = allergies,
                    onValueChange = { allergies = it },
                    label = { Text("Allergies") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Contact number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = DoseKeeperTheme.colors.missedText,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (fullName.isBlank()) {
                        errorMsg = "Please enter a name."
                    } else {
                        val age = (ageText.toIntOrNull() ?: 40).coerceIn(0, 120)
                        if (existingProfile != null) {
                            onSaveEdit(
                                existingProfile.copy(
                                    fullName = fullName.trim(),
                                    shortName = fullName.trim().split(Regex("\\s+")).firstOrNull() ?: existingProfile.shortName,
                                    age = age,
                                    sex = sex,
                                    relation = if (existingProfile.isOwner) existingProfile.relation else relation,
                                    conditions = conditions.ifBlank { "None reported" },
                                    allergies = allergies.ifBlank { "No known medicine allergies" },
                                    contactPhone = phone.ifBlank { "Not added yet" },
                                )
                            )
                        } else {
                            onSaveNew(
                                fullName.trim(),
                                relation,
                                age,
                                sex,
                                conditions,
                                allergies,
                                phone,
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("member_dialog_save"),
            ) {
                Text(if (existingProfile != null) "Save" else "Add profile")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
