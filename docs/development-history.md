# Development history

How Radix, first called Requirement Tree, was built, in order (December 2026).

## 1. Reading the proposal and deciding the shape

The proposal describes a Java Swing + PostgreSQL application. This build was asked for in Kotlin with Compose for
Desktop, with SQLite, a modern animated UI, a layered architecture, no code file over 400 lines, documentation in
`docs/`, and a GitHub Actions workflow that publishes a working Windows MSI on every push.

Decisions made up front:

- **Layers**: domain (pure Kotlin, no UI or SQL) → data → services → UI, wired by hand in `AppContainer`.
- **Honest data.** The app ships with a starter directory for five agencies, but government requirements change. Every
  seeded service starts as *Not yet verified*, fees and processing times are left out, and administrators get a
  verification queue with a 180-day review cycle. At first there were no default accounts and the first launch
  created the administrator; the second request replaced that with a built-in one (see section 11).
- **Graph algorithms written here** rather than pulled from a library, because they are the subject of the project.

## 2. Domain model and dependency engine

`User` and `Requirement` hierarchies, then `DirectedGraph`, `GraphAlgorithms` (BFS, Kahn layering, iterative DFS cycle
search, path finding, would-create-cycle) and `DependencyAnalyzer`.

Tests came with the engine. One early test expected 75% progress where the engine said 50%; the engine was right.
Having document C means its own prerequisites A and B leave the plan, so the denominator shrinks. The test was corrected
and the rule ("having a document ends its branch") became explicit in the analyzer and the docs.

## 3. SQLite data layer

`Database` wraps one JDBC connection behind a lock, with foreign keys on, WAL journaling and a busy timeout. `Schema`
migrates with `PRAGMA user_version`. Each repository is an interface plus a SQLite implementation. The starter catalog
is written with a small DSL (`CatalogSeeder`) so services read like a list of requirements, steps and sources.

## 4. Services and the self-test

