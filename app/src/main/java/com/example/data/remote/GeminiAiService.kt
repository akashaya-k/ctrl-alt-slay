package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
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

private const val TAG = "AstraGeminiAi"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class StructuredSosAiSummary(
    val tacticalSummary: String,
    val immediateActions: List<String>,
    val translatedNote: String
)

data class AdaptiveFusionRecommendation(
    val opticalWeightPct: Int,
    val sarWeightPct: Int,
    val fusionStrategyTitle: String,
    val aiWeightRationale: String,
    val operationalBrief: String
)

class GeminiAiService {
    private val summarySchema = Schema.obj(
        properties = mapOf(
            "tacticalSummary" to Schema.string(description = "Concise factual dispatch summary of the SOS without inventing facts"),
            "immediateActions" to Schema.array(
                items = Schema.string(),
                description = "2 to 4 concrete responder checklist steps based strictly on the reported needs"
            ),
            "translatedNote" to Schema.string(description = "Brief citizen reassurance message in the citizen's preferred language")
        )
    )

    private val fusionSchema = Schema.obj(
        properties = mapOf(
            "opticalWeightPct" to Schema.integer(description = "Recommended Sentinel-2 Optical weighting percentage from 0 to 100 based on cloud cover, scene availability, and hazard focus"),
            "sarWeightPct" to Schema.integer(description = "Recommended Sentinel-1 SAR weighting percentage equal to 100 minus opticalWeightPct"),
            "fusionStrategyTitle" to Schema.string(description = "Short adaptive mode title such as 'SAR-Dominant Cyclone Penetration Fusion', 'Balanced Dual-Sensor Fusion', or 'Optical-Led Clear-Sky Fusion'"),
            "aiWeightRationale" to Schema.string(description = "2 concise sentences explaining why AI selected these exact Optical vs SAR percentages using only observed cloud cover, polarization, scene counts, and hazard"),
            "operationalBrief" to Schema.string(description = "3 concise factual action bullets for rescue commanders around the active SOS coordinates without inventing ground damage or declaring roads safe")
        )
    )

    private fun structuredConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = summarySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun fusionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = fusionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackStructuredModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryFusionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = fusionConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackFusionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = fusionConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = textConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackTextModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = textConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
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
            Log.w(TAG, "Primary model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun summarizeSosReport(
        disasterType: String,
        assistanceTypes: List<String>,
        peopleCount: Long,
        injuredCount: Long,
        vulnerableGroups: List<String>,
        notes: String,
        voiceTranscript: String,
        preferredLanguageCode: String
    ): Result<StructuredSosAiSummary> {
        return try {
            val prompt = """
                You are assisting an emergency rescue dispatch coordinator in ASTRA.
                Summarize ONLY the verified citizen-submitted facts below. Do NOT invent casualties, flood depths, or declare any area safe.
                Disaster: $disasterType
                Assistance requested: ${assistanceTypes.joinToString(", ")}
                People count: $peopleCount | Injured count: $injuredCount
                Vulnerable groups: ${vulnerableGroups.ifEmpty { listOf("None specified") }.joinToString(", ")}
                Citizen notes: ${notes.ifBlank { "None" }}
                Voice transcript: ${voiceTranscript.ifBlank { "None" }}
                Target citizen language code: $preferredLanguageCode
            """.trimIndent()

            val jsonString = runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty summary."))
            }
            val obj = JSONObject(jsonString)
            val tacticalSummary = obj.optString("tacticalSummary").trim()
            if (tacticalSummary.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an incomplete SOS summary."))
            }
            val actionsArr = obj.optJSONArray("immediateActions")
            val actions = if (actionsArr != null) {
                (0 until actionsArr.length()).map { actionsArr.optString(it) }.filter { it.isNotBlank() }
            } else emptyList()

            Result.success(
                StructuredSosAiSummary(
                    tacticalSummary = tacticalSummary,
                    immediateActions = actions,
                    translatedNote = obj.optString("translatedNote").trim()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "SOS summarization failed", e)
            Result.failure(e)
        }
    }

    suspend fun analyzeEvidencePhoto(bitmap: Bitmap, disasterContext: String): Result<String> {
        return try {
            val input = content {
                image(bitmap)
                text(
                    "Describe visible emergency hazards, water levels, structural debris, or access obstructions in this citizen-uploaded photo for disaster context '$disasterContext'. Be factual, concise (max 3 sentences), and do NOT declare the area safe or invent satellite observations."
                )
            }
            val text = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(input).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (text.isBlank()) Result.failure(IllegalStateException("Empty photo analysis response."))
            else Result.success(text.trim())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Photo evidence analysis failed", e)
            Result.failure(e)
        }
    }

