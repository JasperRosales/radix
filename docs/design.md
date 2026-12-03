# Design

## Direction

The subject is Philippine government paperwork: PSA security paper, NBI clearances, manila folders, rubber stamps,
queue numbers. The interface borrows from those objects rather than from a generic dashboard kit, so it feels
like a well-organised desk of documents:

- **Guilloche** (the fine rosettes and wave lines printed on certificates and banknotes) is the signature texture. The
  sign-in screen draws two rosettes on as it opens, the sidebar and the tree canvas carry faint wave lines. It's drawn in
  code (`Guilloche.kt`), not images.
- **Folders.** Each service an applicant prepares for is a manila folder with a tab (`FolderShape`), and finishing one
  stamps it "Ready to apply" with a small spring "thump".
- **Stamps.** Information status is a tilted ink stamp: Verified, Due for review, Not yet verified, Marked outdated.
- **Seals.** Each agency gets a round dotted seal with its monogram, coloured from the agency's record.
- **The mark.** A dependency tree growing up from a root: the root is the application, a paper disc sealed with a
  double kraft rim; teal branches are prerequisites; green leaves are the first documents to get, and one kraft bud is an
  accepted alternative. Branches thicken toward the root and shade from parent to child. On the app icon the tree sits
  on a lit navy tile with fine growth rings spreading from the root, the guilloche again. `LogoGeometry.drawLogo` is
  the only drawing of it: the sidebar, sign-in, splash and icon files (`./gradlew icons`) all use it, and below 48 px it
  drops the rings and glows for a flatter, bolder version that survives a taskbar.

Boldness is spent in one place, the requirement tree. Everything around it stays quiet: flat panels, one radius
family, hairline dividers, no gradients or drop-shadow stacks.

## Palette

| Token | Day paper | Night desk | Use |
| --- | --- | --- | --- |
| `paper` | `#EDF2EF` | `#0D1821` | Page background, a cool security-paper green-grey |
| `sheet` | `#FBFCFA` | `#14222D` | Panels and cards |
| `ink` | `#13233A` | `#E5EEE9` | Text, primary buttons |
| `rail` | `#13233A` | `#09121A` | Sidebar |
| `guilloche` | `#1E6F68` | `#5BBFB2` | Links, accent, single-series charts |
| `kraft` | `#B98544` | `#D9AE72` | Folders, the navigation marker |

Status colours carry meaning everywhere (checklist, tree, bars, PDF):

| Status | Day | Night |
| --- | --- | --- |
| Completed | `#2E8550` | `#40AE66` |
| Have it, need to check | `#8A3FA8` | `#B87BE0` |
| Ready to start | `#A87600` | `#C68A14` |
| Blocked / can't get it | `#C8323F` | `#F65E86` |
| Using an alternative | `#2F6CB0` | `#2FA6D9` |
| Not applicable | `#718093` | `#8E9DAE` |

Both sets were run through a palette validator (OKLab ΔE, simulated colour-vision deficiency, contrast against the
panel surface). Every pair clears ΔE 15 for normal vision; the red/green pairs that sit close for deuteranopia are never
the only cue, because every status also has an icon (check, question mark, lock, circle) and a word.

Night desk is its own palette, chosen for the dark surface rather than inverted from day paper. Filled buttons switch
to dark text in night mode because their fills become light.

## Type

- **Source Serif 4** (600, 700) for display and headings: the voice of an official document.
- **Schibsted Grotesk** (400 to 800) for everything you read or click: compact, sturdy, clear at small sizes.

The scale (`Type.kt`) runs Display 48 / H1 34 / H2 26 / H3 20 / Title 16 / Body 14 / Small 12.5 / Tiny 11, with a
36 pt serif figure style for headline numbers.
Sentence case everywhere, no all-caps labels.

## Motion

Motion is meant to feel like paper being set down on a desk: unhurried, settled, never bouncy except where something
is earned. `ui/theme/Motion.kt` names the curves and `ui/core/Entrance.kt` holds the helpers built on them.

| Curve | Shape | Used for |
| --- | --- | --- |
| Glide | fast start, long soft landing (0.16, 1, 0.3, 1) | almost everything arriving |
| Silk | symmetrical ease-in-out (0.65, 0, 0.35, 1) | things drawing themselves, things leaving |
| Bloom | a small overshoot (0.34, 1.56, 0.64, 1) | the splash medallion only |

Durations run 160, 280, 520 and 900 ms; list staggers step 55 ms and stop after ten items, so a long list never makes
anyone wait.

### Splash

The window opens on navy while the database is prepared off the UI thread (`Main.kt`). Over about 2.7 seconds:

1. Fine guilloche waves fade into the background and a teal glow rises behind the centre.
2. A security-paper rosette inks itself in and starts a very slow turn.
3. A navy seal with kraft rims settles into the middle (the one Bloom moment).
4. The logo's tree draws itself on the seal: each branch traces from its parent, each node blooms with a halo.
5. "Radix" arrives with its letter spacing tightening from wide to normal; the tagline follows.

A kraft hairline at the bottom tracks the sequence. If the database is still busy at the end, the splash waits and
says "Opening your records…"; once it's ready a click skips the rest. It then lifts away (fade with a slight scale up)
as the sign-in screen comes forward. `Splash.kt` drives all of it from one clock read in the draw phase, so it runs
without recomposing.

### Arrivals

- **Sign-in:** the rosettes ink in and turn once every four minutes; logo, name, description and the sample chain
  arrive in sequence, the chain link by link.
- **After sign-in:** the sign-in screen dissolves and scales slightly forward; the sidebar slides in from the left.
- **Pages:** each page rises a few pixels, fades and settles from 98.8% scale; the old page fades quickly so the two
  never compete. The header lands first, its actions a beat later, then the content in a short stagger
  (`Modifier.reveal(index)`).
- **Figures:** numbers count up, progress rings sweep both arcs, stacked bars fill segment by segment, chart columns
  rise left to right. Compose's `animate*AsState` starts at its target on first show, so these use
  `animateFromZero`, which always starts from nothing.

### Responses

- **Checking an item:** the circle fills from the centre, the tick draws itself in one stroke and a soft ring ripples
  outward (`InkCheck`). Unchecking reverses it quickly. Nothing ripples when a page first shows existing ticks.
- **Hover:** service cards lift with a deepening shadow (`hoverLift`); folder cards rise and their edge warms.
- **Toasts** slide in from the right and, when dismissed or timed out, slide away and close the gap they leave.
- **Dialogs** rise and grow into place over a dimming backdrop.
- **The tree** grows from the application outward when it opens, branches fold back into a node when collapsed,
  hovering lights a whole chain, and the next thing to do breathes softly.

Panels are drawn as sheets: an even, soft ambient shadow and a faint edge instead of a hard outline. In lists, the
information status is a quiet tag (icon and word); the tilted stamp is kept for a service's own page.

## Charts

The admin dashboard follows a data-visualization checklist: one hue for single-series charts (no legend needed, the
title names it), bars rounded only at the data end and anchored to the baseline, values labelled directly, hover
read-outs on every bar, status colours used only for status, with icon and label. The information-status mix is a
share bar with a labelled legend that includes counts.

## Writing

Interface copy is written from the applicant's side: "What it is", "Needs first", "Accepted instead", "I have it",
"Can't get it". Buttons say what happens ("Export PDF", "Mark verified", "Send to all applicants"). Errors say what went
wrong and how to fix it ("That would create a loop: SS number → PSA birth certificate → SS number"). Empty screens say
what to do next.
