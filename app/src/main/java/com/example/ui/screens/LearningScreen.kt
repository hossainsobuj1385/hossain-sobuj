package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.LinkHelpers
import com.example.data.BookmarkItem
import com.example.data.ChapterItem
import com.example.ui.MainUiState
import com.example.ui.components.BookmarkIconButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ReportDialog
import com.example.ui.components.SafeMarkdownText
import com.example.ui.components.StatusBadge
import com.example.ui.components.openSafeHttpsUrl

@Composable
fun LearningScreen(
    state: MainUiState,
    initialSectionIndex: Int,
    bookmarks: List<BookmarkItem>,
    onToggleBookmark: (String, String, String, String) -> Unit,
    onOpenComments: (String, String, String) -> Unit,
    onSubmitReport: (String, String, String, String) -> Unit,
    onRecordStat: (String, String) -> Unit
) {
    val context = LocalContext.current
    var sectionTab by remember(initialSectionIndex) { mutableIntStateOf(initialSectionIndex.coerceIn(0, 1)) }
    val activeSectionSlug = if (sectionTab == 0) "learning" else "creator"

    val subsections = remember(state.subsections, activeSectionSlug) {
        if (activeSectionSlug == "learning") {
            state.subsections.filter { it.sectionId == "learning" }
        } else emptyList()
    }
    var selectedSubId by remember(activeSectionSlug) { mutableStateOf<String?>(null) }
    var reportTarget by remember { mutableStateOf<ChapterItem?>(null) }

    val filteredChapters = remember(state.chapters, activeSectionSlug, selectedSubId) {
        state.chapters.filter { ch ->
            ch.sectionId == activeSectionSlug &&
                (selectedSubId == null || ch.subsectionId == selectedSubId)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = sectionTab) {
            Tab(
                selected = sectionTab == 0,
                onClick = { sectionTab = 0 },
                text = { Text("শেখা (Learning)") },
                modifier = Modifier.testTag("tab_learning")
            )
            Tab(
                selected = sectionTab == 1,
                onClick = { sectionTab = 1 },
                text = { Text("ক্রিয়েটর (Creator)") },
                modifier = Modifier.testTag("tab_creator")
            )
        }

        if (subsections.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedSubId == null,
                        onClick = { selectedSubId = null },
                        label = { Text("সব বিষয়") }
                    )
                }
                items(subsections, key = { it.id }) { sub ->
                    FilterChip(
                        selected = selectedSubId == sub.id,
                        onClick = { selectedSubId = sub.id },
                        label = { Text(sub.title) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (filteredChapters.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.MenuBook,
                        title = "এই সেকশনে এখনো অধ্যায় নেই",
                        subtitle = "অ্যাডমিন প্যানেল থেকে নতুন অধ্যায় যোগ করুন বা প্রাথমিক ডেটা সিড করুন।"
                    )
                }
            } else {
                items(filteredChapters, key = { it.id }) { chapter ->
                    val saved = bookmarks.any { it.itemId == chapter.id }
                    val chapterResources = state.resources.filter { it.chapterId == chapter.id }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(chapter.title, style = MaterialTheme.typography.titleLarge)
                                    if (chapter.tags.isNotEmpty()) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            chapter.tags.take(3).forEach { tag ->
                                                StatusBadge(tag, MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f), MaterialTheme.colorScheme.onPrimaryContainer)
                                            }
                                        }
                                    }
                                }
                                BookmarkIconButton(
                                    isSaved = saved,
                                    onClick = { onToggleBookmark(chapter.id, "chapter", chapter.title, chapter.creatorName) }
                                )
                            }

                            if (chapter.markdownBody.isNotBlank()) {
                                SafeMarkdownText(markdown = chapter.markdownBody)
                            }

                            // Creator Reference / Source Card
                            if (chapter.creatorName.isNotBlank() || chapter.creatorSourceUrl.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                            Icon(Icons.Default.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                            Column {
                                                Text("মূল সূত্র / ক্রিয়েটর", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(chapter.creatorName.ifBlank { "Verified Source" }, style = MaterialTheme.typography.labelLarge)
                                            }
                                        }
                                        if (chapter.creatorSourceUrl.startsWith("https://")) {
                                            OutlinedButton(onClick = {
                                                onRecordStat(chapter.id, "clicks")
                                                openSafeHttpsUrl(context, chapter.creatorSourceUrl)
                                            }) {
                                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("খুলুন")
                                            }
                                        }
                                    }
                                }
                            }

                            // Linked PDF / Video / Telegram / WhatsApp Resources
                            if (chapterResources.isNotEmpty()) {
                                HorizontalDivider()
                                chapterResources.forEach { res ->
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("${res.resourceType.uppercase()}: ${res.title}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (res.primaryUrl.startsWith("https://")) {
                                                Button(onClick = {
                                                    onRecordStat(res.id, "downloads")
                                                    val target = if (res.resourceType == "pdf") LinkHelpers.toDrivePreviewUrl(res.primaryUrl) else res.primaryUrl
                                                    openSafeHttpsUrl(context, target)
                                                }) {
                                                    Icon(
                                                        if (res.resourceType == "video") Icons.Default.PlayCircle else Icons.Default.Download,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(6.dp))
                                                    Text(if (res.resourceType == "video") "ভিডিও দেখুন" else "PDF দেখুন")
                                                }
                                            }
                                            if (res.telegramUrl.startsWith("https://")) {
                                                OutlinedButton(onClick = {
                                                    onRecordStat(res.id, "clicks")
                                                    openSafeHttpsUrl(context, res.telegramUrl)
                                                }) { Text("Telegram") }
                                            }
                                            if (res.whatsappUrl.startsWith("https://")) {
                                                OutlinedButton(onClick = {
                                                    onRecordStat(res.id, "clicks")
                                                    openSafeHttpsUrl(context, res.whatsappUrl)
                                                }) { Text("WhatsApp") }
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(onClick = {
                                    onRecordStat(chapter.id, "views")
                                    onOpenComments(chapter.id, chapter.title, "chapter")
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.Comment, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("মতামত")
                                }
                                IconButton(onClick = { reportTarget = chapter }) {
                                    Icon(Icons.Default.Flag, contentDescription = "Report broken link", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    reportTarget?.let { target ->
        ReportDialog(
            itemTitle = target.title,
            onDismiss = { reportTarget = null },
            onSubmit = { reason, details -> onSubmitReport(target.id, "chapter", reason, details) }
        )
    }
}
