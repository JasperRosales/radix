# Database

Radix uses **SQLite** through `org.xerial:sqlite-jdbc`. The project proposal planned a central PostgreSQL
server; this build runs on a single computer instead, so every installation has its own database file and needs no
server, network or credentials. See [proposal traceability](proposal-traceability.md) for what that changes.

## Where it lives

| System | Path |
| --- | --- |
| Windows | `%APPDATA%\Radix\radix.db` |
| macOS | `~/Library/Application Support/Radix/radix.db` |
| Linux | `$XDG_DATA_HOME/radix/radix.db` (default `~/.local/share/…`) |
| Override | `RADIX_HOME=/some/folder` puts the database (and PDF exports) there; `REQTREE_HOME` still works |

PDF and data exports go to `Documents\Radix`. Uninstalling the MSI leaves the database in place; delete the folder to
start over. On Linux and macOS the file is made owner-only (`rw-------`) each time it opens; see [security](security.md).

**Coming from Requirement Tree.** The first time Radix starts, if there is no `radix.db` yet but a Requirement Tree
database exists in the old location (`%APPDATA%\RequirementTree\requirement-tree.db` and so on), Radix copies it, with
its `-wal` and `-shm` files, to the new location and upgrades the copy. The old file is left untouched.

## Connection settings

One connection, guarded by a lock, with `foreign_keys = ON`, `journal_mode = WAL` and `busy_timeout = 5000`.
`Database.transaction {}` nests safely, so a service can call several repositories inside one transaction.

## Migrations

`Schema.migrate` reads `PRAGMA user_version` and applies each newer migration inside a transaction, then bumps the
version. A future change adds a migration to the list; existing databases upgrade on the next launch. A migration that
has shipped is never edited.

| Version | What it adds |
| --- | --- |
| 1 | Everything in Requirement Tree: accounts, the catalog, folders, progress, notifications, sources, activity log |
| 2 | Radix: login lockout and privacy consent on `users`; responsible administrator, review cycle and last editor on services; who last changed a requirement; the question that decides a conditional link; notes on progress events; the activity log's hash chain; and the tables `change_history`, `applicant_facts`, `folder_facts`, `evaluations`, `evaluation_answers`. On an upgraded database it also makes the first active administrator responsible for every service and tags the starter conditions with their questions |

After migrating, `ActivityRepository.seal()` hashes any log entries written before the chain existed, oldest first.

## Tables

All timestamps are epoch milliseconds (UTC).

| Table | Purpose | Notes |
| --- | --- | --- |
| `users` | Applicant, editor and administrator accounts | Username unique, case-insensitive. BCrypt password hash, BCrypt hash of the recovery code, `must_change_password` for temporary passwords, `active`, `failed_logins` and `locked_until` for lockout, `privacy_accepted_at` |
| `agencies` | PSA, NBI, SSS, PhilHealth, Pag-IBIG, … | Code unique, seal colour |
| `government_services` | Services in the directory | Agency, channel (online / office / both), validity, `last_verified_at`, `archived`, `responsible_id`, `review_every_days` (default 180), `updated_by` |
| `requirements` | Shared requirement records | Name unique, and near-duplicates ("PSA Birth Certificate.") are refused. Category decides the subclass. `source_service_id` links to the service that issues it (birth certificate → PSA birth certificate request). `updated_at`, `updated_by` |
| `service_requirements` | Which requirements a service asks for | Mandatory or conditional (`condition_text`), and for a conditional link the question that decides it (`condition_fact`, `condition_values`, e.g. `CIVIL_STATUS` / `MARRIED`); note, order |
| `dependencies` | Prerequisite edges | Primary key (requirement, prerequisite) |
| `alternative_requirements` | Accepted substitutes | Optional `agency_id`, condition, source URL, verified flag; unique per (requirement, alternative, agency) |
| `application_steps` | Process guide | Ordered, with channel |
| `applicant_applications` | Folders | Status: active, ready to apply, archived; note; `last_reminded_at` |
| `requirement_progress` | Current state per folder and requirement | |
| `progress_events` | Every state change, with from/to and time | Powers history, the dashboard's daily chart and the PDF. `note` records "updated from your UMID folder" when a change came from another folder |
| `applicant_facts` | An applicant's answers that apply to every folder | (user, fact) → value: civil status, employment, age group |
| `folder_facts` | Answers that apply to one folder | (folder, fact) → value: requesting for someone else, correcting a record |
| `notifications` | Reminders, blocked notices, updates, announcements | `read_at` null means unread |
| `source_verifications` | Official sources per service | Who verified and when |
| `activity_logs` | Sign-ins (including failures and lockouts), edits, verifications, folder events | Read-only in the UI. `chain_hash` = SHA-256(previous hash, username, action, details, time) |
| `change_history` | Every change to a service or requirement | Entity, who (`user_id`, `username`), summary, the individual changes, time. Shown as **Update history** |
| `evaluations`, `evaluation_answers` | ISO/IEC 25010 questionnaire responses | One response per person (answering again replaces it), scores 1–5 by statement key, optional comment. Deleted with the account |

Indexes cover the lookups the UI makes often: services by agency, links by requirement, folders by user and status,
events by folder and time, notifications by user and read state, activity by time, history by entity, and services by
responsible administrator.

## Seeding

`Seed.ifEmpty` fills an empty database with five agencies, about thirty shared requirements, their prerequisites and
alternatives, and fourteen services with steps and official source links, written with the `CatalogSeeder` DSL in
`data/seed`. Every seeded service starts as **Not yet verified**, and no fees or processing times are included: those
change, and an administrator should confirm them with the agency before adding them.

When a database has no administrator (a new installation), `AuthService.ensureDefaultAdministrator` creates the
built-in one: `Admin1101` / `Admin010101`, admin@gmail.com, stored like any other account (BCrypt hash), and makes it
responsible for every service. It never touches a database that already has an administrator. No applicant accounts
are seeded.
