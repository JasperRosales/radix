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

`Motion.kt` defines one emphasized easing curve and three durations (160, 280, 520 ms). Motion answers something the
person did, or shows them where to look:

- The requirement tree grows from the application outward when it opens, and branches fold back into a node when
  collapsed. Hovering a node lights its whole chain and dims the rest.
- The next thing to do breathes softly in the tree.
- Screens slide in the direction you navigate; tabs underline-slide; lists animate items in and out.
- Progress rings and bars fill to their value; chart bars grow from the baseline.
- Buttons lift on hover and press in on click.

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
