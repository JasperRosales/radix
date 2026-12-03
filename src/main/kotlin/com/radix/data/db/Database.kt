package com.radix.data.db

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/** A read-only view of the current result row. */
class Row(private val rs: ResultSet) {
    fun long(column: String): Long = rs.getLong(column)
    fun longOrNull(column: String): Long? = rs.getLong(column).takeUnless { rs.wasNull() }
    fun int(column: String): Int = rs.getInt(column)
    fun string(column: String): String = rs.getString(column) ?: ""
    fun stringOrNull(column: String): String? = rs.getString(column)
    fun bool(column: String): Boolean = rs.getInt(column) != 0
    inline fun <reified E : Enum<E>> enum(column: String): E = enumValueOf(string(column))
}

/**
 * One SQLite connection shared by the app. Calls are serialised with a re-entrant lock,
 * so a transaction can call other repository methods on the same thread.
 */
class Database private constructor(url: String) : AutoCloseable {
    private val connection: Connection = DriverManager.getConnection(url)
    private val lock = ReentrantLock()

    init {
        execute("PRAGMA foreign_keys = ON")
        execute("PRAGMA busy_timeout = 5000")
        if (!url.endsWith(":memory:")) execute("PRAGMA journal_mode = WAL")
    }

    fun execute(sql: String) = lock.withLock { connection.createStatement().use { it.execute(sql) } }

    fun <T> query(sql: String, vararg args: Any?, map: (Row) -> T): List<T> = lock.withLock {
        connection.prepareStatement(sql).use { st ->
            bind(st, args)
            st.executeQuery().use { rs ->
                val row = Row(rs)
                buildList { while (rs.next()) add(map(row)) }
            }
        }
    }

    fun <T> single(sql: String, vararg args: Any?, map: (Row) -> T): T? = query(sql, *args, map = map).firstOrNull()

    fun count(sql: String, vararg args: Any?): Int = single(sql, *args) { it.int("n") } ?: 0

    fun update(sql: String, vararg args: Any?): Int = lock.withLock {
        connection.prepareStatement(sql).use { st -> bind(st, args); st.executeUpdate() }
    }

    /** Runs an INSERT and returns the new row id. */
    fun insert(sql: String, vararg args: Any?): Long = lock.withLock {
        update(sql, *args)
        connection.createStatement().use { st -> st.executeQuery("SELECT last_insert_rowid()").use { it.next(); it.getLong(1) } }
    }

    /** All or nothing: rolls back if [block] throws. Nested calls join the outer transaction. */
    fun <T> transaction(block: () -> T): T = lock.withLock {
        if (!connection.autoCommit) return block()
        connection.autoCommit = false
        try {
            val result = block()
            connection.commit()
            result
        } catch (e: Throwable) {
            connection.rollback()
            throw e
        } finally {
            connection.autoCommit = true
        }
    }

    var userVersion: Int
        get() = lock.withLock { connection.createStatement().use { st -> st.executeQuery("PRAGMA user_version").use { it.next(); it.getInt(1) } } }
        set(value) { execute("PRAGMA user_version = $value") }

    override fun close() = lock.withLock { connection.close() }

    private fun bind(st: PreparedStatement, args: Array<out Any?>) {
        args.forEachIndexed { i, arg ->
            val index = i + 1
            when (arg) {
                null -> st.setObject(index, null)
                is Boolean -> st.setInt(index, if (arg) 1 else 0)
                is Enum<*> -> st.setString(index, arg.name)
                is Int -> st.setInt(index, arg)
                is Long -> st.setLong(index, arg)
                is Double -> st.setDouble(index, arg)
                else -> st.setString(index, arg.toString())
            }
        }
    }

    companion object {
        fun file(file: File): Database {
            file.parentFile?.mkdirs()
            return Database("jdbc:sqlite:${file.absolutePath}").also { ownerOnly(file) }
        }

        /**
         * On Linux and macOS only the signed-in user may read the database file (SQLite gives its WAL files the
         * same mode). On Windows it sits in the user's own %APPDATA%, which other standard users can't open.
         */
        private fun ownerOnly(file: File) {
            runCatching { Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("rw-------")) }
        }

        fun inMemory(): Database = Database("jdbc:sqlite::memory:")
    }
}
