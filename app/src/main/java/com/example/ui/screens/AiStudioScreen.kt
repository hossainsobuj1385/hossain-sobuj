package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AiImageResolution
import com.example.data.AiModelMode
import com.example.data.AiPersona
import com.example.ui.AiViewModel
import com.example.ui.ImageGenUiState
import com.example.ui.components.SafeMarkdownText
import com.example.ui.components.StatusBadge

@Composable
fun AiStudioScreen(aiViewModel: AiViewModel) {
    val state by aiViewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text("AI চ্যাটবট") },
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("ai_tab_chat")
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text("ইমেজ স্টুডিও") },
                icon = { Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("ai_tab_image")
            )
        }

        if (activeTab == 0) {
            AiChatContent(
                aiViewModel = aiViewModel,
                selectedMode = state.selectedMode,
                selectedPersona = state.selectedPersona,
                messages = state.messages,
                isGenerating = state.isGeneratingText,
                error = state.chatError
            )
        } else {
            AiImageStudioContent(
                selectedResolution = state.selectedResolution,
                imageState = state.imageState,
                onSelectResolution = aiViewModel::selectResolution,
                onGenerate = aiViewModel::generateImage
            )
        }
    }
}

@Composable
private fun AiChatContent(
    aiViewModel: AiViewModel,
    selectedMode: AiModelMode,
    selectedPersona: AiPersona,
    messages: List<com.example.ui.ChatMessage>,
    isGenerating: Boolean,
    error: String?
) {
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Model Selector Row (Fast / General / Interactive / Deep Think)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(AiModelMode.entries) { mode ->
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { aiViewModel.selectMode(mode) },
                    leadingIcon = if (mode.useHighThinking) {
                        { Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    label = { Text(mode.labelBn) },
                    modifier = Modifier.testTag("ai_model_${mode.name.lowercase()}")
                )
            }
            item {
                IconButton(onClick = { aiViewModel.clearChat() }, modifier = Modifier.testTag("clear_chat_btn")) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "Clear chat")
                }
            }
        }

        // System Persona Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(AiPersona.entries) { persona ->
                FilterChip(
                    selected = selectedPersona == persona,
                    onClick = { aiViewModel.selectPersona(persona) },
                    label = { Text(persona.labelBn) }
                )
            }
        }

        // Message Thread
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (msg.isUser) 16.dp else 4.dp,
                            bottomEnd = if (msg.isUser) 4.dp else 16.dp
                        ),
                        color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.widthIn(max = 310.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!msg.isUser && msg.modelLabel.isNotBlank()) {
                                Text(
                                    text = msg.modelLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (msg.isStreaming && msg.text.isEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text("চিন্তা করছে...", style = MaterialTheme.typography.bodySmall)
                                }
                            } else if (msg.isUser) {
                                Text(msg.text, color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.bodyMedium)
                            } else {
                                SafeMarkdownText(markdown = msg.text)
                            }
                        }
                    }
                }
            }
        }

        if (error != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(error, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }

        // Composer Row
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text("বাংলা বা ইংরেজিতে প্রশ্ন লিখুন...") },
                shape = RoundedCornerShape(16.dp),
                maxLines = 3,
                modifier = Modifier.weight(1f).testTag("ai_chat_input")
            )
            IconButton(
                onClick = {
                    val toSend = inputText
                    inputText = ""
                    aiViewModel.sendMessage(toSend)
                },
                enabled = !isGenerating && inputText.isNotBlank(),
                modifier = Modifier.testTag("ai_send_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send prompt",
                    tint = if (!isGenerating && inputText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
private fun AiImageStudioContent(
    selectedResolution: AiImageResolution,
    imageState: ImageGenUiState,
    onSelectResolution: (AiImageResolution) -> Unit,
    onGenerate: (String) -> Unit
) {
    var prompt by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Nano Banana 3 ইমেজ স্টুডিও", style = MaterialTheme.typography.titleMedium)
                Text("উচ্চমানের কভার ব্যানার, স্টাডি ইলাস্ট্রেশন বা থাম্বনেইল তৈরি করুন (1K / 2K / 4K)।", style = MaterialTheme.typography.bodySmall)
            }
        }

        Text("রেজোলিউশন নির্বাচন করুন", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AiImageResolution.entries.forEach { res ->
                FilterChip(
                    selected = selectedResolution == res,
                    onClick = { onSelectResolution(res) },
                    label = { Text(res.label) },
                    modifier = Modifier.testTag("image_size_${res.label.lowercase()}")
                )
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = { Text("ছবির বর্ণনা (Prompt)") },
            placeholder = { Text("যেমন: A minimalist Scandinavian study room with warm sunlight and green plants") },
            shape = RoundedCornerShape(14.dp),
            minLines = 3,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth().testTag("image_prompt_input")
        )

        Button(
            onClick = { onGenerate(prompt) },
            enabled = imageState !is ImageGenUiState.Loading && prompt.isNotBlank(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("generate_image_btn")
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("ছবি তৈরি করুন (${selectedResolution.label})")
        }

        when (val s = imageState) {
            ImageGenUiState.Idle -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth().height(180.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("প্রম্পট লিখে তৈরি বাটনে ট্যাপ করুন", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            ImageGenUiState.Loading -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth().height(200.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator()
                            Text("ছবি তৈরি হচ্ছে... (৩০–৬০ সেকেন্ড লাগতে পারে)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            is ImageGenUiState.Success -> {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge("তৈরি হয়েছে • ${s.resolutionLabel}", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        Image(
                            bitmap = s.bitmap.asImageBitmap(),
                            contentDescription = s.prompt,
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }
            is ImageGenUiState.Error -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = s.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}
