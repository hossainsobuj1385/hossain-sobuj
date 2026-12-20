package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.AppConfig
import com.example.core.LinkHelpers
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MediaCompressorCard
import com.example.ui.components.SafeMarkdownText
import com.example.ui.components.StatusBadge
import com.example.ui.theme.DangerRed
import com.example.ui.theme.ModuleCreator
import com.example.ui.theme.ModuleIncome
import com.example.ui.theme.ModuleJobs
import com.example.ui.theme.ModuleLearning
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@Composable
fun AdminScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onBackHome: () -> Unit
) {
    LaunchedEffect(Unit) {
        if (state.staffContext.isStaff) {
            if (viewModel.isAdminSessionExpired()) {
                viewModel.showToast("নিরাপত্তার জন্য ৩০ মিনিট নিষ্ক্রিয় থাকায় অ্যাডমিন সেশন শেষ হয়েছে।")
                viewModel.touchAdminActivity()
                onBackHome()
            } else {
                viewModel.touchAdminActivity()
                viewModel.loadAdminData()
            }
        }
    }

    // Strict Access Gate UI (real enforcement is Firestore rules)
    if (!state.staffContext.isStaff) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                icon = Icons.Default.Shield,
                title = "আপনার অ্যাক্সেস নেই",
                subtitle = "এই অ্যাডমিন প্যানেলটি শুধু অনুমোদিত মালিক (${AppConfig.OWNER_EMAIL}) ও স্টাফদের জন্য।",
                actionLabel = "হোমে ফিরে যান",
                onAction = onBackHome
            )
        }
        return
    }

    var adminTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("ড্যাশবোর্ড", "কন্টেন্ট তৈরি", "মডারেশন", "স্টাফ ও সেটিংস")

    Column(modifier = Modifier.fillMaxSize()) {
        // Role Banner with manual Refresh
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("অ্যাডমিন প্যানেল", style = MaterialTheme.typography.titleMedium)
                        Text(state.userProfile?.email.orEmpty(), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusBadge(state.staffContext.role.badgeBn, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
                    IconButton(onClick = {
                        viewModel.touchAdminActivity()
                        viewModel.refreshAll(initial = false)
                        viewModel.loadAdminData()
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh admin data")
                    }
                }
            }
        }

        ScrollableTabRow(selectedTabIndex = adminTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = adminTab == idx,
                    onClick = { adminTab = idx; viewModel.touchAdminActivity() },
                    text = { Text(label) },
                    modifier = Modifier.testTag("admin_tab_$idx")
                )
            }
        }

        when (adminTab) {
            0 -> AdminDashboardTab(state, viewModel, onQuickCreate = { adminTab = 1 }, onOpenModeration = { adminTab = 2 })
            1 -> AdminContentTab(state, viewModel)
            2 -> AdminModerationTab(state, viewModel)
            3 -> AdminSettingsStaffTab(state, viewModel)
        }
    }
}

