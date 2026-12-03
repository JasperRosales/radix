# Proposal traceability

How the build maps to *REQUIREMENT TREE: An Object-Oriented Philippine Government Services Requirements Management
System with Dynamic Dependency Analysis, Process Visualization, and Progress Tracking*. The app is now named **Radix**
(December 2026); the proposal's modules are unchanged. The second half of this page maps the panel's questions to what
was added in response.

## Modules

| # | Proposal module | In the app | Code |
| --- | --- | --- | --- |
| 1 | User authentication and account management | Sign in, register (with privacy consent), recovery codes, password change, temporary passwords, deactivation, lockout after repeated failures, idle sign-out, three roles (applicant, editor, administrator) | `service/AuthService`, `ui/auth`, `ui/account`, `ui/admin/UsersScreen` |
| 2 | Government services directory (PSA, NBI, SSS, PhilHealth, Pag-IBIG) | Directory with search by service or document, agency filter, information status stamps; 14 seeded services, admins add more | `service/CatalogService`, `data/seed`, `ui/applicant/DirectoryScreen` |
| 3 | Requirements management | Shared requirement records with kinds, issuer, how to get it, validity; per-service links, conditions (with the situation question that decides each) and order; near-duplicate names refused; update history | `service/RequirementAdminService`, `ServiceAdminService`, `ui/admin/Requirements*`, `ui/admin/ServiceEditor*` |
| 4 | Dynamic requirement dependency analysis | Directed graph, BFS closure, Kahn stages, DFS cycle detection, loop refusal, impact analysis, alternative routing, situation-decided conditions, a step-by-step explanation of every plan | `domain/engine`, `service/PlanExplainer`, [dependency engine](dependency-engine.md) |
| 5 | Interactive requirement tree visualization | Pan, zoom, fit, collapse branches, hover to trace a chain, click for details, animated growth, colour + icon + word per status | `ui/tree` |
| 6 | Applicant progress tracker | Folders per service: completed, needs verification, pending ("ready to start"), blocked, not applicable, can't get; percent, stacked bar, ready-to-apply stamp | `service/PreparationService`, `ui/applicant/Folder*`, `PlanList` |
| 7 | Alternative requirement management | Alternatives with condition, agency scope, source and verified flag; the plan routes through them automatically | `RequirementAdminService`, `DependencyAnalyzer` |
| 8 | Process guide and application instructions | Ordered steps with online / office channel; official sources with links | `ui/applicant/GuideParts`, `ServiceEditorParts` |
| 9 | Notifications and reminders | Two-day reminders, blocked notices, service-change notices, announcements, unread badge | `service/NotificationService`, `ui/applicant/NotificationsScreen` |
| 10 | Application history and reporting | Per-folder change history, folder PDF, admin PDF summary, dashboard analytics, hash-chained activity log, service update history, acceptance criteria and evaluation results | `service/ReportService`, `AnalyticsService`, `EvaluationService`, `ui/admin/Dashboard`, `ActivityScreen`, `ReportsScreen` |

## Specific objectives

All ten objectives are covered by the modules above. Objective 6 ("completed, pending, and unavailable") is covered by
the Completed, Ready to start / Blocked, and Can't get it states, plus Have it, need to check and Doesn't apply.

## Database design

All thirteen proposed tables exist with the proposed names (see [database](database.md)), plus `progress_events` for
the history and daily activity, and, since Radix, `change_history`, `applicant_facts`, `folder_facts`, `evaluations`
and `evaluation_answers`. Requirements are reusable records linked to services through `service_requirements`,
as the proposal's design note asks.

## OOP

`User` → `Applicant`, `Editor`, `Administrator` and `Requirement` → `DocumentRequirement`, `FormRequirement`,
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

## Panel questions

What the capstone panel asked, and what Radix added in response.

| # | Question | What was added | Where to see it |
| --- | --- | --- | --- |
| 1 | How is the information kept accurate? | Official source links and verification dates shown to applicants; a responsible administrator per service ("Maintained by …"); a service can't be verified without a source | Service page header and **Official sources**; **Verification** |
| 2 | What happens when requirements change? | A review cycle per service (30–365 days), review reminders for the responsible administrator, an update history of every change, and edits sending a verified service back for review | **Update history** tab; **Verification**; notifications |
| 3 | What is the scope? | A coverage statement generated from the directory ("14 selected services from the NBI, PSA, Pag-IBIG, PhilHealth and SSS"), on the sign-in screen and the services page | Sign-in; **Services**; [README](../README.md#scope) |
| 4 | How does the dependency analysis decide the order? | The engine records each decision; **Why this order** explains the five steps (BFS, DFS, situation, resolution, Kahn) for the applicant's own folder, and the folder PDF includes it | **Why this order** tab; [dependency engine](dependency-engine.md) |
| 5 | How are alternatives handled? | OR semantics made explicit: "Or any one of: I have …" on the checklist and "I have this instead" in the details panel; tests prove any one alternative is enough | Checklist; `AnalyzerPropertiesTest` |
| 6 | How are conditional requirements decided? | Situation questions (civil status, work, age group, requesting for someone else, correcting a record); each conditional link names the question and answers it applies to; Not applicable is explained per requirement | **Your situation** panel; Account |
| 7 | Are shared requirements stored once? | Yes (one record, many services). Now also: marking a document updates every folder that needs it; new folders start with what you have; near-duplicate names are refused | Checklist toast "Also updated in…"; Requirements |
| 8 | How is the system secured? | BCrypt, lockout, idle sign-out, permission checks in every service, owner-only database file, prepared statements, privacy consent, data export and account deletion | [Security](security.md) |
| 9 | How are administrators controlled? | Editor role (edit, can't approve), a roles-and-permissions table, update history with names, a tamper-evident hash-chained activity log anchored in the PDF report | **Users → Roles and permissions**; **Activity log** |
| 10 | How is the system evaluated? | Ten acceptance criteria measured live by the app, 47 automated tests (including random-graph and 1,000-node performance tests), the installed-app self-test, and an in-app ISO/IEC 25010 questionnaire with a task-based procedure | **Reports**; [evaluation](evaluation.md) |
