# Cold-Start Seeding Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use
> subagent-driven-development (recommended) or executing-plans to
> implement this plan task-by-task. Each task follows TDD
> (test-driven-development) and uses ide-tooling for structural
> editing. Steps use checkbox (`- [ ]`) syntax for tracking.

**Focal issue:** #1254 — Cold-start seeding: generate initial goals/beliefs from disposition axes when stores are empty
**Issue group:** #1254, #543 (partial — runtime YAML only)

**Goal:** Wire `CognitiveGraphGenerator` to run automatically on first tick for agents with empty stores, and add affinity profile YAML for domain-specific goal seeding.

**Architecture:** `ColdStartSeeder` SPI in cognition-api, implemented by `CognitiveGraphColdStartSeeder` in memory-seeding. `CognitionCore` calls it on first tick per agent via `Set<AgentKey>` dedup. Affinity profiles parsed from cognitive profile YAML into `BehavioralDefaults`, seeded as supplementary GOAL nodes alongside drive seeds.

**Tech Stack:** Java 21, Quarkus CDI, Jackson YAML

## Global Constraints

- Java 21 source (Java 26 JVM)
- All new types in existing modules — no new Maven modules
- `ColdStartSeeder` SPI in `cognition-api` (tier 1 — no store deps)
- `AffinityProfile` types in `cognitive-index` inside `BehavioralDefaults`
- Implementation in `memory-seeding` — optional on classpath
- Use `EffectiveCognitiveDefaults.forAgentOrDefaults(tenantId, agentId)` (two-arg), not `CognitiveDefaultsRegistry` (one-arg, no derivation)
- Disposition via `defaults.descriptor().disposition()` — null-safe path required
- `CognitionConfig` is `EnumSet<Subsystem>` — cold-start gate is a builder boolean, not a Subsystem

---

## Batch 1: Types and SPI

### Task 1: AffinityProfile types in cognitive-index

**Files:**
- Create: `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/AffinityProfile.java`
- Create: `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/SeededAffinity.java`
- Create: `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/RewardProfile.java`
- Create: `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/FeedbackSpeed.java`
- Create: `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/NoveltyDemand.java`
- Create: `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/MasterySatisfaction.java`
- Modify: `cognitive-index/src/main/java/io/casehub/neocortex/cognitive/index/BehavioralDefaults.java`
- Test: `cognitive-index/src/test/java/io/casehub/neocortex/cognitive/index/AffinityProfileTest.java`

**Interfaces:**
- Consumes: `BehavioralDefaults` record (existing, 5 fields)
- Produces: `AffinityProfile`, `SeededAffinity`, `RewardProfile` records; `BehavioralDefaults` gains 6th field `affinityProfile`

- [ ] **Step 1: Write failing tests for AffinityProfile types**

```java
package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AffinityProfileTest {

    @Test
    void seededAffinityValidatesStrengthBounds() {
        assertThrows(IllegalArgumentException.class,
                () -> new SeededAffinity("domain", null, 1.5, null));
        assertThrows(IllegalArgumentException.class,
                () -> new SeededAffinity("domain", null, -0.1, null));
    }

    @Test
    void seededAffinityRequiresDomain() {
        assertThrows(NullPointerException.class,
                () -> new SeededAffinity(null, null, 0.5, null));
    }

    @Test
    void seededAffinityAcceptsValidValues() {
        var affinity = new SeededAffinity("mastery-and-competence",
                "intellectual-competence", 0.8, null);
        assertEquals("mastery-and-competence", affinity.domain());
        assertEquals("intellectual-competence", affinity.subdomain());
        assertEquals(0.8, affinity.strength());
        assertNull(affinity.content());
    }

    @Test
    void affinityProfileDefensiveCopiesSeeded() {
        var list = new java.util.ArrayList<SeededAffinity>();
        list.add(new SeededAffinity("test", null, 0.5, null));
        var profile = new AffinityProfile(list, null);
        assertEquals(1, profile.seeded().size());
        list.clear();
        assertEquals(1, profile.seeded().size());
    }

    @Test
    void affinityProfileEmptyConstant() {
        assertEquals(0, AffinityProfile.EMPTY.seeded().size());
        assertNull(AffinityProfile.EMPTY.rewardProfile());
    }

    @Test
    void rewardProfileUsesEnums() {
        var rp = new RewardProfile(FeedbackSpeed.FAST,
                NoveltyDemand.HIGH, MasterySatisfaction.HIGH);
        assertEquals(FeedbackSpeed.FAST, rp.feedbackSpeed());
    }

    @Test
    void behavioralDefaultsCarriesAffinityProfile() {
        var affinity = new AffinityProfile(
                java.util.List.of(new SeededAffinity("test", null, 0.5, null)),
                null);
        var bd = new BehavioralDefaults(null, null, null, null, null, affinity);
        assertEquals(affinity, bd.affinityProfile());
    }

    @Test
    void behavioralDefaultsMergePreservesExplicitAffinity() {
        var explicit = new BehavioralDefaults(null, null, null, null, null,
                new AffinityProfile(java.util.List.of(
                        new SeededAffinity("art", null, 0.9, null)), null));
        var derived = new BehavioralDefaults(null, null, null, null, null,
                new AffinityProfile(java.util.List.of(
                        new SeededAffinity("science", null, 0.5, null)), null));
        var merged = explicit.mergeWith(derived);
        assertEquals("art", merged.affinityProfile().seeded().get(0).domain());
    }

    @Test
    void behavioralDefaultsEmptyHasNullAffinity() {
        assertNull(BehavioralDefaults.empty().affinityProfile());
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognitive-index -Dtest=AffinityProfileTest -DfailIfNoTests=false`
Expected: compilation failures — types don't exist yet