    suspend fun transcribeVoiceMessage(
        audioBytes: ByteArray,
        preferredLanguageCode: String,
        fieldContext: String
    ): Result<String> {
        if (audioBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Audio buffer is empty."))
        }
        if (audioBytes.size > 5 * 1024 * 1024) {
            return Result.failure(IllegalArgumentException("Audio exceeds 5 MB limit."))
        }
        return try {
            val input = content {
                inlineData(audioBytes, "audio/mp4")
                text(
                    """
                    Transcribe this citizen disaster voice message accurately (context: $fieldContext, preferred app language: $preferredLanguageCode).
                    Output ONLY the plain spoken transcript in the speaker's language.
                    If the speech is in Tamil, Malayalam, Kannada, Telugu, Hindi, or another regional language and a brief English emergency translation helps rescue responders, append ' [EN: ...]' right after.
                    If the audio is silent or unintelligible, return an empty string. Do NOT invent details or formatting.
                    """.trimIndent()
                )
            }
            val transcript = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(input).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            val cleaned = transcript.trim()
            if (cleaned.isBlank()) {
                Result.failure(IllegalStateException("No clear speech detected in voice recording."))
            } else {
                Result.success(cleaned.take(1500))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Voice transcription failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateOpticalSarFusionBrief(
        areaName: String,
        disasterFocus: String,
        opticalWeightPct: Int,
        sarWeightPct: Int,
        opticalCount: Int,
        sarCount: Int,
        minCloudPct: Double?,
        activeSosSummary: String,
        productIds: List<String>
    ): Result<String> {
        return try {
            val prompt = """
                You are generating an ASTRA Emergency Satellite Fusion Brief for rescue commanders.
                Base your operational guidance strictly on the verified Copernicus STAC metadata and SOS alerts below. Do NOT fabricate flood depths, unseen infrastructure damage, or declare any road passable without ground confirmation.
                AOI / Region: $areaName
                Hazard Focus: $disasterFocus
                Responder Fusion Weighting: Optical Sentinel-2 = $opticalWeightPct% | SAR Sentinel-1 = $sarWeightPct%
                Scenes Retrieved: $opticalCount Optical Sentinel-2 L2A, $sarCount SAR Sentinel-1 GRD
                Lowest Optical Cloud Cover: ${minCloudPct?.let { "${it.toInt()}%" } ?: "Unavailable"}
                Sample Copernicus Product IDs: ${productIds.ifEmpty { listOf("None") }.take(6).joinToString(", ")}
                Active SOS Summary: ${activeSosSummary.ifBlank { "No active SOS alerts in AOI" }}

                In 3 concise operational bullet points:
                1. Explain how the ${opticalWeightPct}% Optical / ${sarWeightPct}% SAR weighting helps under current cloud cover.
                2. Highlight where ground rescue reconnaissance or drone/team verification should prioritize around the SOS coordinates.
                3. Note one key sensor limitation responders must account for in the field.
            """.trimIndent()

            val text = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (text.isBlank()) Result.failure(IllegalStateException("Empty fusion brief response."))
            else Result.success(text.trim())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Optical+SAR AI brief generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun recommendAdaptiveOpticalSarFusion(
        areaName: String,
        disasterFocus: String,
        opticalCount: Int,
        sarCount: Int,
        minCloudPct: Double?,
        avgCloudPct: Double?,
        timeDeltaHours: Double,
        sarPolarization: String,
        activeSosSummary: String,
        productIds: List<String>
    ): Result<AdaptiveFusionRecommendation> {
        return try {
            val prompt = """
                You are the primary AI-Adaptive Sensor Fusion Engine for ASTRA disaster response.
                Determine the optimal Optical (Sentinel-2 L2A) vs. SAR (Sentinel-1 GRD) weighting percentages (0..100, summing to 100) for current field conditions, strictly using the verified Copernicus STAC telemetry and active SOS summary below.
                Rules:
                - High cloud cover (>40%), cyclone storms, heavy flood cloud cover, or scarce optical scenes should favor SAR (Sentinel-1 all-weather C-band radar, e.g., 70-90% SAR / 10-30% Optical).
                - Clear skies (<20% cloud) with optical scenes available and road/structural/burn focus can lean toward Optical or balanced weighting (e.g., 55-80% Optical).
                - If optical scenes == 0 and SAR > 0, weight SAR strongly (85-95% SAR). If SAR == 0 and Optical > 0, weight Optical strongly (80-90% Optical).
                - Do NOT fabricate flood depths, unseen building damage, or claim roads are safe without ground verification.

                Region / AOI: $areaName
                Hazard Focus: $disasterFocus
                Optical Sentinel-2 Scenes: $opticalCount | Min Cloud: ${minCloudPct?.let { "${it.toInt()}%" } ?: "Unavailable"} | Avg Cloud: ${avgCloudPct?.let { "${it.toInt()}%" } ?: "Unavailable"}
                SAR Sentinel-1 Passes: $sarCount | Polarization: ${sarPolarization.ifBlank { "Unavailable" }}
                Temporal Delta Between Passes: ${String.format(java.util.Locale.US, "%.1f", timeDeltaHours)} hours
                Copernicus Product IDs: ${productIds.ifEmpty { listOf("None") }.take(6).joinToString(", ")}
                Active SOS Summary: ${activeSosSummary.ifBlank { "No active SOS alerts currently inside AOI" }}
            """.trimIndent()

            val jsonString = runWithFallback(primaryFusionModel, fallbackFusionModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }
            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty adaptive fusion decision."))
            }
            val obj = JSONObject(jsonString)
            val optPct = obj.optInt("opticalWeightPct", 50).coerceIn(0, 100)
            val sarPct = (100 - optPct).coerceIn(0, 100)
            val strategy = obj.optString("fusionStrategyTitle").trim()
                .ifBlank { if (optPct <= 35) "SAR-Dominant Adaptive Fusion" else if (optPct >= 65) "Optical-Led Adaptive Fusion" else "Balanced Dual-Sensor Adaptive Fusion" }
            val rationale = obj.optString("aiWeightRationale").trim()
            val brief = obj.optString("operationalBrief").trim()
            if (rationale.isBlank() && brief.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an incomplete adaptive fusion output."))
            }
            Result.success(
                AdaptiveFusionRecommendation(
                    opticalWeightPct = optPct,
                    sarWeightPct = sarPct,
                    fusionStrategyTitle = strategy,
                    aiWeightRationale = rationale,
                    operationalBrief = brief
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI adaptive optical+SAR fusion failed", e)
            Result.failure(e)
        }
    }
}
