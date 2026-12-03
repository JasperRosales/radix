package com.radix.service

import com.radix.app.AppContainer
import com.radix.domain.engine.NodeStatus
import com.radix.domain.model.Category
import com.radix.domain.model.ChangeEntity
import com.radix.domain.model.ConditionOutcome
import com.radix.domain.model.Fact
import com.radix.domain.model.ItemState
import com.radix.domain.model.NotificationKind
import com.radix.domain.model.Questionnaire
import com.radix.domain.model.Role
import com.radix.domain.model.Validity
import com.radix.data.repo.RequirementDraft
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** One test (or a few) per question the capstone panel asked. */
class PanelFeaturesTest {
    private val clock = MutableClock(1_780_000_000_000)
    private val app = AppContainer.inMemory(clock, exports = Files.createTempDirectory("radix").toFile())
    private val admin = app.auth.login(DefaultAdministrator.USERNAME, DefaultAdministrator.PASSWORD)
    private val juan = app.auth.register("Juan Dela Cruz", "juan", null, "password123", "password123", acceptedPrivacy = true).user
    private fun req(name: String) = app.catalog.requirements().values.first { it.name == name }.id
    private fun service(prefix: String) = app.catalog.directory().first { it.service.name.startsWith(prefix) }.service
    private fun days(n: Long) = TimeUnit.DAYS.toMillis(n)
    private fun editor() = app.auth.createAccount(admin, "Maria Santos", "maria", null, Role.EDITOR).first

    // 1. Accuracy: a responsible administrator and a verification date for every service.
    @Test fun `every service has a responsible administrator, and verifying records the date`() {
        assertTrue(app.catalog.directory().all { it.service.responsibleId == admin.id })
        val sss = service("SS number")
        app.serviceAdmin.verify(admin, sss.id, "Checked the SSS page")
        val after = app.catalog.detail(sss.id)!!.service
        assertEquals(Validity.VERIFIED, after.validity)
        assertEquals(clock.now(), after.lastVerifiedAt)
    }

    // 2. Outdated information: a review cycle per service, reminders, and an update history.
    @Test fun `a service falls due for review and its responsible administrator is reminded`() {
        val sss = service("SS number")
        app.serviceAdmin.verify(admin, sss.id, null)
        clock.time += days(170)
        assertTrue(app.catalog.detail(sss.id)!!.service.reviewSoon(clock.now()))
        app.notifications.sweepReviews(admin)
        app.notifications.sweepReviews(admin) // the same day again: no second reminder
        assertEquals(1, app.notifications.forUser(admin).count { it.kind == NotificationKind.REVIEW })
        clock.time += days(11)
        assertEquals(Validity.NEEDS_REVIEW, app.catalog.detail(sss.id)!!.service.effectiveValidity(clock.now()))
    }

    @Test fun `changing a verified service records who changed what and sends it back for review`() {
        val maria = editor()
        val ph = service("PhilHealth member information")
        app.serviceAdmin.verify(admin, ph.id, null)
        app.serviceAdmin.save(maria, ServiceDraft.of(app.catalog.detail(ph.id)!!).copy(processingInfo = "Same day"))
        val latest = app.catalog.history(ph.id).first()
        assertEquals(ChangeEntity.SERVICE, latest.entity)
        assertEquals("Maria Santos", latest.byName)
        assertTrue(latest.details.any { "Same day" in it })
        assertEquals(Validity.NEEDS_REVIEW, app.catalog.detail(ph.id)!!.service.validity)
    }

    // 3. Scope.
    @Test fun `coverage states exactly which agencies and how many services are included`() {
        val c = app.catalog.coverage()
        assertEquals(app.catalog.directory().size, c.services)
        assertEquals(5, c.agencies.size)
        assertEquals(c.services, c.byAgency.values.sum())
    }

    // 6. Conditional requirements: the applicant's answers decide them.
    @Test fun `situation answers decide conditional requirements in every folder`() {
        val folder = app.preparations.start(juan, service("PhilHealth member information").id)
        val marriage = req("PSA marriage certificate")
        assertEquals(ConditionOutcome.UNANSWERED, app.preparations.open(juan, folder).analysis.node(marriage)?.condition)
        app.preparations.setFact(juan, null, Fact.CIVIL_STATUS, "SINGLE")
        val view = app.preparations.open(juan, folder)
        assertEquals(NodeStatus.NOT_APPLICABLE, view.analysis.node(marriage)?.status)
        assertEquals("SINGLE", view.facts[Fact.CIVIL_STATUS])
        assertFailsWith<ActionError> { app.preparations.setFact(juan, null, Fact.CIVIL_STATUS, "COMPLICATED") }
        // The activity log administrators read names the question, never the answer.
        assertTrue(app.activity.recent(10, null, "juan").none { "SINGLE" in it.details.uppercase() })
    }

