package com.radix.domain.model

enum class PreparationStatus(val label: String) { ACTIVE("In progress"), COMPLETED("Ready to apply"), ARCHIVED("Archived") }

/** An applicant's saved preparation for one service: their "folder". */
data class Preparation(
    val id: Long,
    val userId: Long,
    val serviceId: Long,
    val status: PreparationStatus,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?,
    val lastRemindedAt: Long?,
)

data class ProgressEntry(
    val preparationId: Long,
    val requirementId: Long,
    val state: ItemState,
    val note: String?,
    val updatedAt: Long,
)

/** A status change, kept so the folder has a history. */
data class ProgressEvent(
    val id: Long,
    val preparationId: Long,
    val requirementId: Long,
    val requirementName: String,
    val from: ItemState?,
    val to: ItemState,
    val at: Long,
    /** Why it changed when the applicant didn't change it here, e.g. "From your UMID card folder". */
    val note: String? = null,
)

enum class NotificationKind(val label: String) {
    REMINDER("Reminder"), BLOCKED("Blocked step"), UPDATE("Information update"),
    ANNOUNCEMENT("Announcement"), SYSTEM("Account"), REVIEW("Review due"),
}

data class Notification(
    val id: Long,
    val userId: Long,
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val preparationId: Long?,
    val serviceId: Long?,
    val createdAt: Long,
    val readAt: Long?,
) {
    val unread get() = readAt == null
}

data class ActivityEntry(
    val id: Long,
    val userId: Long?,
    val username: String?,
    val action: String,
    val details: String,
    val at: Long,
    /** This entry's link in the hash chain. */
    val hash: String? = null,
)

/** Whether the activity log still matches its hash chain. */
data class LogIntegrity(
    val entries: Int,
    /** The first entry whose hash doesn't match, if someone edited or deleted log rows outside the app. */
    val firstBrokenId: Long?,
    /** The newest entry's hash: printed on reports so a later check can prove nothing older changed. */
    val head: String?,
    val headId: Long? = null,
) {
    val intact get() = firstBrokenId == null
}
