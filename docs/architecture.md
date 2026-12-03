# Architecture

Requirement Tree is a layered desktop application. Each layer only talks to the one below it, and the layers below the
UI know nothing about Compose, so the dependency engine and services are tested without a window.

```text
ui        Compose screens, view-models, theme, components          com.reqtree.ui.*
  │
app       AppContainer (wiring), SelfTest                          com.reqtree.app
  │
service   Business rules: auth, catalog, folders, admin,          com.reqtree.service
          notifications, analytics, PDF reports
  │
data      SQLite access, schema migrations, repositories, seed    com.reqtree.data.*
  │
domain    Models and the dependency engine (pure Kotlin)          com.reqtree.domain.*
```

## Packages

| Package | Contents |
| --- | --- |
| `domain.model` | `User` (sealed: `Applicant`, `Administrator`), `Requirement` (sealed: document, form, qualification), `GovService`, `Agency`, `Preparation`, `Notification`, `ActivityEntry` |
| `domain.engine` | `DirectedGraph`, `GraphAlgorithms` (BFS, Kahn layering, DFS cycle search, paths), `DependencyAnalyzer` and the `Analysis` it produces |
| `data.db` | `Database` (one JDBC connection behind a lock), `Schema` (versioned migrations), `AppPaths` (where files live) |
| `data.repo` | One interface plus one `Sqlite…` implementation per aggregate: users, services, requirements, preparations, notifications, activity |
| `data.seed` | A small DSL (`CatalogSeeder`) and the starting directory for five agencies and fourteen services |
| `service` | `AuthService`, `CatalogService`, `PreparationService`, `NotificationService`, `ServiceAdminService`, `RequirementAdminService`, `AnalyticsService`, `ReportService` + `PdfWriter`, and shared support (`Clock`, `PasswordHasher`, `Validation`, `ActionError`) |
| `app` | `AppContainer` builds every repository and service by hand (no DI framework); `SelfTest` exercises a packaged build end to end |
| `ui.core` | `AppState` (signed-in user, navigation, toasts, theme), `Navigator` and `Route`, `ViewModel` base class, formatting |
| `ui.theme` | Palettes (day and night), type scale, motion tokens |
| `ui.components` | Buttons, fields, panels, badges, overlays, tabs, charts, guilloche patterns, the logo |
| `ui.tree` | Tree layout, canvas, node cards, edges, controls and the detail panel |
| `ui.auth`, `ui.account`, `ui.applicant`, `ui.admin`, `ui.shell` | Screens |

No source file is longer than 400 lines (the longest is about 210); files are split by responsibility, for example the
service editor's screen, view-model and editing parts are three files.

## Object model and the four OOP principles

- **Encapsulation.** Repositories hide SQL behind interfaces. `User` exposes `can(permission)` while its permission set
  stays protected. View-models expose state with private setters and change it only through their methods.
- **Inheritance.** `Applicant` and `Administrator` extend the sealed `User`. `DocumentRequirement`,
  `FormRequirement` and `QualificationRequirement` extend the sealed `Requirement`.
- **Polymorphism.** Each requirement type answers `allowedStates`, `doneLabel` and `actionVerb` its own way. A form can only
  be pending or filled out; a document can also be "have it, need to check" or "can't get it". A requirement linked
  only "if you are married" also allows "doesn't apply". Each user type answers which permissions it has.
- **Abstraction.** `RequirementAnalyzer`, every `…Repository`, `Clock` and `PasswordHasher` are interfaces with one
  production implementation each, and tests substitute an in-memory database, a fixed clock and a fast hasher.

Composition and association follow the proposal: a `ServiceDetail` is composed of its requirement links, steps and
sources, and an applicant has many `Preparation`s (folders), each with its own requirement states and history.
Invalid input and conflicts (a duplicate name, a dependency loop) raise `ActionError` with a message written for the
person reading it; the UI shows it as a toast or inline error.

## Data flow in the UI

Each screen owns a small `ViewModel` created with `rememberViewModel(keys)` and closed when the screen leaves.
`launch(work) { result -> … }` runs `work` (repository and service calls) on the IO dispatcher and hands the result back
on the UI thread; errors become toasts.

`AppState.revision` is a counter bumped after any change other screens should see (a saved edit, a new announcement).
Screens reload in `LaunchedEffect(app.revision)`, so the dashboard, notification badge and folders stay current without
an event bus.

Navigation is a stack of `Route`s in `Navigator`. Sidebar items reset the stack (`root`), links push (`go`), and tab
changes inside a folder replace the top entry so Back leaves the folder instead of cycling tabs. Alt+Left goes back and
F11 toggles full screen.

## Testing and previews

- `./gradlew test` runs the graph algorithm tests, the analyzer tests (prerequisites, alternatives, agency-specific
  alternatives, dead ends, conditional requirements, cycles) and service tests against an in-memory SQLite database
  with a controllable clock.
- `./gradlew preview` swaps the dispatchers for `Unconfined` (`AppDispatchers.usePreview()`), fills a throwaway database
  with `DemoData`, and renders every screen with `ImageComposeScene` into `build/shots`.
- `RequirementTree --self-test` checks a packaged build, including its trimmed Java runtime, against a real on-disk
  database. CI runs it on the installed MSI.
