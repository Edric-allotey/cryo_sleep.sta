package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ModProfile
import com.example.data.local.RepoFile
import com.example.ui.components.SectionHeader
import com.example.ui.components.SlateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SlateCanvas
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusSafeContainer
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForgeScreen(
    activeProfile: ModProfile?,
    profileCount: Int,
    repoFiles: List<RepoFile>,
    onUpdateProfile: ((ModProfile) -> ModProfile) -> Unit,
    onDeleteActiveProfile: () -> Unit,
    onAddProtected: (String) -> Unit,
    onRemoveProtected: (String) -> Unit,
    onAddWatch: (String) -> Unit,
    onRemoveWatch: (String) -> Unit,
    onExportZip: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val codeFiles = remember(repoFiles) { repoFiles.filterNot { it.isDoc } }
    var selectedFileIndex by remember { mutableIntStateOf(0) }
    var newWatchExe by remember { mutableStateOf("") }
    var newProtectedExe by remember { mutableStateOf("") }

    if (activeProfile == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Preparing Windhawk mod profile...", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val safeIndex = selectedFileIndex.coerceIn(0, (codeFiles.size - 1).coerceAtLeast(0))
    val selectedFile = codeFiles.getOrNull(safeIndex)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Windhawk Mod Forge",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Editing \"${activeProfile.name}\" · ${codeFiles.size} source files",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (profileCount > 1) {
                    IconButton(onClick = onDeleteActiveProfile) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete profile", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Export Banner
        item {
            SlateCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Full Windhawk Repo Bundle", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text("Mod .wh.cpp, daemon .py, sensor probe, installer & docs.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = onExportZip,
                        modifier = Modifier.height(48.dp).testTag("forge_export_zip_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ZIP")
                    }
                }
            }
        }

        // Auto-Bag Trigger & Freeze Thresholds
        item {
            SlateCard {
                SectionHeader("Detection & Freeze Thresholds", "Synced to Windhawk YAML settings & bag_config.json")
                Spacer(modifier = Modifier.height(12.dp))
                ForgeSlider("Bag Confidence Trigger", "${activeProfile.bagConfidenceThreshold}/100", activeProfile.bagConfidenceThreshold.toFloat(), 40f..95f) { v ->
                    onUpdateProfile { it.copy(bagConfidenceThreshold = v.roundToInt()) }
                }
                ForgeSlider("Hysteresis Grace Delay", "${activeProfile.graceDelaySec}s", activeProfile.graceDelaySec.toFloat(), 3f..60f) { v ->
                    onUpdateProfile { it.copy(graceDelaySec = v.roundToInt()) }
                }
                ForgeSlider("CPU Freeze Ceiling", "${activeProfile.cpuThresholdPct.roundToInt()}%", activeProfile.cpuThresholdPct, 3f..40f) { v ->
                    onUpdateProfile { it.copy(cpuThresholdPct = v) }
                }
                ForgeSlider("GPU Freeze Ceiling", "${activeProfile.gpuThresholdPct.roundToInt()}%", activeProfile.gpuThresholdPct, 2f..35f) { v ->
                    onUpdateProfile { it.copy(gpuThresholdPct = v) }
                }
                ForgeSlider("Hibernate Escalation", "${activeProfile.hibernateAfterMin} min", activeProfile.hibernateAfterMin.toFloat(), 10f..90f) { v ->
                    onUpdateProfile { it.copy(hibernateAfterMin = v.roundToInt()) }
                }
            }
        }

        // 6-Signal Sensor Fusion Weights
        item {
            SlateCard {
                SectionHeader("Sensor Fusion Weights", " Tune how strongly each Windows signal votes for bag enclosure")
                Spacer(modifier = Modifier.height(12.dp))
                ForgeSlider("Lid Closed (GUID_LIDSWITCH)", "+${activeProfile.weightLidClosed}", activeProfile.weightLidClosed.toFloat(), 0f..70f) { v ->
                    onUpdateProfile { it.copy(weightLidClosed = v.roundToInt()) }
                }
                ForgeSlider("Display Off / WTS Lock", "+${activeProfile.weightDisplayOffOrLocked}", activeProfile.weightDisplayOffOrLocked.toFloat(), 0f..40f) { v ->
                    onUpdateProfile { it.copy(weightDisplayOffOrLocked = v.roundToInt()) }
                }
                ForgeSlider("Ambient Light Dark (< ${activeProfile.ambientLuxDarkLimit.roundToInt()} lux)", "+${activeProfile.weightAmbientDark}", activeProfile.weightAmbientDark.toFloat(), 0f..40f) { v ->
                    onUpdateProfile { it.copy(weightAmbientDark = v.roundToInt()) }
                }
                ForgeSlider("On Battery (DC Power)", "+${activeProfile.weightOnBattery}", activeProfile.weightOnBattery.toFloat(), 0f..35f) { v ->
                    onUpdateProfile { it.copy(weightOnBattery = v.roundToInt()) }
                }
                ForgeSlider("Bag Tilt / Orientation", "+${activeProfile.weightBagTilt}", activeProfile.weightBagTilt.toFloat(), 0f..30f) { v ->
                    onUpdateProfile { it.copy(weightBagTilt = v.roundToInt()) }
                }
                ForgeSlider("Thermal Climb (+${activeProfile.thermalRiseDeltaC.roundToInt()}°C)", "+${activeProfile.weightThermalRise}", activeProfile.weightThermalRise.toFloat(), 0f..35f) { v ->
                    onUpdateProfile { it.copy(weightThermalRise = v.roundToInt()) }
                }
            }
        }

        // Safeguard Switches
        item {
            SlateCard {
                SectionHeader("Runtime Safeguards", "Applied inside cryobag_autodetect.wh.cpp & install_windhawk.ps1")
                Spacer(modifier = Modifier.height(8.dp))
                ForgeToggle("Auto-Resume on Lid Open / Unlock", "Restores exact suspended processes immediately", activeProfile.autoResumeOnWake) { c ->
                    onUpdateProfile { it.copy(autoResumeOnWake = c) }
                }
                ForgeToggle("Verify PID FILETIME on Resume", "Refuses to touch recycled Windows PIDs", activeProfile.verifyCreateTimeOnResume) { c ->
                    onUpdateProfile { it.copy(verifyCreateTimeOnResume = c) }
                }
                ForgeToggle("Disable Network in S0 Standby", "Prevents Modern Standby Wi-Fi heat spikes", activeProfile.disableNetworkStandby) { c ->
                    onUpdateProfile { it.copy(disableNetworkStandby = c) }
                }
                ForgeToggle("Cap CPU Turbo Boost on DC", "Keeps chassis temperatures flat during transit", activeProfile.capProcessorBoost) { c ->
                    onUpdateProfile { it.copy(capProcessorBoost = c) }
                }
            }
        }

        // Watchlist & Allowlist
        item {
            SlateCard {
                SectionHeader("Pinned Heavy Apps", "Frozen proactively in bag mode if active")
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeProfile.pinnedWatchProcesses.forEach { exe ->
                        ForgeRemovableChip(exe, MaterialTheme.colorScheme.primary) { onRemoveWatch(exe) }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newWatchExe,
                        onValueChange = { newWatchExe = it },
                        label = { Text("Add app (e.g. blender.exe)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onAddWatch(newWatchExe); newWatchExe = "" },
                        enabled = newWatchExe.isNotBlank(),
                        modifier = Modifier.height(52.dp)
                    ) { Icon(Icons.Rounded.Add, contentDescription = "Add watch process", modifier = Modifier.size(18.dp)) }
                }
            }
        }

        item {
            SlateCard {
                SectionHeader("Protected Allowlist", "Never frozen by Windhawk mod or daemon")
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeProfile.protectedProcesses.forEach { exe ->
                        ForgeRemovableChip(exe, StatusSafe) { onRemoveProtected(exe) }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newProtectedExe,
                        onValueChange = { newProtectedExe = it },
                        label = { Text("Protect app (e.g. Spotify.exe)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onAddProtected(newProtectedExe); newProtectedExe = "" },
                        enabled = newProtectedExe.isNotBlank(),
                        modifier = Modifier.height(52.dp)
                    ) { Icon(Icons.Rounded.Add, contentDescription = "Add protected process", modifier = Modifier.size(18.dp)) }
                }
            }
        }

        // Source Code Inspector
        item {
            SectionHeader("Generated Source Inspector", "Authentic Windhawk C++ mod, Python daemon & PowerShell tools")
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                codeFiles.forEachIndexed { idx, file ->
                    FilterChip(
                        selected = idx == safeIndex,
                        onClick = { selectedFileIndex = idx },
                        label = { Text(file.title, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CyanContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("forge_tab_${file.path.replace('.', '_')}")
                    )
                }
            }
        }

        if (selectedFile != null) {
            item {
                SlateCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedFile.path,
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(selectedFile.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row {
                            IconButton(onClick = {
                                copyToClipboard(context, selectedFile.title, selectedFile.content)
                                onShowMessage("Copied ${selectedFile.title}")
                            }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy ${selectedFile.title}") }
                            IconButton(onClick = {
                                sharePlainText(context, selectedFile.title, selectedFile.content)
                            }) { Icon(Icons.Rounded.Share, contentDescription = "Share ${selectedFile.title}") }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val lines = remember(selectedFile.content) { selectedFile.content.lines() }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = SlateCanvas,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            Column {
                                lines.forEachIndexed { idx, line ->
                                    Row {
                                        Text(
                                            text = "${idx + 1}".padStart(3, ' '),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, lineHeight = 16.sp),
                                            color = MaterialTheme.colorScheme.outline,
                                            modifier = Modifier.width(28.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, lineHeight = 16.sp),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusPill("${lines.size} lines · UTF-8", StatusSafe, StatusSafeContainer, showDot = false)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun ForgeSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline
            )
        )
    }
}

@Composable
private fun ForgeToggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun ForgeRemovableChip(label: String, accent: Color, onRemove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Row(modifier = Modifier.padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily), color = MaterialTheme.colorScheme.onSurface)
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove $label", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
        }
    }
}

internal fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

internal fun sharePlainText(context: Context, title: String, content: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, content)
    }
    context.startActivity(Intent.createChooser(intent, "Share $title"))
}
