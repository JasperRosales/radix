# Evaluation

How Radix is evaluated, in three parts: acceptance criteria the app measures on its own data, automated tests that
check the engine and the services, and a user evaluation based on ISO/IEC 25010. The first two can be rerun at any
time. The third needs real respondents: its results section below is a blank template until the evaluation is done.

## 1. Acceptance criteria, measured by the app

**Reports → Acceptance criteria, measured now** recomputes these from the live database every time the page opens,
and the administrator PDF includes the same table. "Tracked" criteria have no pass mark; they describe use.

| Criterion | Target | How it is measured |
| --- | --- | --- |
| Preparation order respects every prerequisite | All services | Each service's plan is worked out and every prerequisite is checked to sit in an earlier stage |
| No circular dependencies | None | Depth-first search over every prerequisite link |
| Time to work out a plan | Under 200 ms, slowest service | Timed on the computer running the report, for every service |
| Services verified and within their review date | At least 80% | Verified by an administrator and not past the service's own review cycle |
| Services with a responsible administrator | All services | `responsible_id` set |
| Services with official sources on record | All services | At least one source link |
| Folders that reached "Ready to apply" | Tracked | Share of non-archived folders where everything is prepared |
| Median days from starting a folder to ready | Tracked | From folder start to the day the last item was prepared |
| User evaluation, overall | At least 3.41 (Agree) | Weighted mean of every questionnaire rating (part 3) |
| Activity log integrity | Intact | Every entry's SHA-256 hash recomputed from the first |

The 80% verification target is the team's. It depends on administrators checking the 14 starter services against
their official pages, which is work to do before deployment, not something the software can do for them.

## 2. Automated tests

`./gradlew test` runs on every push before the installer is built (see [CI and releases](ci-and-releases.md)).

| Suite | Tests | What it shows |
| --- | --: | --- |
| `GraphAlgorithmsTest` | 7 | BFS closure, Kahn layering and DFS cycle detection on hand-built graphs |
| `DependencyAnalyzerTest` | 11 | Plan resolution: stages, blocking, pruning what you already have, alternatives, conditions |
| `AnalyzerPropertiesTest` | 8 | Alternatives are OR conditions; situation answers decide conditional requirements; on **200 random acyclic graphs** every prerequisite lands in an earlier stage; loops are reported; a **1,000-requirement** graph is planned under 200 ms |
| `ServicesTest` | 8 | Accounts, folders, admin editing, verification, reports, against a real SQLite database |
| `PanelFeaturesTest` | 13 | One or more tests per panel question: responsibility, review reminders, update history, scope, situation answers, cross-folder reuse, duplicate names, lockout, consent, data export and deletion, editor permissions, log tampering, questionnaire scoring |

As of 3 December 2026 all 47 pass. On the development laptop the 1,000-requirement graph (2,865 prerequisite links, 196
stages) took 13.5 ms at best over five runs; the test prints its own timing so it can be rerun on any machine.

The packaged installer is also tested: CI installs the MSI on a clean Windows runner and runs `Radix.exe --self-test`,
which creates a database, signs in, saves progress, explains a plan, writes a PDF, reopens the database and checks the
activity log's hash chain.

## 3. User evaluation (ISO/IEC 25010)

### Instrument

The questionnaire is built into the app (**Account → Evaluate Radix**; staff can also open it from **Reports**). Each
statement is rated on a five-point scale. Applicants see 12 statements; editors and administrators also see the two
maintainability statements.

| Key | Characteristic | Statement |
| --- | --- | --- |
| FS1 | Functional suitability | The checklist lists the requirements the service actually asks for. |
| FS2 | Functional suitability | The order of the stages made sense: I could see what to get first. |
| FS3 | Functional suitability | Alternatives and "doesn't apply to me" items were handled correctly for my situation. |
| PE1 | Performance efficiency | Screens and the requirement tree respond without noticeable delay. |
| PE2 | Performance efficiency | Updating a requirement re-checks my plan immediately. |
| US1 | Usability | I could start a folder and use the checklist without help. |
| US2 | Usability | The words, colours and icons make each status clear. |
| US3 | Usability | I would recommend Radix to someone preparing government documents. |
| RE1 | Reliability | My folders and progress were still there after closing and reopening the app. |
| RE2 | Reliability | The app didn't crash or lose my work while I used it. |
| SE1 | Security | I trust that my account and personal information are protected. |
| SE2 | Security | Only authorized staff can change the requirements. |
| MA1 | Maintainability (staff) | Administrators can update a service's requirements quickly when an agency changes them. |
| MA2 | Maintainability (staff) | The update history shows clearly who changed what and when. |

### Scoring

Weighted mean = Σ(score × number of respondents giving that score) ÷ number of ratings, per statement, per
characteristic and overall. Interpretation:

| Mean | Interpretation |
| --- | --- |
| 4.21 – 5.00 | Strongly agree |
| 3.41 – 4.20 | Agree |
| 2.61 – 3.40 | Neutral |
| 1.81 – 2.60 | Disagree |
| 1.00 – 1.80 | Strongly disagree |

**Reports → User evaluation** shows the means and interpretations as answers come in; the administrator PDF includes
them. Answering again replaces a respondent's earlier answers, so each person counts once. Deleting an account deletes
its answers.

### Procedure

1. Install Radix on the test computer(s) and verify the services the tasks use.
2. Agree the number of respondents with the adviser. Record how they were chosen (for example, applicants at a
   municipal office, and staff who would maintain the directory).
3. Each respondent creates an account (accepting the privacy notice) and does the tasks below, unassisted where
   possible. The facilitator records completion, time and errors.
4. Each respondent then answers the in-app questionnaire.
5. Export the administrator PDF from **Reports** for the results, and keep it: it also anchors the activity log.

| # | Who | Task | Success means |
| --- | --- | --- | --- |
| T1 | Applicant | Register and sign in | Account created after accepting the privacy notice |
| T2 | Applicant | Find what the UMID card application needs | Service page opened; requirements read |
| T3 | Applicant | Start a UMID folder and mark the PSA birth certificate as done | Item ticked; the stages and progress update |
| T4 | Applicant | Answer the civil status question on a PhilHealth update folder | The marriage certificate moves to "Not needed in your case" |
| T5 | Applicant | Say why the SS number comes before the UMID application form | Uses the **Why this order** tab |
| T6 | Applicant | Use an accepted alternative instead of an original document | "I have this instead" covers the requirement |
| T7 | Applicant | Download your data | JSON file saved |
| S1 | Staff | Change a service's processing information, then find the change | Change appears in **Update history** with their name |
| S2 | Staff | Verify a service against its official source | Service shows Verified with the date and next review |
| S3 | Staff | Check that the activity log hasn't been altered | Reads the integrity banner |

### Results

*Not yet conducted.* Fill this in from the exported report after the evaluation. Do not use the screenshots in
`docs/screenshots`: they come from generated demo data.

| | |
| --- | --- |
| Dates and place | |
| Respondents | ___ applicants, ___ staff |
| How respondents were chosen | |

| Characteristic | Weighted mean | Interpretation |
| --- | --- | --- |
| Functional suitability | | |
| Performance efficiency | | |
| Usability | | |
| Reliability | | |
| Security | | |
| Maintainability (staff) | | |
| **Overall** | | |

| Task | Completed unassisted | Completed with help | Not completed | Median time |
| --- | --- | --- | --- | --- |
| T1 – T7, S1 – S3 | | | | |

Comments and the changes made because of them:
