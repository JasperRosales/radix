# User guide

## First launch

The app opens with a short splash (click to skip once it's ready) while it prepares its database.

Every new installation has one administrator account: username **Admin1101**, password **Admin010101**, email
admin@gmail.com. Sign in with it, then open **Account** to change the password and to create a recovery code (the
built-in account doesn't have one until you do). From **Users** you can create more administrators.

Applicants create their own accounts from the sign-in screen and get a **recovery code** (format `XXXX-XXXX-XXXX`):
keep it somewhere safe, it's the only way to reset a forgotten password without an administrator. Passwords need at
least 8 characters with letters and digits.

## Applicants

![Applicant home](screenshots/home.png)

**Home** shows the one thing to do next across all your folders (with an "I have it" button), your folders, services to
start, and your latest notifications.

**Services** lists every service by agency. Search by service name or by a document you have ("birth certificate" finds
every service that needs one). Each service shows its information status stamp: check that it says **Verified** and how
recently, and confirm fees and schedules with the agency before you go.

A service page has four tabs: **Requirements** (grouped by kind, with what each needs first and what's accepted instead),
**Requirement tree**, **How to apply**, and **Official sources**. **Start a folder** to track your own preparation.

### Folders

![Checklist](screenshots/folder-plan.png)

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

- **Requirement tree** shows the same plan as a graph flowing toward the application on the right. Drag to move, scroll
  to zoom, the corner button fits the whole tree. Hover a requirement to light up everything it depends on; click it for
  details and to change its status; use the arrow on a card to fold its branch away. Dashed lines are accepted
  alternatives.
- **How to apply** is the agency's process, step by step, marked online or at an office.
- **History** lists every change you made, with dates.

When everything is prepared the folder is stamped **Ready to apply**. **Export PDF** saves your plan, steps, history and
sources to `Documents\Requirement Tree` to print or bring along. You can add a note (office hours, reference numbers),
archive a folder when you're done, or delete it.

### Notifications

You get a reminder every two days for folders in progress, a notice when something is blocked and what it's waiting
for, an update when an administrator changes a service you're preparing for, and announcements.

## Administrators

![Dashboard](screenshots/dashboard.png)

**Dashboard**: totals, checklist activity over the last 14 days, information status of the directory, folders by
service, the prerequisites holding the most applicants back, and recent activity. **Send announcement** reaches every
active applicant.

**Services**: add, edit, archive or restore services. In the editor, pick requirements from the shared list (mark each
as needed by everyone or only in some cases, with the condition), order them, write the steps and list the official
sources. Editing a verified service marks it due for review and notifies applicants who have a folder for it.

**Requirements**: one record per document, form or qualification, shared by every service that uses it.

- **Needs first** adds a prerequisite. A link that would make a loop is refused with the loop spelled out.
- **Accepted instead** adds an alternative, optionally for one agency only, with the condition and a source link; mark
  it verified once you've confirmed it.
- **If you change it** shows the impact: which services and how many folders in progress it reaches.
- The banner at the top checks the whole graph for loops and lists requirements no service uses.

**Verification**: services ordered by urgency (outdated, never checked, due for review, verified). Open each source,
compare, then **Mark verified** (needs at least one source) or **Mark outdated**. Verified information becomes due for
review after 180 days.

**Users**: search, filter by role, create accounts for other administrators or for applicants who can't register (they
get a one-time temporary password and must change it at first sign-in), issue a temporary password, deactivate or
reactivate. You can't deactivate yourself or the last administrator.

**Activity log**: every sign-in (including failed and blocked ones), edit, verification and folder event, searchable
and filterable. **Reports**: export a PDF summary of the system, send and review announcements.

## Keyboard

| Keys | Action |
| --- | --- |
| Enter | Submit the sign-in, registration and password forms |
| Alt + Left | Back |
| F11 | Full screen |
