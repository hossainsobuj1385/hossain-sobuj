package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppConfig
import com.example.data.AppLanguage
import com.example.ui.MainUiState
import com.example.ui.components.AdSlotCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeading
import com.example.ui.components.StatusBadge
import com.example.ui.components.computeJobDeadlineBadge
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.theme.ModuleCreator
import com.example.ui.theme.ModuleIncome
import com.example.ui.theme.ModuleJobs
import com.example.ui.theme.ModuleLearning
import com.example.ui.theme.ModulePrompt
import com.example.ui.theme.ModuleService

private data class HomeQuickTile(
    val titleBn: String,
    val titleEn: String,
    val subtitleBn: String,
    val icon: ImageVector,
    val accent: Color,
    val targetTab: Int,
    val subTab: Int = 0
)

@Composable
fun HomeScreen(
    state: MainUiState,
    language: AppLanguage,
    onSearchChange: (String) -> Unit,
    onNavigate: (mainTab: Int, subTab: Int) -> Unit,
    onAdClick: (String, String) -> Unit
) {
    val context = LocalContext.current
    val isBn = language == AppLanguage.BN

    val quickTiles = listOf(
        HomeQuickTile("শেখা", "Learning", "বাংলা, গণিত, GK", Icons.Default.MenuBook, ModuleLearning, 1, 0),
        HomeQuickTile("চাকরি", "Jobs", "সার্কুলার ও ডেডলাইন", Icons.Default.WorkOutline, ModuleJobs, 2, 0),
        HomeQuickTile("ক্রিয়েটর", "Creator", "রেফারেন্স ও গাইড", Icons.Default.VideoLibrary, ModuleCreator, 1, 1),
        HomeQuickTile("ফ্রি ইনকাম", "Free Income", "যাচাইকৃত তথ্য", Icons.Default.MonetizationOn, ModuleIncome, 2, 1),
        HomeQuickTile("প্রম্পট", "Prompts", "AI কপি লাইব্রেরি", Icons.Default.AutoAwesome, ModulePrompt, 2, 2),
        HomeQuickTile("সার্ভিস", "Services", "যোগাযোগ ও গাইড", Icons.Default.SupportAgent, ModuleService, 2, 3)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Maintenance Banner if enabled
        if (state.settings.maintenanceMode) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (state.staffContext.isStaff)
                            "মেইনটেনেন্স মোড চালু আছে (স্টাফ বাইপাস সক্রিয়)"
                        else
                            "সাইট রক্ষণাবেক্ষণ চলছে — কিছু সুবিধা সাময়িক বন্ধ থাকতে পারে।",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Hero Banner Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(168.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.hero_learning_banner_1797768941339),
                        contentDescription = "Hossain Sobuj Hero",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        StatusBadge(
                            text = if (isBn) "১০০% ফ্রি লার্নিং" else "100% Free",
                            containerColor = Color.White.copy(alpha = 0.22f),
                            contentColor = Color.White
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = AppConfig.APP_NAME,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = if (isBn) "পড়াশোনা, চাকরি ও এআই সহায়ক — এক ঠিকানায়" else "Study, Jobs & AI Studio — All in one place",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.92f),
                            modifier = Modifier.fillMaxWidth(0.75f)
                        )
                    }
                }
            }
        }

        // Global Local Search
        item {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(if (isBn) "অধ্যায়, চাকরি, প্রম্পট খুঁজুন..." else "Search chapters, jobs, prompts...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("home_search_input")
            )
        }

        // Search Results
        if (state.searchQuery.isNotBlank()) {
            item {
                SectionHeading(if (isBn) "সার্চ ফলাফল (${state.searchResults.size})" else "Results (${state.searchResults.size})")
            }
            if (state.searchResults.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.Search,
                        title = if (isBn) "কিছু পাওয়া যায়নি" else "No matches found",
                        subtitle = if (isBn) "অন্য কোনো শব্দ দিয়ে চেষ্টা করুন।" else "Try another keyword."
                    )
                }
            } else {
                items(state.searchResults, key = { "${it.type}_${it.id}" }) { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable {
                            when (entry.type) {
                                "chapter" -> onNavigate(1, 0)
                                "job" -> onNavigate(2, 0)
                                "income_site" -> onNavigate(2, 1)
                                "prompt" -> onNavigate(2, 2)
                                else -> onNavigate(2, 3)
                            }
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.titleSmall)
                                Text(entry.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(entry.type, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
        }

        // Notice Board Slider
        if (state.notices.isNotEmpty()) {
            item {
                SectionHeading(if (isBn) "নোটিশ বোর্ড" else "Notice Board")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.notices, key = { it.id }) { notice ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
                            modifier = Modifier.width(280.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                                    Text(notice.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(notice.body, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // 6-Section Quick Grid
        item {
            SectionHeading(if (isBn) "সব সেকশন" else "Explore Sections")
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                quickTiles.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { tile ->
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onNavigate(tile.targetTab, tile.subTab) }
                                    .testTag("home_tile_${tile.titleEn.lowercase().replace(" ", "_")}"),
                                shape = RoundedCornerShape(16.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(tile.accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(tile.icon, contentDescription = null, tint = tile.accent, modifier = Modifier.size(22.dp))
                                    }
                                    Column {
                                        Text(
                                            text = if (isBn) tile.titleBn else tile.titleEn,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = tile.subtitleBn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // AI Studio CTA Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate(3, 0) }
                    .testTag("home_ai_cta")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBn) "Gemini AI সহায়ক ও ইমেজ স্টুডিও" else "Gemini AI Chat & Image Studio",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isBn) "বাংলায় প্রশ্ন, গভীর বিশ্লেষণ ও 1K–4K ছবি তৈরি" else "Bangla chat, deep thinking & 1K–4K images",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        // Latest Jobs Preview
        item {
            SectionHeading(
                title = if (isBn) "সর্বশেষ চাকরি" else "Newest Jobs",
                actionLabel = if (isBn) "সব দেখুন" else "See all",
                onAction = { onNavigate(2, 0) }
            )
        }
        if (state.jobs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.WorkOutline,
                    title = if (isBn) "এখনো কোনো সার্কুলার নেই" else "No job posts yet",
                    subtitle = if (isBn) "অ্যাডমিন প্যানেল থেকে প্রাথমিক বাংলা ডেটা সিড করুন।" else "Seed starter data from the Admin Panel."
                )
            }
        } else {
            items(state.jobs.take(3), key = { it.id }) { job ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onNavigate(2, 0) },
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(job.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            val badge = computeJobDeadlineBadge(job.deadline)
                            StatusBadge(badge.label, badge.containerColor, badge.contentColor)
                        }
                        Text(job.organization, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Ad Slot (labeled বিজ্ঞাপন)
        if (state.settings.adsEnabled && state.ads.isNotEmpty()) {
            item {
                AdSlotCard(ad = state.ads.first(), onAdClick = { ad ->
                    onAdClick(ad.id, ad.linkUrl)
                    openSafeHttpsUrl(context, ad.linkUrl)
                })
            }
        }

        // Social Channels Footer
        if (state.channels.isNotEmpty()) {
            item {
                SectionHeading(if (isBn) "আমাদের চ্যানেল" else "Our Channels")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.channels, key = { it.id }) { ch ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable { openSafeHttpsUrl(context, ch.url) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(ch.name, style = MaterialTheme.typography.labelLarge)
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
