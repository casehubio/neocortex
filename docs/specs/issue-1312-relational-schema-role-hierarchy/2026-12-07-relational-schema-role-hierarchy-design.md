# RelationalSchema Role Hierarchy — Design Spec

**Issue:** casehubio/neocortex#1312
**Date:** 2026-12-07
**Status:** Draft

## Problem

The relational schema system uses flat role labels (`String`) with no structure. Two disconnected role sets exist:

- **Evolution-managed** (produced by `resolveRole`): stranger, ally, mentor, tool, prey, obstacle, threat, protectee — assigned via a trust-only state machine.
- **Aspirational** (consumed by `computeDriveRoleSalience` but never produced): rival, beloved, romantic-interest, ward, family, guardian, suspected-rival — matched with flat string equality against drive types.

Consumers enumerate roles in disjunctive switches. Adding a new role means updating every consumer. The state machine can only produce 8 of the 15 roles the system expects, and reads only trust — missing intimacy, utility, and power asymmetry signals that distinguish roles like "beloved" (high trust + high intimacy) from "ally" (high trust alone).

## Design

### 1. Role Hierarchy Model

A `RoleHierarchy` class in `cognitive-index`, loaded from a classpath YAML resource (`role-hierarchy.yaml`), defines the role taxonomy. Follows the `CapsTopologyLoader` pattern.

#### Data Types

```java
// cognitive-index: io.casehub.neocortex.cognitive.index
public record RoleDefinition(
    String name,
    String parent,
    Set<String> tags,
    Map<String, SignalCondition> conditions
) {}

public record SignalCondition(Double min, Double max) {}
```

#### API

```java
public final class RoleHierarchy {

    public static RoleHierarchy instance()              // lazy singleton from classpath YAML

    public @Nullable RoleDefinition resolve(String role) // null + log for unknown roles
    public boolean isA(String role, String ancestor)     // walks tree
    public Set<String> withTag(String tag)               // all roles carrying tag
    public double tagOverlap(String roleA, String roleB) // Jaccard similarity of tag sets
    public @Nullable String parent(String role)          // immediate parent
    public Set<String> children(String parent)           // direct children
}
```

#### YAML Format

```yaml
roles:
  stranger:
    parent: person

  ally:
    parent: affiliate
    tags: [in-group]
    conditions:
      trust: { min: 0.3 }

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

  # ... full tree below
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
| guardian | authority-figure | in-group, authoritative, protectable |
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

Intermediates (affiliate, authority-figure, dependent, adversary, instrument) are valid classification targets — when signals match a category but not a specific leaf, the agent classifies at the intermediate level.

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

1. **Stickiness check:** If currentRole's conditions still hold (within hysteresis margin), return currentRole.

2. **Collect candidates:** All roles whose conditions are satisfied by the current signals. Roles with no conditions (stranger) always match. Intermediates match when their leaf children don't.

3. **Score candidates:**
   - `specificity`: number of conditions on the role, normalized by the max across all roles (more specific roles score higher — beloved with 2 conditions scores higher than ally with 1)
   - `tagProximity`: Jaccard overlap between candidate's tags and currentRole's tags (prefer psychologically similar transitions)
   - `score = specificity + 0.5 × tagProximity`

4. **Select:** Highest-scoring candidate. Tie-break: prefer deeper tree level (more specific). Require margin: score must exceed currentRole's re-evaluated score by `hysteresisMargin` (default 0.1) to trigger a switch.

5. **Fallback:** If no candidate beats current role with margin, return currentRole.

#### Hysteresis

Each role definition carries an optional `hysteresis` field (default 0.1). This is the margin a competing role must exceed before triggering reclassification. Higher values make the role stickier.

#### Personality Modifiers

A `PersonalityRoleModifier` class (Java, not YAML) adjusts effective signal thresholds before classification:

- High manipulativeness → lowers trust floor for instrument roles (tool, prey)
- High callousness → raises intimacy floor for affiliate roles (harder to become beloved/family)

These follow the existing pattern in `resolveRole` but expressed as threshold adjustments rather than hard-coded transitions. The modifier runs before the classifier, adjusting the conditions that candidates are evaluated against.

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
    hierarchy.hasTag(role, "power-target") ? salience + 1.0 : 0.0;
```

