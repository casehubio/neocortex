# RelationalSchema Role Hierarchy — Design Spec

**Issue:** casehubio/neocortex#1312
**Date:** 2026-12-07
**Status:** Implemented

## Problem

The relational schema system uses flat role labels (`String`) with no structure. Two disconnected role sets exist:

- **Evolution-managed** (produced by `resolveRole`): stranger, ally, mentor, tool, prey, obstacle, threat, protectee — assigned via a trust-only state machine.
- **Aspirational** (consumed by `computeDriveRoleSalience` but never produced): rival, beloved, romantic-interest, ward, family, guardian, suspected-rival — matched with flat string equality against drive types.

Consumers enumerate roles in disjunctive switches. Adding a new role means updating every consumer. The state machine can only produce 8 of the 15 roles the system expects, and reads only trust — missing intimacy, utility, and power asymmetry signals that distinguish roles like "beloved" (high trust + high intimacy) from "ally" (high trust alone).

## Design

### 1. Role Hierarchy Model

A `RoleHierarchy` class in `cognitive-index`, loaded from a classpath YAML resource (`role-hierarchy.yaml`), defines the role taxonomy. Follows the `CapsTopologyLoader` pattern — constructed from a resource, not a static singleton.

#### Data Types

```java
// cognitive-index: io.casehub.neocortex.cognitive.index
public record RoleDefinition(
    String name,
    String parent,
    Set<String> tags,
    Map<String, SignalCondition> conditions,
    double hysteresis  // default 0.1
) {}

public record SignalCondition(Double min, Double max) {}
```

#### API

```java
public final class RoleHierarchy {

    public RoleHierarchy(InputStream yamlSource)        // testable constructor
    public static RoleHierarchy instance()              // convenience: loads default classpath YAML

    public @Nullable RoleDefinition resolve(String role) // null + log for unknown roles
    public boolean isA(String role, String ancestor)     // walks tree
    public boolean hasTag(String role, String tag)       // null-safe tag check
    public Set<String> withTag(String tag)               // all roles carrying tag
    public double tagOverlap(String roleA, String roleB) // Jaccard similarity of tag sets
    public @Nullable String parent(String role)          // immediate parent
    public Set<String> children(String parent)           // direct children
}
```

Tests construct `RoleHierarchy` with custom YAML for minimal/edge-case hierarchies. The `instance()` method delegates to the constructor with the default classpath resource.

#### YAML Format

```yaml
roles:
  stranger:
    parent: person

  ally:
    parent: affiliate
    tags: [in-group]
    conditions:
      trust: { min: 0.5 }

  beloved:
    parent: affiliate
    tags: [in-group, protectable, care-target, intimate]
    conditions:
      trust: { min: 0.5 }
      intimacy: { min: 0.7 }

  rival:
    parent: adversary
    tags: [adversarial, competitive, power-target]
    conditions:
      trust: { max: 0.2 }
      utility: { min: 0.3 }

  threat:
    parent: adversary
    tags: [adversarial]
    conditions:
      trust: { max: -0.3 }

  mentor:
    parent: authority-figure
    tags: [in-group, authoritative]
    conditions:
      trust: { min: 0.3 }
      utility: { min: 0.3 }
      powerAsymmetry: { min: 0.3 }

  guardian:
    parent: authority-figure
    tags: [in-group, authoritative]
    conditions:
      trust: { min: 0.5 }
      powerAsymmetry: { min: 0.3 }

  family:
    parent: affiliate
    tags: [in-group, protectable, intimate]
    conditions:
      trust: { min: 0.3 }
      intimacy: { min: 0.5 }

  romantic-interest:
    parent: affiliate
    tags: [in-group, care-target, intimate]
    conditions:
      trust: { min: 0.3 }
      intimacy: { min: 0.4 }

  tool:
    parent: instrument
    tags: [power-target]
    conditions:
      trust: { min: 0.0 }
      utility: { min: 0.3 }
    hysteresis: 0.15

  prey:
    parent: instrument
    tags: [adversarial, power-target]
    conditions:
      trust: { max: 0.0 }
      powerAsymmetry: { max: -0.3 }
    hysteresis: 0.15

  ward:
    parent: dependent
    tags: [protectable, care-target]
    conditions:
      trust: { min: 0.3 }
      powerAsymmetry: { max: -0.3 }

  protectee:
    parent: dependent
    tags: [protectable]
    conditions:
      trust: { min: 0.0 }
      powerAsymmetry: { max: -0.2 }

  obstacle:
    parent: adversary
    tags: [adversarial, competitive]
    conditions:
      trust: { max: 0.0 }

  suspected-rival:
    parent: adversary
    tags: [adversarial, competitive]
    conditions:
      trust: { max: 0.3 }
      utility: { min: 0.2 }

  # Intermediates — classified when no leaf child matches
  affiliate:
    parent: person
    tags: [in-group]
  authority-figure:
    parent: person
    tags: [authoritative]
    conditions:
      powerAsymmetry: { min: 0.2 }
  dependent:
    parent: person
    tags: [protectable]
  adversary:
    parent: person
    tags: [adversarial]
  instrument:
    parent: person
```

