package com.example.data

import android.content.Context
import com.example.R
import com.example.core.AppConfig
import com.example.core.LinkHelpers
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class AppRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth
    private val countedInSession = mutableSetOf<String>()

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google first.")

    private fun currentEmailLower(): String =
        auth.currentUser?.email?.lowercase(Locale.ROOT).orEmpty()

    private fun isOwnerAuth(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email?.lowercase(Locale.ROOT) == AppConfig.OWNER_EMAIL
    }

    private fun safeId(prefix: String): String =
        "${prefix}_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}"

    // --- User Profile & Staff Role ---
    suspend fun ensureUserProfile(): Result<UserProfile> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val email = user.email?.lowercase(Locale.ROOT).orEmpty()
            val displayName = user.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@").ifBlank { "Member" }
            val photoUrl = user.photoUrl?.toString().orEmpty().takeIf { LinkHelpers.isSafeHttpsUrl(it) }.orEmpty()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to displayName.take(100),
                    "photoUrl" to photoUrl,
                    "blocked" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
                Result.success(UserProfile(id = uid, userId = uid, email = email, displayName = displayName, photoUrl = photoUrl, blocked = false))
            } else {
                val update = mapOf(
                    "email" to email,
                    "displayName" to displayName.take(100),
                    "photoUrl" to photoUrl,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(update).await()
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                Result.success(existing ?: UserProfile(id = uid, userId = uid, email = email, displayName = displayName))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun loadStaffContext(): Result<StaffContext> {
        val user = auth.currentUser ?: return Result.success(StaffContext())
        if (isOwnerAuth()) {
            return Result.success(
                StaffContext(
                    role = UserRole.OWNER,
                    active = true,
                    canPublish = true,
                    canDelete = true,
                    canManageUsers = true,
                    canManageAds = true,
                    canModerate = true,
                    canEditContent = true
                )
            )
        }
        val email = currentEmailLower()
        if (!user.isEmailVerified || email.isBlank()) {
            return Result.success(StaffContext())
        }
        val path = "staff/$email"
        return try {
            val snap = db.collection("staff").document(email).get().await()
            if (!snap.exists()) return Result.success(StaffContext())
            val member = snap.toObject(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.success(StaffContext())
            if (!member.active) return Result.success(StaffContext())
            val role = when (member.role) {
                "admin" -> UserRole.ADMIN
                "moderator" -> UserRole.MODERATOR
                else -> UserRole.USER
            }
            Result.success(
                StaffContext(
                    role = role,
                    active = member.active,
                    canPublish = role == UserRole.ADMIN || member.canPublish,
                    canDelete = role == UserRole.ADMIN || member.canDelete,
                    canManageUsers = role == UserRole.ADMIN || member.canManageUsers,
                    canManageAds = role == UserRole.ADMIN || member.canManageAds,
                    canModerate = role == UserRole.ADMIN || member.canModerate,
                    canEditContent = role == UserRole.ADMIN || member.canEditContent
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Result.success(StaffContext())
            } else {
                handleFirestoreError(e, OperationType.GET, path)
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- Public Paginated Queries (limit 20, published==true rule aligned) ---
    suspend fun fetchSections(includeDrafts: Boolean = false): Result<List<SectionItem>> =
        fetchList("sections", includeDrafts, SectionItem::class.java)

    suspend fun fetchSubsections(includeDrafts: Boolean = false): Result<List<SubsectionItem>> =
        fetchList("subsections", includeDrafts, SubsectionItem::class.java)

    suspend fun fetchChapters(includeDrafts: Boolean = false): Result<List<ChapterItem>> =
        fetchList("chapters", includeDrafts, ChapterItem::class.java)

    suspend fun fetchResources(includeDrafts: Boolean = false): Result<List<ResourceItem>> =
        fetchList("resources", includeDrafts, ResourceItem::class.java)

    suspend fun fetchJobs(includeDrafts: Boolean = false): Result<List<JobPost>> =
        fetchList("jobs", includeDrafts, JobPost::class.java)

    suspend fun fetchPrompts(includeDrafts: Boolean = false): Result<List<PromptItem>> =
        fetchList("prompts", includeDrafts, PromptItem::class.java)

    suspend fun fetchServices(includeDrafts: Boolean = false): Result<List<ServiceItem>> =
        fetchList("services", includeDrafts, ServiceItem::class.java)

    suspend fun fetchIncomeSites(includeDrafts: Boolean = false): Result<List<IncomeSite>> =
        fetchList("incomeSites", includeDrafts, IncomeSite::class.java)

    suspend fun fetchNotices(includeDrafts: Boolean = false): Result<List<NoticeItem>> =
        fetchList("notices", includeDrafts, NoticeItem::class.java)

    suspend fun fetchChannels(includeDrafts: Boolean = false): Result<List<ChannelLink>> =
        fetchList("channels", includeDrafts, ChannelLink::class.java)

    suspend fun fetchStaticPages(includeDrafts: Boolean = false): Result<List<StaticPage>> =
        fetchList("pages", includeDrafts, StaticPage::class.java)

    suspend fun fetchAds(includeInactive: Boolean = false): Result<List<AdBanner>> {
        val path = "ads"
        return try {
            var q: Query = db.collection(path)
            if (!includeInactive) q = q.whereEqualTo("active", true)
            val snap = q.limit(AppConfig.DEFAULT_PAGE_LIMIT).get().await()
            Result.success(snap.toObjects(AdBanner::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchPublicSettings(): Result<AppSettings> {
        val path = "settings/public"
        return try {
            val snap = db.collection("settings").document("public").get().await()
            val settings = if (snap.exists()) {
                snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: AppSettings()
            } else AppSettings()
            Result.success(settings)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    private suspend fun <T : Any> fetchList(
        collection: String,
        includeDrafts: Boolean,
        clazz: Class<T>
    ): Result<List<T>> = try {
        var q: Query = db.collection(collection)
        if (!includeDrafts) q = q.whereEqualTo("published", true)
        val snap = q.limit(AppConfig.DEFAULT_PAGE_LIMIT).get().await()
        Result.success(snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, collection)
        Result.failure(e)
    }

    // --- Real-time Comments (only real-time listener per Free-Tier Discipline) ---
    fun observeApprovedComments(itemId: String): Flow<List<CommentItem>> = flow {
        val uid = requireUserId()
        val path = "comments"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", "approved")
                .whereEqualTo("itemId", itemId)
                .limit(AppConfig.DEFAULT_PAGE_LIMIT)
                .snapshots()
                .map { snap -> snap.toObjects(CommentItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid && fsErr != null) {
                        handleFirestoreError(fsErr, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- User Bookmarks ---
    fun observeBookmarks(): Flow<List<BookmarkItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .limit(50)
                .snapshots()
                .map { snap -> snap.toObjects(BookmarkItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid && fsErr != null) {
                        handleFirestoreError(fsErr, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun toggleBookmark(itemId: String, itemType: String, title: String, subtitle: String, currentlySaved: Boolean): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "anon"}/bookmarks/$itemId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(itemId)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                val payload = mapOf(
                    "itemId" to itemId,
                    "itemType" to itemType,
                    "title" to title.take(200),
                    "subtitle" to subtitle.take(300),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Comments & Reports (deterministic uid_itemId) ---
    suspend fun submitComment(itemId: String, itemType: String, body: String): Result<Unit> {
        val clean = body.trim()
        if (clean.length < 2) return Result.failure(IllegalArgumentException("কমেন্ট অন্তত ২ অক্ষরের হতে হবে।"))
        var path = "comments"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser!!
            val docId = "${uid}_$itemId"
            path = "comments/$docId"
            val payload = mapOf(
                "userId" to uid,
                "authorName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Member").take(100),
                "itemId" to itemId,
                "itemType" to itemType,
                "body" to clean.take(1000),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("comments").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(itemId: String, itemType: String, reason: String, details: String): Result<Unit> {
        var path = "reports"
        return try {
            val uid = requireUserId()
            val docId = "${uid}_$itemId"
            path = "reports/$docId"
            val payload = mapOf(
                "userId" to uid,
                "itemId" to itemId,
                "itemType" to itemType,
                "reason" to reason,
                "details" to details.trim().take(800),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("reports").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Separated Counters (+1 once per session per item + 10-shard statsDaily) ---
    suspend fun recordStatOnce(itemId: String, field: String) {
        if (field !in listOf("views", "downloads", "clicks", "copies")) return
        val sessionKey = "$itemId:$field"
        if (!countedInSession.add(sessionKey)) return
        val uid = auth.currentUser?.uid ?: return
        if (uid.isBlank()) return
        try {
            val docRef = db.collection("stats").document(itemId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "views" to if (field == "views") 1L else 0L,
                        "downloads" to if (field == "downloads") 1L else 0L,
                        "clicks" to if (field == "clicks") 1L else 0L,
                        "copies" to if (field == "copies") 1L else 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        field to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val dateId = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val shardId = Random.nextInt(0, 10).toString()
            val shardRef = db.collection("statsDaily").document(dateId).collection("shards").document(shardId)
            val shardSnap = shardRef.get().await()
            if (!shardSnap.exists()) {
                shardRef.set(
                    mapOf(
                        "views" to if (field == "views") 1L else 0L,
                        "downloads" to if (field == "downloads") 1L else 0L,
                        "clicks" to if (field == "clicks") 1L else 0L,
                        "copies" to if (field == "copies") 1L else 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                shardRef.update(
                    mapOf(
                        field to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "stats/$itemId")
        }
    }

    // --- Admin Read/Write Operations ---
    suspend fun fetchPendingComments(): Result<List<CommentItem>> = try {
        val snap = db.collection("comments").limit(50).get().await()
        Result.success(snap.toObjects(CommentItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "comments")
        Result.failure(e)
    }

    suspend fun fetchReports(): Result<List<ReportItem>> = try {
        val snap = db.collection("reports").limit(50).get().await()
        Result.success(snap.toObjects(ReportItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "reports")
        Result.failure(e)
    }

    suspend fun fetchStaffList(): Result<List<StaffMember>> = try {
        val snap = db.collection("staff").limit(50).get().await()
        Result.success(snap.toObjects(StaffMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "staff")
        Result.failure(e)
    }

    suspend fun fetchAuditLogs(): Result<List<AuditLog>> = try {
        val snap = db.collection("auditLogs").limit(40).get().await()
        Result.success(snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "auditLogs")
        Result.failure(e)
    }

    suspend fun fetchAdminUsers(): Result<List<UserProfile>> = try {
        val snap = db.collection("users").limit(50).get().await()
        Result.success(snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "users")
        Result.failure(e)
    }

    suspend fun fetchDailyStatsTotal(): Result<StatsCounter> = try {
        val dateId = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val snap = db.collection("statsDaily").document(dateId).collection("shards").get().await()
        var v = 0L; var d = 0L; var c = 0L; var cp = 0L
        snap.documents.forEach { doc ->
            v += (doc.data?.get("views") as? Number)?.toLong() ?: 0L
            d += (doc.data?.get("downloads") as? Number)?.toLong() ?: 0L
            c += (doc.data?.get("clicks") as? Number)?.toLong() ?: 0L
            cp += (doc.data?.get("copies") as? Number)?.toLong() ?: 0L
        }
        Result.success(StatsCounter(id = dateId, views = v, downloads = d, clicks = c, copies = cp))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.success(StatsCounter())
    }

    private suspend fun logAudit(action: String, collection: String, targetId: String, summary: String) {
        try {
            val uid = auth.currentUser?.uid ?: return
            val email = currentEmailLower()
            val expireCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 90) }
            db.collection("auditLogs").document(safeId("log")).set(
                mapOf(
                    "actorUid" to uid,
                    "actorEmail" to email,
                    "action" to action.take(80),
                    "targetCollection" to collection.take(80),
                    "targetId" to targetId.take(128),
                    "summary" to summary.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "expireAt" to Timestamp(expireCal.time)
                )
            ).await()
        } catch (_: Exception) {
        }
    }

    suspend fun saveChapter(
        id: String?,
        sectionId: String,
        subsectionId: String,
        title: String,
        markdownBody: String,
        tags: List<String>,
        creatorName: String,
        creatorSourceUrl: String,
        published: Boolean
    ): Result<Unit> {
        val docId = id?.takeIf { it.isNotBlank() } ?: safeId("ch")
        val path = "chapters/$docId"
        return try {
            requireUserId()
            val docRef = db.collection("chapters").document(docId)
            val snap = docRef.get().await()
            val existingOrder = if (snap.exists()) (snap.data?.get("order") as? Number)?.toLong() ?: 1L else 1L
            val payload = mutableMapOf<String, Any>(
                "sectionId" to sectionId,
                "subsectionId" to subsectionId,
                "title" to title.trim().take(200),
                "markdownBody" to markdownBody.take(30000),
                "tags" to tags.take(10),
                "order" to existingOrder,
                "creatorName" to creatorName.trim().take(150),
                "creatorSourceUrl" to creatorSourceUrl.trim().take(1000),
                "published" to published,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!snap.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            } else {
                docRef.update(payload).await()
            }
            if (published) logAudit("publish_chapter", "chapters", docId, title.take(120))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun saveJob(
        title: String,
        organization: String,
        category: String,
        deadline: String,
        salary: String,
        eligibility: String,
        ageLimit: String,
        applyUrl: String,
        circularUrl: String,
        published: Boolean
    ): Result<Unit> {
        val docId = safeId("job")
        val path = "jobs/$docId"
        return try {
            requireUserId()
            val payload = mapOf(
                "title" to title.trim().take(200),
                "organization" to organization.trim().take(150),
                "category" to category,
                "deadline" to deadline.trim().take(40),
                "salary" to salary.trim().take(120),
                "eligibility" to eligibility.trim().take(1000),
                "ageLimit" to ageLimit.trim().take(120),
                "applyUrl" to applyUrl.trim().take(1000),
                "circularUrl" to circularUrl.trim().take(1000),
                "published" to published,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("jobs").document(docId).set(payload).await()
            if (published) logAudit("publish_job", "jobs", docId, title.take(120))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveNotice(title: String, body: String, bannerUrl: String, noticeType: String, published: Boolean): Result<Unit> {
        val docId = safeId("nt")
        return try {
            requireUserId()
            val payload = mapOf(
                "title" to title.trim().take(160),
                "body" to body.trim().take(1500),
                "bannerUrl" to bannerUrl.trim().take(1000),
                "noticeType" to noticeType,
                "published" to published,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("notices").document(docId).set(payload).await()
            logAudit("create_notice", "notices", docId, title.take(120))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notices/$docId")
            Result.failure(e)
        }
    }

    suspend fun savePrompt(title: String, category: String, promptText: String, sampleImageUrl: String, published: Boolean): Result<Unit> {
        val docId = safeId("pr")
        return try {
            requireUserId()
            val payload = mapOf(
                "title" to title.trim().take(160),
                "category" to category.trim().take(80),
                "promptText" to promptText.trim().take(8000),
                "sampleImageUrl" to sampleImageUrl.trim().take(1000),
                "published" to published,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("prompts").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "prompts/$docId")
            Result.failure(e)
        }
    }

    suspend fun moderateComment(commentId: String, status: String, replyBody: String, roleBadge: String): Result<Unit> = try {
        requireUserId()
        db.collection("comments").document(commentId).update(
            mapOf(
                "status" to status,
                "replyBody" to replyBody.trim().take(1000),
                "replyByRole" to roleBadge.take(40),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit("moderate_comment", "comments", commentId, "status=$status")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "comments/$commentId")
        Result.failure(e)
    }

    suspend fun resolveReport(reportId: String, status: String): Result<Unit> = try {
        requireUserId()
        db.collection("reports").document(reportId).update(
            mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
        Result.failure(e)
    }

    suspend fun setUserBlocked(targetUid: String, blocked: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("users").document(targetUid).update(
            mapOf("blocked" to blocked, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        logAudit(if (blocked) "block_user" else "unblock_user", "users", targetUid, "blocked=$blocked")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
        Result.failure(e)
    }

    suspend fun upsertStaff(
        emailRaw: String,
        role: String,
        active: Boolean,
        canPublish: Boolean,
        canDelete: Boolean,
        canModerate: Boolean
    ): Result<Unit> {
        val email = emailRaw.trim().lowercase(Locale.ROOT)
        if (!email.contains("@")) return Result.failure(IllegalArgumentException("সঠিক ইমেইল দিন।"))
        return try {
            requireUserId()
            val ref = db.collection("staff").document(email)
            val snap = ref.get().await()
            val payload = mutableMapOf<String, Any>(
                "email" to email,
                "role" to role,
                "active" to active,
                "canPublish" to canPublish,
                "canDelete" to canDelete,
                "canManageUsers" to (role == "admin"),
                "canManageAds" to (role == "admin"),
                "canModerate" to canModerate,
                "canEditContent" to true,
                "addedBy" to currentEmailLower(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!snap.exists()) {
                payload["addedAt"] = FieldValue.serverTimestamp()
                ref.set(payload).await()
            } else {
                ref.update(payload).await()
            }
            logAudit("upsert_staff", "staff", email, "role=$role active=$active")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "staff/$email")
            Result.failure(e)
        }
    }

    suspend fun saveSettings(settings: AppSettings): Result<Unit> = try {
        requireUserId()
        val payload = mapOf(
            "appName" to settings.appName.trim().take(60),
            "defaultTheme" to settings.defaultTheme,
            "commentsEnabled" to settings.commentsEnabled,
            "approvalBeforePublish" to settings.approvalBeforePublish,
            "adsEnabled" to settings.adsEnabled,
            "maintenanceMode" to settings.maintenanceMode,
            "spamKeywords" to settings.spamKeywords.take(2000),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("settings").document("public").set(payload).await()
        logAudit("update_settings", "settings", "public", "Updated global config")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "settings/public")
        Result.failure(e)
    }

    suspend fun deleteDocument(collection: String, docId: String): Result<Unit> = try {
        requireUserId()
        db.collection(collection).document(docId).delete().await()
        logAudit("delete", collection, docId, "Deleted $collection/$docId")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "$collection/$docId")
        Result.failure(e)
    }

    suspend fun exportSummaryJson(): Result<String> = try {
        val chapters = db.collection("chapters").limit(50).get().await()
        val jobs = db.collection("jobs").limit(50).get().await()
        val prompts = db.collection("prompts").limit(50).get().await()
        val root = JSONObject().apply {
            put("appName", AppConfig.APP_NAME)
            put("exportedAt", Date().toString())
            put("chaptersCount", chapters.size())
            put("jobsCount", jobs.size())
            put("promptsCount", prompts.size())
            put("chapters", JSONArray().apply { chapters.documents.forEach { put(it.id) } })
            put("jobs", JSONArray().apply { jobs.documents.forEach { put(it.id) } })
        }
        Result.success(root.toString(2))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "export")
        Result.failure(e)
    }

    /**
     * One-click Owner bootstrap to seed authentic Bengali starter data into Firestore.
     */
    suspend fun seedStarterContent(): Result<Unit> = try {
        requireUserId()
        val batch = db.batch()
        val now = FieldValue.serverTimestamp()

        // Sections
        batch.set(
            db.collection("sections").document("learning"),
            mapOf("title" to "শেখা", "slug" to "learning", "description" to "বাংলা, ইংরেজি, গণিত, সাধারণ জ্ঞান ও জেলাভিত্তিক প্রশ্ন", "order" to 1L, "published" to true, "createdAt" to now, "updatedAt" to now),
            SetOptions.merge()
        )
        batch.set(
            db.collection("sections").document("creator"),
            mapOf("title" to "কনটেন্ট ক্রিয়েটর", "slug" to "creator", "description" to "ভিডিও এডিটিং, ইউটিউব গাইড ও মূল ক্রিয়েটরদের রেফারেন্সসহ", "order" to 2L, "published" to true, "createdAt" to now, "updatedAt" to now),
            SetOptions.merge()
        )

        // Seed Subsections (required by spec)
        val subs = listOf(
            Triple("bangla", "বাংলা", "ব্যাকরণ, সাহিত্য ও বিসিএস বাংলা প্রস্তুতি"),
            Triple("english", "ইংরেজি", "Grammar, Vocabulary ও Spoken English"),
            Triple("math", "গণিত", "পাটিগণিত, বীজগণিত ও শর্টকাট কৌশল"),
            Triple("gk", "সাধারণ জ্ঞান", "বাংলাদেশ ও আন্তর্জাতিক বিষয়াবলি"),
            Triple("district", "জেলাভিত্তিক প্রশ্ন", "বিগত সালের জেলা ও নিয়োগ পরীক্ষার প্রশ্ন")
        )
        subs.forEachIndexed { idx, (id, title, desc) ->
            batch.set(
                db.collection("subsections").document(id),
                mapOf("sectionId" to "learning", "title" to title, "description" to desc, "order" to (idx + 1).toLong(), "published" to true, "createdAt" to now, "updatedAt" to now),
                SetOptions.merge()
            )
        }

        // Starter Chapters
        batch.set(
            db.collection("chapters").document("ch_bangla_1"),
            mapOf(
                "sectionId" to "learning",
                "subsectionId" to "bangla",
                "title" to "বাংলা ব্যাকরণ: সমাস ও সন্ধি দ্রুত রিভিশন",
                "markdownBody" to "# সমাস ও সন্ধি\n\nপরীক্ষায় দ্রুত উত্তর করার জন্য নিচের মূল নিয়মগুলো মনে রাখুন:\n\n- **দ্বন্দ্ব সমাস:** উভয় পদের অর্থ প্রধান (যেমন: মা-বাবা)।\n- **কর্মধারয় সমাস:** বিশেষণ ও বিশেষ্য পদ মিলিয়ে হয়।\n- **বহুব্রীহি সমাস:** নতুন অর্থ প্রকাশ করে (যেমন: নীলকণ্ঠ)।\n\n> নিয়মিত নোট ও PDF রিভিশন করলে মনে রাখা সহজ হয়।",
                "tags" to listOf("বাংলা", "ব্যাকরণ", "বিসিএস"),
                "order" to 1L,
                "creatorName" to "Hossain Sobuj Editorial",
                "creatorSourceUrl" to "https://drive.google.com",
                "published" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )
        batch.set(
            db.collection("chapters").document("ch_creator_1"),
            mapOf(
                "sectionId" to "creator",
                "subsectionId" to "bangla",
                "title" to "মোবাইল দিয়ে বাংলা ইউটিউব ভিডিও তৈরি গাইড",
                "markdownBody" to "# কনটেন্ট ক্রিয়েটর রোডম্যাপ\n\n- পরিষ্কার অডিও রেকর্ডিং ও নয়েজ রিমুভাল\n- থাম্বনেইলে বড় বাংলা ফন্ট (Hind Siliguri)\n- প্রতিটি রিসোর্সে মূল ক্রিয়েটরের নাম ও লিংক যুক্ত রাখা বাধ্যতামূলক।",
                "tags" to listOf("creator", "youtube"),
                "order" to 1L,
                "creatorName" to "Original Creator Credit",
                "creatorSourceUrl" to "https://www.youtube.com",
                "published" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )

        // Resource PDF
        batch.set(
            db.collection("resources").document("res_pdf_1"),
            mapOf(
                "chapterId" to "ch_bangla_1",
                "title" to "সমাস ও সন্ধি শর্ট নোট (PDF)",
                "resourceType" to "pdf",
                "primaryUrl" to "https://drive.google.com/file/d/1exampleDriveFileIdPlaceholder/view",
                "telegramUrl" to "https://t.me/telegram",
                "whatsappUrl" to "https://whatsapp.com/channel",
                "videoProvider" to "none",
                "creatorName" to "Hossain Sobuj",
                "creatorUrl" to "https://drive.google.com",
                "published" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )

        // Starter Job
        batch.set(
            db.collection("jobs").document("job_demo_1"),
            mapOf(
                "title" to "সহকারী শিক্ষক নিয়োগ প্রস্তুতি সার্কুলার (নমুনা)",
                "organization" to "প্রাথমিক শিক্ষা অধিদপ্তর",
                "category" to "teacher",
                "deadline" to "2027-01-31",
                "salary" to "গ্রেড-১৩ (১১,০০০ - ২৬,৫৯০ টাকা)",
                "eligibility" to "স্বীকৃত বিশ্ববিদ্যালয় থেকে স্নাতক বা সমমান।",
                "ageLimit" to "১৮ - ৩২ বছর",
                "applyUrl" to "https://dpe.gov.bd",
                "circularUrl" to "https://drive.google.com",
                "syllabusUrl" to "https://dpe.gov.bd",
                "resultUrl" to "https://dpe.gov.bd",
                "published" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )

        // Starter Prompt
        batch.set(
            db.collection("prompts").document("prompt_1"),
            mapOf(
                "title" to "বিসিএস লিখিত অনুশীলন প্রশ্ন তৈরির প্রম্পট",
                "category" to "শিক্ষা",
                "promptText" to "তুমি একজন অভিজ্ঞ বিসিএস শিক্ষক। আমাকে বাংলাদেশের সংবিধানের মূলনীতি বিষয়ে ৫টি সংক্ষিপ্ত ও ২টি বিশ্লেষণমূলক প্রশ্ন এবং সহজ বাংলায় উত্তর দাও।",
                "sampleImageUrl" to "",
                "published" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )

        // Starter Service
        batch.set(
            db.collection("services").document("service_1"),
            mapOf(
                "title" to "আকর্ষণীয় বাংলা সিভি ও প্রোফাইল ডিজাইন",
                "description" to "সরকারি/বেসরকারি চাকরির জন্য পরিষ্কার ATS-ফ্রেন্ডলি PDF সিভি ডিজাইন।",
                "price" to "৩০০ টাকা",
                "contactUrl" to "https://t.me/telegram",
                "testimonial" to "খুব দ্রুত ও সুন্দরভাবে সিভি তৈরি করে দিয়েছেন।",
                "customerConsent" to true,
                "published" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )

        // Starter Free Income Site
        batch.set(
            db.collection("incomeSites").document("income_1"),
            mapOf(
                "name" to "Microworkers (শিক্ষামূলক উদাহরণ)",
                "logoUrl" to "",
                "link" to "https://www.microworkers.com",
                "workType" to "ছোট অনলাইন টাস্ক ও ডেটা যাচাই",
                "paymentMethods" to "Payoneer, Airtm",
                "minWithdrawal" to "$9+",
                "worksFromBangladesh" to true,
                "howTo" to "বিনামূল্যে অ্যাকাউন্ট খুলে প্রোফাইল ভেরিফাই করুন। কখনোই আগে কোনো টাকা জমা দেবেন না।",
                "riskLabel" to "caution",
                "referralDisclosure" to "কোনো রেফারেল লিংক নয় — শুধুই তথ্যমূলক।",
                "published" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )

        // Notice & Banner
        batch.set(
            db.collection("notices").document("notice_1"),
            mapOf(
                "title" to "Hossain Sobuj প্ল্যাটফর্মে স্বাগতম!",
                "body" to "সব PDF, চাকরির সার্কুলার, প্রম্পট ও এআই সহায়ক সম্পূর্ণ বিনামূল্যে ব্যবহার করুন।",
                "bannerUrl" to "",
                "linkUrl" to "",
                "noticeType" to "notice",
                "published" to true,
                "createdAt" to now,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )

        // Static Pages (including Draft Bengali Privacy Policy & Terms)
        batch.set(
            db.collection("pages").document("about"),
            mapOf(
                "title" to "আমাদের সম্পর্কে",
                "content" to "# ${AppConfig.APP_NAME}\n\nবাংলাদেশি শিক্ষার্থী, চাকরিপ্রার্থী ও কনটেন্ট ক্রিয়েটরদের জন্য একটি ১০০% ফ্রি লার্নিং ও রিসোর্স প্ল্যাটফর্ম।",
                "published" to true,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )
        batch.set(
            db.collection("pages").document("privacy"),
            mapOf(
                "title" to "গোপনীয়তা নীতি (Privacy Policy)",
                "content" to "# গোপনীয়তা নীতি\n\nআমরা ব্যবহারকারীর গোপনীয়তাকে সর্বোচ্চ গুরুত্ব দিই:\n\n- **Firebase Auth ও Firestore:** লগইন (Google Sign-In) এবং আপনার বুকমার্ক/কমেন্ট সংরক্ষণের জন্য ব্যবহৃত হয়।\n- **Google Drive ও YouTube এমবেড:** PDF প্রিভিউ এবং ভিডিও দেখতে বাহ্যিক সার্ভিস লোড হতে পারে।\n- **কুকি ও লোকাল স্টোরেজ:** থিম, ভাষা ও ড্রাফট সেভ রাখতে ডিভাইসে স্থানীয় মেমোরি ব্যবহৃত হয়।\n- **Analytics:** সাইটের মানোন্নয়নে সমষ্টিগত ব্যবহারের তথ্য ব্যবহৃত হতে পারে।",
                "published" to true,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )
        batch.set(
            db.collection("pages").document("terms"),
            mapOf(
                "title" to "ব্যবহারের শর্তাবলি (Terms)",
                "content" to "# শর্তাবলি\n\n- ফ্রি ইনকাম তালিকায় আয়ের কোনো নিশ্চয়তা নেই; কোনো সাইটে **আগে টাকা দেবেন না**।\n- স্প্যাম, কপিরাইট লঙ্ঘন বা অশালীন মন্তব্য করলে অ্যাকাউন্ট ব্লক করা হতে পারে।\n- প্রতিটি ক্রিয়েটর রিসোর্সে মূল নির্মাতাকে যথাযথ কৃতিত্ব দেওয়া হয়েছে।",
                "published" to true,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )
        batch.set(
            db.collection("pages").document("guide"),
            mapOf(
                "title" to "ব্যবহার নির্দেশিকা",
                "content" to "# দ্রুত গাইড\n\n- **শেখা** ট্যাবে বাংলা/ইংরেজি/গণিত/সাধারণ জ্ঞান পড়ুন।\n- **AI সহায়ক** ট্যাবে প্রশ্ন করুন ও ইমেজ তৈরি করুন।\n- কোনো লিংক কাজ না করলে **রিপোর্ট** বাটনে জানান।",
                "published" to true,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )
        batch.set(
            db.collection("pages").document("copyright"),
            mapOf(
                "title" to "কপিরাইট অভিযোগ",
                "content" to "# কপিরাইট অভিযোগ\n\nআপনার কোনো কন্টেন্ট অনুমতি ছাড়া যুক্ত থাকলে সংশ্লিষ্ট আইটেমে রিপোর্ট করুন অথবা অফিসিয়াল চ্যানেলে যোগাযোগ করুন।",
                "published" to true,
                "updatedAt" to now
            ),
            SetOptions.merge()
        )

        // Channels
        batch.set(
            db.collection("channels").document("ch_youtube"),
            mapOf("name" to "YouTube চ্যানেল", "platform" to "YouTube", "url" to "https://www.youtube.com", "description" to "টিউটোরিয়াল ও ক্লাস ভিডিও", "order" to 1L, "published" to true, "createdAt" to now, "updatedAt" to now),
            SetOptions.merge()
        )
        batch.set(
            db.collection("channels").document("ch_telegram"),
            mapOf("name" to "Telegram চ্যানেল", "platform" to "Telegram", "url" to "https://t.me/telegram", "description" to "সব PDF ও চাকরির দ্রুত আপডেট", "order" to 2L, "published" to true, "createdAt" to now, "updatedAt" to now),
            SetOptions.merge()
        )

        // Default Global Settings
        batch.set(
            db.collection("settings").document("public"),
            mapOf(
                "appName" to AppConfig.APP_NAME,
                "defaultTheme" to "green",
                "commentsEnabled" to true,
                "approvalBeforePublish" to true,
                "adsEnabled" to true,
                "maintenanceMode" to false,
                "spamKeywords" to "casino,bet,hack,loan,free money",
                "updatedAt" to now
            ),
            SetOptions.merge()
        )

        batch.commit().await()
        logAudit("seed_starter", "system", "bootstrap", "Seeded starter Bengali dataset")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "seed")
        Result.failure(e)
    }
}
