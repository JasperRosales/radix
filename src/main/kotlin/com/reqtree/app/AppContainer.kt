package com.reqtree.app

import com.reqtree.data.db.AppPaths
import com.reqtree.data.db.Database
import com.reqtree.data.db.Schema
import com.reqtree.data.repo.SqliteActivityRepository
import com.reqtree.data.repo.SqliteNotificationRepository
import com.reqtree.data.repo.SqlitePreparationRepository
import com.reqtree.data.repo.SqliteRequirementRepository
import com.reqtree.data.repo.SqliteServiceRepository
import com.reqtree.data.repo.SqliteUserRepository
import com.reqtree.data.seed.Seed
import com.reqtree.domain.engine.DependencyAnalyzer
import com.reqtree.service.AnalyticsService
import com.reqtree.service.AuthService
import com.reqtree.service.BCryptHasher
import com.reqtree.service.CatalogService
import com.reqtree.service.Clock
import com.reqtree.service.NotificationService
import com.reqtree.service.PasswordHasher
import com.reqtree.service.PreparationService
import com.reqtree.service.ReportService
import com.reqtree.service.RequirementAdminService
import com.reqtree.service.ServiceAdminService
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

    val auth = AuthService(users, activityRepo, hasher, clock)
    val catalog = CatalogService(serviceRepo, requirementRepo, preparationRepo, DependencyAnalyzer())
    val notifications = NotificationService(notificationRepo, preparationRepo, users, activityRepo, catalog, clock)
    val preparations = PreparationService(preparationRepo, notificationRepo, activityRepo, catalog, clock)
    val serviceAdmin = ServiceAdminService(serviceRepo, activityRepo, notifications, clock)
    val requirementAdmin = RequirementAdminService(requirementRepo, serviceRepo, preparationRepo, activityRepo, notifications, clock)
    val analytics = AnalyticsService(catalog, preparationRepo, users, activityRepo, clock)
    val reports = ReportService(preparations, analytics, catalog, clock, exports)
    val activity = activityRepo

    init { auth.ensureDefaultAdministrator() }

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
