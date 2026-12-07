## D1: Trigger point — factory-integrated

**Choice:** Cold-start detection lives in the CognitionCore pipeline, triggered automatically when the factory-produced core encounters a new agent.
**Alternatives:**
- Separate CDI bean — more host control, but requires every host to wire it
- First-tick lazy detection — deferred from D1 into D2 as the refined approach
**Rationale:** Zero-config cold-start for every agent. The factory already auto-discovers SPIs via CDI; seeding follows the same pattern.
**Trade-offs:** Factory path is slightly more complex. Hosts that handle seeding themselves need an opt-out flag.
**Sources:** CognitionCoreFactory.java, CognitiveGraphGenerator.java
**Exploration:** quick
**Status:** captured

## D2: Timing — per-agent on first tick

**Choice:** Seeding happens on the first `tick()` for a new agentId/tenantId pair, before the normal tick pipeline runs. The AgentView tracks a `seeded` flag so subsequent ticks skip the check.
**Alternatives:**
- During factory create() — factory is agent-agnostic, doesn't know which agents will use the core
- Background async after create() — risk of first tick hitting empty stores before seeding completes
**Rationale:** CognitionCore already maintains per-agent AgentView state. First-tick is the earliest point where agentId is known. One-time check per agent lifecycle.
**Trade-offs:** First tick for a new agent is slower (generator runs). Subsequent ticks unaffected.
**Sources:** CognitionCore.java (AgentView per-agent state), CognitiveGraphGenerator.alreadySeeded()
**Exploration:** quick
**Depends on:** D1 (trigger point)
**Status:** captured

## D3: Scope — auto-trigger + affinity profiles

**Choice:** Implement auto-trigger wiring in CognitionCore + #543 affinity YAML schema + domain-specific goal seeding from affinities. Routing extension point for future #499 templates.
**Alternatives:**
- Auto-trigger only — smallest scope but misses domain-specific goals
- Full routing chain — includes #499 template routing stub, but can't be tested without #499 implementation
**Rationale:** Auto-trigger alone gives generic agents. Affinity profiles (#543) add personality to the goals. #499 routing point is a nullable field on GenerationRequest — no code needed beyond the extension point.
**Trade-offs:** Larger scope than auto-trigger only. #543 schema needs design and implementation.
**Sources:** Issue #543, Issue #499, CognitiveDefaults YAML schema
**Exploration:** quick
**Status:** captured

## D4: Affinity YAML location — in cognitive profile

**Choice:** Add `affinities` section to existing cognitive profile YAML alongside descriptor/briefing/behavioralDefaults.
**Alternatives:**
- Separate affinity YAML files — more files to manage, splits agent config across locations
**Rationale:** One file per agent, everything in one place. CognitiveDefaultsRegistry already parses these files.
**Trade-offs:** Cognitive profile YAML grows. File is already well-structured with sections.
**Sources:** bold-strategist.yaml, CognitiveDefaultsRegistry.java, Issue #543 schema proposal
**Exploration:** quick
**Status:** captured

## D5: Goal layering — supplementary

**Choice:** Affinity goals supplement drive-seed goals. Drive seeds provide baseline motivation (curiosity/competence/affiliation/autonomy). Affinity goals add domain-specific aspirations alongside them.
**Alternatives:**
- Enrich drive seeds — fewer nodes but couples drive and affinity concepts
- Replace when present — simpler graph but loses baseline motivation
**Rationale:** Drive goals are axis-of-agency goals ("understand new things"). Affinity goals are domain-specific goals ("develop expertise in distributed systems"). Different concerns, both valuable.
**Trade-offs:** More GOAL nodes per agent. GoalPrioritizationPhase handles prioritization.
**Sources:** SyntheticGraphWriter.writeDriveSeeds(), Issue #543 schema
**Exploration:** quick
**Status:** captured

## D6: Config gate — default true

**Choice:** `casehub.cognition.cold-start.enabled` defaults to true. Hosts that handle seeding themselves (e.g. via BiographyImportRunner) can set it to false.
**Alternatives:**
- Always on — no opt-out for hosts with custom seeding
- Default false — requires explicit opt-in, new hosts must discover and enable it
**Rationale:** New agents should work out of the box. Existing hosts that use biography import can opt out.
**Trade-offs:** Existing hosts with BiographyImportRunner may see double seeding until they set the flag. Mitigated by idempotency guard (alreadySeeded check).
**Sources:** CognitiveGraphGenerator.alreadySeeded(), GenerationConfig
**Exploration:** quick
**Status:** captured

## D7: Dependency direction — SPI in cognition-api

**Choice:** `ColdStartSeeder` @FunctionalInterface SPI in cognition-api. memory-seeding provides the implementation. CognitionCoreFactory uses Instance<ColdStartSeeder> for discovery.
**Alternatives:**
- Direct dependency (cognition → memory-seeding) — heavy, memory-seeding is optional enrichment
- SPI in cognitive-api — cognitive-api is cross-cutting types, not pipeline SPIs
**Rationale:** Clean tier separation. cognition-api is where other pipeline SPIs live (CognitionTickParticipant, orchestrator interfaces). memory-seeding stays optional — when absent, no seeder bean, cold-start is a no-op.
**Trade-offs:** One more SPI interface. Standard pattern for the codebase.
**Sources:** cognition-api package structure, Instance<T> pattern in CognitionCoreFactory
**Exploration:** quick
**Status:** captured