#### Complete Tree

| Role | Parent | Tags |
|------|--------|------|
| person | (root) | — |
| stranger | person | — |
| affiliate | person | in-group |
| ally | affiliate | in-group |
| family | affiliate | in-group, protectable, intimate |
| beloved | affiliate | in-group, protectable, care-target, intimate |
| romantic-interest | affiliate | in-group, care-target, intimate |
| authority-figure | person | authoritative |
| mentor | authority-figure | in-group, authoritative |
| guardian | authority-figure | in-group, authoritative |
| dependent | person | protectable |
| ward | dependent | protectable, care-target |
| protectee | dependent | protectable |
| adversary | person | adversarial |
| threat | adversary | adversarial |
| obstacle | adversary | adversarial, competitive |
| rival | adversary | adversarial, competitive, power-target |
| suspected-rival | adversary | adversarial, competitive |
| instrument | person | — |
| tool | instrument | power-target |
| prey | instrument | adversarial, power-target |

Intermediates (affiliate, dependent, adversary, instrument) are valid classification targets — when signals match a category but not a specific leaf, the agent classifies at the intermediate level. `authority-figure` has a `powerAsymmetry: { min: 0.2 }` condition so it only matches when a power differential exists, ensuring the classifier can fall back to it when mentor/guardian conditions aren't fully met but authority is present.

#### Functional Tags (8)

| Tag | Meaning | Drive mapping |
|-----|---------|---------------|
| in-group | Part of my circle | loyalty |
| protectable | Someone I'd shield | protection |
| care-target | Someone I cherish | gallantry |
| adversarial | Working against me | scheming |
| competitive | Competing with me | recognition, proving-worth |
| power-target | Beneath me in power contest | gloating, dominance |
| authoritative | Has authority over me | (regulation, stage resolution) |
| intimate | Deep personal bond | (regulation, stage resolution) |

### 2. Role Classification

A `RoleClassifier` in `cognitive-index` replaces the hand-coded `resolveRole` switch in `RelationalSchemaEvolutionPhase`. It takes the current signals and current role, returns the new role.

#### Algorithm

1. **Apply recovery constraint (early return):** If the current role has the `adversarial` tag, check whether the current role's conditions are still satisfied. If they are not, return `stranger` immediately — adversarial roles must transition through stranger before reaching any other role. This preserves the asymmetric recovery path from the existing `resolveRole` (obstacle→stranger, threat→stranger) and covers the adversary-intermediate edge case cleanly.

2. **Collect candidates:** All roles whose conditions are satisfied by the current signals. Roles with no conditions (stranger) always match. Intermediates are candidates only when none of their leaf children match. If the current role has the `adversarial` tag, candidates with the `in-group` tag are excluded (adversarial→affiliative transitions must pass through stranger first).

3. **Score candidates:**
   - `tightness`: measures how tightly the current signals fit the role's conditions. Computed as `condCount / (1 + totalOvershoot)`, where `totalOvershoot` sums, across all conditions, how far each signal exceeds its threshold (`max(0, value - min)` for min conditions, `max(0, max - value)` for max conditions). Roles with no conditions score 0. A tighter fit (less overshoot) scores higher — beloved with trust exactly at 0.5 scores higher than beloved with trust at 0.9, because the conditions describe the boundary, not the ideal.
   - `tagProximity`: Jaccard overlap between candidate's tags and currentRole's tags, with a containment override — if the candidate's tags are a superset of the current role's tags (candidate ⊇ current), tagProximity is 1.0. This prevents upgrade penalties: an ally (tags: in-group) upgrading to beloved (tags: in-group, protectable, care-target, intimate) gets full proximity credit because beloved contains all of ally's tags.
   - `stickinessBonus`: +0.3 if candidate is the current role (inertial bias — the current role is sticky against lateral moves without preventing upgrades to more specific roles)
   - `score = tightness + 0.5 × tagProximity + stickinessBonus`

