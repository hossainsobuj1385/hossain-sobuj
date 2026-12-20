package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String) { BN("bn"), EN("en") }

enum class UserRole(val key: String, val badgeBn: String, val badgeEn: String) {
    OWNER("owner", "মালিক", "Owner"),
    ADMIN("admin", "অ্যাডমিন", "Admin"),
    MODERATOR("moderator", "মডারেটর", "Moderator"),
    USER("user", "সদস্য", "Member")
}

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val blocked: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookmarkItem(
    @DocumentId val id: String = "",
    val itemId: String = "",
    val itemType: String = "chapter",
    val title: String = "",
    val subtitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaffMember(
    @DocumentId val id: String = "",
    val email: String = "",
    val role: String = "moderator",
    val active: Boolean = true,
    val canPublish: Boolean = false,
    val canDelete: Boolean = false,
    val canManageUsers: Boolean = false,
    val canManageAds: Boolean = false,
    val canModerate: Boolean = true,
    val canEditContent: Boolean = true,
    val addedBy: String = "",
    @ServerTimestamp val addedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expireAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SectionItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val slug: String = "",
    val description: String = "",
    val order: Long = 0L,
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubsectionItem(
    @DocumentId val id: String = "",
    val sectionId: String = "",
    val title: String = "",
    val description: String = "",
    val order: Long = 0L,
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChapterItem(
    @DocumentId val id: String = "",
    val sectionId: String = "",
    val subsectionId: String = "",
    val title: String = "",
    val markdownBody: String = "",
    val tags: List<String> = emptyList(),
    val order: Long = 0L,
    val creatorName: String = "",
    val creatorSourceUrl: String = "",
    val published: Boolean = false,
    val deletedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResourceItem(
    @DocumentId val id: String = "",
    val chapterId: String = "",
    val title: String = "",
    val resourceType: String = "pdf",
    val primaryUrl: String = "",
    val telegramUrl: String = "",
    val whatsappUrl: String = "",
    val videoProvider: String = "none",
    val creatorName: String = "",
    val creatorUrl: String = "",
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JobPost(
    @DocumentId val id: String = "",
    val title: String = "",
    val organization: String = "",
    val category: String = "govt",
    val deadline: String = "",
    val salary: String = "",
    val eligibility: String = "",
    val ageLimit: String = "",
    val applyUrl: String = "",
    val circularUrl: String = "",
    val syllabusUrl: String = "",
    val resultUrl: String = "",
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PromptItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "general",
    val promptText: String = "",
    val sampleImageUrl: String = "",
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val price: String = "",
    val contactUrl: String = "",
    val testimonial: String = "",
    val customerConsent: Boolean = false,
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IncomeSite(
    @DocumentId val id: String = "",
    val name: String = "",
    val logoUrl: String = "",
    val link: String = "",
    val workType: String = "",
    val paymentMethods: String = "",
    val minWithdrawal: String = "",
    val worksFromBangladesh: Boolean = true,
    val howTo: String = "",
    val riskLabel: String = "caution",
    val referralDisclosure: String = "",
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommentItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val itemId: String = "",
    val itemType: String = "chapter",
    val body: String = "",
    val status: String = "pending",
    val replyBody: String = "",
    val replyByRole: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReportItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemId: String = "",
    val itemType: String = "",
    val reason: String = "broken_link",
    val details: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NoticeItem(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val bannerUrl: String = "",
    val linkUrl: String = "",
    val noticeType: String = "notice",
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdBanner(
    @DocumentId val id: String = "",
    val title: String = "",
    val imageUrl: String = "",
    val linkUrl: String = "",
    val placement: String = "home",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StaticPage(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val published: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChannelLink(
    @DocumentId val id: String = "",
    val name: String = "",
    val platform: String = "",
    val url: String = "",
    val description: String = "",
    val order: Long = 0L,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val appName: String = "Hossain Sobuj",
    val defaultTheme: String = "green",
    val commentsEnabled: Boolean = true,
    val approvalBeforePublish: Boolean = true,
    val adsEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val spamKeywords: String = "casino,bet,hack,loan,free money",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatsCounter(
    @DocumentId val id: String = "",
    val views: Long = 0L,
    val downloads: Long = 0L,
    val clicks: Long = 0L,
    val copies: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SearchEntry(
    val id: String,
    val title: String,
    val type: String,
    val subtitle: String,
    val tags: String = ""
)

data class StaffContext(
    val role: UserRole = UserRole.USER,
    val active: Boolean = false,
    val canPublish: Boolean = false,
    val canDelete: Boolean = false,
    val canManageUsers: Boolean = false,
    val canManageAds: Boolean = false,
    val canModerate: Boolean = false,
    val canEditContent: Boolean = false
) {
    val isStaff: Boolean get() = role != UserRole.USER && active
    val isOwner: Boolean get() = role == UserRole.OWNER
    val isAdminOrOwner: Boolean get() = role == UserRole.OWNER || (role == UserRole.ADMIN && active)
}
