package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static io.casehub.neocortex.cognition.longitudinal.Situations.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 6: two agents on one core, ticks interleaved, different streams (ava: good exchanges with sam;
 * ben: aversive exchanges with mara and a shock). Each agent's trajectory must equal the trajectory it has
 * when run alone on its own core with the same clock schedule.
 */
class S06TwoAgentIsolationTest {

    static final int TICKS = 300;
    /**
     * Runs are not bit-for-bit repeatable: habituation recovery reads Instant.now(), so the milliseconds between
     * two repetitions of a stimulus change the response in the 7th decimal. Differences below this tolerance are
     * that noise, not leakage.
     */
    static final double TOLERANCE = 1e-4;

    static IntFunction<String> avaStream() {return i -> i % 3 == 0 ? obs(MILD_POS, T_MILD_POS, i) : null;}

    static IntFunction<String> benStream() {
        return i -> i == 100 ? same(OVERWHELM, T_OVERWHELM) : (i % 2 == 0 && i < 200 ? same(AVERSIVE, T_AVERSIVE) : null);
    }

    @Test
    void neitherAgentLeaksIntoTheOther() {
        var shared = shared();
        var avaAlone = alone("ava", Profiles.NEUTRAL, avaStream(), "sam", true);
        var benAlone = alone("ben", Profiles.HOSTILE_LABILE, benStream(), "mara", false);
        var diffs = new ArrayList<String>();
        diffs.addAll(compare("ava", shared.get(0), avaAlone));
        diffs.addAll(compare("ben", shared.get(1), benAlone));
        diffs.forEach(d -> Report.println("S06 " + d));
        Report.println("S06 ava largest |shared - alone| over numeric columns: " + maxDiff(shared.get(0), avaAlone));
        Report.println("S06 ben largest |shared - alone| over numeric columns: " + maxDiff(shared.get(1), benAlone));
        assertThat(diffs).isEmpty();
    }

    static List<Recorder> shared() {
        var model = Situations.register(new ScriptedModel());
        var p = new LongRunPipeline(model);
        p.addAgent("ava", Profiles.NEUTRAL);
        p.addAgent("ben", Profiles.HOSTILE_LABILE);
        initCaps(p, "ava");
        initCaps(p, "ben");
        var ra = new Recorder("s06-shared-ava");
        var rb = new Recorder("s06-shared-ben");
        for (int i = 0; i < TICKS; i++) {
            stepAs(p, "ava", avaStream().apply(i), "sam", MINUTE);
            ra.add(p.snapshot("ava", "sam"));
            stepAs(p, "ben", benStream().apply(i), "mara", Duration.ZERO);
            rb.add(p.snapshot("ben", "mara"));
        }
        ra.write();
        rb.write();
        return List.of(ra, rb);
    }

    /** The agent alone, with the same clock schedule: the clock moves one minute per round either way. */
    static Recorder alone(String agent, Profiles profile, IntFunction<String> stream, String partner, boolean first) {
        var model = Situations.register(new ScriptedModel());
        var p = new LongRunPipeline(model);
        p.addAgent(agent, profile);
        initCaps(p, agent);
        var r = new Recorder("s06-alone-" + agent);
        for (int i = 0; i < TICKS; i++) {
            stepAs(p, agent, stream.apply(i), partner, first ? MINUTE : Duration.ZERO);
            // Sampled at the same instant as in the shared run: felt emotion fades with the clock.
            r.add(p.snapshot(agent, partner));
            if (!first) {p.clock.advance(MINUTE);}
        }
        return r;
    }

    static void initCaps(LongRunPipeline p, String agent) {
        var view = io.casehub.neocortex.cognitive.eidos.EidosCognitiveProfileBridge.toDescriptorView(
                p.addAgent(agent, agent.equals("ava") ? Profiles.NEUTRAL : Profiles.HOSTILE_LABILE));
        p.defaults.updateBase(LongRunPipeline.TENANT, view, "init");
        var cd = p.defaults.forAgentOrDefaults(LongRunPipeline.TENANT, agent);
        p.caps.initializeAgent(LongRunPipeline.TENANT, agent, view.disposition(), cd.copingDefaults());
    }

    static void stepAs(LongRunPipeline p, String agent, String obs, String partner, Duration advance) {
        p.step(agent, advance, obs, obs != null ? partner : null);
    }

    static String maxDiff(Recorder shared, Recorder alone) {
        double max = 0;
        String where = "";
        for (var col : shared.at(0).keySet()) {
            if (col.equals("tick") || col.equals("model_calls") || col.equals("minutes") || col.equals("memories")) {continue;}
            for (int i = 0; i < TICKS; i++) {
                if (shared.at(i).get(col) instanceof Double x && alone.at(i).get(col) instanceof Double y
                    && !Double.isNaN(x) && !Double.isNaN(y) && Math.abs(x - y) > max) {
                    max = Math.abs(x - y);
                    where = col + "@" + i;
                }
            }
        }
        return String.format(java.util.Locale.ROOT, "%.3e (%s)", max, where);
    }

    static List<String> compare(String agent, Recorder shared, Recorder alone) {
        var out = new ArrayList<String>();
        for (var col : shared.at(0).keySet()) {
            if (col.equals("tick") || col.equals("model_calls") || col.equals("minutes") || col.equals("memories")) {continue;}
            for (int i = 0; i < TICKS; i++) {
                Object x = shared.at(i).get(col), y = alone.at(i).get(col);
                boolean same = (x instanceof Double dx && y instanceof Double dy)
                               ? (Double.isNaN(dx) && Double.isNaN(dy)) || Math.abs(dx - dy) < TOLERANCE
                               : java.util.Objects.equals(x, y);
                if (!same) {
                    out.add(agent + " " + col + " first differs at round " + i + ": shared=" + x + " alone=" + y);
                    break;
                }
            }
        }
        return out;
    }
}
