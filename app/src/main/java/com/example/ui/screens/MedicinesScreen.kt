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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.DoseScheduleEngine
import com.example.domain.ExpiryState
import com.example.domain.FamilyProfile
import com.example.domain.MedicineForm
import com.example.domain.MedicineItem
import com.example.domain.StockState
import com.example.domain.TimeOfDay
import com.example.ui.DoseKeeperUiState
import com.example.ui.components.CalloutCard
import com.example.ui.components.DoseKeeperCard
import com.example.ui.components.ExpiryStatusPill
import com.example.ui.components.PageHeader
import com.example.ui.components.StockStatusPill
import com.example.ui.theme.DoseKeeperTheme
import java.io.File
import java.util.Locale

private enum class MedicineOwnerTab(val label: String) {
    ALL("All"),
    MINE("Mine"),
    FAMILY("Family"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MedicinesScreen(
    uiState: DoseKeeperUiState,
    onAddMedicine: (String) -> Unit,
    onEditMedicine: (String) -> Unit,
    onDeleteMedicine: (MedicineItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableStateOf(MedicineOwnerTab.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFormFilter by rememberSaveable { mutableStateOf("All types") }
    var selectedMemberId by rememberSaveable { mutableStateOf("ALL") }

    var formMenuExpanded by remember { mutableStateOf(false) }
    var memberMenuExpanded by remember { mutableStateOf(false) }
    var medicinePendingDelete by remember { mutableStateOf<MedicineItem?>(null) }

    val ownerId = uiState.ownerProfile?.id
    val profileMap = remember(uiState.profiles) { uiState.profiles.associateBy { it.id } }

    val allCount = uiState.medicines.size
    val mineCount = uiState.medicines.count { it.profileId == ownerId }
    val familyCount = uiState.medicines.count { it.profileId != ownerId }

    val filtered = remember(
        uiState.medicines,
        selectedTab,
        searchQuery,
        selectedFormFilter,
        selectedMemberId,
        ownerId,
    ) {
        val q = searchQuery.trim().lowercase(Locale.US)
        uiState.medicines.filter { med ->
            val tabOk = when (selectedTab) {
                MedicineOwnerTab.ALL -> true
                MedicineOwnerTab.MINE -> med.profileId == ownerId
                MedicineOwnerTab.FAMILY -> med.profileId != ownerId
            }
            val queryOk = q.isEmpty() || med.name.lowercase(Locale.US).contains(q)
            val formOk = selectedFormFilter == "All types" || med.form.label == selectedFormFilter
            val memberOk = selectedMemberId == "ALL" || med.profileId == selectedMemberId
            tabOk && queryOk && formOk && memberOk
        }
    }

    val colors = DoseKeeperTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            PageHeader(
                dateText = uiState.today.formatFullHeader(),
                title = "My Medicines",
                subtitle = "A clear, up-to-date view of every medicine in your family’s care.",
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val counts = mapOf(
                    MedicineOwnerTab.ALL to allCount,
                    MedicineOwnerTab.MINE to mineCount,
                    MedicineOwnerTab.FAMILY to familyCount,
                )
                MedicineOwnerTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = {
                            Text("${tab.label} ${String.format(Locale.US, "%02d", counts[tab] ?: 0)}")
                        },
                        modifier = Modifier.testTag("medicines_tab_${tab.name.lowercase(Locale.US)}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = colors.mutedText,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedTab == tab,
                            borderColor = colors.cardBorder,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        ),
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search by medicine name...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = colors.cardBorder,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("medicines_search_input"),
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ExposedDropdownMenuBox(
                    expanded = formMenuExpanded,
                    onExpandedChange = { formMenuExpanded = !formMenuExpanded },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = selectedFormFilter,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = formMenuExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = colors.cardBorder,
                        ),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = formMenuExpanded,
                        onDismissRequest = { formMenuExpanded = false },
                    ) {
                        (listOf("All types") + MedicineForm.entries.map { it.label }).forEach { formLabel ->
                            DropdownMenuItem(
                                text = { Text(formLabel) },
                                onClick = {
                                    selectedFormFilter = formLabel
                                    formMenuExpanded = false
                                },
                            )
                        }
                    }
                }

                val selectedMemberName = if (selectedMemberId == "ALL") {
                    "All members"
                } else {
                    profileMap[selectedMemberId]?.shortName ?: "All members"
                }
                ExposedDropdownMenuBox(
                    expanded = memberMenuExpanded,
                    onExpandedChange = { memberMenuExpanded = !memberMenuExpanded },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = selectedMemberName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Member") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = memberMenuExpanded) },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = colors.cardBorder,
                        ),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = memberMenuExpanded,
                        onDismissRequest = { memberMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("All members") },
                            onClick = {
                                selectedMemberId = "ALL"
                                memberMenuExpanded = false
                            },
                        )
                        uiState.profiles.forEach { prof ->
                            DropdownMenuItem(
                                text = { Text(prof.shortName) },
                                onClick = {
                                    selectedMemberId = prof.id
                                    memberMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            val memberCount = filtered.map { it.profileId }.distinct().size
            Text(
                text = "${filtered.size} medicine(s) · $memberCount family member(s)",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )
        }

        if (filtered.isEmpty()) {
            item {
                DoseKeeperCard {
                    Text(
                        text = "No medicines match your filters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { med ->
                val member = profileMap[med.profileId]
                MedicineLibraryCard(
                    medicine = med,
                    member = member,
                    today = uiState.today,
                    onEdit = { onEditMedicine(med.id) },
                    onDelete = { medicinePendingDelete = med },
                )
            }
        }

        item {
            CalloutCard(
                title = "Keep your medicine cabinet up to date",
                body = "Medicine details are stored locally for your records. Always check labels and follow your clinician’s instructions before changing a dose.",
            )
        }
    }

    medicinePendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { medicinePendingDelete = null },
            title = { Text("Delete ${target.name}?") },
            text = { Text("This removes ${target.name} and cancels its scheduled reminders.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMedicine(target)
                        medicinePendingDelete = null
                    },
                ) {
                    Text("Delete", color = colors.missedText)
                }
            },
            dismissButton = {
                TextButton(onClick = { medicinePendingDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun MedicineLibraryCard(
    medicine: MedicineItem,
    member: FamilyProfile?,
    today: com.example.domain.LocalDay,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = DoseKeeperTheme.colors
    val stockState = DoseScheduleEngine.computeStockState(medicine)
    val expiryState = DoseScheduleEngine.computeExpiryState(medicine, today)
    val stockColor = when (stockState) {
        StockState.AVAILABLE -> colors.takenFill
        StockState.LOW -> colors.skippedFill
        StockState.OUT -> colors.missedFill
    }
    val expiryColor = when (expiryState) {
        ExpiryState.EXPIRED -> colors.missedText
        ExpiryState.SOON -> colors.skippedText
        ExpiryState.OK -> MaterialTheme.colorScheme.onSurface
    }
    val pct = ((medicine.stock.toFloat() / maxOf(1, medicine.total)) * 100f).toInt().coerceIn(0, 100)
    val endText = medicine.endDay?.formatShort() ?: "Ongoing"
    val perDayText = when {
        expiryState == ExpiryState.EXPIRED -> "Stopped · expired"
        medicine.paused -> "Paused · refill needed"
        else -> "${medicine.times.size}× / day · ${medicine.times.joinToString(" · ") { TimeOfDay.fromHhMm(it).format12h() }}"
    }

    DoseKeeperCard(modifier = Modifier.testTag("medicine_card_${medicine.id}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    val photoFile = medicine.photoPath?.let { File(it) }?.takeIf { it.exists() }
                    if (photoFile != null) {
                        AsyncImage(
                            model = photoFile,
                            contentDescription = "${medicine.name} strip photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Medication,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Column {
                    Text(
                        text = medicine.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${medicine.dose} · ${medicine.form.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StockStatusPill(state = stockState)
                if (expiryState != ExpiryState.OK) {
                    ExpiryStatusPill(state = expiryState)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfoCell(
                label = "Member",
                value = "${member?.shortName ?: "Unknown"} · ${member?.displayRelation ?: ""}",
                modifier = Modifier.weight(1f),
            )
            InfoCell(
                label = "Daily times",
                value = perDayText,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InfoCell(
                label = "Start / End",
                value = "${medicine.startDay.formatShort()} → $endText",
                modifier = Modifier.weight(1f),
            )
            InfoCell(
                label = "Expiry",
                value = medicine.expiryDay.formatShort(),
                valueColor = expiryColor,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${medicine.stock} / ${medicine.total}${medicine.unitSuffix} remaining",
                style = MaterialTheme.typography.labelLarge,
                color = stockColor,
                textAlign = TextAlign.Start,
                modifier = Modifier.alignByBaseline(),
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                textAlign = TextAlign.End,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { pct / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = stockColor,
            trackColor = colors.trackBg,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("edit_medicine_${medicine.id}"),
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
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("delete_medicine_${medicine.id}"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.missedText),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Delete")
            }
        }
    }
}

@Composable
private fun InfoCell(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DoseKeeperTheme.colors.mutedText,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
        )
    }
}
