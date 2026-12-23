package com.example.data.repo

import com.example.data.local.CulpritItem
import com.example.data.local.DiagnosticInputType
import com.example.data.local.DiagnosticReport
import com.example.data.local.DiagnosticReportEntity
import com.example.data.local.DocReview
import com.example.data.local.DocReviewDao
import com.example.data.local.DocReviewEntity
import com.example.data.local.DocReviewStatus
import com.example.data.local.ModProfile
import com.example.data.local.ModProfileDao
import com.example.data.local.ModProfileEntity
import com.example.data.local.ReportDao
import com.example.data.local.WakeBlocker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class CryoBagRepository(
    private val profileDao: ModProfileDao,
    private val docReviewDao: DocReviewDao,
    private val reportDao: ReportDao
) {
    val profiles: Flow<List<ModProfile>> = profileDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val docReviews: Flow<Map<String, DocReview>> = docReviewDao.observeAll().map { list ->
        list.associate { entity ->
            entity.docKey to DocReview(
                docKey = entity.docKey,
                status = DocReviewStatus.fromKey(entity.status),
                note = entity.note,
                updatedAt = entity.updatedAt
            )
        }
    }

    val reports: Flow<List<DiagnosticReport>> = reportDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun ensureDefaultsSeeded() {
        if (profileDao.count() == 0) {
            profileDao.insertAll(defaultProfiles().map { it.toEntity() })
        }
    }

    suspend fun saveProfile(profile: ModProfile): Long {
        val updated = profile.copy(updatedAt = System.currentTimeMillis())
        return if (profile.id == 0L) {
            profileDao.insert(updated.toEntity())
        } else {
            profileDao.update(updated.toEntity())
            updated.id
        }
    }

    suspend fun deleteProfile(id: Long) {
        profileDao.deleteById(id)
    }

    suspend fun saveDocReview(docKey: String, status: DocReviewStatus, note: String) {
        docReviewDao.upsert(
            DocReviewEntity(
                docKey = docKey,
                status = status.key,
                note = note.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveReport(report: DiagnosticReport): Long = reportDao.insert(report.toEntity())

    suspend fun deleteReport(id: Long) = reportDao.deleteById(id)

    companion object {
        val BASE_PROTECTED_PROCESSES = listOf(
            "explorer.exe",
            "dwm.exe",
            "csrss.exe",
            "lsass.exe",
            "services.exe",
            "svchost.exe",
            "wininit.exe",
            "winlogon.exe",
            "windhawk.exe",
            "audiodg.exe",
            "MsMpEng.exe",
            "WindowsTerminal.exe",
            "powershell.exe",
            "pwsh.exe"
        )

        fun defaultProfiles(): List<ModProfile> = listOf(
            ModProfile(
                name = "Balanced Auto-Bag",
                description = "Recommended Windhawk mod defaults — triggers automatically when lid closes + dark/battery signals hold for 15s.",
                bagConfidenceThreshold = 70,
                graceDelaySec = 15,
                cpuThresholdPct = 10f,
                gpuThresholdPct = 8f,
                ambientLuxDarkLimit = 3f,
                thermalRiseDeltaC = 4f,
                sampleWindowSec = 3,
                hibernateAfterMin = 25,
                disableNetworkStandby = true,
                capProcessorBoost = true,
                verifyCreateTimeOnResume = true,
                autoResumeOnWake = true,
                weightLidClosed = 45,
                weightDisplayOffOrLocked = 15,
                weightAmbientDark = 20,
                weightOnBattery = 15,
                weightBagTilt = 10,
                weightThermalRise = 15,
                protectedProcesses = BASE_PROTECTED_PROCESSES,
                pinnedWatchProcesses = listOf("chrome.exe", "msedge.exe", "Docker Desktop.exe", "Code.exe")
            ),
            ModProfile(
                name = "Strict Backpack",
                description = "Low threshold for warm gaming or workstation laptops carried in padded sleeves.",
                bagConfidenceThreshold = 55,
                graceDelaySec = 8,
                cpuThresholdPct = 5f,
                gpuThresholdPct = 4f,
                ambientLuxDarkLimit = 5f,
                thermalRiseDeltaC = 2.5f,
                sampleWindowSec = 3,
                hibernateAfterMin = 15,
                disableNetworkStandby = true,
                capProcessorBoost = true,
                verifyCreateTimeOnResume = true,
                autoResumeOnWake = true,
                weightLidClosed = 50,
                weightDisplayOffOrLocked = 15,
                weightAmbientDark = 20,
                weightOnBattery = 15,
                weightBagTilt = 15,
                weightThermalRise = 20,
                protectedProcesses = BASE_PROTECTED_PROCESSES,
                pinnedWatchProcesses = listOf("chrome.exe", "firefox.exe", "Discord.exe", "steam.exe", "Docker Desktop.exe", "blender.exe")
            ),
            ModProfile(
                name = "Desk-Friendly Ultrabook",
                description = "Extra hysteresis so brief lid-closes between meetings never freeze running builds or audio.",
                bagConfidenceThreshold = 80,
                graceDelaySec = 30,
                cpuThresholdPct = 18f,
                gpuThresholdPct = 15f,
                ambientLuxDarkLimit = 2f,
                thermalRiseDeltaC = 5f,
                sampleWindowSec = 4,
                hibernateAfterMin = 45,
                disableNetworkStandby = true,
                capProcessorBoost = true,
                verifyCreateTimeOnResume = true,
                autoResumeOnWake = true,
                weightLidClosed = 40,
                weightDisplayOffOrLocked = 10,
                weightAmbientDark = 20,
                weightOnBattery = 15,
                weightBagTilt = 15,
                weightThermalRise = 20,
                protectedProcesses = BASE_PROTECTED_PROCESSES + listOf("Obsidian.exe", "Spotify.exe"),
                pinnedWatchProcesses = listOf("msedge.exe", "Teams.exe")
            )
        )
    }
}

private fun String.toCleanList(): List<String> =
    split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }

private fun List<String>.toCsv(): String =
    map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.joinToString(",")

private fun ModProfileEntity.toDomain() = ModProfile(
    id = id,
    name = name,
    description = description,
    modVersion = modVersion,
    bagConfidenceThreshold = bagConfidenceThreshold,
    graceDelaySec = graceDelaySec,
    cpuThresholdPct = cpuThresholdPct,
    gpuThresholdPct = gpuThresholdPct,
    ambientLuxDarkLimit = ambientLuxDarkLimit,
    thermalRiseDeltaC = thermalRiseDeltaC,
    sampleWindowSec = sampleWindowSec,
    hibernateAfterMin = hibernateAfterMin,
    disableNetworkStandby = disableNetworkStandby,
    capProcessorBoost = capProcessorBoost,
    verifyCreateTimeOnResume = verifyCreateTimeOnResume,
    autoResumeOnWake = autoResumeOnWake,
    weightLidClosed = weightLidClosed,
    weightDisplayOffOrLocked = weightDisplayOffOrLocked,
    weightAmbientDark = weightAmbientDark,
    weightOnBattery = weightOnBattery,
    weightBagTilt = weightBagTilt,
    weightThermalRise = weightThermalRise,
    protectedProcesses = protectedProcessesCsv.toCleanList(),
    pinnedWatchProcesses = pinnedWatchProcessesCsv.toCleanList(),
    updatedAt = updatedAt
)

private fun ModProfile.toEntity() = ModProfileEntity(
    id = id,
    name = name,
    description = description,
    modVersion = modVersion,
    bagConfidenceThreshold = bagConfidenceThreshold,
    graceDelaySec = graceDelaySec,
    cpuThresholdPct = cpuThresholdPct,
    gpuThresholdPct = gpuThresholdPct,
    ambientLuxDarkLimit = ambientLuxDarkLimit,
    thermalRiseDeltaC = thermalRiseDeltaC,
    sampleWindowSec = sampleWindowSec,
    hibernateAfterMin = hibernateAfterMin,
    disableNetworkStandby = disableNetworkStandby,
    capProcessorBoost = capProcessorBoost,
    verifyCreateTimeOnResume = verifyCreateTimeOnResume,
    autoResumeOnWake = autoResumeOnWake,
    weightLidClosed = weightLidClosed,
    weightDisplayOffOrLocked = weightDisplayOffOrLocked,
    weightAmbientDark = weightAmbientDark,
    weightOnBattery = weightOnBattery,
    weightBagTilt = weightBagTilt,
    weightThermalRise = weightThermalRise,
    protectedProcessesCsv = protectedProcesses.toCsv(),
    pinnedWatchProcessesCsv = pinnedWatchProcesses.toCsv(),
    updatedAt = updatedAt
)

private fun DiagnosticReportEntity.toDomain(): DiagnosticReport {
    val culprits = mutableListOf<CulpritItem>()
    runCatching {
        val arr = JSONArray(culpritsJson)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            culprits += CulpritItem(
                processName = obj.optString("processName"),
                heatImpact = obj.optString("heatImpact", "MEDIUM"),
                safetyRating = obj.optString("safetyRating", "CAUTION"),
                detail = obj.optString("detail")
            )
        }
    }
    val blockers = mutableListOf<WakeBlocker>()
    runCatching {
        val arr = JSONArray(wakeBlockersJson)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            blockers += WakeBlocker(
                component = obj.optString("component"),
                reason = obj.optString("reason"),
                mitigation = obj.optString("mitigation")
            )
        }
    }
    return DiagnosticReport(
        id = id,
        sourceLabel = sourceLabel,
        inputType = DiagnosticInputType.fromKey(inputType),
        thermalRiskScore = thermalRiskScore,
        estimatedWattSavings = estimatedWattSavings,
        summary = summary,
        culprits = culprits,
        wakeBlockers = blockers,
        recommendedCpuThreshold = recommendedCpuThreshold,
        recommendedGpuThreshold = recommendedGpuThreshold,
        recommendedConfidenceThreshold = recommendedConfidenceThreshold,
        recommendedFreezeList = recommendedFreezeListCsv.toCleanList(),
        recommendedProtectList = recommendedProtectListCsv.toCleanList(),
        recommendedDisableNetStandby = recommendedDisableNetStandby,
        createdAt = createdAt
    )
}

