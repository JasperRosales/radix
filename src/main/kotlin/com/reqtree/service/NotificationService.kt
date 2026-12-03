package com.reqtree.service

import com.reqtree.data.repo.ActivityRepository
import com.reqtree.data.repo.NotificationRepository
import com.reqtree.data.repo.PreparationRepository
import com.reqtree.data.repo.UserRepository
import com.reqtree.domain.model.Notification
import com.reqtree.domain.model.NotificationKind
import com.reqtree.domain.model.Permission
import com.reqtree.domain.model.PreparationStatus
import com.reqtree.domain.model.User
import java.util.concurrent.TimeUnit

/** The in-app notification centre: reminders, update notices and announcements. */
class NotificationService(
    private val notifications: NotificationRepository,
    private val preparations: PreparationRepository,
    private val users: UserRepository,
    private val activity: ActivityRepository,
    private val catalog: CatalogService,
    private val clock: Clock,
) {
    fun forUser(user: User): List<Notification> = notifications.forUser(user.id)
    fun unreadCount(user: User): Int = notifications.unreadCount(user.id)
    fun markRead(id: Long) = notifications.markRead(id, clock.now())
    fun markAllRead(user: User) = notifications.markAllRead(user.id, clock.now())
    fun delete(id: Long) = notifications.delete(id)

    /**
     * Creates reminders for folders that have sat untouched. Runs when the applicant signs in;
     * each folder is reminded at most once per [REMINDER_EVERY_DAYS].
     */
    fun sweep(user: User): Int {
        if (!user.can(Permission.RECEIVE_REMINDERS)) return 0
        val now = clock.now()
        val gap = TimeUnit.DAYS.toMillis(REMINDER_EVERY_DAYS)
        var created = 0
        preparations.forUser(user.id).filter { it.status == PreparationStatus.ACTIVE }.forEach { p ->
            val last = maxOf(p.lastRemindedAt ?: 0, p.updatedAt)
            if (now - last < gap) return@forEach
            val detail = catalog.detail(p.serviceId) ?: return@forEach
            val analysis = catalog.analyze(detail, preparations.states(p.id))
            val next = analysis.nextUp.firstOrNull()
            if (analysis.progress.remaining > 0 && next != null) {
                notifications.add(
                    user.id, NotificationKind.REMINDER, "${analysis.progress.remaining} left for ${detail.service.name}",
                    "Next up: ${next.requirement.name}. You're ${analysis.progress.percent}% done.", p.id, p.serviceId, now,
                )
                created++
            }
            analysis.blocked.firstOrNull()?.let { blocked ->
                val waitingOn = blocked.missing.mapNotNull { analysis.node(it)?.requirement?.name }.joinToString(", ")
                notifications.add(
                    user.id, NotificationKind.BLOCKED, "${blocked.requirement.name} is waiting",
                    "You can't prepare it until you have: $waitingOn.", p.id, p.serviceId, now,
                )
                created++
            }
            preparations.markReminded(p.id, now)
        }
        return created
    }

    /** Tells applicants with folders for these services that the information changed. */
    fun notifyServiceChanged(serviceIds: Collection<Long>, what: String) {
        val now = clock.now()
        preparations.activeForServices(serviceIds).forEach { p ->
            val name = catalog.service(p.serviceId)?.name ?: return@forEach
            notifications.add(p.userId, NotificationKind.UPDATE, "$name was updated", what, p.id, p.serviceId, now)
        }
    }

    fun announce(admin: User, title: String, body: String): Int {
        admin.require(Permission.SEND_ANNOUNCEMENTS)
        if (title.isBlank()) fail("Give the announcement a title.")
        if (body.isBlank()) fail("Write the announcement.")
        val now = clock.now()
        val recipients = users.activeApplicantIds()
        recipients.forEach { notifications.add(it, NotificationKind.ANNOUNCEMENT, title.trim(), body.trim(), null, null, now) }
        activity.log(admin.id, admin.username, "ANNOUNCEMENT", "\"${title.trim()}\" to ${recipients.size} applicants", now)
        return recipients.size
    }

    fun announcements(): List<Notification> = notifications.announcements()

    companion object { const val REMINDER_EVERY_DAYS = 2L }
}
