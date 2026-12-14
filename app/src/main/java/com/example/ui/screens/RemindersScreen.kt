package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.DoseScheduleEngine
import com.example.domain.DoseSlot
import com.example.domain.DoseStatus
import com.example.domain.LocalDay
import com.example.domain.TimeBucket
import com.example.domain.TimeOfDay
import com.example.ui.DoseKeeperUiState
import com.example.ui.components.AlertBannerCard
import com.example.ui.components.DoseActionCard
import com.example.ui.components.DoseKeeperCard
import com.example.ui.components.PageHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.DoseKeeperTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    uiState: DoseKeeperUiState,
    onSelectDate: (LocalDay) -> Unit,
    onMarkTaken: (DoseSlot) -> Unit,
    onSkipDose: (DoseSlot) -> Unit,
    onUndoDose: (DoseSlot) -> Unit,
    onEditMedicine: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedDay = uiState.reminderSelectedDate
    val today = uiState.today
    var selectedProfileFilter by rememberSaveable { mutableStateOf("ALL") }
    var dropdownExpanded by remember { mutableStateOf(false) }

    val filterProfileId = if (selectedProfileFilter == "ALL") null else selectedProfileFilter
    val doses = uiState.dosesFor(selectedDay, filterProfileId)
    val takenCount = doses.count { it.status == DoseStatus.TAKEN }
    val upcomingCount = doses.count { it.status == DoseStatus.UPCOMING || it.status == DoseStatus.DUE }
    val missedSlots = doses.filter { it.status == DoseStatus.MISSED }

    val colors = DoseKeeperTheme.colors
    val grouped = remember(doses) {
        TimeBucket.entries.mapNotNull { bucket ->
            val items = doses.filter { DoseScheduleEngine.timeBucketFor(it.scheduledTime) == bucket }
            if (items.isEmpty()) null else bucket to items
        }
    }

    val stoppedMeds = remember(uiState.medicines, today) {
        uiState.medicines.filter { it.paused || DoseScheduleEngine.isExpiredOn(it, today) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            PageHeader(
                dateText = selectedDay.formatFullHeader(),
                title = "Reminders",
                subtitle = "One-tap dose checklist grouped by time of day.",
            )
        }

        item {
            val selectedLabel = if (selectedProfileFilter == "ALL") {
                "All family members"
            } else {
                uiState.profiles.firstOrNull { it.id == selectedProfileFilter }?.shortName ?: "All family members"
            }
            ExposedDropdownMenuBox(
                expanded = dropdownExpanded,
                onExpandedChange = { dropdownExpanded = !dropdownExpanded },
            ) {
                OutlinedTextField(
                    value = selectedLabel,
                    onValueChange = {},
                    readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("reminders_member_filter"),
                )
                ExposedDropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text("All family members") },
                        onClick = {
                            selectedProfileFilter = "ALL"
                            dropdownExpanded = false
                        },
                    )
                    uiState.profiles.forEach { prof ->
                        DropdownMenuItem(
                            text = { Text("${prof.shortName} (${prof.displayRelation})") },
                            onClick = {
                                selectedProfileFilter = prof.id
                                dropdownExpanded = false
                            },
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (offset in -2..2) {
                    val d = selectedDay.plusDays(offset)
                    val isSelected = d == selectedDay
                    Surface(
                        onClick = { onSelectDate(d) },
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp)
                            .testTag("reminders_day_chip_${d.formatIso()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (isSelected) null else BorderStroke(1.dp, colors.cardBorder),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = d.dayOfWeekShort().take(1),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else colors.mutedText,
                            )
                            Text(
                                text = String.format(Locale.US, "%02d", d.day),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            if (selectedDay != today) {
                TextButton(
                    onClick = { onSelectDate(today) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reminders_back_to_today"),
                ) {
                    Text("← Back to today", color = colors.accentTeal)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    label = "Taken ${String.format(Locale.US, "%02d", takenCount)}",
                    backgroundColor = colors.takenBg,
                    contentColor = colors.takenText,
                )
                StatusPill(
                    label = "Upcoming ${String.format(Locale.US, "%02d", upcomingCount)}",
                    backgroundColor = colors.upcomingBg,
                    contentColor = colors.upcomingText,
                )
                StatusPill(
                    label = "Missed ${String.format(Locale.US, "%02d", missedSlots.size)}",
                    backgroundColor = colors.missedBg,
                    contentColor = colors.missedText,
                )
            }
        }

        if (missedSlots.isNotEmpty()) {
            item {
                val first = missedSlots.first()
                val header = if (missedSlots.size == 1) {
                    "A missed dose needs a check-in"
                } else {
                    "${missedSlots.size} missed doses need a check-in"
                }
                AlertBannerCard(
                    title = header,
                    detail = "Confirm ${first.profile.shortName}’s ${first.medicine.name} dose at ${TimeOfDay.fromHhMm(first.scheduledTime).format12h()} with their caregiver. Never double a dose.",
                    actionLabel = null,
                    isUrgent = true,
                )
            }
        }

        if (doses.isEmpty()) {
            item {
                DoseKeeperCard {
                    Text(
                        text = "No doses scheduled for this day.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                    )
                }
            }
        } else {
            grouped.forEach { (bucket, bucketSlots) ->
                item(key = "header_${bucket.name}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val bucketIcon = when (bucket) {
                                TimeBucket.MORNING -> Icons.Filled.WbTwilight
                                TimeBucket.AFTERNOON -> Icons.Filled.WbSunny
                                TimeBucket.EVENING -> Icons.Filled.WbTwilight
                                TimeBucket.NIGHT -> Icons.Filled.Bedtime
                            }
                            Icon(
                                imageVector = bucketIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = bucket.label,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        Text(
                            text = "${bucketSlots.size} dose${if (bucketSlots.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                            textAlign = TextAlign.End,
                        )
                    }
                }

                items(
                    items = bucketSlots,
                    key = { "rem_${selectedDay.toEpochDay()}_${it.profile.id}_${it.medicine.id}_${it.scheduledTime}" },
                ) { slot ->
                    DoseActionCard(
                        slot = slot,
                        today = today,
                        onMarkTaken = { onMarkTaken(slot) },
                        onSkip = { onSkipDose(slot) },
                        onUndo = { onUndoDose(slot) },
                        onEdit = { onEditMedicine(slot.medicine.id) },
                    )
                }
            }
        }

        item {
            val noteText = buildString {
                append("Reminders are enabled.")
                if (stoppedMeds.isNotEmpty()) {
                    val m = stoppedMeds.first()
                    val owner = uiState.profiles.firstOrNull { it.id == m.profileId }?.shortName ?: "this profile"
                    append(" ${m.name} is stopped until $owner’s expired or paused medicine is replaced.")
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = null,
                    tint = colors.mutedText,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = noteText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
            }
        }
    }
}
