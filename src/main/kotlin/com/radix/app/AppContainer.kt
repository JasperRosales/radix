package com.radix.app

import com.radix.data.db.AppPaths
import com.radix.data.db.Database
import com.radix.data.db.Schema
import com.radix.data.repo.SqliteActivityRepository
import com.radix.data.repo.SqliteEvaluationRepository
import com.radix.data.repo.SqliteFactRepository
import com.radix.data.repo.SqliteHistoryRepository
import com.radix.data.repo.SqliteNotificationRepository
import com.radix.data.repo.SqlitePreparationRepository
import com.radix.data.repo.SqliteRequirementRepository
import com.radix.data.repo.SqliteServiceRepository
import com.radix.data.repo.SqliteUserRepository
import com.radix.data.seed.Seed
import com.radix.domain.engine.DependencyAnalyzer
import com.radix.service.AnalyticsService
import com.radix.service.AuthService
import com.radix.service.BCryptHasher
import com.radix.service.CatalogService
import com.radix.service.Clock
import com.radix.service.DefaultAdministrator
import com.radix.service.EvaluationService
import com.radix.service.NotificationService
import com.radix.service.PasswordHasher
import com.radix.service.PreparationService
import com.radix.service.PrivacyService
import com.radix.service.ReportService
import com.radix.service.RequirementAdminService
import com.radix.service.ServiceAdminService
import java.io.File

/**
 * Wires the layers together by hand: database -> repositories -> services.
 * The UI only ever talks to the services.
 */
class AppContainer(
    val db: Database,
    val clock: Clock = Clock.system,
    hasher: PasswordHasher = BCryptHasher(),
    exports: () -> File = { AppPaths.exports },
) : AutoCloseable {
    private val users = SqliteUserRepository(db)
    private val serviceRepo = SqliteServiceRepository(db)
    private val requirementRepo = SqliteRequirementRepository(db)
    private val preparationRepo = SqlitePreparationRepository(db)
    private val notificationRepo = SqliteNotificationRepository(db)
    private val activityRepo = SqliteActivityRepository(db)
    private val historyRepo = SqliteHistoryRepository(db)
    private val factRepo = SqliteFactRepository(db)
    private val evaluationRepo = SqliteEvaluationRepository(db)

    val auth = AuthService(users, activityRepo, hasher, clock)
    val catalog = CatalogService(serviceRepo, requirementRepo, preparationRepo, historyRepo, DependencyAnalyzer())
    val notifications = NotificationService(notificationRepo, preparationRepo, users, activityRepo, catalog, clock)
    val preparations = PreparationService(preparationRepo, notificationRepo, factRepo, activityRepo, catalog, clock)
    val serviceAdmin = ServiceAdminService(serviceRepo, requirementRepo, users, historyRepo, activityRepo, notifications, clock)
    val requirementAdmin = RequirementAdminService(requirementRepo, serviceRepo, preparationRepo, activityRepo, historyRepo, notifications, clock)
    val analytics = AnalyticsService(catalog, preparationRepo, users, activityRepo, clock)
    val evaluation = EvaluationService(evaluationRepo, catalog, preparationRepo, requirementRepo, activityRepo, clock)
    val reports = ReportService(preparations, analytics, catalog, evaluation, activityRepo, clock, exports)
    val privacy = PrivacyService(users, preparations, notificationRepo, activityRepo, clock, exports)
    val activity = activityRepo

    init {
        // Entries written before the log was hash-chained (Requirement Tree databases) are sealed once.
        activityRepo.seal()
        // A new installation's built-in administrator starts out responsible for the starter catalog.
        if (auth.ensureDefaultAdministrator()) users.byUsername(DefaultAdministrator.USERNAME)?.let { serviceRepo.assignUnowned(it.user.id) }
    }

    override fun close() = db.close()

    companion object {
        /** Opens (creating and seeding if needed) the database at [file]. */
        fun open(file: File = AppPaths.database, clock: Clock = Clock.system, exports: () -> File = { AppPaths.exports }): AppContainer {
            val db = Database.file(file)
            Schema.migrate(db)
            Seed.ifEmpty(db, clock.now())
            return AppContainer(db, clock, exports = exports)
        }

        fun inMemory(clock: Clock = Clock.system, hasher: PasswordHasher = BCryptHasher(4), exports: File): AppContainer {
            val db = Database.inMemory()
            Schema.migrate(db)
            Seed.ifEmpty(db, clock.now())
            return AppContainer(db, clock, hasher) { exports }
        }
    }
}