4. **Select:** Highest-scoring candidate. If the best candidate is the current role, return it (no transition needed). Otherwise, require margin: score must exceed the second-best candidate's score by the current role's `hysteresis` value (default 0.1) to trigger a switch. When the margin is insufficient, prefer deeper tree level (more specific) — if the best candidate is deeper than the current role, switch to it; otherwise return currentRole.

5. **Fallback:** If no candidates are collected, return currentRole.

**Key property: upgrades are not blocked.** Unlike the previous algorithm (which had an early return when current conditions held), this algorithm always evaluates all candidates. A more-specific role (beloved) outcompetes a less-specific one (ally) through higher tightness score, even when the less-specific role's conditions still hold. The stickiness bonus makes the current role resistant to *lateral* moves (ally↔tool) without preventing *upward* moves (ally→beloved).

#### Personality Modifiers

A `PersonalityRoleModifier` class (Java, not YAML) adjusts effective signal thresholds before classification, preserving the existing `resolveRole` personality behaviors:

- Manipulativeness > 0.7 → lowers trust floor for tool/prey conditions by 0.3 (favors instrumental roles)
- Manipulativeness > 0.5 → lowers trust floor for tool conditions by 0.15
- Callousness > 0.7 → raises intimacy floor for affiliate roles by 0.2 (harder to reach beloved/family)
- Callousness < 0.3 → no modifier (existing behavior: low callousness enables tool→ally transition, now handled naturally by ally having higher specificity when tool conditions no longer hold)

The modifier creates a copy of the role conditions with adjusted thresholds — it does not mutate the hierarchy's definitions.

#### Integration Points

- **`RelationalSchemaEvolutionPhase.updateSchema`:** Replaces `resolveRole(currentRole, newTrust, facets, utility)` with `roleClassifier.classify(currentRole, newTrust, newIntimacy, currentUtility, newPower)`. Personality modifier runs first, adjusting thresholds based on the agent's facets. The evolution phase remains the owner of *when* reclassification happens.

- **`RelationalSchemaWriter.write`:** Same replacement — replaces its `resolveRole` call with the classifier.

### 3. Consumer Migration

#### 3a. `CognitionObservationBuilder.computeDriveRoleSalience`

The primary consumer. Flat string switches become tag queries:

```java
// Before:
case "gloating", "dominance" ->
    "prey".equals(role) || "rival".equals(role) ? salience + 1.0 : 0.0;

// After:
case "gloating", "dominance" ->
    RoleHierarchy.instance().hasTag(role, "power-target") ? salience + 1.0 : 0.0;
```

Full drive→tag mapping:

| Drive | Current string checks | New tag query | Roles added by tag migration |
|-------|----------------------|---------------|------------------------------|
| gloating, dominance | prey, rival | `power-target` | tool (intentional: exploitative power dynamic) |
| scheming | obstacle, threat, rival, prey | `adversarial` | suspected-rival (intentional: adversarial) |
| gallantry | beloved, romantic-interest, ward | `care-target` | (none) |
| protection | ward, beloved, family | `protectable` | protectee (intentional: explicitly protectable) |
| loyalty | ally, family, guardian | `in-group` | beloved, romantic-interest, mentor (intentional: in-group members) |
| recognition, proving-worth | rival, obstacle, suspected-rival | `competitive` | (none) |

All expansions are intentional improvements. The tag abstraction brings roles that were aspirational but unreachable into the drive system naturally.

#### 3b. `EmotionRegulationTickParticipant.assembleShameContext`

Passes `schema.role()` into `ShameContext`. The role string is rendered into the LLM prompt for emotion regulation. No code change needed — the richer vocabulary gives the LLM better context. Intermediate role labels (affiliate, authority-figure, etc.) are human-readable and meaningful to an LLM.

#### 3c. `DriveDescriptionGenerationPhase`

Reads `rel.role` from overlay properties and passes it to LLM prompts. No code change needed. Note: intermediate roles (affiliate, authority-figure, etc.) will appear as new `rel.role` values in overlays, triggering new description generation runs. These labels are semantically meaningful and produce coherent LLM-generated descriptions.

#### 3d. No-change consumers