@Composable
private fun AdminDashboardTab(
    state: MainUiState,
    viewModel: MainViewModel,
    onQuickCreate: () -> Unit,
    onOpenModeration: () -> Unit
) {
    val pendingComments = state.adminComments.count { it.status == "pending" }
    val pendingReports = state.adminReports.count { it.status == "pending" }
    val blockedUsers = state.adminUsers.count { it.blocked }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 4 Stat Metric Cards
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminStatCard("আজকের Views", state.adminDailyStats.views.toString(), ModuleLearning, Modifier.weight(1f))
                AdminStatCard("Downloads", state.adminDailyStats.downloads.toString(), ModuleJobs, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AdminStatCard("Pending Comments", pendingComments.toString(), ModuleCreator, Modifier.weight(1f))
                AdminStatCard("Pending Reports", pendingReports.toString(), ModuleIncome, Modifier.weight(1f))
            }
        }

        // Daily Stats Visual Bar Chart
        item {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("আজকের অ্যাক্টিভিটি চার্ট (10-Shard মোট)", style = MaterialTheme.typography.titleMedium)
                    val raw = listOf(
                        state.adminDailyStats.views,
                        state.adminDailyStats.downloads,
                        state.adminDailyStats.clicks,
                        state.adminDailyStats.copies
                    )
                    val values = raw.map { it.toFloat().coerceAtLeast(0.4f) }
                    val colors = listOf(ModuleLearning, ModuleJobs, ModuleCreator, ModuleIncome)
                    val maxVal = values.maxOrNull() ?: 1f
                    Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                        val barW = size.width / (values.size * 2f)
                        values.forEachIndexed { idx, v ->
                            val h = (v / maxVal) * size.height * 0.85f
                            val x = (idx * 2f + 0.5f) * barW
                            drawRoundRect(
                                color = colors[idx],
                                topLeft = Offset(x, size.height - h),
                                size = Size(barW, h),
                                cornerRadius = CornerRadius(10f, 10f)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                        listOf("Views (${raw[0]})", "DL (${raw[1]})", "Click (${raw[2]})", "Copy (${raw[3]})").forEach {
                            Text(it, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        // Needs Attention
        item {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("মনোযোগ দরকার", style = MaterialTheme.typography.titleMedium)
                    Text("• মোট অধ্যায়: ${state.chapters.size} | চাকরি: ${state.jobs.size} | প্রম্পট: ${state.prompts.size}", style = MaterialTheme.typography.bodyMedium)
                    Text("• পেন্ডিং কমেন্ট: $pendingComments টি | রিপোর্ট: $pendingReports টি | ব্লকড ইউজার: $blockedUsers জন", style = MaterialTheme.typography.bodyMedium)
                    if (pendingComments > 0 || pendingReports > 0) {
                        OutlinedButton(onClick = onOpenModeration) { Text("মডারেশন কিউ দেখুন") }
                    }
                }
            }
        }

        // Quick Actions + One-Click Starter Seed (Owner)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onQuickCreate, modifier = Modifier.weight(1f)) {
                    Text("নতুন কন্টেন্ট")
                }
                if (state.staffContext.isOwner) {
                    OutlinedButton(onClick = { viewModel.seedStarterData() }, modifier = Modifier.weight(1f).testTag("seed_data_btn")) {
                        Icon(Icons.Default.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ডেটা সিড")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.12f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = accent)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminContentTab(state: MainUiState, viewModel: MainViewModel) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    var contentMode by remember { mutableIntStateOf(0) } // 0=Chapter, 1=Job, 2=Notice, 3=Prompt
    var editingChapterId by remember { mutableStateOf<String?>(null) }

    var sectionId by remember { mutableStateOf("learning") }
    var subsectionId by remember { mutableStateOf("bangla") }
    var jobCategory by remember { mutableStateOf("govt") }

    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var tagsRaw by remember { mutableStateOf("বাংলা") }
    var extra1 by remember { mutableStateOf("") }
    var extra2 by remember { mutableStateOf("") }
    var salary by remember { mutableStateOf("") }
    var ageLimit by remember { mutableStateOf("") }
    var linkUrl by remember { mutableStateOf("") }
    var circularUrl by remember { mutableStateOf("") }
    var publishNow by remember { mutableStateOf(state.staffContext.canPublish) }
    var showPreview by remember { mutableStateOf(false) }

    // Restore saved chapter draft on demand
    val hasDraft = prefs.draftTitle.isNotBlank() || prefs.draftBody.isNotBlank()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            MediaCompressorCard(onToast = viewModel::showToast)
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(0 to "অধ্যায়", 1 to "চাকরি", 2 to "নোটিশ", 3 to "প্রম্পট")) { (i, label) ->
                    FilterChip(
                        selected = contentMode == i,
                        onClick = {
                            contentMode = i
                            editingChapterId = null
                            viewModel.touchAdminActivity()
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
        if (contentMode == 0 && editingChapterId == null && hasDraft && title.isBlank() && body.isBlank()) {
            item {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("আগের সেভ করা ড্রাফট পাওয়া গেছে", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = {
                            title = prefs.draftTitle
                            body = prefs.draftBody
                        }) { Text("লোড করুন") }
                    }
                }
            }
        }
        if (editingChapterId != null) {
            item {
                Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("অধ্যায় এডিট করছেন", style = MaterialTheme.typography.labelLarge)
                        IconButton(onClick = { editingChapterId = null; title = ""; body = ""; extra1 = ""; linkUrl = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel editing")
                        }
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    viewModel.touchAdminActivity()
                    if (contentMode == 0 && editingChapterId == null) viewModel.saveDraft(it, body)
                },
                label = { Text("শিরোনাম") },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            when (contentMode) {
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("সেকশন", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = sectionId == "learning", onClick = { sectionId = "learning" }, label = { Text("শেখা") })
                            FilterChip(selected = sectionId == "creator", onClick = { sectionId = "creator" }, label = { Text("ক্রিয়েটর") })
                        }
                        if (sectionId == "learning") {
                            Text("বিষয় (Subsection)", style = MaterialTheme.typography.labelLarge)
                            val subs = listOf("bangla" to "বাংলা", "english" to "ইংরেজি", "math" to "গণিত", "gk" to "সাধারণ জ্ঞান", "district" to "জেলাভিত্তিক")
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(subs) { (id, label) ->
                                    FilterChip(selected = subsectionId == id, onClick = { subsectionId = id }, label = { Text(label) })
                                }
                            }
                        }
                        OutlinedTextField(value = tagsRaw, onValueChange = { tagsRaw = it }, label = { Text("ট্যাগ (কমা দিয়ে)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = extra1, onValueChange = { extra1 = it }, label = { Text("ক্রিয়েটর নাম (ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = linkUrl, onValueChange = { linkUrl = it }, label = { Text("Google Drive / Source লিংক (https://)") }, modifier = Modifier.fillMaxWidth())
                        if (linkUrl.contains("drive.google.com")) {
                            Text("Preview URL: ${LinkHelpers.toDrivePreviewUrl(linkUrl)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text("মনে রাখুন: Drive ফাইল অবশ্যই 'Anyone with the link' শেয়ার করবেন।", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                        }
                        if (LinkHelpers.isR2DevWarning(linkUrl)) {
                            Text("সতর্কতা: .r2.dev রেট-লিমিটেড; কাস্টম ডোমেইন ব্যবহার করুন।", style = MaterialTheme.typography.labelSmall, color = DangerRed)
                        }
                        OutlinedTextField(
                            value = body,
                            onValueChange = {
                                body = it
                                viewModel.touchAdminActivity()
                                if (editingChapterId == null) viewModel.saveDraft(title, it)
                            },
                            label = { Text("Markdown ব্যাখ্যা") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            FilterChip(selected = showPreview, onClick = { showPreview = !showPreview }, label = { Text("লাইভ প্রিভিউ") })
                        }
                        if (showPreview && body.isNotBlank()) {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                SafeMarkdownText(body, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                }
                1 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ক্যাটেগরি", style = MaterialTheme.typography.labelLarge)
                        val cats = listOf("govt" to "সরকারি", "bank" to "ব্যাংক", "private" to "বেসরকারি", "ngo" to "NGO", "teacher" to "শিক্ষক", "defense" to "প্রতিরক্ষা")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(cats) { (id, label) ->
                                FilterChip(selected = jobCategory == id, onClick = { jobCategory = id }, label = { Text(label) })
                            }
                        }
                        OutlinedTextField(value = extra1, onValueChange = { extra1 = it }, label = { Text("প্রতিষ্ঠানের নাম") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = extra2, onValueChange = { extra2 = it }, label = { Text("শেষ তারিখ (yyyy-MM-dd যেমন 2027-02-28)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = salary, onValueChange = { salary = it }, label = { Text("বেতন স্কেল (ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = ageLimit, onValueChange = { ageLimit = it }, label = { Text("বয়সসীমা (ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = linkUrl, onValueChange = { linkUrl = it }, label = { Text("আবেদন লিংক (https://)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = circularUrl, onValueChange = { circularUrl = it }, label = { Text("সার্কুলার PDF লিংক (https://)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("যোগ্যতা ও বিবরণ") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    }
                }
                2 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = linkUrl, onValueChange = { linkUrl = it }, label = { Text("ব্যানার ছবির লিংক (https:// ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("নোটিশের বিবরণ") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                }
                3 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = extra1, onValueChange = { extra1 = it }, label = { Text("ক্যাটেগরি (শিক্ষা/AI/ডিজাইন)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = linkUrl, onValueChange = { linkUrl = it }, label = { Text("নমুনা ছবির লিংক (https:// ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("প্রম্পট টেক্সট") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (state.staffContext.canPublish) "সরাসরি প্রকাশ (Publish)" else "ড্রাফট হিসেবে সেভ (মডারেটর)")
                Switch(
                    checked = publishNow && state.staffContext.canPublish,
                    onCheckedChange = { if (state.staffContext.canPublish) publishNow = it },
                    enabled = state.staffContext.canPublish
                )
            }
        }
        item {
            Button(
                onClick = {
                    val pub = publishNow && state.staffContext.canPublish
                    viewModel.touchAdminActivity()
                    val onDone: (Boolean) -> Unit = { ok ->
                        if (ok) {
                            editingChapterId = null
                            title = ""; body = ""; extra1 = ""; extra2 = ""; salary = ""; ageLimit = ""; linkUrl = ""; circularUrl = ""
                        }
                    }
                    when (contentMode) {
                        0 -> viewModel.saveChapter(editingChapterId, sectionId, subsectionId, title, body, tagsRaw, extra1, linkUrl, pub, onDone)
                        1 -> viewModel.saveJob(title, extra1, jobCategory, extra2, salary, body, ageLimit, linkUrl, circularUrl, pub, onDone)
                        2 -> viewModel.saveNotice(title, body, linkUrl, "notice", pub, onDone)
                        3 -> viewModel.savePrompt(title, extra1.ifBlank { "শিক্ষা" }, body, linkUrl, pub, onDone)
                    }
                },
                modifier = Modifier.fillMaxWidth().testTag("admin_save_content_btn")
            ) {
                Text(if (editingChapterId != null) "আপডেট করুন" else "সংরক্ষণ করুন")
            }
        }

        // Existing Chapters with Edit & Delete
        item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)); Text("সাম্প্রতিক অধ্যায় (${state.chapters.size})", style = MaterialTheme.typography.titleMedium) }
        items(state.chapters.take(6), key = { it.id }) { ch ->
            Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.title, style = MaterialTheme.typography.titleSmall)
                        StatusBadge(
                            if (ch.published) "Published" else "Draft",
                            if (ch.published) SuccessGreen.copy(alpha = 0.15f) else WarningAmber.copy(alpha = 0.15f),
                            if (ch.published) SuccessGreen else WarningAmber
                        )
                    }
                    Row {
                        IconButton(onClick = {
                            contentMode = 0
                            editingChapterId = ch.id
                            sectionId = ch.sectionId
                            subsectionId = ch.subsectionId
                            title = ch.title
                            body = ch.markdownBody
                            tagsRaw = ch.tags.joinToString(", ")
                            extra1 = ch.creatorName
                            linkUrl = ch.creatorSourceUrl
                            publishNow = ch.published
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit chapter", tint = MaterialTheme.colorScheme.primary)
                        }
                        if (state.staffContext.canDelete) {
                            IconButton(onClick = { viewModel.deleteItem("chapters", ch.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = DangerRed)
                            }
                        }
                    }
                }
            }
        }

        // Existing Jobs quick delete
        if (state.jobs.isNotEmpty() && state.staffContext.canDelete) {
            item { Text("সাম্প্রতিক চাকরি (${state.jobs.size})", style = MaterialTheme.typography.titleMedium) }
            items(state.jobs.take(5), key = { "adm_job_${it.id}" }) { job ->
                Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(job.title, style = MaterialTheme.typography.titleSmall)
                            Text("${job.organization} • ${job.deadline}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { viewModel.deleteItem("jobs", job.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete job", tint = DangerRed)
                        }
                    }
                }
            }
        }
    }
}
