# The dependency engine

Code: `src/main/kotlin/com/radix/domain/engine`. Tests: `src/test/kotlin/com/radix/domain/engine`.

Applicants can see this page's logic applied to their own folder: the **Why this order** tab walks through the five
steps below with the actual decisions the engine made, from its `Trace`.

## The graph

Requirements are nodes. A dependency "SS number needs a PSA birth certificate first" is an edge
`PSA birth certificate → SS number` (prerequisite → what it unlocks). Requirements are shared records, so the same edge
applies in every service that uses them; this is why a document is never duplicated per service.

Alternatives are a second kind of relation: "PhilSys ID is accepted instead of a valid government ID". An alternative
can be limited to one agency (a baptismal certificate stands in for a birth certificate at SSS only).

**Alternatives are OR conditions.** A requirement with alternatives A and B is satisfied by the original, *or* A, *or*
B: any one is enough, and the others (and everything under them) drop out. The checklist shows them as "Or any one of:
I have A · I have B". Prerequisites are AND: a requirement waits for all of them.

**Conditional requirements** apply only in some situations ("If you are married"). Each conditional link can name the
question that decides it (`ConditionRule`: civil status = Married). The applicant's answer settles it; until they
answer, it stays on the list and they can still mark it "doesn't apply to me" themselves.

## Algorithms

| Algorithm | Where | Used for |
| --- | --- | --- |
| Breadth-first search | `GraphAlgorithms.bfs` | Collecting everything a service needs, through prerequisites and alternatives; the highlighted chain on hover; impact of an edit |
| Kahn's topological sort | `GraphAlgorithms.layers` | The preparation order, as stages: everything in a stage can be done in any order |
| Depth-first search, three colours | `GraphAlgorithms.findCycle` | Finding a loop and returning it as a readable path (A → B → C → A) |
| Reachability check | `GraphAlgorithms.wouldCreateCycle` | Refusing a new prerequisite link that would close a loop, before it's saved |

`findCycle` is iterative (no recursion) so a deep graph can't overflow the stack. Kahn layering returns the nodes it
couldn't place as `leftover`: the nodes on a cycle and everything that waits on one.

## Resolving a plan

`DependencyAnalyzer.analyze(input)` takes one service's requirement links, the whole requirement graph, the alternatives,
an applicant's current states and their situation answers, and returns an `Analysis`:

1. **Closure.** BFS from the service's own requirements over prerequisites and over alternatives that apply to this
   agency.
2. **Cycle check.** DFS on the closure. A cycle is reported in the analysis (the UI shows it, and admins see it on the
   Requirements page) rather than crashing the plan.
3. **Situation.** Each conditional link's outcome is worked out from the answers: *applies*, *doesn't apply*,
   *unanswered* (kept) or *marked by the applicant*. Requirements that don't apply leave the plan and don't count toward
   progress. An item counts as satisfied when it's completed, "have it, need to check", doesn't apply, or covered by a
   satisfied alternative.
4. **Resolution, top-down from the service.**
   - Having a document ends that branch; its prerequisites are no longer needed.
   - If an alternative is already satisfied, it substitutes for the requirement.
   - If the applicant marks a requirement "can't get it", the engine routes through the alternative with the fewest
     outstanding steps. If none is usable, it's a dead end, shown with a prompt to ask the agency what else it accepts.
   - Anything still needed is pending if all its prerequisites are satisfied, otherwise blocked, with the missing
     prerequisites listed.
5. **Stages.** Kahn layering of the resolved plan gives the stages, sorted within a stage by category (qualifications,
   primary documents, supporting documents, forms) and then by name.

Every decision is recorded in `Analysis.trace` (`AlreadyHave`, `LeftOut`, `KeptConditional`, `CoveredBy`,
`SwitchedTo`, `DeadEnd`, `Expanded`) together with the counts from the closure and, for each planned requirement, what
it waits for. `service/PlanExplainer` turns the trace into the five plain-language steps of **Why this order**; the
folder PDF prints the same explanation.

`Analysis.progress` counts completed, to-check, pending, blocked and dead-end items over the plan only, so a folder
reaches 100% ("Ready to apply") when everything the applicant actually needs is in hand.

### Example: UMID card application

```text
PSA birth certificate ──► SS number ──► At least one posted contribution ──┐
         ▲ (SSS accepts instead)    └──► UMID card application form ──────┼──► UMID card application
Baptismal certificate                    Valid government-issued ID ───────┘
                                          ▲ (accepted instead)
                                    PhilSys National ID
```

A new applicant gets: stage 1 birth certificate and valid ID, stage 2 SS number, stage 3 posted contribution and the
form. Mark the birth certificate "can't get it" and the baptismal certificate takes its place in stage 1. Already have an
SS number? Mark it done and the birth certificate drops out of the plan entirely.

## How it is tested

| Test | What it checks |
| --- | --- |
| `GraphAlgorithmsTest` | BFS, Kahn layering and DFS cycle detection on hand-built graphs |
| `DependencyAnalyzerTest` | Stages, blocking, pruning what you have, "can't get it" routing, dead ends, conditions |
| `AnalyzerPropertiesTest` | Any one alternative covers a requirement; answers decide conditions; on 200 random acyclic graphs (3–40 requirements, random density, random completed items) every prerequisite of an unfinished requirement sits in an earlier stage; loops are reported; a 1,000-requirement graph with about 2,900 links is planned well under the 200 ms target |

**Complexity.** For a service whose closure has *V* requirements and *E* links, collecting (BFS), loop-checking (DFS)
and staging (Kahn) are each O(V + E); sorting within stages adds O(V log V). The starter directory's largest service
has under 15 requirements, so planning takes well under a millisecond (Reports measures it for every service).
