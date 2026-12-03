package com.reqtree

import com.reqtree.app.AppContainer
import com.reqtree.data.db.AppPaths
import com.reqtree.domain.engine.NodeStatus
import com.reqtree.domain.model.ItemState
import com.reqtree.domain.model.Role
import com.reqtree.domain.model.User
import com.reqtree.service.Clock
import com.reqtree.service.DefaultAdministrator
import com.reqtree.service.MutableClock
import java.util.concurrent.TimeUnit

/**
 * Sample applicants, folders and history spread over the last two weeks, for screenshots
 * and demos. Only ever added to a database with no accounts in it.
 */
object DemoData {
    const val PASSWORD = "demo-pass-2026"
    data class Cast(val admin: User, val applicant: User, val umidFolder: Long)

    private val HOUR = TimeUnit.HOURS.toMillis(1)

    fun populate(c: AppContainer, clock: MutableClock, end: Long = System.currentTimeMillis()): Cast {
        check(c.auth.allUsers(defaultAdmin(c)).none { it.role == Role.APPLICANT }) { "This database already has applicants. Demo data is only added to a new one." }
        clock.time = end - TimeUnit.DAYS.toMillis(18)
        val tick = { hours: Int -> clock.time += hours * HOUR }
        val reqs = c.catalog.requirements().values
        fun req(name: String) = reqs.first { it.name.startsWith(name) }.id
        fun svc(name: String) = c.catalog.directory().first { it.service.name.startsWith(name) }.service.id

        val admin = defaultAdmin(c)
        tick(3)
        listOf("SS number registration", "NBI clearance", "PhilHealth member registration", "Pag-IBIG membership registration").forEach {
            c.serviceAdmin.verify(admin, svc(it), "Matched the requirements on the agency's official page."); tick(1)
        }
        val juan = c.auth.register("Juan Dela Cruz", "juan", "juan@example.com", PASSWORD, PASSWORD).user
        val ana = c.auth.register("Ana Reyes", "ana", null, PASSWORD, PASSWORD).user
        val paolo = c.auth.register("Paolo Mendoza", "paolo", null, PASSWORD, PASSWORD).user
        val liza = c.auth.register("Liza Bautista", "liza", null, PASSWORD, PASSWORD).user
        tick(20)

        val p = c.preparations
        val umid = p.start(juan, svc("UMID card application")); tick(2)
        p.setState(juan, umid, req("PSA birth certificate"), ItemState.COMPLETED); tick(26)
        p.setState(juan, umid, req("Valid government-issued ID"), ItemState.NEEDS_VERIFICATION); tick(30)
        p.setNote(juan, umid, "SSS Balayan branch is open 8 AM to 5 PM on weekdays. Bring photocopies.")

        val nbi = p.start(juan, svc("NBI clearance")); tick(5)
        p.setState(juan, nbi, req("Active email address"), ItemState.COMPLETED); tick(22)
        p.setState(juan, nbi, req("NBI Clearance online account"), ItemState.COMPLETED); tick(28)

        val health = p.start(juan, svc("PhilHealth member registration")); tick(3)
        completeAll(c, juan, health, clock)
        tick(18)

        val anaSss = p.start(ana, svc("SS number registration")); tick(4)
        p.setState(ana, anaSss, req("PSA birth certificate"), ItemState.UNAVAILABLE); tick(20)
        p.setState(ana, anaSss, req("Baptismal certificate"), ItemState.COMPLETED); tick(30)
        p.start(ana, svc("UMID card application")); tick(28)

        val paoloNbi = p.start(paolo, svc("NBI clearance")); tick(9)
        p.setState(paolo, paoloNbi, req("Active email address"), ItemState.COMPLETED); tick(25)
        val paoloPag = p.start(paolo, svc("Pag-IBIG membership registration")); tick(2)
        completeAll(c, paolo, paoloPag, clock)
        tick(20)

        p.start(liza, svc("UMID card application")); tick(6)
        val lizaPh = p.start(liza, svc("PhilHealth member registration")); tick(3)
        p.setState(liza, lizaPh, req("Valid government-issued ID"), ItemState.UNAVAILABLE); tick(24)
        p.setState(liza, lizaPh, req("PSA birth certificate"), ItemState.COMPLETED); tick(12)

        c.notifications.announce(admin, "We're reviewing the directory",
            "Each service is being checked against its agency's official page. Look for the Verified stamp, and confirm fees with the agency before you go.")
        tick(6)
        check(clock.time <= end) { "Demo history ran past today; shorten the gaps." }
        clock.time = end
        c.notifications.sweep(juan)
        return Cast(admin, juan, umid)
    }

    private fun defaultAdmin(c: AppContainer) = c.auth.login(DefaultAdministrator.USERNAME, DefaultAdministrator.PASSWORD)

    /** Marks whatever is next until the folder is ready, a little at a time. */
    private fun completeAll(c: AppContainer, user: User, folder: Long, clock: MutableClock) {
        repeat(30) {
            val view = c.preparations.open(user, folder)
            val next = view.analysis.nextUp.firstOrNull { it.status == NodeStatus.PENDING } ?: return
            c.preparations.setState(user, folder, next.requirement.id, ItemState.COMPLETED)
            clock.time += 9 * HOUR
        }
    }
}

/** ./gradlew demoData: fills an empty database (REQTREE_HOME or the default location). */
fun main() {
    val clock = MutableClock(Clock.system.now())
    AppContainer.open(AppPaths.database, clock).use { c ->
        runCatching { DemoData.populate(c, clock) }
            .onSuccess { println("Demo data added to ${AppPaths.database}. Applicants juan, ana, paolo and liza use password ${DemoData.PASSWORD}; the administrator is ${DefaultAdministrator.USERNAME}.") }
            .onFailure { println(it.message) }
    }
}
