package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.NotificationIconType
import com.example.domain.TimeOfDay
import com.example.notifications.ReminderScheduler
import com.example.ui.DoseKeeperUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.DoseKeeperTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsBottomSheet(
    uiState: DoseKeeperUiState,
    onMarkAllRead: () -> Unit,
    onViewAllReminders: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = DoseKeeperTheme.colors

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Notifications", style = MaterialTheme.typography.titleLarge)
                StatusPill(
                    label = "${uiState.unreadNotificationCount} new",
                    backgroundColor = colors.sageSupportBg,
                    contentColor = colors.sageSupportText,
                )
            }

            if (uiState.notifications.isEmpty()) {
                Text(
                    text = "You’re all caught up.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedText,
                )
            } else {
                uiState.notifications.forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider(color = colors.cardBorder)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val icon = when (item.iconType) {
                            NotificationIconType.UPCOMING -> Icons.Filled.Schedule
                            NotificationIconType.REFILL -> Icons.Filled.Inventory2
                            NotificationIconType.EXPIRED -> Icons.Filled.EventBusy
                            NotificationIconType.MISSED -> Icons.Filled.Warning
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (item.isUrgent) colors.missedBg else colors.sageSupportBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (item.isUrgent) colors.missedText else colors.sageSupportText,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, style = MaterialTheme.typography.titleSmall)
                            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                            Text(item.badge, style = MaterialTheme.typography.labelSmall, color = colors.accentTeal)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onMarkAllRead()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("notifications_mark_read"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Mark read")
                }
                Button(
                    onClick = {
                        onDismiss()
                        onViewAllReminders()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("notifications_view_reminders"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Reminders")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileAndSettingsBottomSheet(
    uiState: DoseKeeperUiState,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onToggleRealClock: (Boolean) -> Unit,
    onSetSimulatedMinutes: (Int) -> Unit,
    onLogout: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = DoseKeeperTheme.colors
    val canExactAlarm = ReminderScheduler.canScheduleExactAlarms(context)
    val account = uiState.currentUser

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (account != null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(account.fullName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = if (account.isDemo) "Demo Account · ${account.email}" else "Caregiver · ${account.email}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                }
                HorizontalDivider(color = colors.cardBorder)
            }

            Text("Switch Active Profile", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Choose whose dashboard and daily checklist you want to view.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )

            uiState.profiles.forEach { profile ->
                val isSelected = profile.id == uiState.activeProfileId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) colors.sageSupportBg else MaterialTheme.colorScheme.surface)
                        .clickable {
                            onSelectProfile(profile.id)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("switch_profile_${profile.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = profile.initials,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile.fullName, style = MaterialTheme.typography.titleSmall)
                        Text(profile.displayRelation, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                    }
                    RadioButton(selected = isSelected, onClick = null)
                }
            }

            HorizontalDivider(color = colors.cardBorder)

            Text("Reminder Delivery & Permissions", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (hasNotificationPermission) Icons.Filled.Check else Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = if (hasNotificationPermission) colors.takenText else colors.skippedText,
                    )
                    Text(
                        text = if (hasNotificationPermission) "Notifications allowed" else "Notifications permission needed",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (!hasNotificationPermission) {
                    TextButton(onClick = onRequestNotificationPermission) {
                        Text("Allow")
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canExactAlarm) {
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Enable Exact Alarms in Settings")
                }
            }

            HorizontalDivider(color = colors.cardBorder)

            Text("Clock Controls", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Use real device clock", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Turn off to test how doses shift from upcoming to due to missed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                }
                Switch(
                    checked = uiState.useRealClock,
                    onCheckedChange = onToggleRealClock,
                    modifier = Modifier.testTag("settings_real_clock_switch"),
                )
            }

            if (!uiState.useRealClock) {
                val simTime = TimeOfDay.fromMinutes(uiState.simulatedMinutes)
                Text(
                    text = "Simulated time: ${simTime.format12h()}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.accentTeal,
                )
                Slider(
                    value = (uiState.simulatedMinutes / 15).toFloat(),
                    onValueChange = { step -> onSetSimulatedMinutes(step.toInt() * 15) },
                    valueRange = 0f..95f,
                    steps = 94,
                    modifier = Modifier.testTag("settings_simulated_time_slider"),
                )
            }

            HorizontalDivider(color = colors.cardBorder)

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onLogout()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_logout_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = colors.missedText,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Log out")
            }
        }
    }
}
