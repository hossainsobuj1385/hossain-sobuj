package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppConfig
import com.example.core.friendlyBnError
import com.example.data.AdBanner
import com.example.data.AppLanguage
import com.example.data.AppRepository
import com.example.data.AppSettings
import com.example.data.AuditLog
import com.example.data.BookmarkItem
import com.example.data.ChannelLink
import com.example.data.ChapterItem
import com.example.data.CommentItem
import com.example.data.IncomeSite
import com.example.data.JobPost
import com.example.data.NoticeItem
import com.example.data.PreferencesStore
import com.example.data.PromptItem
import com.example.data.ReportItem
import com.example.data.ResourceItem
import com.example.data.SearchEntry
import com.example.data.SectionItem
import com.example.data.ServiceItem
import com.example.data.StaffContext
import com.example.data.StaffMember
import com.example.data.StaticPage
import com.example.data.StatsCounter
import com.example.data.SubsectionItem
import com.example.data.UserPrefs
import com.example.data.UserProfile
import com.example.ui.theme.AppColorTheme
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val toastMessage: String? = null,
    val userProfile: UserProfile? = null,
    val staffContext: StaffContext = StaffContext(),
    val settings: AppSettings = AppSettings(),
    val sections: List<SectionItem> = emptyList(),
    val subsections: List<SubsectionItem> = emptyList(),
    val chapters: List<ChapterItem> = emptyList(),
    val resources: List<ResourceItem> = emptyList(),
    val jobs: List<JobPost> = emptyList(),
    val prompts: List<PromptItem> = emptyList(),
    val services: List<ServiceItem> = emptyList(),
    val incomeSites: List<IncomeSite> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
    val ads: List<AdBanner> = emptyList(),
    val channels: List<ChannelLink> = emptyList(),
    val staticPages: List<StaticPage> = emptyList(),
    val searchQuery: String = "",
    // Comments for currently opened item
    val activeCommentItemId: String? = null,
    val activeCommentTitle: String = "",
    val activeCommentItemType: String = "chapter",
    val activeComments: List<CommentItem> = emptyList(),
    val isCommentsLoading: Boolean = false,
    // Admin panel state
    val adminDailyStats: StatsCounter = StatsCounter(),
    val adminComments: List<CommentItem> = emptyList(),
    val adminReports: List<ReportItem> = emptyList(),
    val adminStaff: List<StaffMember> = emptyList(),
    val adminAuditLogs: List<AuditLog> = emptyList(),
    val adminUsers: List<UserProfile> = emptyList(),
    val adminExportJson: String? = null,
    val lastAdminActivityMs: Long = System.currentTimeMillis()
) {
    val searchResults: List<SearchEntry>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return emptyList()
            val all = buildList {
                chapters.forEach { add(SearchEntry(it.id, it.title, "chapter", it.creatorName.ifBlank { "অধ্যায়" }, it.tags.joinToString(" "))) }
                jobs.forEach { add(SearchEntry(it.id, it.title, "job", it.organization, it.category)) }
                prompts.forEach { add(SearchEntry(it.id, it.title, "prompt", it.category, it.promptText.take(120))) }
                services.forEach { add(SearchEntry(it.id, it.title, "service", it.price)) }
                incomeSites.forEach { add(SearchEntry(it.id, it.name, "income_site", it.workType)) }
            }
            return all.filter {
                it.title.lowercase().contains(q) ||
                    it.subtitle.lowercase().contains(q) ||
                    it.tags.lowercase().contains(q)
            }.take(25)
        }
}

