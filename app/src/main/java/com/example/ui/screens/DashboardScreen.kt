package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AlertKind
import com.example.domain.DoseScheduleEngine
import com.example.domain.DoseSlot
import com.example.domain.DoseStatus
import com.example.domain.TimeOfDay
import com.example.ui.DoseKeeperUiState
import com.example.ui.components.AlertBannerCard
import com.example.ui.components.DarkBalanceCard
import com.example.ui.components.DayTimelineCard
import com.example.ui.components.DoseActionCard
import com.example.ui.components.DoseKeeperCard
import com.example.ui.components.DoseStatusPill
import com.example.ui.components.PageHeader
import com.example.ui.components.StatMetricCard
import com.example.ui.components.WeeklyAdherenceCard
import com.example.ui.theme.DoseKeeperTheme

@Composable
fun DashboardScreen(
    uiState: DoseKeeperUiState,
    onAddMedicine: (String) -> Unit,
    onEditMedicine: (String) -> Unit,
    onMarkTaken: (DoseSlot) -> Unit,
    onSkipDose: (DoseSlot) -> Unit,
    onUndoDose: (DoseSlot) -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToStock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeProfile = uiState.activeProfile
    val profileId = activeProfile?.id.orEmpty()
    val today = uiState.today
    val activeDoses = uiState.dosesFor(today, profileId)
    val familyDosesToday = uiState.dosesFor(today, null)

    val takenToday = activeDoses.count { it.status == DoseStatus.TAKEN }
    val upcomingToday = activeDoses.count { it.status == DoseStatus.UPCOMING || it.status == DoseStatus.DUE }
    val activeMedCount = uiState.medicines.count {
        it.profileId == profileId && DoseScheduleEngine.isActiveOn(it, today)
    }
    val expiryAlertCount = uiState.alerts.count { it.kind == AlertKind.EXPIRY }

    val greeting = when {
        uiState.nowTime.hour < 12 -> "Good Morning"
        uiState.nowTime.hour < 18 -> "Good Afternoon"
        uiState.nowTime.hour < 21 -> "Good Evening"
        else -> "Good Night"
    }

    val upcomingFamily = familyDosesToday
        .filter { it.status == DoseStatus.DUE || it.status == DoseStatus.UPCOMING }
        .take(3)
    val missedFamily = familyDosesToday
        .filter { it.status == DoseStatus.MISSED }
        .take(3)

    val stockAlert = uiState.alerts.firstOrNull { it.kind == AlertKind.STOCK }
    val expiryAlert = uiState.alerts.firstOrNull { it.kind == AlertKind.EXPIRY }
    val weeklySummaries = uiState.weeklyHistoryFor(profileId)
    val colors = DoseKeeperTheme.colors

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            PageHeader(
                dateText = today.formatFullHeader(),
                title = "$greeting, ${activeProfile?.shortName ?: "Caregiver"}!",
                subtitle = "Here is your medicine overview for today.",
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatMetricCard(
                        label = "Active Medicines",
                        count = activeMedCount,
                        icon = Icons.Filled.Medication,
                        modifier = Modifier.weight(1f),
                    )
                    StatMetricCard(
                        label = "Taken Today",
                        count = takenToday,
                        icon = Icons.Filled.CheckCircle,
                        iconTint = colors.takenFill,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatMetricCard(
                        label = "Upcoming Doses",
                        count = upcomingToday,
                        icon = Icons.Filled.Schedule,
                        iconTint = colors.accentTeal,
                        modifier = Modifier.weight(1f),
                    )
                    StatMetricCard(
                        label = "Expiry Alerts",
                        count = expiryAlertCount,
                        icon = Icons.Filled.EventAvailable,
                        iconTint = if (expiryAlertCount > 0) colors.accentCoral else colors.accentTeal,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        item {
            DayTimelineCard(
                slots = activeDoses,
                nowTime = uiState.nowTime,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Today’s medicines",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${activeProfile?.displayRelation ?: "Profile"} · $takenToday of ${activeDoses.size} doses taken",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                }
                TextButton(
                    onClick = onNavigateToReminders,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_view_all_reminders"),
                ) {
                    Text("View all", color = colors.accentTeal)
                }
            }
        }

        if (activeDoses.isEmpty()) {
            item {
                DoseKeeperCard {
                    Text(
                        text = "No doses scheduled today for ${activeProfile?.shortName ?: "this profile"}. Add a medicine to get started.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                    )
                }
            }
        } else {
            items(
                items = activeDoses,
                key = { "home_${it.profile.id}_${it.medicine.id}_${it.scheduledTime}" },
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

        item {
            DoseKeeperCard {
                Text(
                    text = "Upcoming Reminders",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (upcomingFamily.isEmpty()) {
                    Text(
                        text = "No more doses due today across your family.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedText,
                    )
                } else {
                    upcomingFamily.forEachIndexed { idx, slot ->
                        if (idx > 0) {
                            HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 8.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = colors.accentTeal,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = slot.medicine.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Start,
                                        modifier = Modifier
                                            .weight(1f)
                                            .alignByBaseline(),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = TimeOfDay.fromHhMm(slot.scheduledTime).format12h(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accentTeal,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.alignByBaseline(),
                                    )
                                }
                                Text(
                                    text = "${slot.profile.shortName} · ${slot.medicine.dose}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText,
                                    textAlign = TextAlign.Start,
                                )
                            }
                        }
                    }
                }

                if (missedFamily.isNotEmpty()) {
                    HorizontalDivider(color = colors.cardBorder, modifier = Modifier.padding(vertical = 8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (missed in missedFamily) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DoseStatusPill(status = DoseStatus.MISSED)
                                Text(
                                    text = "${missed.profile.shortName} · ${missed.medicine.name} · ${TimeOfDay.fromHhMm(missed.scheduledTime).format12h()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.mutedText,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (stockAlert != null) {
            item {
                AlertBannerCard(
                    title = stockAlert.title,
                    detail = stockAlert.detail,
                    actionLabel = stockAlert.actionLabel,
                    isUrgent = stockAlert.isUrgent,
                    onClick = onNavigateToStock,
                )
            }
        }

        if (expiryAlert != null) {
            item {
                AlertBannerCard(
                    title = expiryAlert.title,
                    detail = expiryAlert.detail,
                    actionLabel = expiryAlert.actionLabel,
                    isUrgent = expiryAlert.isUrgent,
                    onClick = onNavigateToStock,
                )
            }
        }

        val displayedAlerts = listOfNotNull(stockAlert, expiryAlert).size
        if (uiState.alerts.size > displayedAlerts) {
            item {
                TextButton(
                    onClick = onNavigateToStock,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("dashboard_more_alerts_button"),
                ) {
                    Text(
                        text = "See ${uiState.alerts.size - displayedAlerts} more alert(s) →",
                        color = colors.accentTeal,
                    )
                }
            }
        }

        item {
            WeeklyAdherenceCard(
                profileName = activeProfile?.shortName ?: "Profile",
                summaries = weeklySummaries,
            )
        }

        item {
            DarkBalanceCard(
                summaries = weeklySummaries,
                upcomingTodayCount = upcomingToday,
            )
        }
    }
}
