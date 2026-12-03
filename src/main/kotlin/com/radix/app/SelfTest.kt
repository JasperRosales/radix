package com.radix.app

import com.radix.domain.model.Administrator
import com.radix.service.DefaultAdministrator
import com.radix.domain.engine.NodeStatus
import com.radix.domain.model.ItemState
import java.io.File
import java.nio.file.Files

/**
 * `Radix --self-test [result-file]` checks the packaged app without opening a window:
 * it creates a SQLite database on disk, seeds it, signs in, runs the dependency engine, writes a
 * PDF and reopens the database. CI runs it on the built Windows app before publishing a release.
 */
object SelfTest {
    fun run(resultFile: File?): Boolean {
        val log = mutableListOf<String>()
        fun check(what: String, ok: Boolean) {
            log += (if (ok) "PASS " else "FAIL ") + what
            if (!ok) error(what)
        }
        val passed = runCatching {
            val dir = Files.createTempDirectory("radix-selftest").toFile()
            val dbFile = File(dir, "selftest.db")
            AppContainer.open(dbFile, exports = { File(dir, "exports") }).use { app ->
                check("database created at ${dbFile.absolutePath}", dbFile.exists())
                check("catalog seeded", app.catalog.directory().size >= 10)
                val admin = app.auth.login(DefaultAdministrator.USERNAME, DefaultAdministrator.PASSWORD)
                check("built-in administrator signs in", admin is Administrator)
                val reg = app.auth.register("Juan Dela Cruz", "juan", null, "password123", "password123", acceptedPrivacy = true)
                val user = app.auth.login("juan", "password123")
                check("applicant signs in", user.id == reg.user.id)
                val service = app.catalog.directory().first { it.service.name.startsWith("UMID") }
                val folder = app.preparations.start(user, service.service.id)
                val birth = app.catalog.requirements().values.first { it.name == "PSA birth certificate" }
                var view = app.preparations.open(user, folder)
                check("dependency engine orders the plan", view.analysis.sequence.first() == birth.id || view.analysis.stages.first().contains(birth.id))
                check("prerequisites start blocked", view.analysis.nodes.values.any { it.status == NodeStatus.BLOCKED })
                view = app.preparations.setState(user, folder, birth.id, ItemState.COMPLETED)
                check("progress saved", app.preparations.open(user, folder).states[birth.id] == ItemState.COMPLETED)
                check("history recorded", view.events.isNotEmpty())
                check("order explained step by step", com.radix.service.PlanExplainer.explain(view.analysis).size == 5)
                val pdf = app.reports.folderReport(user, folder)
                check("PDF report written (${pdf.length()} bytes)", pdf.exists() && pdf.length() > 1000)
            }
            AppContainer.open(dbFile, exports = { File(dir, "exports") }).use { app ->
                check("data survives a restart", app.auth.login("juan", "password123").fullName == "Juan Dela Cruz")
                check("activity log hash chain intact", app.activity.verify().intact)
            }
            dir.deleteRecursively()
        }.onFailure { log += "ERROR ${it::class.simpleName}: ${it.message}" }.isSuccess
        log += if (passed) "SELF-TEST PASSED" else "SELF-TEST FAILED"
        val text = log.joinToString(System.lineSeparator())
        println(text)
        resultFile?.let { runCatching { it.parentFile?.mkdirs(); it.writeText(text) } }
        return passed
    }
}