- [ ] **Step 3: Create the enum types**

`FeedbackSpeed.java`:
```java
package io.casehub.neocortex.cognitive.index;

public enum FeedbackSpeed { FAST, MODERATE, SLOW }
```

`NoveltyDemand.java`:
```java
package io.casehub.neocortex.cognitive.index;

public enum NoveltyDemand { HIGH, MODERATE, LOW }
```

`MasterySatisfaction.java`:
```java
package io.casehub.neocortex.cognitive.index;

public enum MasterySatisfaction { HIGH, MODERATE, LOW }
```

- [ ] **Step 4: Create SeededAffinity record**

```java
package io.casehub.neocortex.cognitive.index;

import org.jspecify.annotations.Nullable;
import java.util.Objects;

public record SeededAffinity(
        String domain,
        @Nullable String subdomain,
        double strength,
        @Nullable String content
) {
    public SeededAffinity {
        Objects.requireNonNull(domain, "domain");
        if (strength < 0 || strength > 1)
            throw new IllegalArgumentException("strength must be in [0, 1]");
    }
}
```

- [ ] **Step 5: Create RewardProfile record**

```java
package io.casehub.neocortex.cognitive.index;

public record RewardProfile(
        FeedbackSpeed feedbackSpeed,
        NoveltyDemand noveltyDemand,
        MasterySatisfaction masterySatisfaction
) {}
```

- [ ] **Step 6: Create AffinityProfile record**

```java
package io.casehub.neocortex.cognitive.index;

import org.jspecify.annotations.Nullable;
import java.util.List;

public record AffinityProfile(
        List<SeededAffinity> seeded,
        @Nullable RewardProfile rewardProfile
) {
    public AffinityProfile {
        seeded = seeded != null ? List.copyOf(seeded) : List.of();
    }

    public static final AffinityProfile EMPTY =
            new AffinityProfile(List.of(), null);
}
```

- [ ] **Step 7: Add affinityProfile field to BehavioralDefaults**

Modify `BehavioralDefaults.java` — add 6th field `@Nullable AffinityProfile affinityProfile`, update `empty()` and `mergeWith()`:

```java
public record BehavioralDefaults(
        CuriosityConfig curiosity,
        TemporalFocusConfig temporalFocus,
        SocialCognitionDefaults socialCognition,
        CbrStrategyDefaults cbrStrategy,
        HabitDefaults habitDefaults,
        @Nullable AffinityProfile affinityProfile
) {
    public static BehavioralDefaults empty() {
        return new BehavioralDefaults(null, null, null, null, null, null);
    }

    public BehavioralDefaults mergeWith(BehavioralDefaults derived) {
        if (derived == null) {return this;}
        return new BehavioralDefaults(
                curiosity != null ? curiosity : derived.curiosity(),
                temporalFocus != null ? temporalFocus : derived.temporalFocus(),
                socialCognition != null ? socialCognition : derived.socialCognition(),
                cbrStrategy != null ? cbrStrategy : derived.cbrStrategy(),
                habitDefaults != null ? habitDefaults : derived.habitDefaults(),
                affinityProfile != null ? affinityProfile : derived.affinityProfile());
    }
}
```

- [ ] **Step 8: Fix all compilation errors from BehavioralDefaults 6-arg constructor**

Search for all callers of `new BehavioralDefaults(` with 5 args and add the 6th `null` argument. Use `ide_find_references` on the `BehavioralDefaults` constructor to find all call sites.

- [ ] **Step 9: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognitive-index -Dtest=AffinityProfileTest`
Expected: all 8 tests PASS

- [ ] **Step 10: Commit**

```bash
git add cognitive-index/src/
git commit -m "feat(cognitive-index): add AffinityProfile types in BehavioralDefaults