    // 7. Shared requirements: one document, every folder.
    @Test fun `a document marked in one folder is reused by the others, and new folders start with it`() {
        val umid = app.preparations.start(juan, service("UMID").id)
        val birth = req("PSA birth certificate")
        app.preparations.setState(juan, umid, birth, ItemState.COMPLETED)
        val nbi = app.preparations.start(juan, service("PhilHealth member registration").id)
        assertEquals(ItemState.COMPLETED, app.preparations.open(juan, nbi).states[birth], "new folder prefilled")
        val back = app.preparations.setState(juan, nbi, birth, ItemState.NEEDS_VERIFICATION)
        assertEquals(listOf("UMID card application"), back.alsoUpdated)
        assertEquals(ItemState.NEEDS_VERIFICATION, app.preparations.open(juan, umid).states[birth])
    }

    @Test fun `a near-duplicate requirement name is refused`() {
        assertFailsWith<ActionError> {
            app.requirementAdmin.save(admin, RequirementDraft(name = "PSA Birth Certificate.", description = "Again", category = Category.PRIMARY))
        }
    }

    // 8. Security.
    @Test fun `five wrong passwords lock the account for fifteen minutes`() {
        repeat(AuthService.MAX_ATTEMPTS) { assertFailsWith<ActionError> { app.auth.login("juan", "wrong-pass1") } }
        val locked = assertFailsWith<ActionError> { app.auth.login("juan", "password123") }
        assertTrue("Try again in 15 minutes" in locked.message!!, locked.message)
        clock.time += TimeUnit.MINUTES.toMillis(AuthService.LOCK_MINUTES + 1)
        assertEquals("juan", app.auth.login("juan", "password123").username)
    }

    @Test fun `registering needs the privacy notice accepted`() {
        assertFailsWith<ActionError> { app.auth.register("Ana Reyes", "ana", null, "password123", "password123", acceptedPrivacy = false) }
        assertNotNull(app.auth.privacyAcceptedAt(juan))
    }

    @Test fun `an applicant can export their data and delete their account`() {
        val folder = app.preparations.start(juan, service("UMID").id)
        app.preparations.setNote(juan, folder, "Bring photocopies")
        val json = app.privacy.exportMyData(juan).readText()
        assertTrue("\"juan\"" in json && "Bring photocopies" in json)
        assertFalse("\$2a\$" in json, "no password hashes in the export")

        assertFailsWith<ActionError> { app.auth.deleteOwnAccount(juan, "wrong-pass1") }
        app.auth.deleteOwnAccount(juan, "password123")
        assertFailsWith<ActionError> { app.auth.login("juan", "password123") }
        assertFailsWith<ActionError> { app.auth.deleteOwnAccount(admin, DefaultAdministrator.PASSWORD) }
        assertTrue(app.activity.verify().intact, "deleting an account doesn't break the log's hash chain")
    }

    // 9. Administrator control: roles, permissions and a tamper-evident log.
    @Test fun `editors change content but can't verify, assign responsibility or manage users`() {
        val maria = editor()
        val ph = service("PhilHealth member information")
        val draft = ServiceDraft.of(app.catalog.detail(ph.id)!!)
        app.serviceAdmin.save(maria, draft.copy(summary = "Update your PhilHealth record."))
        assertFailsWith<ActionError> { app.serviceAdmin.verify(maria, ph.id, null) }
        assertFailsWith<ActionError> { app.serviceAdmin.save(maria, draft.copy(responsibleId = maria.id)) }
        assertFailsWith<ActionError> { app.auth.allUsers(maria) }
        assertFailsWith<ActionError> { app.preparations.start(maria, ph.id) }
    }

    @Test fun `editing or deleting a log entry outside the app is detected`() {
        app.auth.login("juan", "password123")
        val before = app.activity.verify()
        assertTrue(before.intact)
        app.db.update("UPDATE activity_logs SET details = 'nothing happened' WHERE id = 2")
        assertEquals(2L, app.activity.verify().firstBrokenId)
        app.db.update("UPDATE activity_logs SET details = (SELECT details FROM activity_logs WHERE id = 3) WHERE id = 2")
        app.db.update("DELETE FROM activity_logs WHERE id = 3")
        assertFalse(app.activity.verify().intact)
    }

    // 10. Evaluation: answers are combined into weighted means.
    @Test fun `questionnaire answers combine into means per characteristic`() {
        val ana = app.auth.register("Ana Reyes", "ana", null, "password123", "password123", acceptedPrivacy = true).user
        assertFailsWith<ActionError> { app.evaluation.submit(juan, mapOf(Questionnaire.items.first().key to 5), null) }
        app.evaluation.submit(juan, Questionnaire.itemsFor(juan).associate { it.key to 5 }, "Clear")
        app.evaluation.submit(ana, Questionnaire.itemsFor(ana).associate { it.key to 3 }, null)
        app.evaluation.submit(ana, Questionnaire.itemsFor(ana).associate { it.key to 4 }, null) // answering again replaces
        val r = app.evaluation.results(admin)
        assertEquals(2, r.respondents)
        assertEquals(4.5, r.overall!!.mean, 1e-9)
        assertEquals("Strongly agree", Questionnaire.interpret(r.overall!!.mean))
        assertTrue(Questionnaire.itemsFor(juan).none { it.staffOnly })
        assertFailsWith<ActionError> { app.evaluation.results(juan) }
    }
}
