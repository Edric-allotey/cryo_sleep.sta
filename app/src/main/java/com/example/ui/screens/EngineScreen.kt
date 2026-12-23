package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DocReview
import com.example.data.local.DocReviewStatus
import com.example.data.local.ModProfile
import com.example.data.local.SensorSignals
import com.example.data.local.computeBagConfidence
import com.example.ui.components.BagConfidenceGauge
import com.example.ui.components.MetricReadout
import com.example.ui.components.SectionHeader
import com.example.ui.components.SlateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateCanvas
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCautionContainer
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeContainer
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngineScreen(
    profiles: List<ModProfile>,
    activeProfile: ModProfile?,
    docReviews: Map<String, DocReview>,
    totalDocCount: Int,
    repoFileCount: Int,
    testSignals: SensorSignals,
    onUpdateSignals: ((SensorSignals) -> SensorSignals) -> Unit,
    onSelectProfile: (Long) -> Unit,
    onCreateProfile: (String, String) -> Unit,
    onNavigateForge: () -> Unit,
    onNavigateDocs: () -> Unit,
    onNavigateAnalyze: () -> Unit,
    onExportZip: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    val approvedCount = remember(docReviews) {
        docReviews.values.count { it.status == DocReviewStatus.APPROVED }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_cockpit_hero_1798035802310),
                    contentDescription = stringResource(R.string.cd_hero_laptop),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to SlateCanvas.copy(alpha = 0.96f),
                                0.58f to SlateCanvas.copy(alpha = 0.80f),
                                1.0f to SlateCanvas.copy(alpha = 0.25f)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    StatusPill(
                        label = "WINDHAWK MOD · .WH.CPP",
                        color = MaterialTheme.colorScheme.primary,
                        containerColor = CyanContainer
                    )
                    Column {
                        Text(
                            text = "CryoBag Engine",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Auto-detects bag enclosure via Windows hardware signals, freezes heat culprits, and resumes seamlessly.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth(0.78f)
                        )
                    }
                }
            }
        }

        // Interactive Signal Fusion Rule Tester
        if (activeProfile != null) {
            item {
                val result = remember(activeProfile, testSignals) {
                    computeBagConfidence(activeProfile, testSignals)
                }
                val (badgeColor, badgeBg) = when {
                    result.triggersBagMode -> MaterialTheme.colorScheme.primary to CyanContainer
                    result.score >= (activeProfile.bagConfidenceThreshold - 15).coerceAtLeast(15) -> StatusCaution to StatusCautionContainer
                    else -> StatusSafe to StatusSafeContainer
                }

                SlateCard(
                    borderColor = if (result.triggersBagMode) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Detect Rule Tester",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Toggle Windows signals to test your ${activeProfile.name} scoring math",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BagConfidenceGauge(
                            score = result.score,
                            threshold = activeProfile.bagConfidenceThreshold,
                            triggersBagMode = result.triggersBagMode
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            StatusPill(
                                label = result.stateLabel,
                                color = badgeColor,
                                containerColor = badgeBg
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Grace window: ${activeProfile.graceDelaySec}s before NtSuspendProcess",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            if (result.contributions.isEmpty()) {
                                Text(
                                    text = "No signals active (0 pts).",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.outline
                                )
                            } else {
                                Text(
                                    text = result.contributions.joinToString(" · ") { "${it.first} +${it.second}" },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SignalChip(
                            label = "Lid Closed (+${activeProfile.weightLidClosed})",
                            icon = Icons.Rounded.Laptop,
                            selected = testSignals.lidClosed,
                            onClick = { onUpdateSignals { it.copy(lidClosed = !it.lidClosed) } },
                            testTag = "signal_lid"
                        )
                        SignalChip(
                            label = "Display Off (+${activeProfile.weightDisplayOffOrLocked})",
                            icon = Icons.Rounded.Lock,
                            selected = testSignals.displayOffOrLocked,
                            onClick = { onUpdateSignals { it.copy(displayOffOrLocked = !it.displayOffOrLocked) } },
                            testTag = "signal_display"
                        )
                        SignalChip(
                            label = "ALS Dark (+${activeProfile.weightAmbientDark})",
                            icon = Icons.Rounded.DarkMode,
                            selected = testSignals.ambientDark,
                            onClick = { onUpdateSignals { it.copy(ambientDark = !it.ambientDark) } },
                            testTag = "signal_dark"
                        )
                        SignalChip(
                            label = "Battery DC (+${activeProfile.weightOnBattery})",
                            icon = Icons.Rounded.BatteryChargingFull,
                            selected = testSignals.onBattery,
                            onClick = { onUpdateSignals { it.copy(onBattery = !it.onBattery) } },
                            testTag = "signal_battery"
                        )
                        SignalChip(
                            label = "Bag Tilt (+${activeProfile.weightBagTilt})",
                            icon = Icons.Rounded.ScreenRotation,
                            selected = testSignals.bagTilt,
                            onClick = { onUpdateSignals { it.copy(bagTilt = !it.bagTilt) } },
                            testTag = "signal_tilt"
                        )
                        SignalChip(
                            label = "Thermal +${activeProfile.thermalRiseDeltaC.roundToInt()}°C (+${activeProfile.weightThermalRise})",
                            icon = Icons.Rounded.Thermostat,
                            selected = testSignals.thermalRise,
                            onClick = { onUpdateSignals { it.copy(thermalRise = !it.thermalRise) } },
                            testTag = "signal_thermal"
                        )
                    }
                }
            }
        }

        // Primary Actions: Review Docs + Export ZIP
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onNavigateDocs,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("engine_review_docs_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Review Docs ($approvedCount/$totalDocCount)")
                }
                OutlinedButton(
                    onClick = onExportZip,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("engine_export_zip_button"),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export ($repoFileCount)")
                }
            }
        }

        // Quick Stats
        if (activeProfile != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricReadout(
                        label = "Docs OK",
                        value = "$approvedCount/$totalDocCount",
                        accent = if (approvedCount == totalDocCount && totalDocCount > 0) StatusSafe else StatusCaution,
                        modifier = Modifier.weight(1f)
                    )
                    MetricReadout(
                        label = "CPU Cut",
                        value = "${activeProfile.cpuThresholdPct.roundToInt()}%",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricReadout(
                        label = "Hibernate",
                        value = "${activeProfile.hibernateAfterMin}m",
                        accent = StatusSafe,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Jump cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EngineJumpCard(
                    title = "Mod Forge",
                    subtitle = "C++ mod & weights",
                    icon = Icons.Rounded.Tune,
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onNavigateForge,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("jump_forge")
                )
                EngineJumpCard(
                    title = "AI Forensics",
                    subtitle = "Sensor & power logs",
                    icon = Icons.Rounded.Analytics,
                    accent = StatusSafe,
                    onClick = onNavigateAnalyze,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("jump_analyze")
                )
            }
        }

        // Profile Switcher
        item {
            SectionHeader(
                title = "Windhawk Mod Profiles",
                subtitle = "Every file and doc regenerates live from the active preset",
                trailing = {
                    OutlinedButton(
                        onClick = { showCreateDialog = true },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("new_profile_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New")
                    }
                }
            )
        }

        items(profiles, key = { it.id }) { profile ->
            val selected = activeProfile?.id == profile.id
            SlateCard(
                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surface,
                borderColor = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outlineVariant,
                onClick = { onSelectProfile(profile.id) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Trigger ${profile.bagConfidenceThreshold}/100 · Grace ${profile.graceDelaySec}s · CPU ${profile.cpuThresholdPct.roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Windhawk Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Profile name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description (optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateProfile(name, desc)
                        showCreateDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SignalChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        leadingIcon = {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = CyanContainer,
            selectedLabelColor = MaterialTheme.colorScheme.primary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun EngineJumpCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(82.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
