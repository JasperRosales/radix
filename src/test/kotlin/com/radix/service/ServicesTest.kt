package com.radix.service

import com.radix.app.AppContainer
import com.radix.app.SelfTest
import com.radix.domain.engine.NodeStatus
import com.radix.domain.model.ItemState
import com.radix.domain.model.PreparationStatus
import com.radix.domain.model.Role
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ServicesTest {
    private val clock = MutableClock(1_780_000_000_000)
    private val app = AppContainer.inMemory(clock, exports = Files.createTempDirectory("rt").toFile())
    private val admin = app.auth.login(DefaultAdministrator.USERNAME, DefaultAdministrator.PASSWORD)
    private val juan = app.auth.register("Juan Dela Cruz", "juan", "juan@example.com", "password123", "password123", acceptedPrivacy = true)

    private fun req(name: String) = app.catalog.requirements().values.first { it.name == name }
    private fun service(prefix: String) = app.catalog.directory().first { it.service.name.startsWith(prefix) }.service

    @Test fun `seed has every agency and no dependency cycles`() {
        assertEquals(5, app.catalog.agencies().size)
        assertTrue(app.catalog.directory().size >= 14)
        assertNull(app.requirementAdmin.health().cycle)
    }

    @Test fun `login, wrong password and deactivation`() {
        assertEquals(Role.APPLICANT, app.auth.login("JUAN", "password123").role)
        assertFailsWith<ActionError> { app.auth.login("juan", "nope") }
        app.auth.setActive(admin, juan.user.id, false)
        assertFailsWith<ActionError> { app.auth.login("juan", "password123") }
        assertFailsWith<ActionError> { app.auth.setActive(admin, admin.id, false) }
        assertFalse(app.auth.ensureDefaultAdministrator(), "the built-in administrator is created only once")
        assertEquals(DefaultAdministrator.EMAIL, admin.email)
        assertEquals(Role.ADMINISTRATOR, admin.role)
    }

    @Test fun `recovery code resets the password once`() {
        val fresh = app.auth.recover("juan", juan.recoveryCode.lowercase(), "newpass123", "newpass123")
        app.auth.login("juan", "newpass123")
        assertFailsWith<ActionError> { app.auth.recover("juan", juan.recoveryCode, "other1234", "other1234") }
        app.auth.recover("juan", fresh, "other1234", "other1234")
    }

    @Test fun `folder progress follows the dependency engine`() {
        val umid = service("UMID")
        val id = app.preparations.start(juan.user, umid.id)
        assertEquals(id, app.preparations.start(juan.user, umid.id), "starting twice reuses the folder")
        var view = app.preparations.open(juan.user, id)
        assertEquals(NodeStatus.BLOCKED, view.analysis.node(req("SS number").id)?.status)
        view = app.preparations.setState(juan.user, id, req("PSA birth certificate").id, ItemState.COMPLETED)
        assertEquals(NodeStatus.PENDING, view.analysis.node(req("SS number").id)?.status)
        view.analysis.sequence.forEach { rid ->
            val node = view.analysis.node(rid)!!
            if (node.inPlan && node.status != NodeStatus.COMPLETED) view = app.preparations.setState(juan.user, id, rid, ItemState.COMPLETED)
        }
        assertEquals(PreparationStatus.COMPLETED, view.preparation.status)
        assertTrue(app.notifications.forUser(juan.user).any { it.title.startsWith("Ready to apply") })
        assertTrue(app.reports.folderReport(juan.user, id).length() > 1000)
    }

    @Test fun `admin cannot create a dependency loop`() {
        val error = assertFailsWith<ActionError> {
            app.requirementAdmin.addDependency(admin, req("PSA birth certificate").id, req("At least one posted contribution").id, null)
        }
        assertTrue(error.message!!.contains("loop"))
    }

    @Test fun `editing a requirement notifies affected folders`() {
        val id = app.preparations.start(juan.user, service("UMID").id)
        val impact = app.requirementAdmin.impact(req("PSA birth certificate").id)
        assertTrue(impact.services.any { it.name.startsWith("UMID") } && impact.activeFolders == 1)
        app.requirementAdmin.addDependency(admin, req("UMID card application form").id, req("Active email address").id, "test")
        assertTrue(app.notifications.forUser(juan.user).any { it.preparationId == id })
    }

    @Test fun `verification and reminders`() {
        val s = service("NBI clearance (first")
        app.serviceAdmin.verify(admin, s.id, "Checked")
        assertEquals(com.radix.domain.model.Validity.VERIFIED, app.catalog.service(s.id)?.effectiveValidity(clock.now()))
        app.preparations.start(juan.user, s.id)
        clock.time += 3L * 24 * 3600 * 1000
        assertTrue(app.notifications.sweep(juan.user) > 0)
        assertEquals(0, app.notifications.sweep(juan.user), "reminders are throttled")
        assertNotNull(app.reports.adminReport(admin))
    }

    @Test fun `packaged self test passes`() = assertTrue(SelfTest.run(null))
}
