# Radix documentation

Radix was called Requirement Tree until December 2026.

| Document | What it covers |
| --- | --- |
| [User guide](user-guide.md) | How applicants and staff use the app, screen by screen |
| [Architecture](architecture.md) | Layers, packages, object model, threading, how screens get their data |
| [Dependency engine](dependency-engine.md) | The graph, the algorithms (BFS, Kahn, DFS) and how a plan is resolved |
| [Database](database.md) | The SQLite schema, migrations, where the file lives, seeding |
| [Security and privacy](security.md) | Passwords, lockout, roles and permissions, accountability, the database file, the Data Privacy Act |
| [Evaluation](evaluation.md) | Acceptance criteria, automated tests, and the ISO/IEC 25010 user evaluation procedure |
| [Design](design.md) | Visual direction, palette, type, motion and the components built from them |
| [CI and releases](ci-and-releases.md) | The GitHub Actions workflow that tests, builds, installs and publishes the MSI |
| [Proposal traceability](proposal-traceability.md) | Each module of the project proposal and where it lives in the app |
| [Development history](development-history.md) | How the app was built, in order, with the problems found along the way |

Screenshots in this folder come from `./gradlew preview`, which renders every screen headlessly against demo data
(sample applicants, folders and verifications created by `DemoData`). They are not real records.