SeededAffinity, RewardProfile with enums, AffinityProfile record.
BehavioralDefaults gains 6th field with mergeWith support.

Refs #1254, Refs #543

Co-Authored-By: Claude Opus 4.6 (1M context) <noreply@anthropic.com>"
```

### Task 2: YAML parsing for affinity profiles

**Files:**
- Create: `cognitive-index/src/test/resources/cognitive-profiles/affinity-test.yaml`
- Test: `cognitive-index/src/test/java/io/casehub/neocortex/cognitive/index/AffinityProfileYamlTest.java`

**Interfaces:**
- Consumes: `AffinityProfile`, `SeededAffinity`, `RewardProfile` from Task 1; `CognitiveDefaultsRegistry.createMapper()` (existing)
- Produces: YAML parsing works for `affinities` section in cognitive profile YAML

- [ ] **Step 1: Write failing tests for YAML parsing**

```java
package io.casehub.neocortex.cognitive.index;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AffinityProfileYamlTest {

    @Test
    void parsesAffinityProfileFromYaml() throws Exception {
        var registry = CognitiveDefaultsRegistry.loadFromClasspath(
                "cognitive-profiles/", getClass().getClassLoader());
        var defaults = registry.forAgent("affinity-test").orElseThrow();
        var ap = defaults.behavioralDefaults().affinityProfile();
        assertNotNull(ap);
        assertEquals(2, ap.seeded().size());
        assertEquals("mastery-and-competence", ap.seeded().get(0).domain());
        assertEquals("intellectual-competence", ap.seeded().get(0).subdomain());
        assertEquals(0.8, ap.seeded().get(0).strength());
        assertEquals("creative-expression", ap.seeded().get(1).domain());
        assertEquals(0.6, ap.seeded().get(1).strength());
        assertEquals("Express ideas through unconventional formats",
                ap.seeded().get(1).content());
        assertNotNull(ap.rewardProfile());
        assertEquals(FeedbackSpeed.FAST, ap.rewardProfile().feedbackSpeed());
        assertEquals(NoveltyDemand.HIGH, ap.rewardProfile().noveltyDemand());
        assertEquals(MasterySatisfaction.HIGH,
                ap.rewardProfile().masterySatisfaction());
    }

    @Test
    void existingProfilesWithoutAffinitiesParseWithNull() throws Exception {
        var registry = CognitiveDefaultsRegistry.loadFromClasspath(
                "cognitive-profiles/", getClass().getClassLoader());
        var defaults = registry.forAgent("alice").orElseThrow();
        assertNull(defaults.behavioralDefaults().affinityProfile());
    }
}
```

- [ ] **Step 2: Create the test YAML fixture**

`cognitive-index/src/test/resources/cognitive-profiles/affinity-test.yaml`:
```yaml
agentId: affinity-test

descriptor:
  agentId: affinity-test
  disposition:
    socialOrient: collaborative
    ruleFollowing: principled
    riskAppetite: bold
    autonomy: autonomous
    conflictMode: competing

affinities:
  seeded:
    - domain: mastery-and-competence
      subdomain: intellectual-competence
      strength: 0.8
    - domain: creative-expression
      strength: 0.6
      content: "Express ideas through unconventional formats"
  reward-profile:
    feedback-speed: FAST
    novelty-demand: HIGH
    mastery-satisfaction: HIGH
```

- [ ] **Step 3: Run tests to verify they fail**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognitive-index -Dtest=AffinityProfileYamlTest -DfailIfNoTests=false`
Expected: FAIL — the `affinities` YAML section is not mapped to `BehavioralDefaults.affinityProfile` yet

- [ ] **Step 4: Inspect how YAML maps to CognitiveDefaults**

The registry uses Jackson to map YAML directly to `CognitiveDefaults`. The `affinities` key needs to map to `behavioralDefaults.affinityProfile`. Since `CognitiveDefaults` is a flat YAML structure at the top level, the `affinities` key needs a Jackson `@JsonProperty` or a custom deserializer path. Check the existing YAML structure to understand the mapping.

If the existing YAML maps `behavioralDefaults:` as a nested object, add `affinityProfile` inside it. If it's flat at the top level (like existing `curiosity:`, `temporalFocus:` keys), then `CognitiveDefaults` has a custom deserializer or `@JsonUnwrapped` that flattens nested objects. Follow the established pattern — `affinities` at the top level should map through to `behavioralDefaults.affinityProfile`.

Check via `ide_search_text` for `JsonProperty` or `JsonUnwrapped` on `CognitiveDefaults` and `BehavioralDefaults`. If neither exists, the flat YAML keys work because Jackson maps them through `@ConstructorProperties` on the record — the YAML top-level key `affinities` would need to map to a top-level parameter. In that case, add an `affinities` leaf accessor/`withAffinityProfile` to `CognitiveDefaults` that delegates to `behavioralDefaults`, similar to `curiosity()`.