- `RelationalBiasing` — uses trust, not role
- `RelationshipStagePhase` — uses trust/familiarity, not role (the hierarchy enables a future refinement: different stage progressions for intimate vs professional vs hierarchical relationships, keyed off the `intimate`/`authoritative` tags)
- `SocialContextInputComputer` — uses trust/trajectory, not role
- `LlmAppraisalStrategy.appendRelationship` — deliberately does not render role word (measured: added noise)

#### 3e. Hierarchy Access

`RoleHierarchy` is constructed from a YAML `InputStream` (testable) with a convenience `instance()` method that loads the default classpath resource. The hierarchy is immutable and species-level (not per-tenant, not per-agent). No CDI producer needed; the static accessor is sufficient since all consumers already have access to cognitive-index.

### 4. Testing Strategy

#### 4a. `RoleHierarchyTest` (cognitive-index)

- Tree integrity: every role has a valid parent chain to `person`, no orphans, no cycles
- Tag consistency: every tag in the tree has at least one role
- `isA()`: mentor isA authority-figure isA person; mentor is not isA affiliate
- `withTag()`: `withTag("protectable")` returns {family, beloved, ward, protectee} (not guardian — guardian protects the agent)
- `tagOverlap()`: beloved↔family high overlap; beloved↔threat zero
- Unknown role: `resolve("typo")` returns null
- Custom hierarchy: construct from test YAML with minimal/broken hierarchies

#### 4b. `RoleClassifierTest` (cognitive-index)

- Stickiness: signals within current role's conditions → role unchanged against lateral moves
- **Upgrade:** ally with rising intimacy → beloved (not blocked by stickiness)
- Reclassification: trust drops below ally threshold → degrades to stranger
- Hysteresis: marginal change doesn't trigger switch
- Multi-signal: high trust + high intimacy → beloved (not just ally)
- Classification fallback: authority signals without specific leaf match → authority-figure
- Tag proximity: beloved losing intimacy → ally (high tag overlap) not stranger (low overlap)
- **Recovery constraint:** obstacle with rising trust → stranger first, then ally (never obstacle→ally directly)
- Personality modifier: high manipulativeness + high trust → tool instead of ally

#### 4c. Integration Tests (cognition)

- `RelationalSchemaEvolutionPhase` uses classifier — existing evolution tests pass with richer outcomes
- `computeDriveRoleSalience` with tag queries — existing drive-targeting behavior preserved for all current role strings, plus intentional expansions per §3a table
- Regression: `LlmAppraisalStrategy` still does not render role word

#### 4d. Migration Safety

All 15 existing role strings appear in the new tree with the same names. `fromProperties()` with any existing `rel.role` value resolves to the same role. A test asserts this explicitly — no data migration needed.

### 5. Scope Boundaries

**In scope:**
- `RoleHierarchy`, `RoleDefinition`, `SignalCondition` in cognitive-index
- `role-hierarchy.yaml` with full tree, tags, and signal conditions
- `RoleClassifier` with upgrade-aware inertial classification algorithm
- `PersonalityRoleModifier` with concrete thresholds matching existing resolveRole behavior
- Consumer migration in `computeDriveRoleSalience`
- Integration in `RelationalSchemaEvolutionPhase` and `RelationalSchemaWriter`
- Tests per section 4

**Out of scope (future work):**
- Role-aware relationship stage progressions (different stage paths for intimate/authoritative/etc.)
- Moving personality modifiers into YAML
- Java enum for role identity (D5 — strings with registry validation for now)
- Dynamic per-tenant role taxonomies
- Role-aware MindMapQuery/CbrQuery predicates

## References

- `cognitive-index/src/main/java/.../RelationalSchema.java` — current role record
- `cognition/src/main/java/.../RelationalSchemaEvolutionPhase.java:239-290` — current resolveRole
- `cognition/src/main/java/.../CognitionObservationBuilder.java:520-537` — drive→role matching
- `cognition/src/main/java/.../RelationalSchemaWriter.java` — role write path
- `cognition/src/main/java/.../RelationalSchemaResolver.java` — role read path
- `cognition/src/main/java/.../LlmAppraisalStrategy.java:377-381` — deliberate role word omission
- `cognition/src/main/java/.../EmotionRegulationTickParticipant.java:831` — ShameContext role rendering
- `caps-engine/src/main/resources/caps-topology.yaml` — YAML registry pattern precedent
- Bowlby, J. (1969). Attachment and Loss — internal working models of relationships
- Slovic, P. (1993). Perceived risk, trust, and democracy — trust asymmetry (losses > gains)
