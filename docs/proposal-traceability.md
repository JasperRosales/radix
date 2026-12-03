# Proposal traceability

How the build maps to *REQUIREMENT TREE: An Object-Oriented Philippine Government Services Requirements Management
System with Dynamic Dependency Analysis, Process Visualization, and Progress Tracking*.

## Modules

| # | Proposal module | In the app | Code |
| --- | --- | --- | --- |
| 1 | User authentication and account management | Sign in, register, recovery codes, password change, temporary passwords, deactivation, failed sign-ins logged | `service/AuthService`, `ui/auth`, `ui/account`, `ui/admin/UsersScreen` |
| 2 | Government services directory (PSA, NBI, SSS, PhilHealth, Pag-IBIG) | Directory with search by service or document, agency filter, information status stamps; 14 seeded services, admins add more | `service/CatalogService`, `data/seed`, `ui/applicant/DirectoryScreen` |
| 3 | Requirements management | Shared requirement records with kinds, issuer, how to get it, validity; per-service links, conditions and order | `service/RequirementAdminService`, `ui/admin/Requirements*`, `ui/admin/ServiceEditor*` |
| 4 | Dynamic requirement dependency analysis | Directed graph, BFS closure, Kahn stages, DFS cycle detection, loop refusal, impact analysis, alternative routing | `domain/engine`, [dependency engine](dependency-engine.md) |
| 5 | Interactive requirement tree visualization | Pan, zoom, fit, collapse branches, hover to trace a chain, click for details, animated growth, colour + icon + word per status | `ui/tree` |
| 6 | Applicant progress tracker | Folders per service: completed, needs verification, pending ("ready to start"), blocked, not applicable, can't get; percent, stacked bar, ready-to-apply stamp | `service/PreparationService`, `ui/applicant/Folder*`, `PlanList` |
| 7 | Alternative requirement management | Alternatives with condition, agency scope, source and verified flag; the plan routes through them automatically | `RequirementAdminService`, `DependencyAnalyzer` |
| 8 | Process guide and application instructions | Ordered steps with online / office channel; official sources with links | `ui/applicant/GuideParts`, `ServiceEditorParts` |
| 9 | Notifications and reminders | Two-day reminders, blocked notices, service-change notices, announcements, unread badge | `service/NotificationService`, `ui/applicant/NotificationsScreen` |
| 10 | Application history and reporting | Per-folder change history, folder PDF, admin PDF summary, dashboard analytics, activity log | `service/ReportService`, `AnalyticsService`, `ui/admin/Dashboard`, `ActivityScreen`, `ReportsScreen` |

## Specific objectives

All ten objectives are covered by the modules above. Objective 6 ("completed, pending, and unavailable") is covered by
the Completed, Ready to start / Blocked, and Can't get it states, plus Have it, need to check and Doesn't apply.

## Database design

All thirteen proposed tables exist with the proposed names (see [database](database.md)), plus `progress_events` for
the history and daily activity. Requirements are reusable records linked to services through `service_requirements`,
as the proposal's design note asks.

## OOP

`User` → `Applicant`, `Administrator` and `Requirement` → `DocumentRequirement`, `FormRequirement`,
`QualificationRequirement` (the proposal's `ConditionalRequirement` became a property of the service link, because the
same document can be required for everyone in one service and only conditionally in another). See
[architecture](architecture.md#object-model-and-the-four-oop-principles).

## Technology changes

| Proposed | Used | Why |
| --- | --- | --- |
| Java Swing | Kotlin + Compose Multiplatform for Desktop | Requested for this build: a modern, animated UI with less code |
| PostgreSQL (central server) | SQLite (one file per installation) | Requested for this build. No server to install or secure; the app works offline and installs from one MSI |
| JDBC | JDBC (xerial sqlite-jdbc) | Same API |
| JGraphT | Own `DirectedGraph` + `GraphAlgorithms` | The graph algorithms are the core of the project, so they're written and tested here, in under 200 lines |
| GraphStream | Custom Compose canvas | Full control over layout, animation and styling |
| JFreeChart | Custom Compose charts | Match the app's look and theme in both modes |
| JasperReports | Apache PDFBox | Lighter, no report designer needed |
| BCrypt | jBCrypt | Same algorithm |
| Apache POI (Excel export) | Not included | PDF reports cover the reporting objective |

### What SQLite changes

The proposal's centralized-access section (several laptops sharing one database) doesn't apply: each computer that
installs the app has its own users, folders and directory edits. A school lab demo works on one machine. For a shared
deployment, the repository layer is already behind interfaces, so a PostgreSQL implementation or, as the proposal
recommends for production, an API server in front of a database, can be added without changing the services or UI.

## Scope

Everything listed under "Included in the project" is implemented except the centralized PostgreSQL database
(replaced by SQLite, above). Nothing under "Not included" is done: the app doesn't submit applications, approve them,
issue certificates, touch government databases, take payments, verify uploaded documents or sync with government sites.
