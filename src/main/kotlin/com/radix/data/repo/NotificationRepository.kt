package com.radix.data.repo

import com.radix.data.db.Database
import com.radix.domain.model.Notification
import com.radix.domain.model.NotificationKind

interface NotificationRepository {
    fun add(userId: Long, kind: NotificationKind, title: String, body: String, preparationId: Long?, serviceId: Long?, at: Long): Long
    fun forUser(userId: Long, limit: Int = 100): List<Notification>
    fun unreadCount(userId: Long): Int
    fun markRead(id: Long, at: Long)
    fun markAllRead(userId: Long, at: Long)
    fun delete(id: Long)
    /** When this user last got a notification of [kind], if ever. */
    fun lastOfKind(userId: Long, kind: NotificationKind): Long?
    /** Announcements sent by administrators, newest first (one row per announcement). */
    fun announcements(limit: Int = 20): List<Notification>
}

class SqliteNotificationRepository(private val db: Database) : NotificationRepository {
    override fun add(userId: Long, kind: NotificationKind, title: String, body: String, preparationId: Long?, serviceId: Long?, at: Long) = db.insert(
        "INSERT INTO notifications(user_id, kind, title, body, application_id, service_id, created_at) VALUES(?,?,?,?,?,?,?)",
        userId, kind, title, body, preparationId, serviceId, at,
    )

    override fun forUser(userId: Long, limit: Int) = db.query(
        "SELECT * FROM notifications WHERE user_id = ? ORDER BY created_at DESC, id DESC LIMIT ?", userId, limit,
    ) {
        Notification(
            it.long("id"), it.long("user_id"), it.enum("kind"), it.string("title"), it.string("body"),
            it.longOrNull("application_id"), it.longOrNull("service_id"), it.long("created_at"), it.longOrNull("read_at"),
        )
    }

    override fun unreadCount(userId: Long) =
        db.count("SELECT COUNT(*) n FROM notifications WHERE user_id = ? AND read_at IS NULL", userId)

    override fun markRead(id: Long, at: Long) {
        db.update("UPDATE notifications SET read_at = ? WHERE id = ? AND read_at IS NULL", at, id)
    }

    override fun markAllRead(userId: Long, at: Long) {
        db.update("UPDATE notifications SET read_at = ? WHERE user_id = ? AND read_at IS NULL", at, userId)
    }

    override fun lastOfKind(userId: Long, kind: NotificationKind) =
        db.single("SELECT MAX(created_at) t FROM notifications WHERE user_id = ? AND kind = ?", userId, kind) { it.longOrNull("t") }

    override fun delete(id: Long) {
        db.update("DELETE FROM notifications WHERE id = ?", id)
    }

    override fun announcements(limit: Int) = db.query(
        """SELECT MIN(id) id, 0 user_id, kind, title, body, NULL application_id, NULL service_id, created_at, NULL read_at
           FROM notifications WHERE kind = ? GROUP BY title, body, created_at ORDER BY created_at DESC LIMIT ?""",
        NotificationKind.ANNOUNCEMENT, limit,
    ) {
        Notification(it.long("id"), 0, NotificationKind.ANNOUNCEMENT, it.string("title"), it.string("body"), null, null, it.long("created_at"), null)
    }
}
