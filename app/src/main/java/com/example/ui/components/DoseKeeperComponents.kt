package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DoseSlot
import com.example.domain.DoseStatus
import com.example.domain.ExpiryState
import com.example.domain.FamilyProfile
import com.example.domain.LocalDay
import com.example.domain.StockState
import com.example.domain.TimeOfDay
import com.example.domain.WeeklyDaySummary
import com.example.ui.theme.DoseKeeperTheme
import java.util.Locale

@Composable
fun DoseKeeperCard(
    modifier: Modifier = Modifier,
    borderColor: Color = DoseKeeperTheme.colors.cardBorder,
    borderWidth: Dp = 1.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun DoseKeeperTopBar(
    activeProfile: FamilyProfile?,
    unreadCount: Int,
    onNotificationsClick: () -> Unit,
    onProfileSwitchClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.dosekeeper_logo),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(8.dp)),
            )
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Start,
                )
                if (activeProfile != null) {
                    Text(
                        text = "Viewing: ${activeProfile.shortName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DoseKeeperTheme.colors.mutedText,
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onNotificationsClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("top_notifications_button"),
            ) {
                BadgedBox(
                    badge = {
                        if (unreadCount > 0) {
                            Badge(
                                containerColor = DoseKeeperTheme.colors.accentTeal,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ) {
                                Text(unreadCount.toString())
                            }
                        }
                    },
                ) {
                    Icon(
                        imageVector = if (unreadCount > 0) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                        contentDescription = stringResource(R.string.notifications_title),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(onClick = onProfileSwitchClick)
                    .testTag("top_profile_avatar_button"),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
            ) {
                Box(
                    modifier = Modifier.size(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = activeProfile?.initials ?: "DK",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

@Composable
fun PageHeader(
    dateText: String,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
    ) {
        Text(
            text = dateText.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = DoseKeeperTheme.colors.mutedText,
            textAlign = TextAlign.Start,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Start,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = DoseKeeperTheme.colors.mutedText,
                textAlign = TextAlign.Start,
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = backgroundColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(contentColor),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun DoseStatusPill(status: DoseStatus, modifier: Modifier = Modifier) {
    val colors = DoseKeeperTheme.colors
    val (bg, fg) = when (status) {
        DoseStatus.TAKEN -> colors.takenBg to colors.takenText
        DoseStatus.SKIPPED -> colors.skippedBg to colors.skippedText
        DoseStatus.MISSED -> colors.missedBg to colors.missedText
        DoseStatus.DUE -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
        DoseStatus.UPCOMING -> colors.upcomingBg to colors.upcomingText
    }
    StatusPill(label = status.label, backgroundColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun StockStatusPill(state: StockState, modifier: Modifier = Modifier) {
    val colors = DoseKeeperTheme.colors
    val (bg, fg) = when (state) {
        StockState.AVAILABLE -> colors.takenBg to colors.takenText
        StockState.LOW -> colors.skippedBg to colors.skippedText
        StockState.OUT -> colors.missedBg to colors.missedText
    }
    StatusPill(label = state.label, backgroundColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun ExpiryStatusPill(state: ExpiryState, modifier: Modifier = Modifier) {
    val colors = DoseKeeperTheme.colors
    val (bg, fg) = when (state) {
        ExpiryState.OK -> colors.takenBg to colors.takenText
        ExpiryState.SOON -> colors.skippedBg to colors.skippedText
        ExpiryState.EXPIRED -> colors.missedBg to colors.missedText
    }
    StatusPill(label = state.label, backgroundColor = bg, contentColor = fg, modifier = modifier)
}

@Composable
fun StatMetricCard(
    label: String,
    count: Int,
    icon: ImageVector,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val colors = DoseKeeperTheme.colors
    DoseKeeperCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (iconTint == colors.accentCoral || iconTint == colors.missedFill) colors.missedBg else colors.sageSupportBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = String.format(Locale.US, "%02d", count),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DoseKeeperTheme.colors.mutedText,
            textAlign = TextAlign.Start,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun DoseActionCard(
    slot: DoseSlot,
    today: LocalDay,
    onMarkTaken: () -> Unit,
    onSkip: () -> Unit,
    onUndo: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = DoseKeeperTheme.colors
    val isMissed = slot.status == DoseStatus.MISSED
    val formattedTime = TimeOfDay.fromHhMm(slot.scheduledTime).format12h()

    DoseKeeperCard(
        modifier = modifier.testTag("dose_card_${slot.medicine.id}_${slot.scheduledTime}"),
        borderColor = if (isMissed) colors.missedText else colors.cardBorder,
        borderWidth = if (isMissed) 1.5.dp else 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            DoseStatusPill(status = slot.status)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.sageSupportBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Medication,
                    contentDescription = null,
                    tint = colors.sageSupportText,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = slot.medicine.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Start,
                )
                Text(
                    text = "${slot.medicine.dose} · ${slot.medicine.form.label.lowercase(Locale.US)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    textAlign = TextAlign.Start,
                )
                Text(
                    text = "${slot.profile.shortName} · ${slot.profile.displayRelation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    textAlign = TextAlign.Start,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (slot.date != today) {
            if (slot.status == DoseStatus.TAKEN) {
                Text(
                    text = "✓ Recorded",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.takenText,
                    textAlign = TextAlign.Start,
                )
            }
        } else if (slot.status == DoseStatus.TAKEN || slot.status == DoseStatus.SKIPPED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (slot.status == DoseStatus.TAKEN) "✓ Recorded today" else "Skipped today",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (slot.status == DoseStatus.TAKEN) colors.takenText else colors.skippedText,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = onUndo,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("undo_dose_${slot.medicine.id}_${slot.scheduledTime}"),
                    ) {
                        Text(stringResource(R.string.undo_dose), color = colors.mutedText)
                    }
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_dose_${slot.medicine.id}_${slot.scheduledTime}"),
                    ) {
                        Text("Edit", color = colors.accentTeal)
                    }
                }
            }
        } else {
            Button(
                onClick = onMarkTaken,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("mark_taken_${slot.medicine.id}_${slot.scheduledTime}"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.mark_taken))
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    onClick = onSkip,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("skip_dose_${slot.medicine.id}_${slot.scheduledTime}"),
                ) {
                    Text(stringResource(R.string.skip_dose), color = colors.mutedText)
                }
                TextButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_reminder_${slot.medicine.id}_${slot.scheduledTime}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = colors.accentTeal,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit Reminder", color = colors.accentTeal)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayTimelineCard(
    slots: List<DoseSlot>,
    nowTime: TimeOfDay,
    modifier: Modifier = Modifier,
) {
    val colors = DoseKeeperTheme.colors
    val upcomingBorderColor = colors.accentTeal
    val surfaceColor = MaterialTheme.colorScheme.surface
    val darkCursorColor = MaterialTheme.colorScheme.onSurface

    DoseKeeperCard(modifier = modifier) {
        Text(
            text = "Your day at a glance",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (slots.isEmpty()) {
            Text(
                text = "No doses scheduled today.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedText,
            )
        } else {
            val startMin = 300f // 5:00 AM
            val endMin = 1440f // 12:00 AM

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                val trackY = size.height * 0.5f
                val padX = 14.dp.toPx()
                val usableWidth = (size.width - padX * 2f).coerceAtLeast(1f)

                fun xForMinutes(min: Int): Float {
                    val frac = ((min - startMin) / (endMin - startMin)).coerceIn(0f, 1f)
                    return padX + frac * usableWidth
                }

                // Full day track line (visible Muted Olive Gray tint against Soft Alabaster card)
                drawLine(
                    color = colors.mutedText.copy(alpha = 0.42f),
                    start = Offset(padX, trackY),
                    end = Offset(padX + usableWidth, trackY),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Subtle hour ticks for 6 AM, 9 AM, 12 PM, 3 PM, 6 PM, 9 PM
                listOf(360, 540, 720, 900, 1080, 1260).forEach { tickMin ->
                    val tx = xForMinutes(tickMin)
                    drawLine(
                        color = colors.mutedText.copy(alpha = 0.38f),
                        start = Offset(tx, trackY - 6.dp.toPx()),
                        end = Offset(tx, trackY + 6.dp.toPx()),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Elapsed portion of today in Deep Sage Green
                val nowX = xForMinutes(nowTime.toMinutes())
                if (nowX > padX) {
                    drawLine(
                        color = colors.takenFill.copy(alpha = 0.85f),
                        start = Offset(padX, trackY),
                        end = Offset(nowX, trackY),
                        strokeWidth = 5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Current time vertical line (high-contrast Deep Forest Charcoal + cap dot)
                drawLine(
                    color = darkCursorColor,
                    start = Offset(nowX, 5.dp.toPx()),
                    end = Offset(nowX, size.height - 5.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                drawCircle(
                    color = darkCursorColor,
                    radius = 3.5.dp.toPx(),
                    center = Offset(nowX, 5.dp.toPx()),
                )

                // Dose dots
                for (slot in slots) {
                    val mins = TimeOfDay.fromHhMm(slot.scheduledTime).toMinutes()
                    val cx = xForMinutes(mins)
                    val dotRadius = 9.dp.toPx()
                    val dotColor = when (slot.status) {
                        DoseStatus.TAKEN -> colors.takenFill
                        DoseStatus.SKIPPED -> colors.skippedFill
                        DoseStatus.MISSED -> colors.missedFill
                        DoseStatus.DUE -> darkCursorColor
                        DoseStatus.UPCOMING -> surfaceColor
                    }
                    // Outer white ring
                    drawCircle(
                        color = surfaceColor,
                        radius = dotRadius + 2.dp.toPx(),
                        center = Offset(cx, trackY),
                    )
                    drawCircle(
                        color = dotColor,
                        radius = dotRadius,
                        center = Offset(cx, trackY),
                    )
                    if (slot.status == DoseStatus.UPCOMING) {
                        drawCircle(
                            color = upcomingBorderColor,
                            radius = dotRadius,
                            center = Offset(cx, trackY),
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf("6 AM", "9 AM", "12 PM", "3 PM", "6 PM", "9 PM").forEach { hourLabel ->
                    Text(
                        text = hourLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LegendDot("Taken", colors.takenFill)
                LegendDot("Skipped", colors.skippedFill)
                LegendDot("Missed", colors.missedFill)
                LegendDot("Upcoming", surfaceColor, border = upcomingBorderColor)
            }
        }
    }
}

@Composable
private fun LegendDot(
    label: String,
    fillColor: Color,
    border: Color? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(fillColor)
                .then(
                    if (border != null) Modifier.border(2.dp, border, CircleShape)
                    else Modifier
                ),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DoseKeeperTheme.colors.mutedText,
        )
    }
}

@Composable
fun AlertBannerCard(
    title: String,
    detail: String,
    actionLabel: String?,
    isUrgent: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = DoseKeeperTheme.colors
    val bg = if (isUrgent) colors.missedBg else colors.skippedBg
    val fg = if (isUrgent) colors.missedText else colors.skippedText
    val border = if (isUrgent) colors.missedBorder else colors.skippedBorder

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = fg,
                textAlign = TextAlign.Start,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
                textAlign = TextAlign.Start,
            )
            if (!actionLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun WeeklyAdherenceCard(
    profileName: String,
    summaries: List<WeeklyDaySummary>,
    modifier: Modifier = Modifier,
) {
    val colors = DoseKeeperTheme.colors
    val firstDay = summaries.firstOrNull()?.day
    val lastDay = summaries.lastOrNull()?.day

    DoseKeeperCard(modifier = modifier) {
        Text(
            text = "Weekly adherence",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Start,
        )
        if (firstDay != null && lastDay != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${firstDay.formatMonthDay()} – ${lastDay.formatMonthDay()} · $profileName",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
                textAlign = TextAlign.Start,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot("Taken", colors.takenFill)
            LegendDot("Missed", colors.missedFill)
            LegendDot("Skipped", colors.skippedFill)
        }
        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            for (daySum in summaries) {
                val tot = maxOf(1, daySum.total).toFloat()
                val takenFrac = (daySum.taken / tot).coerceIn(0f, 1f)
                val skippedFrac = (daySum.skipped / tot).coerceIn(0f, 1f)
                val missedFrac = (daySum.missed / tot).coerceIn(0f, 1f)

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(106.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.trackBg),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            if (missedFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((106f * missedFrac).dp)
                                        .background(colors.missedFill),
                                )
                            }
                            if (skippedFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((106f * skippedFrac).dp)
                                        .background(colors.skippedFill),
                                )
                            }
                            if (takenFrac > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((106f * takenFrac).dp)
                                        .background(colors.takenFill),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = daySum.dayShort.take(1),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (daySum.isToday) FontWeight.Bold else FontWeight.Normal,
                        color = if (daySum.isToday) MaterialTheme.colorScheme.primary else colors.mutedText,
                    )
                }
            }
        }
    }
}

@Composable
fun DarkBalanceCard(
    summaries: List<WeeklyDaySummary>,
    upcomingTodayCount: Int,
    modifier: Modifier = Modifier,
) {
    val colors = DoseKeeperTheme.colors
    val taken = summaries.sumOf { it.taken }
    val skipped = summaries.sumOf { it.skipped }
    val missed = summaries.sumOf { it.missed }
    val logged = taken + skipped + missed
    val pct = if (logged > 0) (taken * 100) / logged else 0

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.darkSummaryBg,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Your week, in balance",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                textAlign = TextAlign.Start,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                BalanceMetric(value = "$pct%", label = "Adherence")
                BalanceMetric(value = taken.toString(), label = "Doses taken")
                BalanceMetric(value = String.format(Locale.US, "%02d", missed), label = "Doses missed")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (daySum in summaries) {
                    val denom = maxOf(1, daySum.taken + daySum.skipped + daySum.missed)
                    val barFrac = ((daySum.taken.toFloat() / denom) * 1f).coerceIn(0.08f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(barFrac)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.darkSummaryAccent.copy(alpha = 0.88f)),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "$taken of $logged logged doses taken. $upcomingTodayCount more due today.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.darkSummaryMuted,
                textAlign = TextAlign.Start,
            )
        }
    }
}

@Composable
private fun BalanceMetric(value: String, label: String) {
    val colors = DoseKeeperTheme.colors
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.darkSummaryAccent,
            textAlign = TextAlign.Start,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.darkSummaryMuted,
            textAlign = TextAlign.Start,
        )
    }
}

@Composable
fun CalloutCard(
    title: String,
    body: String,
    isGreenTint: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = DoseKeeperTheme.colors
    val bg = if (isGreenTint) colors.takenBg else colors.sageSupportBg
    val titleColor = if (isGreenTint) colors.takenText else colors.sageSupportText

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = bg,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = titleColor,
                modifier = Modifier.size(20.dp),
            )
            Column(horizontalAlignment = Alignment.Start) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = titleColor,
                    textAlign = TextAlign.Start,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }
}
