package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.LinkHelpers
import com.example.data.BookmarkItem
import com.example.ui.MainUiState
import com.example.ui.components.BookmarkIconButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ReportDialog
import com.example.ui.components.SafeMarkdownText
import com.example.ui.components.StatusBadge
import com.example.ui.components.computeJobDeadlineBadge
import com.example.ui.components.openSafeHttpsUrl
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
fun ResourcesHubScreen(
    state: MainUiState,
    initialSubTab: Int,
    bookmarks: List<BookmarkItem>,
    onToggleBookmark: (String, String, String, String) -> Unit,
    onOpenComments: (String, String, String) -> Unit,
    onSubmitReport: (String, String, String, String) -> Unit,
    onRecordStat: (String, String) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 5)) }
    var jobCategory by remember { mutableStateOf("all") }
    var reportPayload by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    val tabTitles = listOf("চাকরি", "ফ্রি ইনকাম", "প্রম্পট", "সার্ভিস", "পেজ ও চ্যানেল", "বুকমার্ক")

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            tabTitles.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> { // Jobs
                    item {
                        val cats = listOf("all" to "সব", "govt" to "সরকারি", "bank" to "ব্যাংক", "private" to "বেসরকারি", "ngo" to "NGO", "teacher" to "শিক্ষক", "defense" to "প্রতিরক্ষা")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(cats) { (key, label) ->
                                FilterChip(selected = jobCategory == key, onClick = { jobCategory = key }, label = { Text(label) })
                            }
                        }
                    }
                    val list = state.jobs.filter { jobCategory == "all" || it.category == jobCategory }
                    if (list.isEmpty()) {
                        item { EmptyStateCard(Icons.Default.WorkOutline, "কোনো চাকরি পাওয়া যায়নি", "অন্য ক্যাটেগরি নির্বাচন করুন বা অ্যাডমিন থেকে যোগ করুন।") }
                    } else {
                        items(list, key = { it.id }) { job ->
                            val saved = bookmarks.any { it.itemId == job.id }
                            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(job.title, style = MaterialTheme.typography.titleMedium)
                                            Text(job.organization, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        BookmarkIconButton(
                                            isSaved = saved,
                                            onClick = {
                                                onToggleBookmark(job.id, "job", job.title, job.organization)
                                            }
                                        )
                                    }
                                    val badge = remember(job.deadline) { computeJobDeadlineBadge(job.deadline) }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusBadge(badge.label, badge.containerColor, badge.contentColor)
                                        if (job.salary.isNotBlank()) StatusBadge(job.salary, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    }
                                    if (job.eligibility.isNotBlank()) Text("যোগ্যতা: ${job.eligibility}", style = MaterialTheme.typography.bodySmall)
                                    if (job.ageLimit.isNotBlank()) Text("বয়সসীমা: ${job.ageLimit}", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (job.applyUrl.startsWith("https://")) {
                                            Button(onClick = {
                                                onRecordStat(job.id, "clicks")
                                                openSafeHttpsUrl(context, job.applyUrl)
                                            }) { Text("আবেদন") }
                                        }
                                        if (job.circularUrl.startsWith("https://")) {
                                            OutlinedButton(onClick = {
                                                onRecordStat(job.id, "downloads")
                                                openSafeHttpsUrl(context, job.circularUrl)
                                            }) { Text("সার্কুলার") }
                                        }
                                        IconButton(onClick = {
                                            onRecordStat(job.id, "views")
                                            onOpenComments(job.id, job.title, "job")
                                        }) {
                                            Icon(Icons.AutoMirrored.Filled.Comment, contentDescription = "Comments", tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { reportPayload = Triple(job.id, "job", job.title) }) {
                                            Icon(Icons.Default.Flag, contentDescription = "Report", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> { // Free Income Sites
                    item {
                        Surface(
                            color = WarningAmber.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber)
                                Text(
                                    "আয়ের নিশ্চয়তা নেই, আগে টাকা দেবেন না।",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = WarningAmber
                                )
                            }
                        }
                    }
                    items(state.incomeSites, key = { it.id }) { site ->
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(site.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    StatusBadge(
                                        text = if (site.riskLabel == "verified") "যাচাইকৃত" else "সতর্কতা",
                                        containerColor = if (site.riskLabel == "verified") SuccessGreen.copy(alpha = 0.15f) else WarningAmber.copy(alpha = 0.15f),
                                        contentColor = if (site.riskLabel == "verified") SuccessGreen else WarningAmber
                                    )
                                }
                                Text("কাজের ধরন: ${site.workType}", style = MaterialTheme.typography.bodyMedium)
                                if (site.paymentMethods.isNotBlank()) Text("পেমেন্ট: ${site.paymentMethods} | সর্বনিম্ন: ${site.minWithdrawal}", style = MaterialTheme.typography.bodySmall)
                                Text(if (site.worksFromBangladesh) "বাংলাদেশ থেকে কাজ করা যায়: হ্যাঁ" else "বাংলাদেশ সীমাবদ্ধ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                if (site.howTo.isNotBlank()) Text(site.howTo, style = MaterialTheme.typography.bodySmall)
                                if (site.referralDisclosure.isNotBlank()) Text("ডিসক্লোজার: ${site.referralDisclosure}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        onRecordStat(site.id, "clicks")
                                        openSafeHttpsUrl(context, site.link)
                                    }) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("ভিজিট করুন")
                                    }
                                    OutlinedButton(onClick = { reportPayload = Triple(site.id, "income_site", site.name) }) {
                                        Text("এটা প্রতারণা", color = DangerRed)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> { // Prompts
                    items(state.prompts, key = { it.id }) { prompt ->
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(prompt.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    StatusBadge(prompt.category, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                                if (LinkHelpers.isSafeHttpsUrl(prompt.sampleImageUrl) && prompt.sampleImageUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = prompt.sampleImageUrl,
                                        contentDescription = prompt.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(12.dp))
                                    )
                                }
                                Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(prompt.promptText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                                }
                                Button(onClick = {
                                    copyToClipboard(context, prompt.title, prompt.promptText)
                                    onRecordStat(prompt.id, "copies")
                                    onShowToast("প্রম্পট কপি করা হয়েছে!")
                                }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("প্রম্পট কপি করুন")
                                }
                            }
                        }
                    }
                }

                3 -> { // Services
                    items(state.services, key = { it.id }) { svc ->
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(svc.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    StatusBadge(svc.price, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                Text(svc.description, style = MaterialTheme.typography.bodyMedium)
                                // Show testimonial strictly ONLY if admin checked customer consent!
                                if (svc.customerConsent && svc.testimonial.isNotBlank()) {
                                    Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Text("“${svc.testimonial}” — গ্রাহকের সম্মতিতে প্রকাশিত", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                                    }
                                }
                                if (svc.contactUrl.startsWith("https://")) {
                                    Button(onClick = { openSafeHttpsUrl(context, svc.contactUrl) }) {
                                        Text("যোগাযোগ করুন (WhatsApp / Telegram)")
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> { // Static Pages & Channels
                    items(state.staticPages, key = { it.id }) { page ->
                        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(page.title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                SafeMarkdownText(markdown = page.content)
                            }
                        }
                    }
                    items(state.channels, key = { it.id }) { ch ->
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.name, style = MaterialTheme.typography.titleSmall)
                                    Text(ch.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                OutlinedButton(onClick = { openSafeHttpsUrl(context, ch.url) }) { Text("যোগ দিন") }
                            }
                        }
                    }
                }

                5 -> { // Bookmarks
                    if (bookmarks.isEmpty()) {
                        item { EmptyStateCard(Icons.Default.Bookmark, "কোনো বুকমার্ক নেই", "পছন্দের অধ্যায় বা চাকরি বুকমার্ক করে রাখুন।") }
                    } else {
                        items(bookmarks, key = { it.id }) { bm ->
                            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.title, style = MaterialTheme.typography.titleSmall)
                                        Text(bm.subtitle.ifBlank { bm.itemType }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    BookmarkIconButton(
                                        isSaved = true,
                                        onClick = {
                                            onToggleBookmark(bm.itemId, bm.itemType, bm.title, bm.subtitle)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    reportPayload?.let { (itemId, itemType, title) ->
        ReportDialog(
            itemTitle = title,
            onDismiss = { reportPayload = null },
            onSubmit = { reason, details -> onSubmitReport(itemId, itemType, reason, details) }
        )
    }
}
