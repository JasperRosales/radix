package com.reqtree.data.db

import java.io.File

/** Where the app keeps its database and exported reports on each platform. */
object AppPaths {
    private val os = System.getProperty("os.name").lowercase()
    private val userHome = File(System.getProperty("user.home"))

    val home: File by lazy {
        System.getenv("REQTREE_HOME")?.takeIf { it.isNotBlank() }?.let(::File) ?: when {
            os.contains("win") -> File(System.getenv("APPDATA") ?: userHome.path, "RequirementTree")
            os.contains("mac") -> File(userHome, "Library/Application Support/RequirementTree")
            else -> File(System.getenv("XDG_DATA_HOME") ?: File(userHome, ".local/share").path, "requirement-tree")
        }
    }

    val database: File get() = File(home, "requirement-tree.db")

    /** PDF reports go here, so people can find them next to their other documents. */
    val exports: File get() = System.getenv("REQTREE_HOME")?.takeIf { it.isNotBlank() }?.let { File(it, "exports") }
        ?: File(File(userHome, "Documents"), "Requirement Tree")
}
