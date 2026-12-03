# Database

Requirement Tree uses **SQLite** through `org.xerial:sqlite-jdbc`. The project proposal planned a central PostgreSQL
server; this build runs on a single computer instead, so every installation has its own database file and needs no
server, network or credentials. See [proposal traceability](proposal-traceability.md) for what that changes.

## Where it lives

| System | Path |
| --- | --- |
| Windows | `%APPDATA%\RequirementTree\requirement-tree.db` |
| macOS | `~/Library/Application Support/RequirementTree/requirement-tree.db` |
| Linux | `$XDG_DATA_HOME/requirement-tree/requirement-tree.db` (default `~/.local/share/…`) |
| Override | `REQTREE_HOME=/some/folder` puts the database (and PDF exports) there |

PDF exports go to `Documents\Requirement Tree`. Uninstalling the MSI leaves the database in place; delete the folder to
start over.

## Connection settings

One connection, guarded by a lock, with `foreign_keys = ON`, `journal_mode = WAL` and `busy_timeout = 5000`.
`Database.transaction {}` nests safely, so a service can call several repositories inside one transaction.

## Migrations

`Schema.migrate` reads `PRAGMA user_version` and applies each newer migration inside a transaction, then bumps the
version. Version 1 creates everything below. A future change adds a migration to the list; existing databases upgrade
on the next launch.

## Tables

All timestamps are epoch milliseconds (UTC).

| Table | Purpose | Notes |
| --- | --- | --- |
| `users` | Applicant and administrator accounts | Username unique, case-insensitive. BCrypt password hash, BCrypt hash of the recovery code, `must_change_password` for temporary passwords, `active` |
| `agencies` | PSA, NBI, SSS, PhilHealth, Pag-IBIG, … | Code unique, seal colour |
| `government_services` | Services in the directory | Agency, channel (online / office / both), validity, `last_verified_at`, `archived` |
| `requirements` | Shared requirement records | Name unique. Category decides the subclass. `source_service_id` links to the service that issues it (birth certificate → PSA birth certificate request) |
| `service_requirements` | Which requirements a service asks for | Mandatory or conditional (`condition_text`), note, order |
| `dependencies` | Prerequisite edges | Primary key (requirement, prerequisite) |
| `alternative_requirements` | Accepted substitutes | Optional `agency_id`, condition, source URL, verified flag; unique per (requirement, alternative, agency) |
| `application_steps` | Process guide | Ordered, with channel |
| `applicant_applications` | Folders | Status: active, ready to apply, archived; note; `last_reminded_at` |
| `requirement_progress` | Current state per folder and requirement | |
| `progress_events` | Every state change, with from/to and time | Powers history, the dashboard's daily chart and the PDF |
| `notifications` | Reminders, blocked notices, updates, announcements | `read_at` null means unread |
| `source_verifications` | Official sources per service | Who verified and when |
| `activity_logs` | Sign-ins (including failures), edits, verifications, folder events | Read-only in the UI |

Indexes cover the lookups the UI makes often: services by agency, links by requirement, folders by user and status,
events by folder and time, notifications by user and read state, and activity by time.

## Seeding

`Seed.ifEmpty` fills an empty database with five agencies, about thirty shared requirements, their prerequisites and
alternatives, and fourteen services with steps and official source links, written with the `CatalogSeeder` DSL in
`data/seed`. Every seeded service starts as **Not yet verified**, and no fees or processing times are included: those
change, and an administrator should confirm them with the agency before adding them.

When a database has no administrator (a new installation), `AuthService.ensureDefaultAdministrator` creates the
built-in one: `Admin1101` / `Admin010101`, admin@gmail.com, stored like any other account (BCrypt hash). It never
touches a database that already has an administrator. No applicant accounts are seeded.
