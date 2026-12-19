package io.casehub.neocortex.cognition.psyche;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.neocortex.cognition.core.CognitionCore;
import io.casehub.neocortex.cognition.snapshot.AgentSnapshot;
import io.casehub.neocortex.cognitive.world.IdSource;
import io.casehub.neocortex.cognitive.world.SimulatedClock;
import io.casehub.neocortex.cognitive.world.Snapshottable;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * A simulated world of one tenant: a {@link CognitionCore}, its agents, and the stores and trackers
 * the run uses. {@link #capture()} takes a {@link PsycheSnapshot}; {@link #restore(PsycheSnapshot)}
 * puts one back, into this world or into a newly built one ("load a saved game").
 *
 * <pre>{@code
 * var world = Psyche.of(core, tenant)          // the stores the builder was given
 *         .with("cbr", cbrStore)                         // stores handed to orchestrators directly
 *         .with("experience-phase", experiencePhase)     // trackers and phases the host runs
 *         .agents("ava", "ben")
 *         .clock(clock);
 * PsycheSnapshot save = world.capture();
 * String json = PsycheJson.write(save);
 * ...
 * freshWorld.restore(PsycheJson.read(json));
 * }</pre>
 *
 * <p><b>What is captured.</b> For each named component that implements {@link Snapshottable}, its
 * snapshot for the tenant; for each agent, its {@link AgentSnapshot}; the core's tick count and id
 * position; the clock reading. A component that does not implement {@code Snapshottable} (a durable
 * backend such as SQLite, JPA or Qdrant) is listed in {@link PsycheSnapshot#notCaptured()} with its
 * class name: it persists itself, and the host backs it up at the same moment.
 *
 * <p><b>Restore.</b> Replaces the world's state with the save point's. Everything that can be checked is
 * checked before anything changes: the format version, the tenant, that every captured component
 * has a component of that name here and the other way round, that each component's state reads as
 * its snapshot type, and each agent snapshot's version. Each store then validates its own content
 * before changing anything (an id held by another tenant, a conflicting edge type). Agents the world
 * names that the save point does not hold are forgotten. A {@link SimulatedClock} given with
 * {@link #clock(Clock)} is set to the save point's instant; another clock is left alone (the agents
 * then show the time that has passed since). Each agent's next tick must carry its descriptor, as
 * after {@link CognitionCore#restore(AgentSnapshot)}.
 *
 * <p>Take a save point between ticks and between consolidation passes, not during one.
 */
public final class Psyche {

    private final CognitionCore core;
    private final String tenantId;
    private final Map<String, Object> components = new LinkedHashMap<>();
    private final TreeSet<String> agents = new TreeSet<>();
    private Clock clock;

    private Psyche(CognitionCore core, String tenantId) {
        this.core = Objects.requireNonNull(core, "core");
        this.tenantId = Objects.requireNonNull(tenantId, "tenantId");
        this.clock = core.clock();
    }

    /** A world over {@code core} with the components its builder registered (see {@link CognitionCore#worldComponents()}). */
    public static Psyche of(CognitionCore core, String tenantId) {
        var world = new Psyche(core, tenantId);
        world.components.putAll(core.worldComponents());
        return world;
    }

    /** A world over {@code core} with no components yet. */
    public static Psyche empty(CognitionCore core, String tenantId) {
        return new Psyche(core, tenantId);
    }

    /** Adds (or replaces) the component called {@code name}. */
    public Psyche with(String name, Object component) {
        components.put(Objects.requireNonNull(name, "name"), Objects.requireNonNull(component, "component"));
        return this;
    }

    /** The agents whose state the save point holds (default: the agents the core has ticked). */
    public Psyche agents(String... agentIds) {
        return agents(List.of(agentIds));
    }

    public Psyche agents(Collection<String> agentIds) {
        agents.addAll(agentIds);
        return this;
    }

    /** The world's clock (default: the core's). A {@link SimulatedClock} is set back on restore. */
    public Psyche clock(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
        return this;
    }

    public String tenantId() {return tenantId;}

    public CognitionCore core() {return core;}

    /** The component names, in the order they were added. */
    public List<String> componentNames() {return List.copyOf(components.keySet());}

    // ------------------------------------------------------------------------------------------

    /** Everything the world holds for its tenant, now. */
    public PsycheSnapshot capture() {
        var componentStates = new TreeMap<String, JsonNode>();
        var notCaptured = new ArrayList<String>();
        components.forEach((name, component) -> {
            if (component instanceof Snapshottable<?> s) {
                componentStates.put(name, PsycheJson.tree(s.snapshot(tenantId)));
            } else {
                notCaptured.add(name + ": " + component.getClass().getName()
                                + " (not Snapshottable; a durable backend persists itself, back up its storage at this moment)");
            }
        });
        var agentSnapshots = new ArrayList<AgentSnapshot>();
        for (var agentId : agentIds()) {
            // A copy through JSON: the save point shares no structure with the live pipeline.
            agentSnapshots.add(PsycheJson.fromTree(PsycheJson.tree(core.snapshot(agentId, tenantId)), AgentSnapshot.class));
        }
        return new PsycheSnapshot(PsycheSnapshot.FORMAT_VERSION, tenantId, clock.instant(),
                                  new PsycheSnapshot.CoreCounters(core.tickCount(), IdSource.positionOf(core.idSource())),
                                  agentSnapshots, componentStates, notCaptured);
    }

    /**
     * Replaces the world's state with {@code snapshot}'s (see the class description).
     *
     * @throws IllegalArgumentException if the save point is from a newer format, another tenant, or does
     *                                  not match this world's components; nothing has changed then
     */
    public void restore(PsycheSnapshot snapshot) {
        Objects.requireNonNull(snapshot, "snapshot");
        if (snapshot.formatVersion() > PsycheSnapshot.FORMAT_VERSION) {
            throw new IllegalArgumentException("World save point format version " + snapshot.formatVersion()
                                               + " is newer than this code supports (" + PsycheSnapshot.FORMAT_VERSION
                                               + "); restore it with a newer version of the cognitive pipeline");
        }
        if (!snapshot.tenantId().equals(tenantId)) {
            throw new IllegalArgumentException("World save point is for tenant " + snapshot.tenantId()
                                               + ", this world is tenant " + tenantId);
        }
        var saved = snapshot.components();
        var missingHere = new TreeSet<>(saved.keySet());
        var missingThere = new TreeSet<String>();
        components.forEach((name, component) -> {
            if (component instanceof Snapshottable<?>) {
                if (!missingHere.remove(name)) {missingThere.add(name);}
            }
        });
        if (!missingHere.isEmpty() || !missingThere.isEmpty()) {
            throw new IllegalArgumentException("World save point does not match this world: components saved but not here "
                    + missingHere + ", components here but not saved " + missingThere);
        }
        for (var agent : snapshot.agents()) {
            if (agent.formatVersion() > AgentSnapshot.FORMAT_VERSION) {
                throw new IllegalArgumentException("Agent snapshot of " + agent.agentId() + " has format version "
                        + agent.formatVersion() + ", newer than this code supports (" + AgentSnapshot.FORMAT_VERSION + ")");
            }
            if (!agent.tenantId().equals(tenantId)) {
                throw new IllegalArgumentException("Agent snapshot of " + agent.agentId() + " is for tenant " + agent.tenantId());
            }
        }
        // Read every state before anything changes; a state that does not read stops the restore here.
        var states = new LinkedHashMap<Snapshottable<Object>, Object>();
        components.forEach((name, component) -> {
            if (component instanceof Snapshottable<?> s) {
                @SuppressWarnings("unchecked")
                var typed = (Snapshottable<Object>) s;
                states.put(typed, PsycheJson.fromTree(saved.get(name), typed.snapshotType()));
            }
        });
        var agentCopies = new ArrayList<AgentSnapshot>();
        for (var agent : snapshot.agents()) {
            agentCopies.add(PsycheJson.fromTree(PsycheJson.tree(agent), AgentSnapshot.class));
        }

        if (clock instanceof SimulatedClock simulated) {simulated.set(snapshot.takenAt());}
        states.forEach(Snapshottable::restore);
        core.setTickCount(snapshot.core().ticks());
        IdSource.seek(core.idSource(), snapshot.core().idPosition());
        var restored = new TreeSet<String>();
        for (var agent : agentCopies) {
            core.restore(agent);
            restored.add(agent.agentId());
        }
        for (var agentId : agents) {
            if (!restored.contains(agentId)) {core.restore(emptyAgent(agentId, snapshot));}
        }
        agents.addAll(restored);
    }

    /** {@link PsycheJson#canonical(Object)} of a fresh capture. */
    public String canonicalJson() {
        return PsycheJson.canonical(capture());
    }

    private List<String> agentIds() {
        var ids = new TreeSet<>(agents);
        if (ids.isEmpty()) {ids.addAll(core.activeAgents(tenantId));}
        return List.copyOf(ids);
    }

    private AgentSnapshot emptyAgent(String agentId, PsycheSnapshot snapshot) {
        return new AgentSnapshot(AgentSnapshot.FORMAT_VERSION, agentId, tenantId, snapshot.takenAt(),
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null);
    }
}
