<p align="center"><img src="docs/requirement-tree-512.png" width="112" alt="Requirement Tree logo"></p>

<h1 align="center">Requirement Tree</h1>

<p align="center">Philippine government requirements, untangled. A desktop app that shows which documents a service asks for,
what you have to get first, and what you can use instead.</p>

![Applicant home](docs/screenshots/home.png)

Applying for a UMID card means having an SS number, which means having a PSA birth certificate, which you may have to
replace with a baptismal certificate. Requirement Tree stores those relationships as a dependency graph, works out the
order that fits each applicant's situation, and tracks their progress until they're ready to go to the agency.

It covers the PSA, NBI, SSS, PhilHealth and Pag-IBIG to start with, and administrators can add any agency or service.
It prepares applicants; it does not submit applications, take payments or issue documents.

## Download

Every push to `main` builds a Windows installer. Get the latest **RequirementTree-1.0.N.msi** from
[Releases](../../releases/latest) and run it. It installs for the current user and upgrades earlier versions.

Every new installation comes with one administrator account:

| Username | Password | Email |
| --- | --- | --- |
| `Admin1101` | `Admin010101` | admin@gmail.com |

These are public (they're in this README and the source), so sign in and change the password from **Account** before
anyone else uses the computer. Applicants register themselves. Data is kept in a SQLite database at
`%APPDATA%\RequirementTree\requirement-tree.db`.

> The bundled directory is a starting point. Each service is marked **Not yet verified** until an administrator checks it
> against the agency's official page in **Verification**. Fees and processing times are deliberately left out until
> someone confirms them.

## What it does

| For applicants | For administrators |
| --- | --- |
| Browse and search services by agency, or by a document you already have | Dashboard: folders by service, daily checklist activity, bottlenecks, information status |
| Start a folder per service: a checklist in stages, worked out from the dependency graph | Add and edit services: requirements, conditions, steps and official sources |
| Interactive requirement tree: pan, zoom, collapse branches, follow a requirement's chain | Shared requirement records with prerequisites and accepted alternatives |
| Mark items done, "have it, need to check", not applicable, or "can't get it" (routes through an alternative) | Loops are refused before they're saved; impact shown before you change anything |
| Reminders, blocked-step notices and announcements | Source verification queue (verified information is due for review after 180 days) |
| Step-by-step process guide, change history, PDF export of the plan | Users (temporary passwords, deactivation), activity log, PDF summary, announcements |

| The tree | The dashboard |
| --- | --- |
| ![Requirement tree](docs/screenshots/folder-tree.png) | ![Administrator dashboard](docs/screenshots/dashboard.png) |

## Build from source

Needs JDK 17.

```bash
./gradlew run                       # start the app (data in ~/.local/share/requirement-tree on Linux)
./gradlew test                      # dependency engine, services and SQLite tests
./gradlew packageMsi                # Windows installer (run on Windows)
./gradlew preview                   # render every screen to build/shots against a throwaway demo database
./gradlew demoData                  # fill an empty database with sample applicants and folders
./gradlew icons                     # regenerate the app icons from the logo geometry
```

Set `REQTREE_HOME` to keep the database somewhere else, for example a scratch folder while testing.
A packaged build can check itself: `RequirementTree --self-test result.txt` creates a database, seeds it, signs in,
saves progress, writes a PDF and reopens the database, then writes PASS/FAIL lines to the file.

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

See [docs/](docs/README.md): architecture, the dependency engine, the database, the design system, CI and releases,
a user guide, how the build maps to the project proposal, and the development history.
