package com.example.data.repo

import android.util.Log
import com.example.data.local.CulpritItem
import com.example.data.local.DiagnosticInputType
import com.example.data.local.DiagnosticReport
import com.example.data.local.WakeBlocker
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiDiagnosticRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_LOG_CHARS = 28_000

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiDiagnosticRepository {

    private val reportSchema = Schema.obj(
        properties = mapOf(
            "thermalRiskScore" to Schema.integer(description = "Laptop-bag thermal risk score 0..100"),
            "estimatedWattSavings" to Schema.string(description = "Wattage drop range like '6–12 W'"),
            "summary" to Schema.string(description = "Concise engineering summary of heat/drain and sensor auto-detect tuning"),
            "culprits" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "processName" to Schema.string(),
                        "heatImpact" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH", "CRITICAL")),
                        "safetyRating" to Schema.enumeration(listOf("SAFE_TO_FREEZE", "CAUTION", "DO_NOT_FREEZE")),
                        "detail" to Schema.string()
                    )
                )
            ),
            "wakeBlockers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "component" to Schema.string(),
                        "reason" to Schema.string(),
                        "mitigation" to Schema.string()
                    )
                )
            ),
            "recommendedCpuThreshold" to Schema.double(description = "Recommended CPU % suspend threshold 3..40"),
            "recommendedGpuThreshold" to Schema.double(description = "Recommended GPU % suspend threshold 2..35"),
            "recommendedConfidenceThreshold" to Schema.integer(description = "Recommended Bag Confidence score threshold 45..90"),
            "recommendedFreezeList" to Schema.array(items = Schema.string()),
            "recommendedProtectList" to Schema.array(items = Schema.string()),
            "recommendedDisableNetStandby" to Schema.boolean()
        )
    )

    private val sysInstruction = content {
        text(
            "You are a senior Windows kernel, Windhawk C++ mod, and laptop power/sensor diagnostics engineer. " +
                "Analyze user-provided Windows sensor probes, sleepstudy reports, batteryreports, energy reports, " +
                "or process scans to tune automatic Bag Mode detection and safe NtSuspendProcess freezing. " +
                "Never recommend suspending critical Windows processes (csrss.exe, lsass.exe, dwm.exe, explorer.exe, " +
                "services.exe, svchost.exe, windhawk.exe, audiodg.exe, MsMpEng.exe)."
        )
    }

    private fun reportConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = reportSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryReportModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", reportConfig(ThinkingLevel.LOW), systemInstruction = sysInstruction)
    }
    private val fallbackReportModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", reportConfig(ThinkingLevel.MINIMAL), systemInstruction = sysInstruction)
    }
    private val primaryAuditModel by lazy {
        Firebase.ai.generativeModel("gemini-4-hydrogen", textConfig(ThinkingLevel.LOW), systemInstruction = sysInstruction)
    }
    private val fallbackAuditModel by lazy {
        Firebase.ai.generativeModel("gemini-3.5-flash-lite", textConfig(ThinkingLevel.MINIMAL), systemInstruction = sysInstruction)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeLog(
        rawInput: String,
        sourceLabel: String,
        inputType: DiagnosticInputType,
        onStreamProgress: (Int) -> Unit
    ): DiagnosticReport {
        val clipped = rawInput.trim().take(MAX_LOG_CHARS)
        val prompt = buildString {
            appendLine("Input Type: ${inputType.label}")
            appendLine("Source: ${sourceLabel.ifBlank { "Manual paste" }}")
            appendLine("Evaluate thermal risk, heat/wake culprits, safe NtSuspendProcess candidates, and optimal Windhawk BagConfidenceThreshold.")
            appendLine()
            appendLine("--- LOG DATA ---")
            appendLine(clipped)
        }
        val jsonText = runWithFallback(primaryReportModel, fallbackReportModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onStreamProgress(buf.length)
                }
            }
            buf.toString()
        }
        if (jsonText.isBlank()) throw IllegalStateException("AI analysis returned an empty response.")
        return parseReportJson(jsonText, sourceLabel.ifBlank { "${inputType.label} analysis" }, inputType)
    }

    suspend fun auditDocument(
        docTitle: String,
        docContent: String,
        onStreamText: (String) -> Unit
    ): String {
        val prompt = """
Review the following Windows Windhawk Auto Bag Mode repository document (`$docTitle`) for completeness, accuracy, Windows API edge cases (Modern Standby S0 vs S3, lid switch false positives, Windhawk privilege boundaries, NtSuspendProcess caveats), and clarity.
Respond with a crisp, scannable checklist:
1. Verdict (Strong / Needs Minor Revisions / Needs Major Revisions)
2. Top Strengths (2 bullets)
3. Gaps or Risks to Confirm (3-4 short bullets)

--- DOCUMENT ---
${docContent.take(18_000)}
""".trimIndent()
        return runWithFallback(primaryAuditModel, fallbackAuditModel) { model ->
            val buf = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buf.append(delta)
                    onStreamText(buf.toString())
                }
            }
            buf.toString()
        }
    }

    private fun parseReportJson(
        jsonString: String,
        sourceLabel: String,
        inputType: DiagnosticInputType
    ): DiagnosticReport {
        val root = JSONObject(jsonString)
        val culprits = buildList {
            val arr = root.optJSONArray("culprits") ?: return@buildList
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    CulpritItem(
                        processName = obj.optString("processName", "unknown.exe"),
                        heatImpact = obj.optString("heatImpact", "MEDIUM"),
                        safetyRating = obj.optString("safetyRating", "CAUTION"),
                        detail = obj.optString("detail", "")
                    )
                )
            }
        }
        val blockers = buildList {
            val arr = root.optJSONArray("wakeBlockers") ?: return@buildList
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    WakeBlocker(
                        component = obj.optString("component", "Unknown"),
                        reason = obj.optString("reason", ""),
                        mitigation = obj.optString("mitigation", "")
                    )
                )
            }
        }
        val freezeList = buildList {
            val arr = root.optJSONArray("recommendedFreezeList") ?: return@buildList
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let(::add)
            }
        }
        val protectList = buildList {
            val arr = root.optJSONArray("recommendedProtectList") ?: return@buildList
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let(::add)
            }
        }
        return DiagnosticReport(
            sourceLabel = sourceLabel,
            inputType = inputType,
            thermalRiskScore = root.optInt("thermalRiskScore", 50).coerceIn(0, 100),
            estimatedWattSavings = root.optString("estimatedWattSavings", "—"),
            summary = root.optString("summary", ""),
            culprits = culprits,
            wakeBlockers = blockers,
            recommendedCpuThreshold = root.optDouble("recommendedCpuThreshold", 10.0).toFloat().coerceIn(3f, 40f),
            recommendedGpuThreshold = root.optDouble("recommendedGpuThreshold", 8.0).toFloat().coerceIn(2f, 35f),
            recommendedConfidenceThreshold = root.optInt("recommendedConfidenceThreshold", 70).coerceIn(45, 90),
            recommendedFreezeList = freezeList,
            recommendedProtectList = protectList,
            recommendedDisableNetStandby = root.optBoolean("recommendedDisableNetStandby", true),
            createdAt = System.currentTimeMillis()
        )
    }
}
