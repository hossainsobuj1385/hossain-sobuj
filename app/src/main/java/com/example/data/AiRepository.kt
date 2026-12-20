package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

enum class AiModelMode(
    val modelName: String,
    val labelBn: String,
    val labelEn: String,
    val subtitleBn: String,
    val useHighThinking: Boolean = false
) {
    FAST("gemini-3.5-flash-lite", "দ্রুত (Flash-Lite)", "Fast (Flash-Lite)", "কম সময় ও দ্রুত উত্তর"),
    GENERAL("gemini-helium", "সাধারণ (Helium)", "General (Helium)", "দৈনন্দিন প্রশ্ন ও বাংলা ব্যাখ্যা"),
    INTERACTIVE("gemini-4-neon", "জটিল (Neon)", "Interactive (Neon)", "বিস্তারিত বিশ্লেষণ ও গাইড"),
    DEEP_THINK("gemini-4-carbon", "গভীর চিন্তা (Carbon)", "Deep Think (Carbon)", "সর্বোচ্চ যুক্তি ও ThinkingLevel.HIGH", useHighThinking = true)
}

enum class AiPersona(val labelBn: String, val labelEn: String, val systemInstruction: String) {
    STUDY_COACH(
        "শিক্ষক",
        "Study Coach",
        "You are a warm, accurate Bengali-first teacher for Bangladeshi students (HSC, BCS, Primary Teacher, Bank exams). Reply clearly in simple Bengali unless the user asks in English. Format answers cleanly with short bullet points."
    ),
    JOB_MENTOR(
        "চাকরি মেন্টর",
        "Job Mentor",
        "You are a practical career and exam preparation mentor in Bangladesh. Help users prepare CVs, viva answers, syllabus plans, and exam strategies in clear Bengali. Never guarantee employment or suggest paying fees to dubious sites."
    ),
    CREATOR_GUIDE(
        "ক্রিয়েটর সহায়ক",
        "Creator Helper",
        "You are a helpful content creator assistant. Generate YouTube scripts, hooks, SEO titles, thumbnail ideas, and prompts in simple Bengali while reminding creators to credit original sources."
    ),
    GENERAL(
        "সাধারণ সহায়ক",
        "General Assistant",
        "You are the friendly AI assistant inside the Hossain Sobuj learning platform. Respond concisely and helpfully in simple Bengali by default."
    )
}

enum class AiImageResolution(val label: String, val sdkSize: ImageSize) {
    SIZE_1K("1K", ImageSize.SIZE_1K),
    SIZE_2K("2K", ImageSize.SIZE_2K),
    SIZE_4K("4K", ImageSize.SIZE_4K)
}

class AiRepository {

    private fun buildTextModel(mode: AiModelMode, persona: AiPersona): GenerativeModel {
        val config = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = when {
                    mode.useHighThinking -> ThinkingLevel.HIGH
                    mode == AiModelMode.FAST -> ThinkingLevel.MINIMAL
                    else -> ThinkingLevel.LOW
                }
            }
            // Note: Do NOT set maxOutputTokens when ThinkingLevel.HIGH is enabled on gemini-4-carbon.
        }
        return Firebase.ai.generativeModel(
            modelName = mode.modelName,
            generationConfig = config,
            systemInstruction = content { text(persona.systemInstruction) }
        )
    }

    private fun buildFallbackModel(persona: AiPersona): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = AiModelMode.FAST.modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content { text(persona.systemInstruction) }
        )

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    fun sendMessageStream(
        mode: AiModelMode,
        persona: AiPersona,
        history: List<Content>,
        userMessage: String
    ): Flow<String> = flow {
        val primary = buildTextModel(mode, persona)
        val fallback = buildFallbackModel(persona)

        // Attempt primary model with split timeout
        var emittedAny = false
        val primaryFailedTransiently: Boolean = try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primary.startChat(history = history)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emittedAny = true
                        emit(delta)
                    }
                }
            }
            false
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (emittedAny) {
                Log.w(TAG, "Primary AI (${mode.modelName}) timed out mid-stream; keeping partial answer", e)
                throw e
            }
            Log.w(TAG, "Primary AI (${mode.modelName}) timed out; falling back to flash-lite", e)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e) || mode == AiModelMode.FAST || emittedAny) {
                Log.e(TAG, "Non-transient or mid-stream AI error on ${mode.modelName}", e)
                throw e
            }
            Log.w(TAG, "Transient AI error on ${mode.modelName}; falling back to flash-lite", e)
            true
        }

        if (primaryFailedTransiently && !emittedAny && mode != AiModelMode.FAST) {
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallback.startChat(history = history)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        emit(delta)
                    }
                }
            }
        }
    }

    suspend fun generateImage(
        prompt: String,
        resolution: AiImageResolution
    ): Bitmap {
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            imageConfig = ImageConfig.builder()
                .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                .setImageSize(resolution.sdkSize)
                .build()
        }
        val imageModel = Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-3",
            generationConfig = config
        )
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(prompt)
            val part = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            part?.image ?: throw IllegalStateException("মডেল কোনো ছবি রিটার্ন করেনি।")
        }
    }
}