private fun DiagnosticReport.toEntity(): DiagnosticReportEntity {
    val culpritsArr = JSONArray().apply {
        culprits.forEach {
            put(
                JSONObject()
                    .put("processName", it.processName)
                    .put("heatImpact", it.heatImpact)
                    .put("safetyRating", it.safetyRating)
                    .put("detail", it.detail)
            )
        }
    }
    val blockersArr = JSONArray().apply {
        wakeBlockers.forEach {
            put(
                JSONObject()
                    .put("component", it.component)
                    .put("reason", it.reason)
                    .put("mitigation", it.mitigation)
            )
        }
    }
    return DiagnosticReportEntity(
        id = id,
        sourceLabel = sourceLabel,
        inputType = inputType.key,
        thermalRiskScore = thermalRiskScore,
        estimatedWattSavings = estimatedWattSavings,
        summary = summary,
        culpritsJson = culpritsArr.toString(),
        wakeBlockersJson = blockersArr.toString(),
        recommendedCpuThreshold = recommendedCpuThreshold,
        recommendedGpuThreshold = recommendedGpuThreshold,
        recommendedConfidenceThreshold = recommendedConfidenceThreshold,
        recommendedFreezeListCsv = recommendedFreezeList.toCsv(),
        recommendedProtectListCsv = recommendedProtectList.toCsv(),
        recommendedDisableNetStandby = recommendedDisableNetStandby,
        createdAt = createdAt
    )
}