- [ ] **Step 5: Wire the YAML mapping**

Add leaf accessor and withX method to `CognitiveDefaults`:

```java
public AffinityProfile affinityProfile() {
    return behavioralDefaults != null ? behavioralDefaults.affinityProfile() : null;
}
```

The YAML deserialization path needs the `affinities` key to route to the `BehavioralDefaults.affinityProfile` field. Follow whichever pattern the existing `curiosity` or `temporalFocus` keys use.

- [ ] **Step 6: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognitive-index -Dtest=AffinityProfileYamlTest`
Expected: both tests PASS

- [ ] **Step 7: Commit**

```bash
git add cognitive-index/src/
git commit -m "feat(cognitive-index): parse affinities from cognitive profile YAML

Backward compatible — existing profiles without affinities parse with null.

Refs #1254, Refs #543

Co-Authored-By: Claude Opus 4.6 (1M context) <noreply@anthropic.com>"
```

### Task 3: ColdStartSeeder SPI in cognition-api

**Files:**
- Create: `cognition-api/src/main/java/io/casehub/neocortex/cognition/core/ColdStartSeeder.java`

**Interfaces:**
- Consumes: nothing (SPI definition)
- Produces: `ColdStartSeeder` @FunctionalInterface with `GenerationResult seed(String agentId, String tenantId)`

- [ ] **Step 1: Create ColdStartSeeder SPI**

```java
package io.casehub.neocortex.cognition.core;

@FunctionalInterface
public interface ColdStartSeeder {
    io.casehub.neocortex.memory.seeding.synthetic.GenerationResult seed(
            String agentId, String tenantId);
}
```

Wait — `GenerationResult` is in `memory-seeding`, which `cognition-api` must not depend on. The SPI needs its own result type or must reference a type in a tier-1 module. Since the spec says return `GenerationResult` directly, but the dependency is wrong, we need a simple `SeedResult` type in `cognition-api` after all.

```java
package io.casehub.neocortex.cognition.core;

public record SeedResult(
        int memoriesCreated,
        int nodesCreated,
        boolean alreadySeeded
) {
    public static final SeedResult ALREADY_SEEDED = new SeedResult(0, 0, true);
    public static final SeedResult NOTHING_TO_SEED = new SeedResult(0, 0, false);
}
```

```java
package io.casehub.neocortex.cognition.core;

@FunctionalInterface
public interface ColdStartSeeder {
    SeedResult seed(String agentId, String tenantId);
}
```

- [ ] **Step 2: Run build to verify compilation**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn compile -pl cognition-api`
Expected: BUILD SUCCESS

- [ ] **Step 3: Commit**

```bash
git add cognition-api/src/
git commit -m "feat(cognition-api): add ColdStartSeeder SPI and SeedResult

FunctionalInterface for per-agent cold-start seeding.
SeedResult carries counts and alreadySeeded flag.

Refs #1254

Co-Authored-By: Claude Opus 4.6 (1M context) <noreply@anthropic.com>"
```

---

## Batch 2: Implementation and Wiring

### Task 4: Extend GenerationResult and add affinity goal seeding

