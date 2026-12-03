<p align="center"><img src="docs/radix-512.png" width="112" alt="Radix logo"></p>

<h1 align="center">Radix</h1>

<p align="center">Philippine government requirements, traced to the root. A desktop app that shows which documents a
service asks for, what you have to get first, and what you can use instead.</p>

![Applicant home](docs/screenshots/home.png)

Applying for a UMID card means having an SS number, which means having a PSA birth certificate, which you may have to
replace with a baptismal certificate. Radix stores those relationships as a dependency graph, works out the order that
fits each applicant's situation, explains how it got there, and tracks progress until the applicant is ready to go to
the agency.

Radix was called **Requirement Tree** until December 2026. The Radix installer upgrades an installed Requirement Tree
and carries its database over.

## Scope

Radix covers **14 selected services from five agencies**: the PSA, NBI, SSS, PhilHealth and Pag-IBIG. It is not a
complete list of Philippine government services, and it says so on the sign-in screen and in the directory.
Administrators can add agencies and services. Radix prepares applicants: it doesn't submit applications, take payments
or issue documents. Each service shows its official sources, when it was last checked against them, and who is
responsible for keeping it accurate.

## Download

Every push to `main` builds a Windows installer. Get the latest **Radix-1.0.N.msi** from
[Releases](../../releases/latest) and run it. It installs for the current user and upgrades earlier versions.

Every new installation comes with one administrator account:

| Username | Password | Email |
| --- | --- | --- |
| `Admin1101` | `Admin010101` | admin@gmail.com |

These are public (they're in this README and the source), so sign in and change the password from **Account** before
anyone else uses the computer. Applicants register themselves after accepting the privacy notice. Data is kept in a
SQLite database at `%APPDATA%\Radix\radix.db`.

> The bundled directory is a starting point. Each service is marked **Not yet verified** until an administrator checks it
> against the agency's official page in **Verification**. Fees and processing times are deliberately left out until
> someone confirms them.

## What it does

| For applicants | For staff (editors and administrators) |
| --- | --- |
| Browse and search services by agency, or by a document you already have | Dashboard: folders by service, daily checklist activity, bottlenecks, information status |
| Start a folder per service: a checklist in stages, worked out from the dependency graph | Edit services: requirements, conditions (and the question that decides each), steps, sources |
| **Why this order**: the five algorithm steps behind the plan, with every decision named | Shared requirement records with prerequisites and accepted alternatives; near-duplicates refused |
| Answer a few situation questions; requirements that don't apply drop out automatically | A responsible administrator and review cycle per service, with reminders when reviews fall due |
| Alternatives are OR options: "I have this instead" covers a requirement with any one of them | **Update history** on every service: who changed what, and when |
| A document marked in one folder updates every folder that needs it | Roles and permissions (applicant, editor, administrator); a hash-chained activity log |
| Requirement tree, process guide, folder history, PDF export | Measured acceptance criteria and the ISO/IEC 25010 questionnaire results in **Reports** |
| Download your data, delete your account, answer the evaluation questionnaire | Users (temporary passwords, deactivation), announcements, PDF summary |

| Why this order | Update history |
| --- | --- |
| ![Why this order](docs/screenshots/folder-situation-why.png) | ![Update history](docs/screenshots/service-history.png) |

## Answers to the panel

| Question | Where Radix answers it |
| --- | --- |
| How accurate is the information? | Official source links, verification date and responsible administrator on every service ([user guide](docs/user-guide.md#trusting-the-information)) |
| What if requirements change? | Per-service review cycle, daily review reminders, update history; edits send a verified service back for review |
| What does it cover? | The [scope](#scope) statement above, on the sign-in screen and in the directory |
| How is the order worked out? | [Dependency engine](docs/dependency-engine.md) and the in-app **Why this order** tab |
| Alternative documents? | OR semantics: any one accepted alternative covers a requirement (tested in `AnalyzerPropertiesTest`) |
| Conditional requirements? | Situation questions decide them; "Not applicable" is explained per requirement |
| Shared requirements? | One requirement record used by many services; progress syncs across folders |
| Security and privacy? | [Security](docs/security.md): BCrypt, lockout, roles, owner-only database file, consent, export and deletion |
| Who changed what? | Roles, update history and a tamper-evident activity log ([security](docs/security.md#accountability)) |
| How was it evaluated? | [Evaluation](docs/evaluation.md): acceptance criteria measured by the app, tests, and the questionnaire procedure |

## Build from source

Needs JDK 17.

```bash
./gradlew run                       # start the app (data in ~/.local/share/radix on Linux)
./gradlew test                      # dependency engine, services and SQLite tests
./gradlew packageMsi                # Windows installer (run on Windows)
./gradlew preview                   # render every screen to build/shots against a throwaway demo database
./gradlew demoData                  # fill an empty database with sample applicants and folders
./gradlew icons                     # regenerate the app icons from the logo geometry
```

Set `RADIX_HOME` to keep the database somewhere else, for example a scratch folder while testing (`REQTREE_HOME`, the
old name, still works). A packaged build can check itself: `Radix --self-test result.txt` creates a database, seeds it,
signs in, saves progress, explains a plan, writes a PDF, reopens the database and checks the activity log's hash
chain, then writes PASS/FAIL lines to the file.

## Motion

The app opens on a splash: the logo's tree draws itself from the root up on a security-paper rosette, then lifts away
into the sign-in screen while the database opens in the background. After that, motion stays quiet and purposeful:
pages rise softly into place, figures count up and bars fill as they arrive, checking an item draws its tick and sends
out a small ripple, and the requirement tree grows from the application outward. See [design](docs/design.md#motion).

![Splash](docs/screenshots/splash.png)

## Built with

Kotlin 2.1, Compose Multiplatform for Desktop 1.7 (Material 3), SQLite (xerial sqlite-jdbc), jBCrypt, Apache PDFBox,
kotlinx-coroutines. Type is Source Serif 4 and Schibsted Grotesk, both under the SIL Open Font License (bundled in
`src/main/resources/fonts`). Logo, icons, charts and the guilloche patterns are drawn in code.

## License

[MIT](LICENSE). The bundled fonts, Source Serif 4 and Schibsted Grotesk, are under the SIL Open Font License; their
license texts are in `src/main/resources/fonts`.

## Documentation

See [docs/](docs/README.md): architecture, the dependency engine, the database, security and privacy, evaluation, the
design system, CI and releases, a user guide, how the build maps to the project proposal, and the development history.
