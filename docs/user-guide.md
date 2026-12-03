# User guide

## First launch

The app opens with a short splash (click to skip once it's ready) while it prepares its database. If Requirement Tree
(Radix's earlier name) was installed, its data is carried over the first time.

Every new installation has one administrator account: username **Admin1101**, password **Admin010101**, email
admin@gmail.com. Sign in with it, then open **Account** to change the password and to create a recovery code (the
built-in account doesn't have one until you do). From **Users** you can create editors and more administrators.

Applicants create their own accounts from the sign-in screen. They read and accept the **privacy notice** first, and get
a **recovery code** (format `XXXX-XXXX-XXXX`): keep it somewhere safe, it's the only way to reset a forgotten password
without an administrator. Passwords need at least 8 characters with letters and digits.

Five wrong passwords in a row lock an account for 15 minutes. Radix signs out by itself after 15 minutes without any
mouse or keyboard input, so a shared computer isn't left signed in.

## What Radix covers

Radix covers 14 selected services from the PSA, NBI, SSS, PhilHealth and Pag-IBIG. It is not a complete list of
government services; the sign-in screen and the services page say so. It helps you prepare documents: it doesn't submit
applications, take payments or issue documents.

## Applicants

![Applicant home](screenshots/home.png)

**Home** shows the one thing to do next across all your folders (with an "I have it" button), your folders, services to
start, and your latest notifications.

**Services** lists every service by agency. Search by service name or by a document you have ("birth certificate" finds
every service that needs one).

A service page has six tabs: **Requirements** (grouped by kind, with what each needs first and what's accepted instead),
**Requirement tree**, **Why this order**, **How to apply**, **Official sources** and **Update history**. **Start a
folder** to track your own preparation.

### Trusting the information

Under the service name you'll see who maintains it and how current it is, for example *Maintained by Ana Reyes ·
verified Nov 17, 2026 · next review by May 16, 2027*.

- The **stamp** says whether an administrator has checked the service against the agency's official pages: Verified,
  Due for review, Marked outdated or Not yet verified.
- **Official sources** links to the pages it was checked against, with when each was last checked.
- **Update history** lists every change to the service and its requirements: what changed, who changed it and when.

Always confirm fees and schedules with the agency before you go.

### Folders

![Checklist](screenshots/folder-situation.png)

A folder is your plan for one service.

- **Checklist** puts everything you need in stages. Stage 1 can be started right away, in any order; later stages wait
  on earlier ones. Tick the circle when you have something, or open the **⋯** menu for more answers:

  | Answer | Means |
  | --- | --- |
  | I have it / Filled out / I meet this | Done |
  | Have it, need to check | You have it but should confirm it's valid (not expired, right copy). Counts as prepared |
  | Doesn't apply to me | Only offered for conditional requirements, such as a marriage certificate "if you are married" |
  | Can't get it / I don't meet this | The plan switches to an accepted alternative if there is one |
  | Not yet | Back to the start |

- **Alternatives.** When a requirement has accepted alternatives, the checklist shows "Or any one of: I have …". Any
  one of them is enough. Click it and the original drops out, along with anything only it needed.
- **Your situation.** Some requirements depend on your situation: a marriage certificate if you're married, an
  authorization letter if you're requesting for someone else. Answer the questions in the side panel and requirements
  that don't apply move to **Not needed in your case**, each saying why. Civil status, work and age group are saved to
  your profile and used in every folder; the others are per folder. You can change or clear an answer any time.
- **Documents you already have.** Requirements are shared between services. Mark your PSA birth certificate in one folder
  and every other folder that needs it is updated too (you'll see a note saying which). A new folder starts with the
  documents you've already marked.
- **Requirement tree** shows the same plan as a graph flowing toward the application on the right. Drag to move, scroll
  to zoom, the corner button fits the whole tree. Hover a requirement to light up everything it depends on; click it for
  details and to change its status; use the arrow on a card to fold its branch away. Dashed lines are accepted
  alternatives.
- **Why this order** explains how Radix worked out your plan, in five steps: what it collected, the loop check, how
  your situation applied, the path it took through what you have, and how it grouped the rest into stages. Click a
  requirement in the explanation to see it in the tree.
- **How to apply** is the agency's process, step by step, marked online or at an office.
- **History** lists every change to the folder, with dates.

When everything is prepared the folder is stamped **Ready to apply**. **Export PDF** saves your plan, the explanation of
its order, steps, history and sources to `Documents\Radix` to print or bring along. You can add a note (office hours,
reference numbers), archive a folder when you're done, or delete it.

### Notifications

You get a reminder every two days for folders in progress, a notice when something is blocked and what it's waiting
for, an update when staff change a service you're preparing for, and announcements.

### Account

Change your name, email and password, or make a new recovery code. **Your situation** holds the answers used in every
folder. **Your data and privacy** lets you read the privacy notice again, **download my data** (a JSON file with
everything Radix keeps about you), or **delete your account** with all its folders and answers. **Evaluate Radix** opens
a short questionnaire about how well it works for you.

## Staff

There are two staff roles. **Editors** keep services and requirements up to date. **Administrators** can also verify
services, be responsible for them, manage accounts, read the activity log, send announcements and see reports. The full
table is under **Users → Roles and permissions** and in [security](security.md#roles-and-permissions).

![Dashboard](screenshots/dashboard.png)

**Dashboard** (administrators): totals, checklist activity over the last 14 days, information status of the directory,
folders by service, the prerequisites holding the most applicants back, and recent activity. **Send announcement**
reaches every active applicant.

**Services**: add, edit, archive or restore services. In the editor, pick requirements from the shared list and mark
each as needed by everyone or only in some cases. For a conditional one, write the condition and pick the question that
decides it and the answers it applies to (for example civil status: Married). Order the requirements, write the steps
and list the official sources. Set how often the service must be re-checked (30 to 365 days; 180 by default) and, as an
administrator, who is responsible for it. Every save is recorded in the service's update history with your name.
Editing a verified service sends it back to **Due for review** and notifies applicants who have a folder for it.

**Requirements**: one record per document, form or qualification, shared by every service that uses it. A name that
differs from an existing one only by case or punctuation is refused, so the same document isn't entered twice.

- **Needs first** adds a prerequisite. A link that would make a loop is refused with the loop spelled out.
- **Accepted instead** adds an alternative, optionally for one agency only, with the condition and a source link; mark
  it verified once you've confirmed it.
- **If you change it** shows the impact: which services and how many folders in progress it reaches.
- The banner at the top checks the whole graph for loops and lists requirements no service uses.

**Verification** (administrators): services ordered by urgency (outdated, never checked, overdue, due soon, verified),
each with its review date and responsible administrator. **Mine and unassigned** narrows the list to yours. Open each
source, compare, then **Mark verified** (needs at least one source) or **Mark outdated**. **Make me responsible** takes
over a service. Recent changes are shown alongside, so you can see what an editor changed since the last check. When
services you're responsible for need checking (never verified, marked outdated, overdue, or due within 14 days),
signing in brings a **Review due** notification that counts them (at most one a day).

**Users**: search, filter by role, create accounts for editors, administrators or applicants who can't register (they
get a one-time temporary password and must change it at first sign-in), issue a temporary password, deactivate or
reactivate. You can't deactivate yourself or the last administrator.

**Activity log**: every sign-in (including failed, locked and blocked ones), edit, verification and folder event,
searchable and filterable. The banner checks the log's hash chain: if anyone edited or deleted entries outside Radix,
it shows where. **Reports**: the acceptance criteria measured on your data, the evaluation questionnaire results, a PDF
summary of the system, and announcements.

## Keyboard

| Keys | Action |
| --- | --- |
| Enter | Submit the sign-in, registration and password forms |
| Alt + Left | Back |
| F11 | Full screen |
