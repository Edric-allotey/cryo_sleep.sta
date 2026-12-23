package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mod_profiles")
data class ModProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String,
    val modVersion: String,
    val bagConfidenceThreshold: Int,
    val graceDelaySec: Int,
    val cpuThresholdPct: Float,
    val gpuThresholdPct: Float,
    val ambientLuxDarkLimit: Float,
    val thermalRiseDeltaC: Float,
    val sampleWindowSec: Int,
    val hibernateAfterMin: Int,
    val disableNetworkStandby: Boolean,
    val capProcessorBoost: Boolean,
    val verifyCreateTimeOnResume: Boolean,
    val autoResumeOnWake: Boolean,
    val weightLidClosed: Int,
    val weightDisplayOffOrLocked: Int,
    val weightAmbientDark: Int,
    val weightOnBattery: Int,
    val weightBagTilt: Int,
    val weightThermalRise: Int,
    val protectedProcessesCsv: String,
    val pinnedWatchProcessesCsv: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "doc_reviews")
data class DocReviewEntity(
    @PrimaryKey val docKey: String,
    val status: String, // PENDING, APPROVED, NEEDS_CHANGES
    val note: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "diagnostic_reports")
data class DiagnosticReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sourceLabel: String,
    val inputType: String,
    val thermalRiskScore: Int,
    val estimatedWattSavings: String,
    val summary: String,
    val culpritsJson: String,
    val wakeBlockersJson: String,
    val recommendedCpuThreshold: Float,
    val recommendedGpuThreshold: Float,
    val recommendedConfidenceThreshold: Int,
    val recommendedFreezeListCsv: String,
    val recommendedProtectListCsv: String,
    val recommendedDisableNetStandby: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

enum class DiagnosticInputType(val label: String, val key: String) {
    SENSOR_PROBE("Sensor Probe", "SENSOR_PROBE"),
    PROCESS_SCAN("Process Scan", "PROCESS_SCAN"),
    SLEEP_STUDY("Sleep Study", "SLEEP_STUDY"),
    BATTERY_REPORT("Battery Report", "BATTERY_REPORT"),
    ENERGY_REPORT("Energy Report", "ENERGY_REPORT");

    companion object {
        fun fromKey(key: String): DiagnosticInputType =
            entries.firstOrNull { it.key == key } ?: PROCESS_SCAN
    }
}

enum class DocReviewStatus(val key: String, val label: String) {
    PENDING("PENDING", "Pending Review"),
    APPROVED("APPROVED", "Doc OK"),
    NEEDS_CHANGES("NEEDS_CHANGES", "Needs Changes");

    companion object {
        fun fromKey(key: String): DocReviewStatus =
            entries.firstOrNull { it.key == key } ?: PENDING
    }
}

data class ModProfile(
    val id: Long = 0L,
    val name: String,
    val description: String,
    val modVersion: String = "1.0.0",
    val bagConfidenceThreshold: Int,
    val graceDelaySec: Int,
    val cpuThresholdPct: Float,
    val gpuThresholdPct: Float,
    val ambientLuxDarkLimit: Float,
    val thermalRiseDeltaC: Float,
    val sampleWindowSec: Int,
    val hibernateAfterMin: Int,
    val disableNetworkStandby: Boolean,
    val capProcessorBoost: Boolean,
    val verifyCreateTimeOnResume: Boolean,
    val autoResumeOnWake: Boolean,
    val weightLidClosed: Int,
    val weightDisplayOffOrLocked: Int,
    val weightAmbientDark: Int,
    val weightOnBattery: Int,
    val weightBagTilt: Int,
    val weightThermalRise: Int,
    val protectedProcesses: List<String>,
    val pinnedWatchProcesses: List<String>,
    val updatedAt: Long = System.currentTimeMillis()
)

data class SensorSignals(
    val lidClosed: Boolean = false,
    val displayOffOrLocked: Boolean = false,
    val ambientDark: Boolean = false,
    val onBattery: Boolean = true,
    val bagTilt: Boolean = false,
    val thermalRise: Boolean = false
)

data class DocReview(
    val docKey: String,
    val status: DocReviewStatus = DocReviewStatus.PENDING,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class CulpritItem(
    val processName: String,
    val heatImpact: String,
    val safetyRating: String,
    val detail: String
)

data class WakeBlocker(
    val component: String,
    val reason: String,
    val mitigation: String
)

data class DiagnosticReport(
    val id: Long = 0L,
    val sourceLabel: String,
    val inputType: DiagnosticInputType,
    val thermalRiskScore: Int,
    val estimatedWattSavings: String,
    val summary: String,
    val culprits: List<CulpritItem>,
    val wakeBlockers: List<WakeBlocker>,
    val recommendedCpuThreshold: Float,
    val recommendedGpuThreshold: Float,
    val recommendedConfidenceThreshold: Int,
    val recommendedFreezeList: List<String>,
    val recommendedProtectList: List<String>,
    val recommendedDisableNetStandby: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

data class RepoFile(
    val path: String,
    val title: String,
    val subtitle: String,
    val content: String,
    val isDoc: Boolean = false,
    val mimeType: String = "text/plain"
)

data class BagStateResult(
    val score: Int,
    val triggersBagMode: Boolean,
    val stateLabel: String,
    val contributions: List<Pair<String, Int>>
)

fun computeBagConfidence(profile: ModProfile, signals: SensorSignals): BagStateResult {
    val contributions = mutableListOf<Pair<String, Int>>()
    if (signals.lidClosed) contributions += "Lid closed" to profile.weightLidClosed
    if (signals.displayOffOrLocked) contributions += "Display off / locked" to profile.weightDisplayOffOrLocked
    if (signals.ambientDark) contributions += "Ambient light < ${profile.ambientLuxDarkLimit.toInt()} lux" to profile.weightAmbientDark
    if (signals.onBattery) contributions += "On battery (DC)" to profile.weightOnBattery
    if (signals.bagTilt) contributions += "Bag orientation tilt" to profile.weightBagTilt
    if (signals.thermalRise) contributions += "Thermal climb +${profile.thermalRiseDeltaC.toInt()}°C" to profile.weightThermalRise

    val rawTotal = contributions.sumOf { it.second }
    val capped = rawTotal.coerceIn(0, 100)

    // Safety rule: never auto-freeze while lid is open and display is actively unlocked unless user forces extreme weights.
    val interactiveGuardBlocked = !signals.lidClosed && !signals.displayOffOrLocked && !signals.ambientDark
    val triggers = !interactiveGuardBlocked && capped >= profile.bagConfidenceThreshold

    val label = when {
        interactiveGuardBlocked && capped >= profile.bagConfidenceThreshold -> "GUARDED (ACTIVE USE)"
        triggers -> "BAG DETECTED → AUTO-FREEZE"
        capped >= (profile.bagConfidenceThreshold - 15).coerceAtLeast(15) -> "ARMING (HYSTERESIS WATCH)"
        else -> "INTERACTIVE (COOL)"
    }
    return BagStateResult(
        score = capped,
        triggersBagMode = triggers,
        stateLabel = label,
        contributions = contributions
    )
}
