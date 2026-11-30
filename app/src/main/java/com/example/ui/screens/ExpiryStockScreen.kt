package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.AlertKind
import com.example.domain.DoseScheduleEngine
import com.example.domain.MedicineItem
import com.example.domain.StockState
import com.example.ui.DoseKeeperUiState
import com.example.ui.components.AlertBannerCard
import com.example.ui.components.CalloutCard
import com.example.ui.components.DoseKeeperCard
import com.example.ui.components.PageHeader
import com.example.ui.components.StatMetricCard
import com.example.ui.components.StockStatusPill
import com.example.ui.theme.DoseKeeperTheme

private enum class StockFilterOption(val label: String, val matchState: StockState?) {
    ALL("All", null),
    AVAILABLE("Available", StockState.AVAILABLE),
    LOW("Low Stock", StockState.LOW),
    OUT("Out of Stock", StockState.OUT),
}

@Composable
fun ExpiryStockScreen(
    uiState: DoseKeeperUiState,
    onUpdateStock: (String, Int) -> Unit,
    onEditMedicine: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(StockFilterOption.ALL) }
    var editingStockMed by remember { mutableStateOf<MedicineItem?>(null) }
    var quantityDraft by remember { mutableStateOf("") }

    val colors = DoseKeeperTheme.colors
    val profileMap = remember(uiState.profiles) { uiState.profiles.associateBy { it.id } }

    val lowCount = uiState.medicines.count { DoseScheduleEngine.computeStockState(it) == StockState.LOW }
    val outCount = uiState.medicines.count { DoseScheduleEngine.computeStockState(it) == StockState.OUT }
    val availableCount = uiState.medicines.size - outCount

    val expiryAlerts = remember(uiState.alerts) {
        uiState.alerts.filter { it.kind == AlertKind.EXPIRY }.sortedBy { it.daysMetric }
    }
    val expiredCount = expiryAlerts.count { it.isUrgent }
    val soonCount = expiryAlerts.count { !it.isUrgent }

    val filteredMedicines = remember(uiState.medicines, selectedFilter) {
        val want = selectedFilter.matchState
        if (want == null) uiState.medicines
        else uiState.medicines.filter { DoseScheduleEngine.computeStockState(it) == want }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            PageHeader(
                dateText = uiState.today.formatFullHeader(),
                title = "Expiry & Stock",
                subtitle = "A safer medicine cabinet starts with a little forward planning.",
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatMetricCard(
                    label = "Available",
                    count = availableCount,
                    icon = Icons.Filled.Inventory2,
                    iconTint = colors.takenFill,
                    modifier = Modifier.weight(1f),
                )
                StatMetricCard(
                    label = "Low stock",
                    count = lowCount,
                    icon = Icons.Filled.Warning,
                    iconTint = colors.skippedFill,
                    modifier = Modifier.weight(1f),
                )
                StatMetricCard(
                    label = "Out of stock",
                    count = outCount,
                    icon = Icons.Filled.Block,
                    iconTint = colors.missedFill,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Expiry Alerts",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = "$expiredCount expired · $soonCount soon",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                    textAlign = TextAlign.End,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }

        if (expiryAlerts.isEmpty()) {
            item {
                CalloutCard(
                    title = "All medicines within safe expiry",
                    body = "Nothing is expired or expiring in the next 30 days.",
                    isGreenTint = true,
                )
            }
        } else {
            items(expiryAlerts, key = { "exp_${it.medicine.id}" }) { alert ->
                AlertBannerCard(
                    title = alert.title,
                    detail = alert.detail,
                    actionLabel = "Review medicine",
                    isUrgent = alert.isUrgent,
                    onClick = { onEditMedicine(alert.medicine.id) },
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Stock Monitoring", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Updated at ${uiState.nowTime.format12h()} · All family members",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StockFilterOption.entries.forEach { option ->
                    FilterChip(
                        selected = selectedFilter == option,
                        onClick = { selectedFilter = option },
                        label = { Text(option.label) },
                        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.surface,
                            labelColor = colors.mutedText,
                        ),
                        border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedFilter == option,
                            borderColor = colors.cardBorder,
                            selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                        ),
                        modifier = Modifier.testTag("stock_filter_${option.name.lowercase()}"),
                    )
                }
            }
        }

        items(filteredMedicines, key = { "stock_${it.id}" }) { med ->
            val stockState = DoseScheduleEngine.computeStockState(med)
            val stockColor = when (stockState) {
                StockState.AVAILABLE -> colors.takenFill
                StockState.LOW -> colors.skippedFill
                StockState.OUT -> colors.missedFill
            }
            val pct = ((med.stock.toFloat() / maxOf(1, med.total)) * 100f).toInt().coerceIn(0, 100)
            val ownerName = profileMap[med.profileId]?.shortName ?: "Unknown"

            DoseKeeperCard(modifier = Modifier.testTag("stock_card_${med.id}")) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(med.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${med.dose} · ${med.form.label} · $ownerName",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedText,
                        )
                    }
                    StockStatusPill(state = stockState)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${med.stock} / ${med.total}${med.unitSuffix}",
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

                OutlinedButton(
                    onClick = {
                        editingStockMed = med
                        quantityDraft = med.stock.toString()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("update_stock_button_${med.id}"),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Update Quantity")
                }
            }
        }

        item {
            Text(
                text = "Low stock means fewer than 7 doses (or 3 days of supply) remain. Expired medicines are automatically paused and should not be taken, even if tablets remain.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedText,
            )
        }
    }

    editingStockMed?.let { med ->
        AlertDialog(
            onDismissRequest = { editingStockMed = null },
            title = { Text("Update ${med.name} stock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter remaining quantity${if (med.unitSuffix.isNotEmpty()) " (ml)" else ""}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                    OutlinedTextField(
                        value = quantityDraft,
                        onValueChange = { raw -> quantityDraft = raw.filter { it.isDigit() } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        leadingIcon = {
                            IconButton(
                                onClick = {
                                    val next = maxOf(0, (quantityDraft.toIntOrNull() ?: 0) - 1)
                                    quantityDraft = next.toString()
                                },
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                            }
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val next = (quantityDraft.toIntOrNull() ?: 0) + 1
                                    quantityDraft = next.toString()
                                },
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("stock_dialog_input"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val qty = quantityDraft.toIntOrNull() ?: med.stock
                        onUpdateStock(med.id, qty)
                        editingStockMed = null
                    },
                    modifier = Modifier.testTag("stock_dialog_save"),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingStockMed = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}