**Files:**
- Modify: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/synthetic/GenerationResult.java`
- Modify: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/synthetic/SyntheticGraphWriter.java`
- Modify: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/synthetic/CognitiveGraphGenerator.java`
- Test: `memory-seeding/src/test/java/io/casehub/neocortex/memory/seeding/synthetic/AffinityGoalSeedingTest.java`

**Interfaces:**
- Consumes: `AffinityProfile`, `SeededAffinity` from Task 1; existing `SyntheticGraphWriter`, `GenerationResult`
- Produces: `GenerationResult` with `affinityGoalsCreated` field; `SyntheticGraphWriter.writeAffinityGoals()` method

- [ ] **Step 1: Write failing tests for affinity goal seeding**

```java
package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.cognitive.index.AffinityProfile;
import io.casehub.neocortex.cognitive.index.SeededAffinity;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AffinityGoalSeedingTest {

    @Test
    void writesGoalNodesForAffinitiesAboveThreshold() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("mastery-and-competence",
                        "intellectual-competence", 0.8, null),
                new SeededAffinity("creative-expression",
                        null, 0.6, "Express ideas unconventionally")),
                null);
        int count = SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        assertEquals(2, count);
        var goals = store.listSubgraphs("tenant1").stream()
                .filter(sg -> sg.type().equals(SubgraphTypes.GOAL))
                .flatMap(sg -> store.getNodes(sg.id(), "tenant1").stream())
                .toList();
        assertEquals(2, goals.size());
    }

    @Test
    void skipsAffinitiesBelowThreshold() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("weak-domain", null, 0.2, null)),
                null);
        int count = SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        assertEquals(0, count);
    }

    @Test
    void usesContentWhenProvided() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("art", null, 0.7,
                        "Create visual art that challenges perception")),
                null);
        SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        var goals = store.listSubgraphs("tenant1").stream()
                .filter(sg -> sg.type().equals(SubgraphTypes.GOAL))
                .flatMap(sg -> store.getNodes(sg.id(), "tenant1").stream())
                .toList();
        assertEquals("Create visual art that challenges perception",
                goals.get(0).name());
    }

    @Test
    void derivesTextFromDomainWhenNoContent() {
        var store = new InMemoryMindMapStore();
        var affinities = new AffinityProfile(List.of(
                new SeededAffinity("mastery-and-competence",
                        "intellectual-competence", 0.8, null)),
                null);
        SyntheticGraphWriter.writeAffinityGoals(
                "agent1", "tenant1", affinities, store);
        var goals = store.listSubgraphs("tenant1").stream()
                .filter(sg -> sg.type().equals(SubgraphTypes.GOAL))
                .flatMap(sg -> store.getNodes(sg.id(), "tenant1").stream())
                .toList();
        assertTrue(goals.get(0).name().contains("intellectual-competence"));
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl memory-seeding -Dtest=AffinityGoalSeedingTest -DfailIfNoTests=false`
Expected: FAIL — `writeAffinityGoals` doesn't exist

- [ ] **Step 3: Add affinityGoalsCreated field to GenerationResult**

Modify `GenerationResult.java` — add `int affinityGoalsCreated` as 6th count field (between `driveSeedsCreated` and `situationsSettled`). Update all callers of the constructor (use `ide_find_references` on the record).

- [ ] **Step 4: Implement writeAffinityGoals in SyntheticGraphWriter**

Add static method `writeAffinityGoals(String agentId, String tenantId, AffinityProfile affinities, MindMapStore store)` returning `int` — the count of goals created. For each `SeededAffinity` with `strength >= 0.3`:

- Text: `content` if non-null, else `"Develop expertise in " + subdomain` if subdomain non-null, else `"Explore and grow in " + domain`
- Create GOAL node with provenance `cognitive-seeding`, properties: `source-affinity`, `affinity-subdomain` (if present), `priority`, `horizon=ongoing`, `agent-id`
- Confidence: `ConfidenceOrigin.STATED` with value = strength

- [ ] **Step 5: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl memory-seeding -Dtest=AffinityGoalSeedingTest`
Expected: all 4 tests PASS

- [ ] **Step 6: Run full memory-seeding tests for regressions**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl memory-seeding`
Expected: all tests PASS (GenerationResult constructor callers updated)

- [ ] **Step 7: Commit**

```bash
git add memory-seeding/src/
git commit -m "feat(memory-seeding): affinity goal seeding in SyntheticGraphWriter

writeAffinityGoals creates GOAL nodes for seeded affinities >= 0.3.
GenerationResult gains affinityGoalsCreated field.

Refs #1254, Refs #543

Co-Authored-By: Claude Opus 4.6 (1M context) <noreply@anthropic.com>"
```

### Task 5: CognitiveGraphColdStartSeeder implementation

**Files:**
- Create: `memory-seeding/src/main/java/io/casehub/neocortex/memory/seeding/synthetic/CognitiveGraphColdStartSeeder.java`
- Test: `memory-seeding/src/test/java/io/casehub/neocortex/memory/seeding/synthetic/CognitiveGraphColdStartSeederTest.java`

**Interfaces:**
- Consumes: `ColdStartSeeder` SPI from Task 3; `EffectiveCognitiveDefaults` (existing); `CognitiveGraphGenerator`, `SyntheticGraphWriter.writeAffinityGoals()` from Task 4; `MindMapStore`, `CaseMemoryStore`, `CapsEngine` SPIs
- Produces: `CognitiveGraphColdStartSeeder` @ApplicationScoped CDI bean implementing `ColdStartSeeder`

- [ ] **Step 1: Write failing tests**

```java
package io.casehub.neocortex.memory.seeding.synthetic;

import io.casehub.neocortex.caps.testing.InMemoryCapsEngine;
import io.casehub.neocortex.cognitive.index.*;
import io.casehub.neocortex.cognition.core.ColdStartSeeder;
import io.casehub.neocortex.cognition.core.SeedResult;
import io.casehub.neocortex.memory.inmem.InMemoryMemoryStore;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CognitiveGraphColdStartSeederTest {

    @Test
    void seedsEmptyStores() {
        var defaults = createDefaults("agent1");
        var seeder = createSeeder(defaults);
        var result = seeder.seed("agent1", "tenant1");
        assertFalse(result.alreadySeeded());
        assertTrue(result.memoriesCreated() > 0);
    }

    @Test
    void skipsWhenAlreadySeeded() {
        var defaults = createDefaults("agent1");
        var seeder = createSeeder(defaults);
        seeder.seed("agent1", "tenant1");
        var result = seeder.seed("agent1", "tenant1");
        assertTrue(result.alreadySeeded());
        assertEquals(0, result.memoriesCreated());
    }

    @Test
    void skipsWhenNoDisposition() {
        var defaults = CognitiveDefaults.empty("agent1");
        var seeder = createSeeder(
                EffectiveCognitiveDefaults.forTesting(defaults));
        var result = seeder.seed("agent1", "tenant1");
        assertFalse(result.alreadySeeded());
        assertEquals(0, result.memoriesCreated());
    }

    @Test
    void skipsWhenExistingContent() {
        var defaults = createDefaults("agent1");
        var memoryStore = new InMemoryMemoryStore();
        // Pre-populate with backstory content
        memoryStore.store(io.casehub.neocortex.memory.MemoryInput.of(
                "Some backstory memory",
                new io.casehub.neocortex.memory.MemoryDomain("experience"),
                io.casehub.neocortex.memory.Subject.of("agent", "agent1"),
                "tenant1"));
        var seeder = createSeeder(defaults, memoryStore);
        var result = seeder.seed("agent1", "tenant1");
        assertTrue(result.alreadySeeded());
    }

    private EffectiveCognitiveDefaults createDefaults(String agentId) {
        var descriptor = new DescriptorView(agentId,
                new DispositionAxes("collaborative", "principled",
                        "bold", "autonomous", "competing"),
                null, null);
        var defaults = CognitiveDefaults.empty(agentId)
                .withDescriptor(descriptor);
        return EffectiveCognitiveDefaults.forTesting(defaults);
    }

    private ColdStartSeeder createSeeder(EffectiveCognitiveDefaults defaults) {
        return createSeeder(defaults, new InMemoryMemoryStore());
    }

    private ColdStartSeeder createSeeder(EffectiveCognitiveDefaults defaults,
                                          InMemoryMemoryStore memoryStore) {
        var mindMapStore = new InMemoryMindMapStore();
        var capsEngine = new InMemoryCapsEngine();
        return new CognitiveGraphColdStartSeeder(
                defaults, mindMapStore, memoryStore, capsEngine, null);
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl memory-seeding -Dtest=CognitiveGraphColdStartSeederTest -DfailIfNoTests=false`
Expected: FAIL — class doesn't exist

- [ ] **Step 3: Implement CognitiveGraphColdStartSeeder**

Create `CognitiveGraphColdStartSeeder.java` — an `@ApplicationScoped` CDI bean implementing `ColdStartSeeder`. Inject `Instance<EffectiveCognitiveDefaults>`, `Instance<MindMapStore>`, `Instance<CaseMemoryStore>`, `Instance<CapsEngine>`, `Instance<SessionPipeline>`. Also provide a plain-Java constructor for testing (all deps passed directly).

The `seed()` method:
1. Check all deps resolvable, return `NOTHING_TO_SEED` if not
2. `hasExistingContent()` — query for any experience memories for this agent, return `ALREADY_SEEDED` if found
3. Resolve `CognitiveDefaults` via `effectiveDefaults.forAgentOrDefaults(tenantId, agentId)`
4. Get disposition via `defaults.descriptor().disposition()` — return `NOTHING_TO_SEED` if null
5. Run `CognitiveGraphGenerator.generate()`
6. Run `SyntheticGraphWriter.writeAffinityGoals()` if `affinityProfile()` is non-null
7. Return `SeedResult` with counts

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl memory-seeding -Dtest=CognitiveGraphColdStartSeederTest`
Expected: all 4 tests PASS

- [ ] **Step 5: Commit**

```bash
git add memory-seeding/src/
git commit -m "feat(memory-seeding): CognitiveGraphColdStartSeeder implementation

CDI bean implementing ColdStartSeeder SPI. Checks for existing content,
resolves defaults, runs generator + affinity goal seeding.

Refs #1254

Co-Authored-By: Claude Opus 4.6 (1M context) <noreply@anthropic.com>"
```

---

## Batch 3: CognitionCore Integration

### Task 6: Wire cold-start seeding into CognitionCore

**Files:**
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/core/CognitivePipelineBuilder.java`
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/core/CognitionCore.java`
- Modify: `cognition/src/main/java/io/casehub/neocortex/cognition/core/CognitionCoreFactory.java`
- Test: `cognition/src/test/java/io/casehub/neocortex/cognition/core/ColdStartIntegrationTest.java`

**Interfaces:**
- Consumes: `ColdStartSeeder` SPI from Task 3; `SeedResult` from Task 3; `CognitivePipelineBuilder.build()` pattern
- Produces: `CognitivePipelineBuilder.coldStartSeeder()` setter; `CognitionCore` calls seeder on first tick per agent; `CognitionCoreFactory` injects and wires `Instance<ColdStartSeeder>`

- [ ] **Step 1: Write failing integration test**

```java
package io.casehub.neocortex.cognition.core;

import org.junit.jupiter.api.Test;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ColdStartIntegrationTest {

    @Test
    void callsSeederOnFirstTickOnly() {
        var callCount = new AtomicInteger(0);
        ColdStartSeeder seeder = (agentId, tenantId) -> {
            callCount.incrementAndGet();
            return new SeedResult(5, 3, false);
        };
        var core = buildCore(seeder, true);
        core.tick("agent1", "tenant1", (aid, tid) -> java.util.Set.of());
        assertEquals(1, callCount.get());
        core.tick("agent1", "tenant1", (aid, tid) -> java.util.Set.of());
        assertEquals(1, callCount.get());
    }

    @Test
    void callsSeederPerAgent() {
        var agents = new java.util.HashSet<String>();
        ColdStartSeeder seeder = (agentId, tenantId) -> {
            agents.add(agentId);
            return new SeedResult(1, 1, false);
        };
        var core = buildCore(seeder, true);
        core.tick("agent1", "tenant1", (aid, tid) -> java.util.Set.of());
        core.tick("agent2", "tenant1", (aid, tid) -> java.util.Set.of());
        assertEquals(2, agents.size());
    }

    @Test
    void skipsWhenDisabled() {
        var callCount = new AtomicInteger(0);
        ColdStartSeeder seeder = (agentId, tenantId) -> {
            callCount.incrementAndGet();
            return new SeedResult(1, 1, false);
        };
        var core = buildCore(seeder, false);
        core.tick("agent1", "tenant1", (aid, tid) -> java.util.Set.of());
        assertEquals(0, callCount.get());
    }

    @Test
    void retriesOnFailure() {
        var callCount = new AtomicInteger(0);
        ColdStartSeeder seeder = (agentId, tenantId) -> {
            int n = callCount.incrementAndGet();
            if (n == 1) throw new RuntimeException("store failure");
            return new SeedResult(5, 3, false);
        };
        var core = buildCore(seeder, true);
        core.tick("agent1", "tenant1", (aid, tid) -> java.util.Set.of());
        assertEquals(1, callCount.get());
        core.tick("agent1", "tenant1", (aid, tid) -> java.util.Set.of());
        assertEquals(2, callCount.get());
    }

    private CognitionCore buildCore(ColdStartSeeder seeder, boolean enabled) {
        var mood = new io.casehub.neocortex.cognition.mood.MoodOrchestrator();
        var drives = new io.casehub.neocortex.cognition.drive.DriveOrchestrator(null);
        return CognitivePipelineBuilder.create(mood, drives)
                .config(CognitionConfig.none())
                .coldStartSeeder(seeder)
                .coldStartEnabled(enabled)
                .build();
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=ColdStartIntegrationTest -DfailIfNoTests=false`
Expected: FAIL — `coldStartSeeder()` method doesn't exist on builder

- [ ] **Step 3: Add cold-start fields to CognitivePipelineBuilder**

Add two fields and setters:

```java
private @Nullable ColdStartSeeder coldStartSeeder;
private boolean coldStartEnabled = true;

public CognitivePipelineBuilder coldStartSeeder(@Nullable ColdStartSeeder seeder) {
    this.coldStartSeeder = seeder;
    return this;
}

public CognitivePipelineBuilder coldStartEnabled(boolean enabled) {
    this.coldStartEnabled = enabled;
    return this;
}
```

In `build()`, after constructing the core, add:

```java
if (coldStartSeeder != null && coldStartEnabled) {
    core.configureColdStart(coldStartSeeder);
}
```

- [ ] **Step 4: Add cold-start detection to CognitionCore**

Add field + set of checked agents + configure method:

```java
private @Nullable ColdStartSeeder coldStartSeeder;
private final Set<AgentKey> coldStartChecked = ConcurrentHashMap.newKeySet();

void configureColdStart(ColdStartSeeder seeder) {
    this.coldStartSeeder = seeder;
}
```

In the `tick()` method (the 7-arg version at line 370), add after `tickCounter.incrementAndGet()` and `lintGate.noticeInputs()`, before the `try {` block opens (or just inside it, before the tenant registrar):

```java
if (coldStartSeeder != null
        && coldStartChecked.add(new AgentKey(agentId, tenantId))) {
    try {
        var seedResult = coldStartSeeder.seed(agentId, tenantId);
        if (!seedResult.alreadySeeded() && seedResult.memoriesCreated() > 0) {
            System.getLogger(CognitionCore.class.getName()).log(
                    System.Logger.Level.INFO,
                    "Cold-start seeded agent {0}: {1} memories, {2} nodes",
                    agentId, seedResult.memoriesCreated(), seedResult.nodesCreated());
        }
    } catch (RuntimeException e) {
        coldStartChecked.remove(new AgentKey(agentId, tenantId));
        System.getLogger(CognitionCore.class.getName()).log(
                System.Logger.Level.WARNING,
                "Cold-start seeding failed for agent {0}: {1}",
                agentId, e.getMessage());
    }
}
```

- [ ] **Step 5: Wire in CognitionCoreFactory**

Add injection and wiring:

```java
@Inject Instance<ColdStartSeeder> coldStartSeeder;
```

In `create()`, before `builder.build()`:

```java
if (coldStartSeeder != null && coldStartSeeder.isResolvable()) {
    builder.coldStartSeeder(coldStartSeeder.get());
}
```

For the config property, add a field:

```java
@jakarta.inject.Inject
@org.eclipse.microprofile.config.inject.ConfigProperty(
        name = "casehub.cognition.cold-start.enabled",
        defaultValue = "true")
boolean coldStartEnabledConfig;
```

And in `create()`:

```java
builder.coldStartEnabled(coldStartEnabledConfig);
```

- [ ] **Step 6: Run tests to verify they pass**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition -Dtest=ColdStartIntegrationTest`
Expected: all 4 tests PASS

- [ ] **Step 7: Run full cognition module tests**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test -pl cognition`
Expected: all tests PASS

- [ ] **Step 8: Commit**

```bash
git add cognition-api/src/ cognition/src/
git commit -m "feat(cognition): wire cold-start seeding into CognitionCore

CognitivePipelineBuilder accepts ColdStartSeeder + enabled flag.
CognitionCore calls seeder on first tick per agent via Set<AgentKey>.
CognitionCoreFactory injects Instance<ColdStartSeeder> and config property.
Retry on failure, skip on success or existing content.

Refs #1254

Co-Authored-By: Claude Opus 4.6 (1M context) <noreply@anthropic.com>"
```

### Task 7: Full build verification

**Files:**
- No new files

- [ ] **Step 1: Run full project build**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn clean install -DskipTests`
Expected: BUILD SUCCESS across all modules

- [ ] **Step 2: Run full test suite**

Run: `JAVA_HOME=$(/usr/libexec/java_home -v 26) mvn test`
Expected: all tests PASS

- [ ] **Step 3: Fix any regressions**

If any tests fail, fix the root cause. Common issues:
- `BehavioralDefaults` 6-arg constructor not updated in all callers
- `GenerationResult` constructor callers not updated

- [ ] **Step 4: Commit any fixes**

```bash
git add -A
git commit -m "fix: resolve build regressions from cold-start seeding

Refs #1254

Co-Authored-By: Claude Opus 4.6 (1M context) <noreply@anthropic.com>"
```

---

## References

- `docs/specs/issue-1254-cold-start-seeding/2026-12-07-cold-start-seeding-design.md` — design spec
- `cognitive-index/.../BehavioralDefaults.java:5` — 5-field record, gains 6th
- `cognitive-index/.../CognitiveDefaults.java:35` — 9-field grouped record, leaf accessors
- `cognitive-index/.../CognitiveDefaultsRegistry.java:66` — forAgentOrDefaults(agentId) one-arg
- `cognitive-index/.../EffectiveCognitiveDefaults.java:114` — forAgentOrDefaults(tenantId, agentId) two-arg
- `cognition-api/.../CognitionConfig.java:3` — EnumSet<Subsystem>, not boolean fields
- `cognition/.../CognitivePipelineBuilder.java:52` — builder pattern, field + setter + build()
- `cognition/.../CognitionCore.java:138` — AgentView immutable record
- `cognition/.../CognitionCore.java:230` — AgentKey record
- `cognition/.../CognitionCore.java:232` — PerTickState mutable class
- `cognition/.../CognitionCore.java:370` — tick() 7-arg entry point
- `cognition/.../CognitionCoreFactory.java:150` — create() method
- `memory-seeding/.../CognitiveGraphGenerator.java` — existing 5-phase generator
- `memory-seeding/.../SyntheticGraphWriter.java` — store writes
- `memory-seeding/.../biography/AffinityProfileEntry.java` — existing extraction-side types
- GitHub #1254 — Cold-start seeding
- GitHub #543 — Affinity profile YAML (partial)
