# The dependency engine

Code: `src/main/kotlin/com/reqtree/domain/engine`. Tests: `src/test/kotlin/com/reqtree/domain/engine`.

## The graph

Requirements are nodes. A dependency "SS number needs a PSA birth certificate first" is an edge
`PSA birth certificate → SS number` (prerequisite → what it unlocks). Requirements are shared records, so the same edge
applies in every service that uses them; this is why a document is never duplicated per service.

Alternatives are a second kind of relation: "PhilSys ID is accepted instead of a valid government ID". An alternative
can be limited to one agency (a baptismal certificate stands in for a birth certificate at SSS only).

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

`DependencyAnalyzer.analyze(input)` takes one service's requirement links, the whole requirement graph, the alternatives
and an applicant's current states, and returns an `Analysis`:

1. **Closure.** BFS from the service's own requirements over prerequisites and over alternatives that apply to this
   agency.
2. **Cycle check.** DFS on the closure. A cycle is reported in the analysis (the UI shows it, and admins see it on the
   Requirements page) rather than crashing the plan.
3. **Satisfaction.** An item counts as satisfied when it's completed, "have it, need to check", doesn't apply, or covered
   by a satisfied alternative.
4. **Resolution, top-down from the service.**
   - Having a document ends that branch; its prerequisites are no longer needed.
   - If an alternative is already satisfied, it substitutes for the requirement.
   - If the applicant marks a requirement "can't get it", the engine routes through the alternative with the fewest
     outstanding steps. If none is usable, it's a dead end, shown with a prompt to ask the agency what else it accepts.
   - Anything still needed is pending if all its prerequisites are satisfied, otherwise blocked, with the missing
     prerequisites listed.
5. **Stages.** Kahn layering of the resolved plan gives the stages, sorted within a stage by category (qualifications,
   primary documents, supporting documents, forms) and then by name.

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
