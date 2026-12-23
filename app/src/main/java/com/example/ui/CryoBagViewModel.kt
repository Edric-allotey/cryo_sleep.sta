package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.DiagnosticInputType
import com.example.data.local.DiagnosticReport
import com.example.data.local.DocReview
import com.example.data.local.DocReviewStatus
import com.example.data.local.EndpointPreferences
import com.example.data.local.ModProfile
import com.example.data.local.RepoFile
import com.example.data.local.SensorSignals
import com.example.data.repo.AiDiagnosticRepository
import com.example.data.repo.CryoBagRepository
import com.example.data.repo.RepoBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "CryoBagViewModel"

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data class Streaming(val receivedChars: Int) : AnalysisUiState
    data class Success(val report: DiagnosticReport) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

sealed interface DocAuditUiState {
    data object Idle : DocAuditUiState
    data class Streaming(val docKey: String, val text: String) : DocAuditUiState
    data class Success(val docKey: String, val text: String) : DocAuditUiState
    data class Error(val docKey: String, val message: String) : DocAuditUiState
}

class CryoBagViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val repository = CryoBagRepository(
        database.profileDao(),
        database.docReviewDao(),
        database.reportDao()
    )
    private val prefs = EndpointPreferences(application)
    private val aiRepository = AiDiagnosticRepository()

    val profiles: StateFlow<List<ModProfile>> = repository.profiles.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val docReviews: StateFlow<Map<String, DocReview>> = repository.docReviews.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap()
    )

    val reports: StateFlow<List<DiagnosticReport>> = repository.reports.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val activeProfileId: StateFlow<Long> = prefs.activeProfileIdFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = 1L
    )

    val activeProfile: StateFlow<ModProfile?> = combine(profiles, activeProfileId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null
    )

    val repoFiles: StateFlow<List<RepoFile>> = activeProfile.combine(profiles) { active, _ ->
        active?.let { RepoBuilder.generateRepoFiles(it) } ?: emptyList()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    private val _testSignals = MutableStateFlow(
        SensorSignals(
            lidClosed = true,
            displayOffOrLocked = true,
            ambientDark = false,
            onBattery = true,
            bagTilt = false,
            thermalRise = false
        )
    )
    val testSignals: StateFlow<SensorSignals> = _testSignals.asStateFlow()

    private val _analysisState = MutableStateFlow<AnalysisUiState>(AnalysisUiState.Idle)
    val analysisState: StateFlow<AnalysisUiState> = _analysisState.asStateFlow()

    private val _docAuditState = MutableStateFlow<DocAuditUiState>(DocAuditUiState.Idle)
    val docAuditState: StateFlow<DocAuditUiState> = _docAuditState.asStateFlow()

    private val _logDraft = MutableStateFlow("")
    val logDraft: StateFlow<String> = _logDraft.asStateFlow()

    private val _logSourceLabel = MutableStateFlow("")
    val logSourceLabel: StateFlow<String> = _logSourceLabel.asStateFlow()

    private val _selectedInputType = MutableStateFlow(DiagnosticInputType.SENSOR_PROBE)
    val selectedInputType: StateFlow<DiagnosticInputType> = _selectedInputType.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultsSeeded()
        }
    }

    fun updateTestSignals(transform: (SensorSignals) -> SensorSignals) {
        _testSignals.value = transform(_testSignals.value)
    }

    fun selectProfile(profileId: Long) {
        viewModelScope.launch { prefs.setActiveProfileId(profileId) }
    }

    fun updateActiveProfile(transform: (ModProfile) -> ModProfile) {
        val current = activeProfile.value ?: return
        viewModelScope.launch { repository.saveProfile(transform(current)) }
    }

    fun createProfile(name: String, description: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val base = activeProfile.value ?: CryoBagRepository.defaultProfiles().first()
        viewModelScope.launch {
            val newId = repository.saveProfile(
                base.copy(
                    id = 0L,
                    name = cleanName,
                    description = description.trim().ifEmpty { "Custom Windhawk Auto-Bag-Mode profile." }
                )
            )
            prefs.setActiveProfileId(newId)
            emitBanner("Created profile \"$cleanName\"")
        }
    }

    fun deleteActiveProfile() {
        val current = activeProfile.value ?: return
        val remaining = profiles.value.filter { it.id != current.id }
        if (remaining.isEmpty()) {
            emitBanner("At least one profile must remain.")
            return
        }
        viewModelScope.launch {
            repository.deleteProfile(current.id)
            prefs.setActiveProfileId(remaining.first().id)
            emitBanner("Deleted profile \"${current.name}\"")
        }
    }

    fun addProcessToProtected(processName: String) {
        val clean = processName.trim()
        if (clean.isEmpty()) return
        updateActiveProfile { p ->
            p.copy(
                protectedProcesses = (p.protectedProcesses + clean).distinctBy { it.lowercase() },
                pinnedWatchProcesses = p.pinnedWatchProcesses.filterNot { it.equals(clean, ignoreCase = true) }
            )
        }
    }

    fun removeProcessFromProtected(processName: String) {
        updateActiveProfile { p ->
            p.copy(protectedProcesses = p.protectedProcesses.filterNot { it.equals(processName, ignoreCase = true) })
        }
    }

    fun addProcessToWatchlist(processName: String) {
        val clean = processName.trim()
        if (clean.isEmpty()) return
        updateActiveProfile { p ->
            p.copy(
                pinnedWatchProcesses = (p.pinnedWatchProcesses + clean).distinctBy { it.lowercase() },
                protectedProcesses = p.protectedProcesses.filterNot { it.equals(clean, ignoreCase = true) }
            )
        }
    }

    fun removeProcessFromWatchlist(processName: String) {
        updateActiveProfile { p ->
            p.copy(pinnedWatchProcesses = p.pinnedWatchProcesses.filterNot { it.equals(processName, ignoreCase = true) })
        }
    }

    fun saveDocReview(docKey: String, status: DocReviewStatus, note: String) {
        viewModelScope.launch {
            repository.saveDocReview(docKey, status, note)
            val label = when (status) {
                DocReviewStatus.APPROVED -> "Marked OK"
                DocReviewStatus.NEEDS_CHANGES -> "Flagged for changes"
                DocReviewStatus.PENDING -> "Reset to pending"
            }
            emitBanner("$label: $docKey")
        }
    }

    fun auditDoc(doc: RepoFile) {
        viewModelScope.launch {
            _docAuditState.value = DocAuditUiState.Streaming(doc.path, "")
            try {
                val result = aiRepository.auditDocument(doc.title, doc.content) { partial ->
                    _docAuditState.value = DocAuditUiState.Streaming(doc.path, partial)
                }
                if (result.isNotBlank()) {
                    _docAuditState.value = DocAuditUiState.Success(doc.path, result)
                } else {
                    _docAuditState.value = DocAuditUiState.Error(doc.path, "AI audit returned empty text.")
                }
            } catch (e: TimeoutCancellationException) {
                _docAuditState.value = DocAuditUiState.Error(doc.path, "AI audit timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Doc audit failed", e)
                _docAuditState.value = DocAuditUiState.Error(
                    doc.path,
                    e.localizedMessage ?: "AI document audit failed."
                )
            }
        }
    }

    fun clearDocAudit() {
        _docAuditState.value = DocAuditUiState.Idle
    }

    fun buildReviewSummaryText(): String {
        val docs = repoFiles.value.filter { it.isDoc }
        val reviews = docReviews.value
        return buildString {
            appendLine("CryoBag Windhawk Repo — Doc Review Summary")
            appendLine("Profile: ${activeProfile.value?.name ?: "Default"}")
            appendLine("-----------------------------------------")
            docs.forEach { doc ->
                val review = reviews[doc.path]
                val status = review?.status?.label ?: DocReviewStatus.PENDING.label
                appendLine("[$status] ${doc.path}")
                if (!review?.note.isNullOrBlank()) {
                    appendLine("  Note: ${review?.note}")
                }
            }
        }.trim()
    }

    fun exportRepoZip(context: Context, destinationUri: Uri) {
        val files = repoFiles.value
        val profile = activeProfile.value
        if (files.isEmpty()) {
            emitBanner("No active profile to export.")
            return
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val slug = (profile?.name ?: "windhawk").lowercase()
                        .replace(Regex("[^a-z0-9]+"), "-").trim('-')
                    context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                        RepoBuilder.writeZip(out, files, rootFolder = "cryobag-windhawk-$slug")
                    } ?: error("Could not open export destination.")
                }
            }
            if (result.isSuccess) {
                emitBanner("Exported ${files.size} files (mod + daemon + docs) to ZIP.")
            } else {
                Log.e(TAG, "ZIP export failed", result.exceptionOrNull())
                emitBanner("Export failed: ${result.exceptionOrNull()?.localizedMessage ?: "Error"}")
            }
        }
    }

    fun updateLogDraft(text: String) { _logDraft.value = text }
    fun updateLogSourceLabel(label: String) { _logSourceLabel.value = label }
    fun selectInputType(type: DiagnosticInputType) { _selectedInputType.value = type }

    fun importLogFromUri(context: Context, uri: Uri, displayName: String?) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                        val chars = CharArray(32_000)
                        val count = reader.read(chars)
                        if (count > 0) String(chars, 0, count) else ""
                    } ?: error("Unable to read selected file.")
                }
            }
            result.onSuccess { content ->
                _logDraft.value = content
                val label = displayName ?: uri.lastPathSegment ?: "Imported log"
                _logSourceLabel.value = label
                val lower = label.lowercase()
                _selectedInputType.value = when {
                    "sensor" in lower || "probe" in lower -> DiagnosticInputType.SENSOR_PROBE
                    "sleep" in lower -> DiagnosticInputType.SLEEP_STUDY
                    "battery" in lower -> DiagnosticInputType.BATTERY_REPORT
                    "energy" in lower -> DiagnosticInputType.ENERGY_REPORT
                    else -> DiagnosticInputType.PROCESS_SCAN
                }
                emitBanner("Loaded \"$label\" (${content.length} chars).")
            }.onFailure { err ->
                emitBanner("Could not read file: ${err.localizedMessage ?: "Error"}")
            }
        }
    }

    fun runAiAnalysis() {
        val raw = _logDraft.value.trim()
        if (raw.length < 15) {
            _analysisState.value = AnalysisUiState.Error(
                "Paste or import a Windows sensor_probe.json, process scan, or powercfg report excerpt."
            )
            return
        }
        val source = _logSourceLabel.value.trim().ifEmpty { "${_selectedInputType.value.label} excerpt" }
        val inputType = _selectedInputType.value
        viewModelScope.launch {
            _analysisState.value = AnalysisUiState.Streaming(0)
            try {
                val report = aiRepository.analyzeLog(raw, source, inputType) { chars ->
                    _analysisState.value = AnalysisUiState.Streaming(chars)
                }
                val savedId = repository.saveReport(report)
                _analysisState.value = AnalysisUiState.Success(report.copy(id = savedId))
                emitBanner("Saved forensic report to history.")
            } catch (e: TimeoutCancellationException) {
                _analysisState.value = AnalysisUiState.Error("Analysis timed out. Please retry with a shorter excerpt.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                _analysisState.value = AnalysisUiState.Error(
                    e.localizedMessage ?: "Unable to complete AI analysis."
                )
            }
        }
    }

    fun openSavedReport(report: DiagnosticReport) {
        _analysisState.value = AnalysisUiState.Success(report)
    }

    fun deleteReport(reportId: Long) {
        viewModelScope.launch {
            repository.deleteReport(reportId)
            val current = _analysisState.value
            if (current is AnalysisUiState.Success && current.report.id == reportId) {
                _analysisState.value = AnalysisUiState.Idle
            }
        }
    }

    fun clearAnalysisView() {
        _analysisState.value = AnalysisUiState.Idle
    }

    fun applyReportToActiveProfile(report: DiagnosticReport) {
        val current = activeProfile.value ?: return
        viewModelScope.launch {
            val mergedProtected = (current.protectedProcesses + report.recommendedProtectList)
                .distinctBy { it.lowercase() }
            val mergedWatch = (current.pinnedWatchProcesses + report.recommendedFreezeList)
                .distinctBy { it.lowercase() }
                .filterNot { w -> mergedProtected.any { it.equals(w, ignoreCase = true) } }
            repository.saveProfile(
                current.copy(
                    cpuThresholdPct = report.recommendedCpuThreshold.coerceIn(3f, 40f),
                    gpuThresholdPct = report.recommendedGpuThreshold.coerceIn(2f, 35f),
                    bagConfidenceThreshold = report.recommendedConfidenceThreshold.coerceIn(45, 90),
                    disableNetworkStandby = report.recommendedDisableNetStandby,
                    protectedProcesses = mergedProtected,
                    pinnedWatchProcesses = mergedWatch
                )
            )
            emitBanner("Applied AI thresholds & confidence (${report.recommendedConfidenceThreshold}) to \"${current.name}\".")
        }
    }

    fun emitBanner(message: String) { _statusBanner.value = message }
    fun clearBanner() { _statusBanner.value = null }
}
