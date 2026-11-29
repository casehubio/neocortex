package io.casehub.neocortex.cognition.longitudinal;

import io.casehub.neocortex.cognition.memory.MemoryHygieneOrchestratorImpl;
import io.casehub.neocortex.memory.Memory;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.memory.experience.ExperienceEvents;
import io.casehub.neocortex.mindmap.intelligence.consolidation.ExperienceConsolidationPhase;
import io.casehub.neocortex.mindmap.intelligence.consolidation.LongitudinalConsolidationAccess;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 13: experience memories under memory hygiene. The host records one experience memory per
 * exchange (as an {@code ExperienceRecorder} would) and runs experience consolidation on a schedule; the
 * core's tick drives hygiene. Each run is made with and without the hygiene the builder wires.
 *
 * <p>A: S02's 300 mild negative exchanges, one a minute, then 300 quiet minutes, consolidation hourly.
 * Ten hours is shorter than an unimportant consolidated episode lasts (about 40 hours at the 12-hour
 * half-life), so hygiene must change nothing here. B: one exchange every ten minutes for seven days,
 * consolidation every six hours: the count of current experience memories must level off.
 */
class S13ExperienceHygieneTest {

    record Result(String name, Recorder rec, int finalCount, int retired, List<String> tailTexts) {}

    static Result shortOff, shortOn, longOff, longOn;

    @BeforeAll
    static void run() {
        shortOff = run("s13-a-no-hygiene", false, 600, MINUTE, steady(MILD_NEG, T_MILD_NEG, 300), 60);
        shortOn = run("s13-a", true, 600, MINUTE, steady(MILD_NEG, T_MILD_NEG, 300), 60);
        var every10 = Duration.ofMinutes(10);
        int week = 7 * 24 * 6;
        longOff = run("s13-b-no-hygiene", false, week, every10, i -> obs(MILD_NEG, T_MILD_NEG, i), 36);
        longOn = run("s13-b", true, week, every10, i -> obs(MILD_NEG, T_MILD_NEG, i), 36);
        for (var r : List.of(shortOff, shortOn, longOff, longOn)) {
            Report.println("S13 " + r.name + ": current experiences " + r.finalCount + ", retired " + r.retired);
        }
        Report.println("S13 B, current experiences each day (no hygiene / hygiene): "
                       + daily(longOff.rec) + " / " + daily(longOn.rec));
    }

    static List<Object> daily(Recorder rec) {
        var out = new java.util.ArrayList<Object>();
        for (int i = 143; i < rec.rows().size(); i += 144) {out.add(rec.at(i).get("experiences"));}
        return out;
    }

    static Result run(String name, boolean hygiene, int ticks, Duration step, IntFunction<String> stream,
                      int consolidateEvery) {
        var p = pipeline(Profiles.NEUTRAL, null, hygiene);
        ExperienceConsolidationPhase consolidation = LongitudinalConsolidationAccess.experienceConsolidation(p.memory, p.mindMap);
        consolidation.setClock(p.clock);
        var rec = new Recorder(name);
        for (int i = 0; i < ticks; i++) {
            String o = stream.apply(i);
            p.step(AGENT, step, o, o != null ? "sam" : null);
            if (o != null) {
                p.memory.store(MemoryInput.of(Subject.of("agent", AGENT), ExperienceEvents.DOMAIN, LongRunPipeline.TENANT, o)
                                          .withAttributes(Map.of(ExperienceAttributeKeys.EVENT_TYPE, "observation",
                                                                 ExperienceAttributeKeys.SUBJECT, "sam")));
            }
            if (i % consolidateEvery == consolidateEvery - 1) {
                consolidation.beginTick();
                consolidation.run(LongRunPipeline.TENANT, List.of());
            }
            var row = new java.util.LinkedHashMap<String, Object>();
            row.put("tick", i);
            row.put("experiences", current(p).size());
            row.put("P", p.snapshot(AGENT, "sam").get("P"));
            rec.add(row);
        }
        rec.write();
        var kept = current(p);
        // Retired = superseded by hygiene in the experience domain (the store supersedes; nothing is moved).
        int retired = (int) p.memory.findSupersededMemories(io.casehub.neocortex.memory.experience.ExperienceEvents.DOMAIN,
                                                            LongRunPipeline.TENANT).stream()
                                    .filter(st -> MemoryHygieneOrchestratorImpl.RETIREMENT_REASON.equals(st.reason()))
                                    .count();
        var tail = kept.subList(Math.max(0, kept.size() - 20), kept.size()).stream().map(Memory::text).toList();
        return new Result(name, rec, kept.size(), retired, tail);
    }

    static List<Memory> current(LongRunPipeline p) {
        return p.memory.scan(new MemoryScanRequest(LongRunPipeline.TENANT, ExperienceEvents.DOMAIN.name(), null, null,
                                                   1_000_000, null));
    }

    @Test
    void inAShortRunHygieneChangesNothing() {
        assertThat(shortOn.finalCount).isEqualTo(shortOff.finalCount).isEqualTo(300);
        assertThat(shortOn.retired).isZero();
        for (int i = 0; i < shortOn.rec.rows().size(); i++) {
            assertThat(shortOn.rec.d(i, "P")).as("mood at %d", i).isEqualTo(shortOff.rec.d(i, "P"));
        }
    }

    @Test
    void overAWeekTheCurrentExperiencesLevelOff() {
        int week = 7 * 24 * 6;
        assertThat(longOff.finalCount).isEqualTo(week);
        assertThat(longOn.finalCount).isLessThan(week / 2);
        assertThat(longOn.finalCount + longOn.retired).as("retired, not lost").isEqualTo(week);
        // the last two days add (almost) nothing to the count
        int dayFive = (int) longOn.rec.d(5 * 144 - 1, "experiences");
        assertThat(longOn.finalCount - dayFive).isLessThan(20);
    }

    @Test
    void theNewestExperiencesAreKept() {
        assertThat(longOn.tailTexts).isEqualTo(longOff.tailTexts);
    }
}
