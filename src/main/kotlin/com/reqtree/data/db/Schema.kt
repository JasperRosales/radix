package com.reqtree.data.db

/**
 * Database schema, applied as numbered migrations (PRAGMA user_version tracks progress).
 * Add a new entry at the end to change the schema; never edit a shipped one.
 */
object Schema {
    private val migrations: List<List<String>> = listOf(
        // 1: initial schema
        listOf(
            """CREATE TABLE users(
                id INTEGER PRIMARY KEY,
                username TEXT NOT NULL UNIQUE COLLATE NOCASE,
                full_name TEXT NOT NULL,
                email TEXT,
                role TEXT NOT NULL,
                password_hash TEXT NOT NULL,
                recovery_hash TEXT,
                active INTEGER NOT NULL DEFAULT 1,
                must_change INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                last_login_at INTEGER)""",
            """CREATE TABLE agencies(
                id INTEGER PRIMARY KEY,
                code TEXT NOT NULL UNIQUE,
                name TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                website TEXT,
                color INTEGER NOT NULL)""",
            """CREATE TABLE government_services(
                id INTEGER PRIMARY KEY,
                agency_id INTEGER NOT NULL REFERENCES agencies(id),
                name TEXT NOT NULL,
                summary TEXT NOT NULL,
                description TEXT NOT NULL DEFAULT '',
                channel TEXT NOT NULL,
                processing_info TEXT,
                official_url TEXT,
                validity TEXT NOT NULL DEFAULT 'UNVERIFIED',
                last_verified_at INTEGER,
                archived INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL)""",
            """CREATE TABLE requirements(
                id INTEGER PRIMARY KEY,
                name TEXT NOT NULL UNIQUE COLLATE NOCASE,
                description TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL,
                issuer TEXT,
                how_to_get TEXT,
                validity_note TEXT,
                source_service_id INTEGER REFERENCES government_services(id) ON DELETE SET NULL,
                archived INTEGER NOT NULL DEFAULT 0)""",
            """CREATE TABLE service_requirements(
                service_id INTEGER NOT NULL REFERENCES government_services(id) ON DELETE CASCADE,
                requirement_id INTEGER NOT NULL REFERENCES requirements(id),
                mandatory INTEGER NOT NULL DEFAULT 1,
                condition_text TEXT,
                note TEXT,
                sort_order INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(service_id, requirement_id))""",
            """CREATE TABLE dependencies(
                requirement_id INTEGER NOT NULL REFERENCES requirements(id) ON DELETE CASCADE,
                prerequisite_id INTEGER NOT NULL REFERENCES requirements(id) ON DELETE CASCADE,
                note TEXT,
                PRIMARY KEY(requirement_id, prerequisite_id),
                CHECK(requirement_id <> prerequisite_id))""",
            """CREATE TABLE alternative_requirements(
                id INTEGER PRIMARY KEY,
                requirement_id INTEGER NOT NULL REFERENCES requirements(id) ON DELETE CASCADE,
                alternative_id INTEGER NOT NULL REFERENCES requirements(id) ON DELETE CASCADE,
                condition_text TEXT,
                source_url TEXT,
                verified INTEGER NOT NULL DEFAULT 0,
                agency_id INTEGER REFERENCES agencies(id),
                UNIQUE(requirement_id, alternative_id, agency_id),
                CHECK(requirement_id <> alternative_id))""",
            """CREATE TABLE application_steps(
                id INTEGER PRIMARY KEY,
                service_id INTEGER NOT NULL REFERENCES government_services(id) ON DELETE CASCADE,
                step_no INTEGER NOT NULL,
                title TEXT NOT NULL,
                body TEXT NOT NULL DEFAULT '',
                channel TEXT NOT NULL DEFAULT 'OFFICE')""",
            """CREATE TABLE applicant_applications(
                id INTEGER PRIMARY KEY,
                user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                service_id INTEGER NOT NULL REFERENCES government_services(id),
                status TEXT NOT NULL DEFAULT 'ACTIVE',
                note TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                completed_at INTEGER,
                last_reminded_at INTEGER)""",
            """CREATE TABLE requirement_progress(
                application_id INTEGER NOT NULL REFERENCES applicant_applications(id) ON DELETE CASCADE,
                requirement_id INTEGER NOT NULL REFERENCES requirements(id),
                state TEXT NOT NULL,
                note TEXT,
                updated_at INTEGER NOT NULL,
                PRIMARY KEY(application_id, requirement_id))""",
            """CREATE TABLE progress_events(
                id INTEGER PRIMARY KEY,
                application_id INTEGER NOT NULL REFERENCES applicant_applications(id) ON DELETE CASCADE,
                requirement_id INTEGER NOT NULL REFERENCES requirements(id),
                from_state TEXT,
                to_state TEXT NOT NULL,
                at INTEGER NOT NULL)""",
            """CREATE TABLE notifications(
                id INTEGER PRIMARY KEY,
                user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                kind TEXT NOT NULL,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                application_id INTEGER REFERENCES applicant_applications(id) ON DELETE CASCADE,
                service_id INTEGER REFERENCES government_services(id) ON DELETE SET NULL,
                created_at INTEGER NOT NULL,
                read_at INTEGER)""",
            """CREATE TABLE source_verifications(
                id INTEGER PRIMARY KEY,
                service_id INTEGER NOT NULL REFERENCES government_services(id) ON DELETE CASCADE,
                title TEXT NOT NULL,
                url TEXT NOT NULL,
                verified_by INTEGER REFERENCES users(id) ON DELETE SET NULL,
                verified_at INTEGER,
                note TEXT)""",
            """CREATE TABLE activity_logs(
                id INTEGER PRIMARY KEY,
                user_id INTEGER REFERENCES users(id) ON DELETE SET NULL,
                username TEXT,
                action TEXT NOT NULL,
                details TEXT NOT NULL DEFAULT '',
                at INTEGER NOT NULL)""",
            "CREATE INDEX idx_services_agency ON government_services(agency_id)",
            "CREATE INDEX idx_links_requirement ON service_requirements(requirement_id)",
            "CREATE INDEX idx_apps_user ON applicant_applications(user_id, status)",
            "CREATE INDEX idx_events_app ON progress_events(application_id, at)",
            "CREATE INDEX idx_notifications_user ON notifications(user_id, read_at)",
            "CREATE INDEX idx_activity_at ON activity_logs(at)",
        ),
    )

    val version get() = migrations.size

    fun migrate(db: Database) {
        val current = db.userVersion
        if (current >= migrations.size) return
        // user_version is transactional in SQLite, so a failed migration leaves the old version behind.
        db.transaction {
            migrations.drop(current).forEach { statements -> statements.forEach { db.execute(it) } }
            db.userVersion = migrations.size
        }
    }
}
