package io.casehub.neocortex.memory.relationship.runtime;

import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.experience.Action;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceEvent;
import io.casehub.neocortex.memory.experience.FormativeExperience;
import io.casehub.neocortex.memory.experience.ExperienceRecorded;
import io.casehub.neocortex.memory.experience.Observation;
import io.casehub.neocortex.memory.experience.Outcome;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import io.casehub.neocortex.memory.relationship.RelationshipEvent;
import io.casehub.neocortex.memory.relationship.RelationshipEvents;
import io.casehub.neocortex.memory.relationship.RelationshipRecorded;

import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RelationshipProcessor {

    private static final Logger LOG = Logger.getLogger(RelationshipProcessor.class.getName());

    private final CaseMemoryStore store;
    private final Consumer<RelationshipRecorded> recorded;
    private final Clock clock;

    public RelationshipProcessor(CaseMemoryStore store, Consumer<RelationshipRecorded> recorded) {
        this(store, recorded, Clock.systemUTC());
    }

    /** Stamps relationship events from {@code clock} instead of the system clock. */
    public RelationshipProcessor(CaseMemoryStore store, Consumer<RelationshipRecorded> recorded, Clock clock) {
        this.store = store;
        this.recorded = recorded;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public void onExperienceRecorded(ExperienceRecorded event) {
        var exp = event.event();
        String otherAgent = exp.metadata().get(ExperienceAttributeKeys.TARGET_AGENT);
        if ((otherAgent == null || otherAgent.isBlank()) && exp instanceof Action a) {
            otherAgent = a.targetAgent();
        }
        if (otherAgent == null || otherAgent.isBlank()) return;
        if (otherAgent.equals(exp.agentId())) return;

        var relEvent = new RelationshipEvent(
                exp.agentId(), otherAgent, exp.tenantId(), exp.caseId(),
                exp.turnId(), clock.instant(), sourceEventType(exp), QualitySignal.NEUTRAL,
                exp.description(), exp.confidence(), Map.of());

        try {
            var input = RelationshipEvents.toMemoryInput(relEvent);
            var memoryId = store.store(input);
            recorded.accept(new RelationshipRecorded(relEvent, memoryId));
        } catch (SecurityException e) {
            throw e;
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Relationship memory store failed for agent=" +
                exp.agentId() + " other=" + otherAgent + " tenant=" + exp.tenantId(), e);
        }
    }

    private static String sourceEventType(ExperienceEvent exp) {
        return switch (exp) {
            case Observation o         -> "observation";
            case Action a              -> "action";
            case Outcome o             -> "outcome";
            case FormativeExperience f -> "formative";
        };
    }
}