Full drive→tag mapping:

| Drive | Current string checks | New tag query |
|-------|----------------------|---------------|
| gloating, dominance | prey, rival | `power-target` |
| scheming | obstacle, threat, rival, prey | `adversarial` |
| gallantry | beloved, romantic-interest, ward | `care-target` |
| protection | ward, beloved, family | `protectable` |
| loyalty | ally, family, guardian | `in-group` |
| recognition, proving-worth | rival, obstacle, suspected-rival | `competitive` |

Adding a new role with the right tags automatically makes it visible to the correct drives.

#### 3b. `EmotionRegulationTickParticipant.assembleShameContext`

Passes `schema.role()` into `ShameContext`. The role string is rendered into the LLM prompt for emotion regulation. No change needed — the role string is still a string, and the richer vocabulary gives the LLM better context than the current impoverished set.

#### 3c. `DriveDescriptionGenerationPhase`

Reads `rel.role` from overlay properties and passes it to LLM prompts. No change needed.

#### 3d. No-change consumers

- `RelationalBiasing` — uses trust, not role
- `RelationshipStagePhase` — uses trust/familiarity, not role (the hierarchy enables a future refinement: different stage progressions for intimate vs professional vs hierarchical relationships, keyed off the `intimate`/`authoritative` tags)
- `SocialContextInputComputer` — uses trust/trajectory, not role
- `LlmAppraisalStrategy.appendRelationship` — deliberately does not render role word (measured: added noise)

#### 3e. Hierarchy Access

`RoleHierarchy.instance()` — static factory, lazy-loaded singleton. The hierarchy is immutable and species-level (not per-tenant, not per-agent). No CDI producer needed; the static accessor is sufficient since all consumers already have access to cognitive-index.

Convenience: `RoleHierarchy.hasTag(String role, String tag)` as a static shorthand for `instance().resolve(role).tags().contains(tag)` with null-safety.

### 4. Testing Strategy

#### 4a. `RoleHierarchyTest` (cognitive-index)

- Tree integrity: every role has a valid parent chain to `person`, no orphans, no cycles
- Tag consistency: every tag in the tree has at least one role
- `isA()`: mentor isA authority-figure isA person; mentor is not isA affiliate
- `withTag()`: `withTag("protectable")` returns {family, beloved, guardian, ward, protectee}
- `tagOverlap()`: beloved↔family high overlap; beloved↔threat zero
- Unknown role: `resolve("typo")` returns null

#### 4b. `RoleClassifierTest` (cognitive-index)

- Stickiness: signals within current role's conditions → role unchanged
- Reclassification: trust drops below ally threshold → degrades to stranger
- Hysteresis: marginal change doesn't trigger switch
- Multi-signal: high trust + high intimacy → beloved (not just ally)
- Classification fallback: authority signals without specific leaf match → authority-figure
- Tag proximity: beloved losing intimacy → ally (high tag overlap) not stranger (low overlap)
- Personality modifier: high manipulativeness + high trust → tool instead of ally

#### 4c. Integration Tests (cognition)

- `RelationalSchemaEvolutionPhase` uses classifier — existing evolution tests pass with richer outcomes
- `computeDriveRoleSalience` with tag queries — existing drive-targeting behavior preserved for all current role strings
- Regression: `LlmAppraisalStrategy` still does not render role word

#### 4d. Migration Safety

All 15 existing role strings appear in the new tree with the same names. `fromProperties()` with any existing `rel.role` value resolves to the same role. A test asserts this explicitly — no data migration needed.

### 5. Scope Boundaries

**In scope:**
- `RoleHierarchy` and `RoleDefinition` in cognitive-index
- `role-hierarchy.yaml` with full tree, tags, and signal conditions
- `RoleClassifier` with inertial classification algorithm
- `PersonalityRoleModifier` for threshold adjustments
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
