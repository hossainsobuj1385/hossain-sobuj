package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiImageResolution
import com.example.data.AiModelMode
import com.example.data.AiPersona
import com.example.data.AiRepository
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "AiViewModel"

data class ChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val modelLabel: String = "",
    val isStreaming: Boolean = false
)

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(val bitmap: Bitmap, val resolutionLabel: String, val prompt: String) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

data class AiUiState(
    val selectedMode: AiModelMode = AiModelMode.GENERAL,
    val selectedPersona: AiPersona = AiPersona.STUDY_COACH,
    val messages: List<ChatMessage> = listOf(
        ChatMessage(
            id = "welcome",
            isUser = false,
            text = "হ্যালো! আমি Hossain Sobuj এআই সহায়ক। পড়াশোনা, চাকরির প্রস্তুতি, কনটেন্ট আইডিয়া বা জটিল যেকোনো প্রশ্ন আমাকে বাংলায় লিখুন।",
            modelLabel = AiModelMode.GENERAL.labelBn
        )
    ),
    val isGeneratingText: Boolean = false,
    val chatError: String? = null,
    val selectedResolution: AiImageResolution = AiImageResolution.SIZE_1K,
    val imageState: ImageGenUiState = ImageGenUiState.Idle
)

class AiViewModel(private val aiRepository: AiRepository = AiRepository()) : ViewModel() {

    private val _uiState = MutableStateFlow(AiUiState())
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private val history = mutableListOf<Content>()

    fun selectMode(mode: AiModelMode) {
        _uiState.update { it.copy(selectedMode = mode, chatError = null) }
    }

    fun selectPersona(persona: AiPersona) {
        _uiState.update { it.copy(selectedPersona = persona, chatError = null) }
    }

    fun selectResolution(resolution: AiImageResolution) {
        _uiState.update { it.copy(selectedResolution = resolution) }
    }

    fun clearChat() {
        history.clear()
        _uiState.update {
            it.copy(
                messages = listOf(
                    ChatMessage(
                        id = "welcome_${System.currentTimeMillis()}",
                        isUser = false,
                        text = "নতুন চ্যাট শুরু হয়েছে। যেকোনো প্রশ্ন লিখুন!",
                        modelLabel = it.selectedMode.labelBn
                    )
                ),
                chatError = null,
                isGeneratingText = false
            )
        }
    }

    fun sendMessage(userText: String) {
        val clean = userText.trim()
        if (clean.isEmpty() || _uiState.value.isGeneratingText) return

        val mode = _uiState.value.selectedMode
        val persona = _uiState.value.selectedPersona
        val userMsgId = "u_${System.currentTimeMillis()}"
        val botMsgId = "m_${System.currentTimeMillis() + 1}"

        _uiState.update {
            it.copy(
                messages = it.messages +
                    ChatMessage(id = userMsgId, isUser = true, text = clean) +
                    ChatMessage(id = botMsgId, isUser = false, text = "", modelLabel = mode.labelBn, isStreaming = true),
                isGeneratingText = true,
                chatError = null
            )
        }

        val snapshotHistory = history.toList()
        viewModelScope.launch {
            val accumulated = StringBuilder()
            try {
                aiRepository.sendMessageStream(mode, persona, snapshotHistory, clean).collect { delta ->
                    accumulated.append(delta)
                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages.map { msg ->
                                if (msg.id == botMsgId) msg.copy(text = accumulated.toString(), isStreaming = true) else msg
                            }
                        )
                    }
                }
                val finalText = accumulated.toString().trim()
                if (finalText.isNotEmpty()) {
                    history.add(content("user") { text(clean) })
                    history.add(content("model") { text(finalText) })
                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages.map { msg ->
                                if (msg.id == botMsgId) msg.copy(text = finalText, isStreaming = false) else msg
                            },
                            isGeneratingText = false
                        )
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            messages = state.messages.filterNot { it.id == botMsgId },
                            isGeneratingText = false,
                            chatError = "মডেল থেকে কোনো উত্তর আসেনি। আবার চেষ্টা করুন।"
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.filterNot { it.id == botMsgId && it.text.isEmpty() }
                            .map { if (it.id == botMsgId) it.copy(isStreaming = false) else it },
                        isGeneratingText = false,
                        chatError = "উত্তর আসতে বেশি সময় লেগেছে। দ্রুত মোড (Flash-Lite) দিয়ে চেষ্টা করুন।"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat failed", e)
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.filterNot { it.id == botMsgId && it.text.isEmpty() }
                            .map { if (it.id == botMsgId) it.copy(isStreaming = false) else it },
                        isGeneratingText = false,
                        chatError = e.localizedMessage ?: "AI রেসপন্স ব্যর্থ হয়েছে।"
                    )
                }
            }
        }
    }

    fun generateImage(promptText: String) {
        val clean = promptText.trim()
        if (clean.isEmpty()) {
            _uiState.update { it.copy(imageState = ImageGenUiState.Error("ছবির বর্ণনা (Prompt) লিখুন।")) }
            return
        }
        val resolution = _uiState.value.selectedResolution
        _uiState.update { it.copy(imageState = ImageGenUiState.Loading) }
        viewModelScope.launch {
            try {
                val bitmap = aiRepository.generateImage(clean, resolution)
                _uiState.update {
                    it.copy(imageState = ImageGenUiState.Success(bitmap, resolution.label, clean))
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out", e)
                _uiState.update {
                    it.copy(imageState = ImageGenUiState.Error("৬০ সেকেন্ডে ছবি তৈরি হয়নি। আবার চেষ্টা করুন।"))
                }
            } catch (e: QuotaExceededException) {
                Log.e(TAG, "Image quota exceeded", e)
                _uiState.update {
                    it.copy(imageState = ImageGenUiState.Error("কোটা সীমা শেষ। Blaze প্ল্যান বা পরে আবার চেষ্টা করুন।"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed", e)
                _uiState.update {
                    it.copy(imageState = ImageGenUiState.Error(e.localizedMessage ?: "ছবি তৈরি ব্যর্থ হয়েছে।"))
                }
            }
        }
    }

    companion object {
        fun provideFactory(): ViewModelProvider.Factory = viewModelFactory {
            initializer { AiViewModel(AiRepository()) }
        }
    }
}
