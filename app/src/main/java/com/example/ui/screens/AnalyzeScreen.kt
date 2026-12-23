package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.data.local.CulpritItem
import com.example.data.local.DiagnosticInputType
import com.example.data.local.DiagnosticReport
import com.example.ui.AnalysisUiState
import com.example.ui.components.SectionHeader
import com.example.ui.components.SlateCard
import com.example.ui.components.StatusPill
import com.example.ui.components.riskColor
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateCanvas
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.StatusAlertContainer
import com.example.ui.theme.StatusCaution
import com.example.ui.theme.StatusCautionContainer
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeContainer
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyzeScreen(
    logDraft: String,
    sourceLabel: String,
    selectedInputType: DiagnosticInputType,
    analysisState: AnalysisUiState,
    reports: List<DiagnosticReport>,
    activeProfileName: String,
    onDraftChange: (String) -> Unit,
    onSourceLabelChange: (String) -> Unit,
    onSelectInputType: (DiagnosticInputType) -> Unit,
    onImportLogFile: () -> Unit,
    onRunAnalysis: () -> Unit,
    onApplyReport: (DiagnosticReport) -> Unit,
    onOpenReport: (DiagnosticReport) -> Unit,
    onDeleteReport: (Long) -> Unit,
    onClearResult: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Delicate AI Forensics",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Feed Windows sensor probes or powercfg reports to calibrate Windhawk auto-bag triggers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            SlateCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Capture Windows Sensor & Power Logs", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(modifier = Modifier.height(8.dp))
                CommandCopyRow(".\\sensor_probe.ps1") {
                    copyToClipboard(context, "Sensor probe", ".\\sensor_probe.ps1")
                    onShowMessage("Copied sensor probe command")
                }
                Spacer(modifier = Modifier.height(6.dp))
                CommandCopyRow("python bag_daemon.py --scan --json") {
                    copyToClipboard(context, "Process scan", "python bag_daemon.py --scan --json")
                    onShowMessage("Copied scan command")
                }
            }
        }

        item {
            SlateCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Input Log or Sensor Probe", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    OutlinedButton(
                        onClick = onImportLogFile,
                        modifier = Modifier.height(48.dp).testTag("import_log_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import File")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DiagnosticInputType.entries.forEach { type ->
                        FilterChip(
                            selected = type == selectedInputType,
                            onClick = { onSelectInputType(type) },
                            label = { Text(type.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CyanContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = sourceLabel,
                    onValueChange = onSourceLabelChange,
                    label = { Text("Report label (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = logDraft,
                    onValueChange = onDraftChange,
                    label = { Text("Paste sensor_probe.json, sleepstudy, batteryreport, or scan JSON") },
                    minLines = 5,
                    maxLines = 9,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier.fillMaxWidth().testTag("log_draft_input")
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRunAnalysis,
                        enabled = analysisState !is AnalysisUiState.Streaming,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("run_ai_analysis_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (analysisState is AnalysisUiState.Streaming) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Analyzing...")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Run Delicate Analysis")
                        }
                    }
                    if (logDraft.isNotEmpty()) {
                        OutlinedButton(onClick = { onDraftChange("") }, modifier = Modifier.height(48.dp)) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        when (analysisState) {
            is AnalysisUiState.Streaming -> item {
                SlateCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                    Text("Streaming Forensic Findings...", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        if (analysisState.receivedChars > 0) "Received ${analysisState.receivedChars} chars of structured diagnostics."
                        else "Inspecting sensors, wake blockers, and suspend safety...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            is AnalysisUiState.Error -> item {
                SlateCard(containerColor = StatusAlertContainer.copy(alpha = 0.5f), borderColor = StatusAlert.copy(alpha = 0.6f)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusAlert, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(analysisState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            is AnalysisUiState.Success -> item {
                val report = analysisState.report
                val riskTint = riskColor(report.thermalRiskScore)
                SlateCard(borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(report.sourceLabel, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                            Text("${report.inputType.label} · Est. ${report.estimatedWattSavings} saved", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        StatusPill("RISK ${report.thermalRiskScore}/100", riskTint, riskTint.copy(alpha = 0.14f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(report.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)

                    if (report.culprits.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("PROCESS & THERMAL CULPRITS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            report.culprits.forEach { CulpritRow(it) }
                        }
                    }

                    if (report.wakeBlockers.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text("MODERN STANDBY WAKE BLOCKERS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            report.wakeBlockers.forEach { blocker ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = SlateCanvas,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusCaution, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(blocker.component, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(blocker.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("Fix: ${blocker.mitigation}", style = MaterialTheme.typography.labelMedium, color = StatusSafe)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = CyanContainer.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("RECOMMENDED WINDHAWK SETTINGS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                "Bag Trigger ${report.recommendedConfidenceThreshold}/100  ·  CPU ≥ ${report.recommendedCpuThreshold.roundToInt()}%  ·  GPU ≥ ${report.recommendedGpuThreshold.roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (report.recommendedFreezeList.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    report.recommendedFreezeList.forEach { exe ->
                                        StatusPill("PIN $exe", MaterialTheme.colorScheme.primary, SlateCanvas, showDot = false)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { onApplyReport(report) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("apply_ai_rules_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Apply to $activeProfileName")
                        }
                        TextButton(onClick = onClearResult, modifier = Modifier.height(48.dp)) { Text("Dismiss") }
                    }
                }
            }

            AnalysisUiState.Idle -> Unit
        }

        if (reports.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Saved Forensic History",
                    subtitle = "${reports.size} stored report(s)",
                    trailing = { Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp)) }
                )
            }
            items(reports, key = { it.id }) { item ->
                val accent = riskColor(item.thermalRiskScore)
                SlateCard(onClick = { onOpenReport(item) }) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("${item.thermalRiskScore}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold), color = accent)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.sourceLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                            Text("${item.inputType.label} · Trigger ${item.recommendedConfidenceThreshold} · ${item.estimatedWattSavings}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onDeleteReport(item.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete report", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun CulpritRow(culprit: CulpritItem) {
    val (badgeColor, badgeBg, badgeLabel) = when (culprit.safetyRating) {
        "SAFE_TO_FREEZE" -> Triple(StatusSafe, StatusSafeContainer, "SAFE FREEZE")
        "DO_NOT_FREEZE" -> Triple(StatusAlert, StatusAlertContainer, "KEEP ALIVE")
        else -> Triple(StatusCaution, StatusCautionContainer, "CAUTION")
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = SlateCanvas,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(culprit.processName, style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily), color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                StatusPill(badgeLabel, badgeColor, badgeBg, showDot = false)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("${culprit.heatImpact} HEAT · ${culprit.detail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CommandCopyRow(command: String, onCopy: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SlateCanvas,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = command,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy command", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}
