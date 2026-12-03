# CI and releases

Workflow: `.github/workflows/release.yml`, on every push to `main` (and on demand from the Actions tab). Pushes that
only change Markdown or `docs/` are skipped.

## What it does, on `windows-latest`

1. **Set up** Temurin JDK 17 and the Gradle cache.
2. **Unit tests.** `./gradlew test`: graph algorithms, the dependency analyzer (including a property test on random
   graphs and a 1,000-requirement performance test), and the services against an in-memory SQLite database.
3. **Build the installer.** `./gradlew packageMsi -PappVersion=1.0.<run number>`. Compose Desktop uses `jpackage` and
   bundles a trimmed Java runtime with only the modules the app needs (`java.sql` for JDBC, `jdk.unsupported`,
   `java.instrument`, `java.naming`, `java.management`), so users don't install Java.
4. **Install it and test the installed app.** `msiexec /i … /qn` installs the MSI for the runner's user, then the
   workflow runs the installed `Radix.exe --self-test <file>` and waits for it. The self-test creates a SQLite
   database on disk, runs the migrations and seed, signs in as the built-in administrator, registers and signs in an applicant, starts
   a UMID folder, checks the dependency engine's stages and blocked items, saves progress, checks the history, explains
   the order step by step, writes a PDF, closes the database and reopens it to confirm the data survived, and checks
   the activity log's hash chain. The release is only published if the file ends
   with `SELF-TEST PASSED`.

   This catches a whole class of failure that unit tests can't: the trimmed runtime missing a module, the native SQLite
   library not loading on Windows, fonts not embedding in the PDF.
5. **Upload** the MSI as a build artifact.
6. **Publish** a GitHub release `v1.0.<run number>` named "Radix 1.0.<run number>" with `Radix-1.0.<run number>.msi`
   attached.

## Versions and upgrades

The version is `1.0.<GitHub run number>`, so each build is higher than the last. The MSI has a fixed `upgradeUuid`, so
installing a newer one replaces the older version. It installs per user (no administrator rights needed). User data lives
outside the install folder, in `%APPDATA%\Radix`, so upgrades and uninstalls keep it.

The `upgradeUuid` is the one Requirement Tree used, so the Radix MSI replaces an installed Requirement Tree. Its data
stays in `%APPDATA%\RequirementTree`, and Radix copies it to `%APPDATA%\Radix` the first time it starts.

## Unsigned installer

The MSI isn't code-signed, so Windows SmartScreen may say the publisher is unknown. Choose **More info**, then **Run
anyway**. Signing needs a certificate, which can be added later as repository secrets.
