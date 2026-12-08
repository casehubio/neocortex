# Affinity Profile YAML for Synthetic Cognitive Agents

**Issue:** casehubio/neocortex#543
**Parent:** casehubio/neocortex#538 (goal & motivation taxonomy model extension)
**Date:** 2026-12-07

## Problem

The affinity profile data model exists (AffinityProfile, SeededAffinity, RewardProfile, enums, YAML parsing, BehavioralDefaults integration) but nothing is wired:

- No derivation pathway in CognitiveDerivationEngine — every agent gets null RewardProfile
- `SyntheticGraphWriter.writeAffinityGoals()` is orphaned — CognitiveGraphGenerator doesn't call it
- No production profile declares affinities — the four personas have no domain preferences

The result: the affinity system is plumbing that produces nothing observable.

## Design Principle

**Derive the shape, observe the content** (research spec §4-5).

Disposition axes + PID-5 facets predict *how* an agent processes rewards (fast/slow feedback, high/low novelty demand, mastery satisfaction). They do not predict *which* domains the agent prefers — a bold autonomous agent could love art, mathematics, or competitive strategy equally. Domain affinities are content, authored in YAML.

Three affinity sources exist conceptually:
- **Seeded** — pre-experiential, declared in profile YAML (this issue)
- **Acquired** — competence-driven feedback loop (emergent, existing drive systems)
- **Borrowed** — relationship/social association (emergent, existing memory systems)

Only seeded needs declaration. Acquired and borrowed emerge from existing subsystems.

## Scope

1. Add `deriveRewardProfile()` to CognitiveDerivationEngine
2. Author affinity sections for the four production profiles
3. Wire `writeAffinityGoals()` into CognitiveGraphGenerator
4. Tests

## 1. RewardProfile Derivation

New static method in CognitiveDerivationEngine following the existing pattern: canonicalise disposition axes, compute continuous score from axis maps + PID-5 facet modifications, threshold into enum.

### feedbackSpeed

How quickly the agent needs reward signals.

Base from disposition:
- riskAppetite: bold → 0.8, measured → 0.5, conservative → 0.2
- ruleFollowing: flexible → +0.15, principled → 0.0, strict → −0.15

PID-5 modifications:
- Impulsivity ↑ → faster (coefficient +0.15)
- Rigid Perfectionism ↑ → slower (coefficient −0.10)
- Risk Taking ↑ → faster (coefficient +0.10)

Threshold: >0.67 FAST, 0.33–0.67 MODERATE, <0.33 SLOW. Clamp to [0, 1] before thresholding.

Rationale: Impulsivity predicts inability to delay gratification (Whiteside & Lynam 2001, direction). Risk appetite predicts comfort with acting on incomplete information. Rigid perfectionism predicts tolerance for slow, thorough feedback loops. Coefficients are design choices.

### noveltyDemand

How much the agent seeks novel stimuli.

Base from disposition:
- riskAppetite: bold → 0.8, measured → 0.5, conservative → 0.2

PID-5 modifications:
- Risk Taking ↑ → higher (coefficient +0.15)
- Impulsivity ↑ → higher (coefficient +0.10)
- Withdrawal ↑ → lower (coefficient −0.15)
- Anxiousness ↑ → lower (coefficient −0.10)

Same threshold and clamp.

Rationale: Risk taking and impulsivity are facets of sensation seeking (Zuckerman 1994, direction). Withdrawal and anxiousness predict avoidance of novel situations (direction from PID-5 trait descriptions). Coefficients are design choices.

### masterySatisfaction

How much reward the agent gets from competence gains.

Base from disposition:
- ruleFollowing: strict → 0.8, principled → 0.6, flexible → 0.3

PID-5 modifications:
- Rigid Perfectionism ↑ → higher (coefficient +0.15)
- Perseveration ↑ → higher (coefficient +0.10)
- Impulsivity ↑ → lower (coefficient −0.10)

Same threshold and clamp.

Rationale: Rigid perfectionism predicts valuing competence and correctness (direction from PID-5 trait descriptions). Perseveration predicts sustained effort toward goals. Impulsivity predicts impatience with mastery processes. Coefficients are design choices.

### Predicted Values for Production Profiles

| Profile | riskAppetite | ruleFollowing | feedbackSpeed | noveltyDemand | masterySatisfaction |
|---------|-------------|---------------|---------------|---------------|---------------------|
| bold-strategist | bold | flexible | FAST | HIGH | MODERATE |
| stoic-mentor | conservative | strict | SLOW | LOW | HIGH |
| thorough-planner | conservative | strict | SLOW | LOW | HIGH |
| pragmatic-assistant | measured | principled | MODERATE | MODERATE | MODERATE |

