package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.DoseScheduleEngine
import com.example.domain.DoseSlot
import com.example.domain.DoseStatus
import com.example.domain.FamilyProfile
import com.example.domain.TimeOfDay
import com.example.export.ReportExporter
import com.example.ui.DoseKeeperUiState
import com.example.ui.components.CalloutCard
import com.example.ui.components.DoseKeeperCard
import com.example.ui.components.DoseStatusPill
import com.example.ui.components.StatusPill
import com.example.ui.components.StockStatusPill
import com.example.ui.theme.DoseKeeperTheme

@Composable
fun ProfileDetailScreen(
    uiState: DoseKeeperUiState,
    profileId: String,
    onBack: () -> Unit,
    onManageMedicines: () -> Unit,
    onAddMedicineForPerson: (String) -> Unit,
    onMarkTaken: (DoseSlot) -> Unit,
    onUpdateProfile: (FamilyProfile) -> Unit,
    onDeleteProfile: (FamilyProfile) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val profile = uiState.profiles.firstOrNull { it.id == profileId }
    if (profile == null) {
        onBack()
        return
    }

    val context = LocalContext.current
    val colors = DoseKeeperTheme.colors
    val ownerName = uiState.ownerProfile?.fullName ?: "Caregiver"
    val today = uiState.today

    val todaySlots = uiState.dosesFor(today, profile.id)
    val takenCount = todaySlots.count { it.status == DoseStatus.TAKEN }
    val nextActionableSlot = todaySlots.firstOrNull {
        it.status == DoseStatus.DUE || it.status == DoseStatus.UPCOMING || it.status == DoseStatus.MISSED
    }
    val nextUpcomingSlot = todaySlots.firstOrNull {
        it.status == DoseStatus.DUE || it.status == DoseStatus.UPCOMING
    }

    val memberMeds = uiState.medicines.filter { it.profileId == profile.id }
    val activeMedsCount = memberMeds.count { DoseScheduleEngine.isActiveOn(it, today) }
    val historyRecords = remember(uiState.doseLogs, uiState.medicines, profile.id, today) {
        uiState.historyFor(profile.id, days = 7)
    }

    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf"),
        onResult = { uri ->
            if (uri != null) {
                ReportExporter.writePdf(context, uri, profile, historyRecords, today)
                    .onSuccess { onShowMessage("Exported PDF history for ${profile.shortName}.") }
                    .onFailure { onShowMessage("Failed to export PDF: ${it.localizedMessage}") }
            }
        },
    )

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = { uri ->
            if (uri != null) {
                ReportExporter.writeCsv(context, uri, historyRecords)
                    .onSuccess { onShowMessage("Exported CSV history for ${profile.shortName}.") }
                    .onFailure { onShowMessage("Failed to export CSV: ${it.localizedMessage}") }
            }
        },
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag("profile_detail_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Family Profiles")
            }
        }

        item {
            DoseKeeperCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = profile.initials,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(profile.fullName, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "${profile.displayRelation} · ${profile.age} years old · ${profile.sex}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                        )
                        StatusPill(
                            label = "Active",
                            backgroundColor = colors.takenBg,
                            contentColor = colors.takenText,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Care managed by $ownerName",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onManageMedicines,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("profile_manage_medicines_button"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Manage Medicines")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit Profile")
                    }
                    if (!profile.isOwner) {
                        OutlinedButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = colors.missedText,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete", color = colors.missedText)
                        }
                    }
                }
            }
        }

        item {
            DoseKeeperCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Today’s reminders",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        text = "$takenCount of ${todaySlots.size} taken",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.takenText,
                        textAlign = TextAlign.End,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                Text(
                    text = today.formatDisplay(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
                if (todaySlots.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No doses today.", style = MaterialTheme.typography.bodyMedium, color = colors.mutedText)
                } else {
                    todaySlots.forEach { slot ->
                        HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = TimeOfDay.fromHhMm(slot.scheduledTime).format12h(),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = slot.medicine.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText,
                                )
                            }
                            DoseStatusPill(status = slot.status)
                        }
                    }
                    if (nextActionableSlot != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = { onMarkTaken(nextActionableSlot) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("profile_quick_mark_taken"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mark ${nextActionableSlot.medicine.name} as Taken")
                        }
                    }
                }
            }
        }

        item {
            DoseKeeperCard {
                Text("Medicine list", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "$activeMedsCount active medicines · Care plan",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
                if (memberMeds.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No medicines yet.", style = MaterialTheme.typography.bodyMedium, color = colors.mutedText)
                } else {
                    memberMeds.forEach { med ->
                        HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Medication,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column {
                                    Text(med.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${med.dose} · ${med.form.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.mutedText,
                                    )
                                    Text(
                                        text = med.times.joinToString(" & ") { TimeOfDay.fromHhMm(it).format12h() },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.accentTeal,
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                StockStatusPill(state = DoseScheduleEngine.computeStockState(med))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${med.stock} / ${med.total}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText,
                                    textAlign = TextAlign.End,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedButton(
                    onClick = { onAddMedicineForPerson(profile.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add medicine")
                }
            }
        }

        item {
            DoseKeeperCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Medication history",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        text = "Last 7 days",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.accentTeal,
                        textAlign = TextAlign.End,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
                if (historyRecords.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "No logged doses in the last 7 days.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                    )
                } else {
                    historyRecords.take(6).forEach { rec ->
                        HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.medicineName, style = MaterialTheme.typography.titleSmall)
                                val dayLabel = if (rec.date == today) "Today" else rec.date.formatMonthDay()
                                Text(
                                    text = "$dayLabel, ${TimeOfDay.fromHhMm(rec.scheduledTime).format12h()} · ${rec.dose}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText,
                                )
                            }
                            DoseStatusPill(status = rec.status)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            pdfExportLauncher.launch("${profile.shortName}_history_${today.formatIso()}.pdf")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_pdf_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            csvExportLauncher.launch("${profile.shortName}_history_${today.formatIso()}.csv")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_csv_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export CSV")
                    }
                }
            }
        }

        item {
            DoseKeeperCard {
                Text("Care information", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                CareInfoRow("Health conditions", profile.conditions)
                CareInfoRow("Allergies", profile.allergies)
                CareInfoRow("Primary contact", profile.contactName)
                CareInfoRow("Contact number", profile.contactPhone)
            }
        }

        item {
            val checkInText = if (nextUpcomingSlot != null) {
                "Ask ${profile.shortName} about the ${TimeOfDay.fromHhMm(nextUpcomingSlot.scheduledTime).format12h()} dose of ${nextUpcomingSlot.medicine.name}. A small check-in can make all the difference."
            } else {
                "Today’s doses are done for ${profile.shortName}. A small check-in can make all the difference."
            }
            CalloutCard(
                title = "Next check-in",
                body = checkInText,
                isGreenTint = true,
            )
        }
    }

    if (showEditDialog) {
        AddEditFamilyMemberDialog(
            existingProfile = profile,
            onDismiss = { showEditDialog = false },
            onSaveNew = { _, _, _, _, _, _, _ -> },
            onSaveEdit = { updated ->
                onUpdateProfile(updated)
                showEditDialog = false
            },
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete ${profile.fullName}?") },
            text = { Text("Delete ${profile.fullName} and all of their medicines? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteProfile(profile)
                        onBack()
                    },
                ) {
                    Text("Yes, delete", color = colors.missedText)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun CareInfoRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DoseKeeperTheme.colors.mutedText,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
