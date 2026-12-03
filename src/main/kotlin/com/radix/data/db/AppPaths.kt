package com.radix.data.db

import java.io.File

/** Where the app keeps its database and exported reports on each platform. */
object AppPaths {
    private val os = System.getProperty("os.name").lowercase()
    private val userHome = File(System.getProperty("user.home"))

    /** RADIX_HOME moves everything (database and exports) to one folder; REQTREE_HOME is the old name, still honoured. */
    private val override: File? get() =
        (System.getenv("RADIX_HOME") ?: System.getenv("REQTREE_HOME"))?.takeIf { it.isNotBlank() }?.let(::File)

    val home: File by lazy {
        override ?: when {
            os.contains("win") -> File(System.getenv("APPDATA") ?: userHome.path, "Radix")
            os.contains("mac") -> File(userHome, "Library/Application Support/Radix")
            else -> File(System.getenv("XDG_DATA_HOME") ?: File(userHome, ".local/share").path, "radix")
        }
    }

    val database: File get() = File(home, "radix.db")

    /** PDF reports go here, so people can find them next to their other documents. */
    val exports: File get() = override?.let { File(it, "exports") } ?: File(File(userHome, "Documents"), "Radix")

    /** Where the app kept its database while it was called Requirement Tree. */
    private val legacyDatabase: File? get() = when {
        override != null -> File(override, "requirement-tree.db")
        os.contains("win") -> File(File(System.getenv("APPDATA") ?: userHome.path, "RequirementTree"), "requirement-tree.db")
        os.contains("mac") -> File(userHome, "Library/Application Support/RequirementTree/requirement-tree.db")
        else -> File(File(System.getenv("XDG_DATA_HOME") ?: File(userHome, ".local/share").path, "requirement-tree"), "requirement-tree.db")
    }

    /**
     * Copies a Requirement Tree database (and its WAL files) to the Radix location the first time Radix starts,
     * so upgrading keeps every account and folder. The old files are left where they were.
     */
    fun adoptLegacyDatabase(): Boolean {
        val target = database
        val old = legacyDatabase ?: return false
        if (target.exists() || !old.exists()) return false
        target.parentFile?.mkdirs()
        listOf("", "-wal", "-shm").forEach { suffix ->
            val from = File(old.path + suffix)
            if (from.exists()) from.copyTo(File(target.path + suffix))
        }
        return true
    }
}