Authentication (BCrypt for passwords and for recovery codes, temporary passwords that force a change, guards against
deactivating yourself or the last administrator), catalog, folders, notifications, admin services, analytics and PDF
reports (PDFBox with the app's fonts embedded).

`SelfTest` was added so a *packaged* build can prove itself: it creates a real on-disk database, runs the whole applicant
flow, writes a PDF and reopens the database. The service tests run the same check. 26 tests passing at this point.

## 5. Design system

The visual idea came from the paperwork itself: security-paper green-grey, navy ink, kraft folders, rubber stamps and
guilloche rosettes. Palette, type (Source Serif 4 + Schibsted Grotesk, bundled under the OFL), motion tokens, the logo
(a small dependency tree, defined once in `LogoGeometry` and shared with the icon generator) and the component set.

Compose compile fixes along the way: `rotate` needed the drawscope import, and a helper couldn't be `inline` because it
captured a lambda.

## 6. Applicant screens and the tree

Shell and sidebar, sign-in / register / recover / first-run setup, account, home with a "next up" spotlight, directory,
service pages, folders with checklist, tree, guide and history tabs.

The tree layout puts the application on the right and requirements in columns by longest path, ordered to reduce
crossings. Nodes animate from their downstream neighbour, the tree grows right to left on open, and hover lights the
chain a requirement depends on. A side effect inside composition (`if (hovered) onHover(true)`) was replaced with a
`LaunchedEffect`.

## 7. Administrator screens and charts

Dashboard, services, the service editor, requirements (prerequisites, alternatives, impact, graph health),
verification, users, activity and reports.

Before the dashboard charts, the status colours were run through a palette validator. The original amber/red and
blue/violet pairs were too close even for normal colour vision (ΔE about 10), so the status palette was re-stepped for
both day and night until every pair cleared ΔE 15, and every status keeps an icon and a word so colour is never the only
cue.

## 8. Headless preview and visual review

`./gradlew preview` renders every screen with `ImageComposeScene` against a throwaway database filled by `DemoData`
(sample applicants and folders spread over two weeks), so the UI could be reviewed without a display. All 22 screens
were inspected. What that found and fixed:

- **A compiler bug.** The tree crashed with `ClassFormatError: Illegal method name "<anonymous>"`. Kotlin 2.1.0
  generated an invalid method for a `return@key` inside Compose's `key {}`; restructuring the loop with plain
  conditionals fixed it.
- **The tree was unreadable**, scaled to about 60% to fit. It now opens at a readable size with the application in view
  (drag or press fit for the rest), and cards grew so two-line names keep their status pill.
- One word for one state: "Pending" became "Ready to start" everywhere.
- Coloured body text (amber "Needs first", red counts) moved to text colours for contrast.
- Category chips on the Requirements page wrapped into a column of letters; they now flow onto two lines.
- "Showing 21 entrys": the plural helper learned -ies and -es.
- The demo history ran three days into the future; it now starts earlier and checks it never passes today.
- White text on light fills in night mode; filled buttons now switch to dark text.
- The Ready stamp squeezed folder names; it moved beside the progress count.
- An administrator's own row offered a deactivate switch that the service would refuse; it's gone.
- `AppState` was created inside the window's composition and could be reset by recomposition; it's now created once.

## 9. Packaging and CI

`suggestRuntimeModules` added `java.instrument` to the trimmed runtime. `createDistributable` plus
`RequirementTree --self-test` passed locally against the packaged runtime.

The release workflow runs the tests, builds the MSI, **installs it on the Windows runner and runs the installed app's
self-test**, and only then publishes the release. See [CI and releases](ci-and-releases.md).

Schema migration was tightened so the `user_version` bump commits in the same transaction as the migration.

## 10. Documentation and repository

README, this folder, screenshots from the preview harness, and the public GitHub repository.

## 11. Splash, motion and the built-in administrator

The second request asked for a splash, more elegant animation throughout, a fixed administrator account and an MIT
license.

**Built-in administrator.** The first-launch "create an administrator" step was replaced by an account every new
database gets: `Admin1101` / `Admin010101`, admin@gmail.com (`DefaultAdministrator` in `AuthService.kt`).
`AppContainer` calls `ensureDefaultAdministrator()` on open; it does nothing if any administrator exists, so upgrading
an installation that already has one changes nothing. The setup mode left the sign-in form, the self-test now signs
in with the built-in account (so CI checks it on the installed MSI), and a test checks it's created once only. The
README says plainly that the password is public and should be changed from Account.

**Splash.** `ui/splash/Splash.kt`, described in [design](design.md#splash). The database now opens on a background
thread while the splash plays; `ui/Root.kt` switches splash → app (or a startup error) with a cross-fade. The first
version drew the rosette straight through the logo; a navy seal under the mark fixed it. The rosette's paths are now
cached per size (`drawWithCache`), so the animation only redraws.

**Motion pass.** The old single easing curve made everything feel the same speed. It became three named curves and
four durations, plus `Entrance.kt` (`reveal`, `hoverLift`, `animateFromZero`). Findings worth keeping:

- `animateFloatAsState` starts at its target on first composition, so rings, counters and bars had never actually
  animated when a page opened, only when a value changed afterwards. `animateFromZero` fixes that.
- Entrances read their `Animatable` inside `graphicsLayer`, so a stagger of a dozen cards doesn't recompose them.
- The checklist tick (`InkCheck`) only ripples on a change from unfilled to filled, so opening a folder with ticked
  items stays calm.
- Toasts used to disappear the instant they were dismissed; they now animate out and are removed once idle.

The preview harness gained `splash-*` frames and two mid-arrival frames (`home-arriving`, `dashboard-arriving`) to
check that motion is really happening rather than snapping to the end.

**Elegance.** Panels lost their hard outline for a soft sheet shadow; the tilted status stamp in lists became a
quiet tag; the sign-in hero now clips its rosettes and narrows its disclaimer.

**License.** MIT, `LICENSE` at the root. The bundled fonts keep their own OFL licenses.

## 12. Radix: the rename and the panel's questions

The third request renamed the app **Radix** and asked for answers to ten questions the capstone panel raised (accuracy,
outdated information, scope, how the order is decided, alternatives, conditions, shared requirements, security,
administrator control, evaluation). [Proposal traceability](proposal-traceability.md#panel-questions) maps each one to
what was built.

**Rename without stranding anyone.** The package moved from `com.reqtree` to `com.radix`, and the window, splash, PDFs,
MSI (`Radix-1.0.N.msi`, `Radix.exe`) and docs followed. Three things keep existing installations working:
the MSI keeps Requirement Tree's `upgradeUuid`, so it replaces the old app; `AppPaths.adoptLegacyDatabase` copies an
old `requirement-tree.db` (with its WAL files) to the new `radix.db` location on first start; and `REQTREE_HOME` is still
honoured. The upgrade was tested for real: the previous commit was checked out into a temporary worktree, filled with
demo data, and the resulting database opened by Radix. That test found the one gap: upgraded databases had no
responsible administrator for any service (only new databases got one), so migration 2 now assigns the first active
administrator.

**Migration 2.** Everything new is one migration (see [database](database.md#migrations)). SQLite only allows
`ALTER TABLE … ADD COLUMN … REFERENCES` with a NULL default, so the new foreign-key columns are nullable. The starter
catalog's conditions are tagged with their questions in the same migration, so upgraded and new databases behave the
same.

**Accountability.** `ServiceDiff` compares a service before and after a save and writes readable lines ("Processing
information now reads: …", "Responsible: Ana → Paolo") to `change_history`. The activity log became a SHA-256 hash
chain. User ids are left out of the hash on purpose: deleting an account sets them to NULL, which would otherwise break
the chain for everyone after. Entries written before the chain existed are sealed once on open. A chain without a key
can be recomputed by someone with write access, so the administrator PDF prints the latest hash as an outside anchor,
and the docs say so plainly.

**Explaining the order.** Rather than describing the algorithm in general, the analyzer records each decision it makes
(`Trace`), and `PlanExplainer` turns that into the five steps of **Why this order**. The first wording said "reached 6
in total: 0 prerequisites" while the next step said "checked 2 prerequisite links" (the prerequisites were themselves
asked for, so none were *new*); it now says "the 5 asked for, 0 more needed only as prerequisites". It also said "You
have X" for something only marked to double-check; that now says so.

**Situation answers.** Conditions used to be free text the applicant had to judge. Each conditional link can now name a
question and the answers it applies to, and the analyzer decides from the applicant's answers. The activity log records
that a question was answered, never the answer, because administrators read that log.

**Privacy.** Account deletion first left evaluation answers behind (`ON DELETE SET NULL`), contradicting the deletion
dialog. Since migration 2 hadn't shipped, it was changed to cascade. The database file is made owner-only on Linux and
macOS; only the file, not its folder, because with `RADIX_HOME` the folder could be the user's home.

**Evaluation.** The app measures ten acceptance criteria on its own data; tests add a property test on 200 random
graphs and a 1,000-requirement performance test (13.5 ms at best on the development laptop). The questionnaire is in
the app, but no user evaluation has been run yet, so [evaluation](evaluation.md) has a blank results template and the
demo screenshots show "No responses yet" rather than invented numbers. The "median days to ready" criterion picked the
upper middle value for even counts; it now averages the two.

**A new mark.** The icon was a flat navy square with grey branches. It became a richer version of the same idea: a
lit navy tile with growth rings around the root, branches shading from teal into green, glowing nodes, a fourth leaf
for balance, and the root sealed in kraft like the agency seals. The icon generator used to redraw the mark with its
own Skia code; now it renders `LogoGeometry.drawLogo` into a bitmap, the same function the sidebar, sign-in and splash
use, so they can't drift apart. `./gradlew icons` also writes `build/icon-sizes.png`, every size enlarged, because the
16 and 24 px icons are where a mark fails first; small sizes get a flat, bolder variant.

47 tests pass, the self-test passes, and `./gradlew preview` renders 34 screens, including the new ones
(`folder-why`, `folder-situation`, `folder-situation-why`, `service-history`, `evaluate`, `editor-home`).