These values are pre-PID-5 — facets may shift the final enum by one step. Without declared PID-5 facets, only the disposition base applies.

## 2. Authored Affinity Profiles

Each profile gets seeded affinities grounded in its character concept and disposition. The domain strings are open (SeededAffinity.domain is a String), following the taxonomy conventions from the research spec.

### bold-strategist

Disposition: collaborative, flexible, bold, autonomous, competing.
Character: opportunity-seeking, challenges assumptions, values initiative and decisive action.

```yaml
affinityProfile:
  seeded:
    - domain: strategic-analysis
      strength: 0.8
    - domain: innovation
      strength: 0.7
      content: "Find unconventional approaches to hard problems"
```

### stoic-mentor

Disposition: facilitative, strict, conservative, autonomous, collaborating.
Character: duty-focused, long-view, values discipline, patience, clear-eyed assessment.

```yaml
affinityProfile:
  seeded:
    - domain: mastery-and-competence
      subdomain: intellectual-competence
      strength: 0.8
    - domain: philosophical-reflection
      strength: 0.6
      content: "Understand principles that govern effective action"
```

### thorough-planner

Disposition: facilitative, strict, conservative, semi-autonomous, collaborating.
Character: systematic, preparation-focused, values completeness and coverage.

```yaml
affinityProfile:
  seeded:
    - domain: systematic-analysis
      strength: 0.8
    - domain: mastery-and-competence
      subdomain: methodological-competence
      strength: 0.7
```

### pragmatic-assistant

Disposition: collaborative, principled, measured, semi-autonomous, accommodating.
Character: action-oriented, practical solutions, values responsiveness and keeping commitments.

```yaml
affinityProfile:
  seeded:
    - domain: practical-problem-solving
      strength: 0.7
    - domain: interpersonal-effectiveness
      strength: 0.6
      content: "Help people get what they need"
```

## 3. Generator Wiring

`CognitiveGraphGenerator.generate()` calls `SyntheticGraphWriter.writeAffinityGoals()` after the existing generation steps.

The affinity profile comes from `request.defaults().affinityProfile()`. The merge path in BehavioralDefaults.mergeWith() already handles explicit-wins-over-derived: authored seeded affinities from YAML override, derived RewardProfile fills in when not explicitly set.

The existing `writeAffinityGoals()` method:
- Iterates seeded affinities
- Skips strength < 0.3
- Creates GOAL subgraph nodes with content (or derived text from subdomain/domain)
- Sets properties: source-affinity, affinity-subdomain, priority, horizon=ongoing, agent-id
- Confidence set to affinity.strength()

No changes needed to writeAffinityGoals itself — only the call site in the generator.

## 4. Test Coverage

### Derivation tests (CognitiveDerivationEngineTest)
- Each disposition axis combination → expected RewardProfile enum
- PID-5 facets shift result by one step (e.g., bold + high Rigid Perfectionism → MODERATE not FAST feedbackSpeed)
- Neutral profile (all midpoints) → all MODERATE
- Null/empty facets → disposition-only derivation
- deriveAndMerge: explicit RewardProfile in YAML overrides derived

### YAML round-trip tests (AffinityProfileYamlTest)
- Each production profile parses with correct seeded affinities
- Existing test for affinity-test.yaml continues passing
- Profiles without affinities → null (existing test)

### Generator integration tests (AffinityGoalSeedingTest / CognitiveGraphGeneratorTest)
- generate() with affinity profile produces goal nodes
- Goal node properties match seeded affinity data
- generate() without affinity profile produces no affinity goals (backward compatible)

## References

- specs/2026-10-11-goal-motivation-taxonomy-rnd.md §4-5 — three affinity sources, derive-shape-observe-content principle
- CognitiveDerivationEngine.java — 15 existing derivation pathways, pattern for adding new ones
- AffinityProfile.java, SeededAffinity.java, RewardProfile.java — existing data model
- SyntheticGraphWriter.writeAffinityGoals() — existing goal seeding logic (orphaned)
- CognitiveGraphGenerator.java — generation pipeline, missing affinity call
- Production profile YAMLs — bold-strategist, stoic-mentor, thorough-planner, pragmatic-assistant
- AffinityProfileHandler.java — biography import handler (not modified by this issue)
- casehubio/neocortex#538 — parent epic