class MainViewModel(
    private val repository: AppRepository,
    private val preferencesStore: PreferencesStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val prefs: StateFlow<UserPrefs> = preferencesStore.prefsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UserPrefs()
    )

    val bookmarks: StateFlow<List<BookmarkItem>> = repository.observeBookmarks()
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private var commentsJob: Job? = null

    init {
        refreshAll(initial = true)
    }

    fun refreshAll(initial: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = initial, isRefreshing = !initial, errorMessage = null) }
            val profile = repository.ensureUserProfile().getOrNull()
            val staff = repository.loadStaffContext().getOrDefault(StaffContext())
            val includeDrafts = staff.isStaff

            val settings = repository.fetchPublicSettings().getOrDefault(AppSettings())
            val sections = repository.fetchSections(includeDrafts).getOrDefault(emptyList()).sortedBy { it.order }
            val subsections = repository.fetchSubsections(includeDrafts).getOrDefault(emptyList()).sortedBy { it.order }
            val chapters = repository.fetchChapters(includeDrafts).getOrDefault(emptyList()).sortedBy { it.order }
            val resources = repository.fetchResources(includeDrafts).getOrDefault(emptyList())
            val jobs = repository.fetchJobs(includeDrafts).getOrDefault(emptyList())
            val prompts = repository.fetchPrompts(includeDrafts).getOrDefault(emptyList())
            val services = repository.fetchServices(includeDrafts).getOrDefault(emptyList())
            val incomeSites = repository.fetchIncomeSites(includeDrafts).getOrDefault(emptyList())
            val notices = repository.fetchNotices(includeDrafts).getOrDefault(emptyList())
            val ads = repository.fetchAds(includeInactive = staff.canManageAds).getOrDefault(emptyList())
            val channels = repository.fetchChannels(includeDrafts).getOrDefault(emptyList()).sortedBy { it.order }
            val pages = repository.fetchStaticPages(includeDrafts).getOrDefault(emptyList())

            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    userProfile = profile ?: it.userProfile,
                    staffContext = staff,
                    settings = settings,
                    sections = sections,
                    subsections = subsections,
                    chapters = chapters,
                    resources = resources,
                    jobs = jobs,
                    prompts = prompts,
                    services = services,
                    incomeSites = incomeSites,
                    notices = notices,
                    ads = ads,
                    channels = channels,
                    staticPages = pages
                )
            }
            if (staff.isStaff) loadAdminData()
        }
    }

    fun loadAdminData() {
        val staff = _uiState.value.staffContext
        if (!staff.isStaff) return
        viewModelScope.launch {
            val stats = repository.fetchDailyStatsTotal().getOrDefault(StatsCounter())
            val comments = repository.fetchPendingComments().getOrDefault(emptyList())
            val reports = repository.fetchReports().getOrDefault(emptyList())
            val staffList = if (staff.isOwner) repository.fetchStaffList().getOrDefault(emptyList()) else emptyList()
            val logs = if (staff.isOwner) repository.fetchAuditLogs().getOrDefault(emptyList()) else emptyList()
            val users = if (staff.canManageUsers) repository.fetchAdminUsers().getOrDefault(emptyList()) else emptyList()
            _uiState.update {
                it.copy(
                    adminDailyStats = stats,
                    adminComments = comments,
                    adminReports = reports,
                    adminStaff = staffList,
                    adminAuditLogs = logs,
                    adminUsers = users
                )
            }
        }
    }

    fun touchAdminActivity() {
        _uiState.update { it.copy(lastAdminActivityMs = System.currentTimeMillis()) }
    }

    fun isAdminSessionExpired(): Boolean =
        System.currentTimeMillis() - _uiState.value.lastAdminActivityMs > AppConfig.ADMIN_IDLE_TIMEOUT_MS

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    // --- Preferences ---
    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { preferencesStore.setLanguage(lang) }
    }

    fun setDarkMode(dark: Boolean) {
        viewModelScope.launch { preferencesStore.setDarkMode(dark) }
    }

    fun setColorTheme(theme: AppColorTheme) {
        viewModelScope.launch { preferencesStore.setColorTheme(theme) }
    }

    fun saveDraft(title: String, body: String) {
        viewModelScope.launch { preferencesStore.saveDraft(title, body) }
    }

    // --- User Actions ---
    fun recordStat(itemId: String, field: String) {
        viewModelScope.launch { repository.recordStatOnce(itemId, field) }
    }

    fun toggleBookmark(itemId: String, itemType: String, title: String, subtitle: String) {
        val saved = bookmarks.value.any { it.itemId == itemId }
        viewModelScope.launch {
            repository.toggleBookmark(itemId, itemType, title, subtitle, saved)
                .onSuccess {
                    showToast(if (saved) "বুকমার্ক থেকে সরানো হয়েছে" else "বুকমার্কে সেভ করা হয়েছে")
                }
                .onFailure { showToast(friendlyBnError(it, "বুকমার্ক আপডেট হয়নি")) }
        }
    }

    fun openComments(itemId: String, title: String = itemId, itemType: String = "chapter") {
        commentsJob?.cancel()
        _uiState.update {
            it.copy(
                activeCommentItemId = itemId,
                activeCommentTitle = title,
                activeCommentItemType = itemType,
                activeComments = emptyList(),
                isCommentsLoading = true
            )
        }
        commentsJob = viewModelScope.launch {
            repository.observeApprovedComments(itemId)
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    _uiState.update { it.copy(isCommentsLoading = false) }
                }
                .collect { list ->
                    _uiState.update { it.copy(activeComments = list, isCommentsLoading = false) }
                }
        }
    }

    fun closeComments() {
        commentsJob?.cancel()
        _uiState.update {
            it.copy(
                activeCommentItemId = null,
                activeCommentTitle = "",
                activeCommentItemType = "chapter",
                activeComments = emptyList(),
                isCommentsLoading = false
            )
        }
    }

    fun submitComment(itemId: String, itemType: String, body: String) {
        val spamList = _uiState.value.settings.spamKeywords.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        if (spamList.any { body.lowercase().contains(it) }) {
            showToast("স্প্যাম শব্দ শনাক্ত হয়েছে — অনুগ্রহ করে মার্জিত মন্তব্য লিখুন।")
            return
        }
        viewModelScope.launch {
            repository.submitComment(itemId, itemType, body)
                .onSuccess { showToast("আপনার মন্তব্যটি অনুমোদনের জন্য পাঠানো হয়েছে।") }
                .onFailure { showToast(friendlyBnError(it, "মন্তব্য পাঠানো যায়নি।")) }
        }
    }

    fun submitReport(itemId: String, itemType: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(itemId, itemType, reason, details)
                .onSuccess { showToast("রিপোর্ট জমা হয়েছে। ধন্যবাদ!") }
                .onFailure { showToast(friendlyBnError(it, "রিপোর্ট পাঠানো যায়নি।")) }
        }
    }

    // --- Admin Actions ---
    fun seedStarterData() {
        viewModelScope.launch {
            repository.seedStarterContent()
                .onSuccess {
                    showToast("প্রাথমিক বাংলা ডেটা সফলভাবে যুক্ত হয়েছে!")
                    refreshAll(initial = false)
                }
                .onFailure { showToast(friendlyBnError(it, "ডেটা সিড করা যায়নি।")) }
        }
    }

    private fun isValidOptionalHttps(url: String): Boolean {
        val clean = url.trim()
        return clean.isEmpty() || clean.startsWith("https://")
    }

    fun saveChapter(
        id: String? = null,
        sectionId: String,
        subsectionId: String,
        title: String,
        markdownBody: String,
        tagsRaw: String,
        creatorName: String,
        creatorSourceUrl: String,
        published: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (title.isBlank()) {
            showToast("শিরোনাম লিখুন।")
            onComplete(false)
            return
        }
        if (!isValidOptionalHttps(creatorSourceUrl)) {
            showToast("লিংক অবশ্যই https:// দিয়ে শুরু হতে হবে।")
            onComplete(false)
            return
        }
        val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        viewModelScope.launch {
            repository.saveChapter(id, sectionId, subsectionId, title, markdownBody, tags, creatorName, creatorSourceUrl, published)
                .onSuccess {
                    preferencesStore.clearDraft()
                    showToast(
                        when {
                            id != null -> "অধ্যায় আপডেট হয়েছে!"
                            published -> "অধ্যায় প্রকাশিত হয়েছে!"
                            else -> "ড্রাফট সংরক্ষিত হয়েছে!"
                        }
                    )
                    refreshAll(initial = false)
                    onComplete(true)
                }
                .onFailure {
                    showToast(friendlyBnError(it, "অধ্যায় সেভ হয়নি।"))
                    onComplete(false)
                }
        }
    }

    fun saveJob(
        title: String,
        org: String,
        category: String,
        deadline: String,
        salary: String,
        eligibility: String,
        ageLimit: String,
        applyUrl: String,
        circularUrl: String,
        published: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (title.isBlank() || org.isBlank()) {
            showToast("পদের নাম ও প্রতিষ্ঠানের নাম দিন।")
            onComplete(false)
            return
        }
        if (deadline.trim().length < 4) {
            showToast("সঠিক শেষ তারিখ লিখুন (যেমন 2027-02-28)।")
            onComplete(false)
            return
        }
        if (!isValidOptionalHttps(applyUrl) || !isValidOptionalHttps(circularUrl)) {
            showToast("আবেদন ও সার্কুলার লিংক https:// দিয়ে শুরু হতে হবে।")
            onComplete(false)
            return
        }
        viewModelScope.launch {
            repository.saveJob(title, org, category, deadline, salary, eligibility, ageLimit, applyUrl, circularUrl, published)
                .onSuccess {
                    showToast(if (published) "চাকরি প্রকাশিত হয়েছে!" else "চাকরির ড্রাফট সেভ হয়েছে!")
                    refreshAll(initial = false)
                    onComplete(true)
                }
                .onFailure {
                    showToast(friendlyBnError(it, "চাকরি সেভ হয়নি।"))
                    onComplete(false)
                }
        }
    }

    fun saveNotice(
        title: String,
        body: String,
        bannerUrl: String,
        noticeType: String,
        published: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (title.isBlank()) {
            showToast("নোটিশের শিরোনাম লিখুন।")
            onComplete(false)
            return
        }
        if (!isValidOptionalHttps(bannerUrl)) {
            showToast("ব্যানার লিংক https:// দিয়ে শুরু হতে হবে।")
            onComplete(false)
            return
        }
        viewModelScope.launch {
            repository.saveNotice(title, body, bannerUrl, noticeType, published)
                .onSuccess {
                    showToast("নোটিশ/ব্যানার সংরক্ষিত হয়েছে!")
                    refreshAll(initial = false)
                    onComplete(true)
                }
                .onFailure {
                    showToast(friendlyBnError(it, "নোটিশ সেভ হয়নি।"))
                    onComplete(false)
                }
        }
    }

    fun savePrompt(
        title: String,
        category: String,
        promptText: String,
        sampleImageUrl: String,
        published: Boolean,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (title.isBlank() || promptText.isBlank()) {
            showToast("প্রম্পটের নাম ও টেক্সট লিখুন।")
            onComplete(false)
            return
        }
        if (!isValidOptionalHttps(sampleImageUrl)) {
            showToast("ছবির লিংক https:// দিয়ে শুরু হতে হবে।")
            onComplete(false)
            return
        }
        viewModelScope.launch {
            repository.savePrompt(title, category.ifBlank { "শিক্ষা" }, promptText, sampleImageUrl, published)
                .onSuccess {
                    showToast("প্রম্পট যুক্ত হয়েছে!")
                    refreshAll(initial = false)
                    onComplete(true)
                }
                .onFailure {
                    showToast(friendlyBnError(it, "প্রম্পট সেভ হয়নি।"))
                    onComplete(false)
                }
        }
    }

    fun moderateComment(commentId: String, status: String, replyBody: String) {
        val badge = _uiState.value.staffContext.role.badgeBn
        viewModelScope.launch {
            repository.moderateComment(commentId, status, replyBody, badge)
                .onSuccess {
                    showToast("মন্তব্য আপডেট হয়েছে!")
                    loadAdminData()
                }
                .onFailure { showToast(friendlyBnError(it, "মন্তব্য আপডেট হয়নি।")) }
        }
    }

    fun resolveReport(reportId: String, status: String) {
        viewModelScope.launch {
            repository.resolveReport(reportId, status)
                .onSuccess {
                    showToast("রিপোর্ট আপডেট হয়েছে!")
                    loadAdminData()
                }
                .onFailure { showToast(friendlyBnError(it, "রিপোর্ট আপডেট হয়নি।")) }
        }
    }

    fun setUserBlocked(uid: String, blocked: Boolean) {
        viewModelScope.launch {
            repository.setUserBlocked(uid, blocked)
                .onSuccess {
                    showToast(if (blocked) "ইউজার ব্লক করা হয়েছে" else "ইউজার আনব্লক করা হয়েছে")
                    loadAdminData()
                }
                .onFailure { showToast(friendlyBnError(it, "আপডেট হয়নি।")) }
        }
    }

    fun upsertStaff(email: String, role: String, active: Boolean, canPublish: Boolean, canDelete: Boolean, canModerate: Boolean) {
        viewModelScope.launch {
            repository.upsertStaff(email, role, active, canPublish, canDelete, canModerate)
                .onSuccess {
                    showToast("স্টাফ তালিকা আপডেট হয়েছে!")
                    loadAdminData()
                }
                .onFailure { showToast(friendlyBnError(it, "স্টাফ যুক্ত হয়নি।")) }
        }
    }

    fun saveSettings(settings: AppSettings) {
        viewModelScope.launch {
            repository.saveSettings(settings)
                .onSuccess {
                    showToast("সেটিংস সেভ হয়েছে!")
                    _uiState.update { it.copy(settings = settings) }
                }
                .onFailure { showToast(friendlyBnError(it, "সেটিংস সেভ হয়নি।")) }
        }
    }

    fun deleteItem(collection: String, docId: String) {
        viewModelScope.launch {
            repository.deleteDocument(collection, docId)
                .onSuccess {
                    showToast("আইটেম মুছে ফেলা হয়েছে")
                    refreshAll(initial = false)
                }
                .onFailure { showToast(friendlyBnError(it, "মুছে ফেলা যায়নি।")) }
        }
    }

    fun exportJson() {
        viewModelScope.launch {
            repository.exportSummaryJson()
                .onSuccess { json ->
                    _uiState.update { it.copy(adminExportJson = json) }
                    showToast("JSON এক্সপোর্ট প্রস্তুত হয়েছে!")
                }
                .onFailure { showToast(friendlyBnError(it, "এক্সপোর্ট ব্যর্থ হয়েছে।")) }
        }
    }

    companion object {
        fun provideFactory(repository: AppRepository, prefs: PreferencesStore): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { MainViewModel(repository, prefs) }
            }
    }
}
