package com.radix

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import com.radix.app.AppContainer
import com.radix.data.db.AppPaths
import com.radix.service.Clock
import com.radix.service.MutableClock
import com.radix.ui.App
import com.radix.ui.core.AppDispatchers
import com.radix.ui.core.AppState
import com.radix.ui.core.FolderTab
import com.radix.ui.core.Route
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/*
 * Headless screenshots of every screen against a throwaway database filled with DemoData:
 *   ./gradlew preview                 all shots -> build/shots/
 *   ./gradlew preview -Pshots=home,folder-tree
 */
private val outDir = File("build/shots")
private lateinit var only: Set<String>

fun render(name: String, w: Int = 1380, h: Int = 880, millis: Int = 2400, content: @Composable () -> Unit) {
    if (only.isNotEmpty() && name !in only) return
    ImageComposeScene(w, h, Density(1f), content = content).use { scene ->
        var t = 0L
        while (t <= millis) { scene.render(t * 1_000_000); t += 16 }
        File(outDir, "$name.png").apply { parentFile.mkdirs() }
            .writeBytes(scene.render(millis * 1_000_000L + 16_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }
    println("shot $name")
}

fun main(args: Array<String>) {
    only = args.flatMap { it.split(",") }.filter { it.isNotBlank() }.toSet()
    AppDispatchers.usePreview()
    AppPaths.home.deleteRecursively()
    val clock = MutableClock(Clock.system.now())
    val c = AppContainer.open(AppPaths.database, clock)
    val cast = DemoData.populate(c, clock)
    val umid = c.catalog.directory().first { it.service.name.startsWith("UMID") }.service.id
    val sssNumber = c.catalog.requirements().values.first { it.name == "SS number" }.id
    val phUpdate = c.catalog.directory().first { it.service.name.startsWith("PhilHealth member information") }.service.id

    fun shot(name: String, user: com.radix.domain.model.User?, route: Route? = null, dark: Boolean = false, millis: Int = 2400, setup: (AppState) -> Unit = {}) {
        val app = AppState(c)
        app.dark = dark
        user?.let(app::signIn)
        route?.let { app.nav.go(it) }
        setup(app)
        render(name, millis = millis) { App(app) }
    }

    // The splash at four moments: rosette inking in, tree growing, name settling, complete.
    listOf(500, 950, 1500, 2600).forEach { ms -> render("splash-$ms", millis = ms) { com.radix.ui.splash.Splash(ready = true) {} } }
    shot("signin", null)
    shot("home", cast.applicant)
    shot("home-dark", cast.applicant, dark = true)
    shot("directory", cast.applicant, Route.Directory)
    shot("service", cast.applicant, Route.ServiceInfo(umid))
    shot("folder-plan", cast.applicant, Route.Folder(cast.umidFolder, FolderTab.PLAN))
    shot("folder-tree", cast.applicant, Route.Folder(cast.umidFolder, FolderTab.TREE))
    shot("folder-tree-dark", cast.applicant, Route.Folder(cast.umidFolder, FolderTab.TREE), dark = true)
    shot("folder-why", cast.applicant, Route.Folder(cast.umidFolder, FolderTab.WHY))
    shot("folder-situation", cast.applicant, Route.Folder(cast.updateFolder, FolderTab.PLAN))
    shot("folder-situation-why", cast.applicant, Route.Folder(cast.updateFolder, FolderTab.WHY))
    shot("folder-guide", cast.applicant, Route.Folder(cast.umidFolder, FolderTab.GUIDE))
    shot("folder-history", cast.applicant, Route.Folder(cast.umidFolder, FolderTab.HISTORY))
    shot("folders", cast.applicant, Route.Folders)
    shot("notifications", cast.applicant, Route.Notifications)
    shot("account", cast.applicant, Route.Account)
    shot("evaluate", cast.applicant, Route.Evaluate)
    shot("service-history", cast.applicant, Route.ServiceInfo(phUpdate, com.radix.ui.applicant.InfoTab.HISTORY))
    shot("editor-home", cast.editor)
    shot("dashboard", cast.admin)
    shot("dashboard-dark", cast.admin, dark = true)
    // Mid-arrival frames, to check the entrance choreography (figures counting, columns rising, cards settling).
    shot("home-arriving", cast.applicant, millis = 420)
    shot("dashboard-arriving", cast.admin, millis = 650)
    shot("services", cast.admin, Route.Services)
    shot("editor", cast.admin, Route.EditService(umid))
    shot("requirements", cast.admin, Route.Requirements(sssNumber))
    shot("verification", cast.admin, Route.Verification)
    shot("users", cast.admin, Route.Users)
    shot("activity", cast.admin, Route.Activity)
    shot("reports", cast.admin, Route.Reports)
    c.close()
    kotlin.system.exitProcess(0)
}
