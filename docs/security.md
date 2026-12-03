# Security and privacy

How Radix protects accounts and personal data, who may do what, and how changes are traced. Each claim names the
code that enforces it and the test that checks it.

## Passwords and sign-in

| Measure | Detail | Code |
| --- | --- | --- |
| Passwords are hashed, never stored | BCrypt with a per-password salt, cost 10. Recovery codes are hashed the same way. | `service/Support.kt` (`BCryptHasher`) |
| Password rules | At least 8 characters, mixing letters and numbers | `Validation.password` |
| Lockout | 5 wrong passwords (or recovery codes) in a row lock the account for 15 minutes. A correct sign-in, a recovery or an administrator's reset clears the count. Locks and refusals are logged. | `AuthService.refuseIfLocked`, `countFailure` |
| Idle sign-out | After 15 minutes without mouse or keyboard input, Radix signs out, for shared office computers | `AppState.signOutIfIdle` |
| Temporary passwords | Accounts an administrator creates or resets must choose their own password before doing anything else | `ForcePasswordChange` |
| The built-in administrator | Its password is public (README), so the first thing to do after installing is change it | `DefaultAdministrator` |

Tests: `PanelFeaturesTest` (lockout, consent), `ServicesTest` (login, deactivation, recovery).

## Roles and permissions

Every service method checks a **permission**, not a screen: hiding a button is never the only protection.
`User.require(permission)` throws before anything is read or written. The rail only shows what a role can use.

| Permission | Applicant | Editor | Administrator |
| --- | :-: | :-: | :-: |
| Browse services and requirements | ✓ | ✓ | ✓ |
| Keep folders and track progress | ✓ | | |
| Get folder reminders | ✓ | | |
| Add and edit services | | ✓ | ✓ |
| Add and edit requirements, prerequisites and alternatives | | ✓ | ✓ |
| Verify services against official sources | | | ✓ |
| Create, reset and deactivate accounts | | | ✓ |
| Read the activity log | | | ✓ |
| Send announcements | | | ✓ |
| See the dashboard, reports and evaluation results | | | ✓ |

An **editor** keeps content up to date but can't approve it: an editor's change to a verified service sends it back to
"due for review", and only an administrator can verify it again or change who is responsible for it. Radix keeps at
least one active administrator: the last one can't be deactivated. The same table is in the app under
**Users → Roles and permissions**, generated from `Role.grants`, so the documentation and the code can't drift apart.

Test: `PanelFeaturesTest.editors change content but can't verify, assign responsibility or manage users`.

## Accountability

Three records answer "who changed what, and when":

1. **Update history** (`change_history` table). Every change to a service or a requirement is stored with the person, the
   time, a one-line summary and the individual changes ("Processing information now reads: …", "Added requirement:
   PSA marriage certificate (only if …)", "Responsible: Ana Reyes → Paolo Mendoza"). Applicants see it on each service's
   **Update history** tab; administrators see it in **Verification**.
2. **Responsible administrator** per service, shown to applicants as "Maintained by …", with the verification date and
   the next review date.
3. **Activity log** (`activity_logs`). Sign-ins, failures, lockouts, folder actions, edits, verifications and account
   changes. Each entry stores `SHA-256(previous hash + username + action + details + time)`, so the entries form a chain.
   **Activity log** shows whether the chain is intact, and the administrator PDF prints the latest entry number and hash.

What the hash chain does and doesn't do: editing or deleting an entry with a database tool breaks every hash after it,
and Radix shows exactly where (`ActivityRepository.verify`). It has no secret key, so someone with write access to the
file could recompute the whole chain. That is why the PDF report prints the latest hash: a printed or emailed report
fixes the chain at that point, and a later rewrite won't match it. User ids are left out of the hash because deleting an
account sets them to NULL; the username stays in each entry.

Tests: `PanelFeaturesTest.editing or deleting a log entry outside the app is detected`, `… records who changed what …`.

## The database

- **Local only.** One SQLite file per computer: `%APPDATA%\Radix\radix.db` on Windows, `~/Library/Application Support/Radix`
  on macOS, `~/.local/share/radix` on Linux. Radix makes no network connections; official-source links open in the
  browser only when someone clicks them.
- **File permissions.** On Linux and macOS the database file is set to owner-only (`rw-------`) every time it is opened.
  On Windows it lives in the user's own profile folder, which other standard users can't read.
- **No SQL injection.** Every query with a value uses a prepared statement with bound parameters (`Database.query`,
  `Database.update`). The only plain statements are fixed schema and PRAGMA strings.
- **Integrity.** Foreign keys are on, so deleting an account removes its folders, answers, notifications and evaluation
  answers with it. Schema changes are numbered migrations (`PRAGMA user_version`) and shipped ones are never edited.
- **Not encrypted.** Anyone who can sign in to the computer's own account can copy the file. Keep the computer's sign-in
  and disk encryption (BitLocker, FileVault) on. Encrypting the file is listed under future work.

## Personal data (Data Privacy Act of 2012, RA 10173)

| Principle | How Radix applies it |
| --- | --- |
| Transparency | A privacy notice (sign-in screen, registration, Account) says what is kept, why, where and who sees it |
| Consent | Registration needs the notice accepted; the acceptance time is stored and shown in Account |
| Proportionality | Only a name and username are required. Email and situation answers are optional. No birth dates, ID numbers or document scans are collected: Radix tracks whether you *have* a document, never its contents |
| Access | **Download my data** writes everything Radix keeps about the person to a JSON file (no password hashes) |
| Correction | Name and email can be changed in Account; situation answers can be changed or cleared |
| Erasure | **Delete account** (password required) removes the account and everything attached. Staff accounts are deactivated instead, so the record of their changes stays |
| Limited staff access | Administrators see names, usernames, email and last sign-in, plus actions in the log. The log names a situation question when it is answered, never the answer. Staff never see an applicant's checklist answers or notes |

Tests: `PanelFeaturesTest.an applicant can export their data and delete their account`,
`situation answers decide conditional requirements in every folder` (checks that the answer isn't logged).

## Known limits

- One computer, one database: there is no central server, so there is no network attack surface, but also no backups
  unless someone copies the file.
- The database file isn't encrypted (see above).
- The hash chain proves tampering only up to the last report someone kept.
