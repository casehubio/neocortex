# Cold-start seeding: findings from labelling its constants

**Date:** 2026-12-14. **Code read:** `memory-seeding`, package `synthetic` (880 lines), against
`docs/specs/issue-1305-synthetic-cognitive-graph-gen/` and `docs/specs/issue-1254-cold-start-seeding/`.
**What was done:** every constant, threshold and mapping in the package got a provenance label in the
code and in `provenance-register.yaml` (36 entries: 31 `unsourced`, none searched yet; 5 `engineering
choice`). `ProvenanceRegisterTest` now reads `memory-seeding`. No value was changed.

Nothing below is fixed. Each item is something read in the code; none was tested in a run.

## How little the profile changes what is seeded

1. Every character gets the competence goal: its intensity is 0.6, 0.5 or 0.5 and the threshold is 0.3.
2. Only a `directed` character's autonomy drive (0.2) falls below the threshold. Every other character
   gets all four drive goals, with identical wording.
3. Drive intensities read three of the five disposition axes and no facet.
4. The four drives all have the horizon "ongoing"; that map differentiates nothing.
5. The templates have no intensity slots (the spec says they do): attractor strength does not change the
   wording, so two characters whose networks settle on the same attractor get the same memory text.
6. Templates exist for `relationship:*`, `achievement:*` and `experience:*` only. A threat, social,
   resource, autonomy, consequence or social-context situation matches through `experience:<attractor>`
   (six attractors) or gets one generic pair.

## Defaults that are claims

7. An attractor outside the positive list gets pleasure −0.3; that includes `cautious_approach`,
   `consolidate` and `comply`.
8. An unlisted attractor's action tendency defaults to "approach"; that includes `distrust`, `abandon`
   and `comply`.
9. An unnamed disposition axis value gives drive intensity 0.5.

## Differences from the spec

10. The spec chooses two high-contrast input nodes per category by connection weight; the code takes the
    first and last by id.
11. The cap of 24 seed memories cuts by node-id order, not by attractor strength.
12. The six affect points sit seven to two days back, so the newest seeded mood is two days old.

## Computed and not read (unfinished wiring, kept)

13. `competitionOutcomes` is computed, passed to `AttractorPadMapper.derive`, and ignored.
14. `seedDomain` is used only as a template key; every seed memory is stored as an experience.
15. `maxPerturbation = 0.1` cannot be reached.
16. `RewardProfile` is parsed and read by nothing (issue #1315).

## Bookkeeping

17. `alreadySeeded` reads the first 100 experience memories only.
18. `SeedResult` does not count the four drive goals.
19. The five-argument seeder constructor ignores its `pipeline` argument.
20. Six `Instant.now()` stamps make two inceptions of one profile differ (bears on #1344).
21. An affinity's `content` is authored text that becomes a goal; the emergent lint does not see it.

## What follows

Items 1 to 6 together mean that a dispositional synthetic's seeded wants and memories vary little with
its profile. That is a prediction about behaviour, not a finding: whether two dispositional characters
with different profiles act alike because of it needs a run. It is the commissioning-time form of the
sameness the review set out to work against, and it is where the motive protocol's affinity strengths
and the owner's seeded residual would act.
