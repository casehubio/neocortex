package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognitive.tck.EmergentPrompt;
import io.casehub.neocortex.cognitive.tck.Entry;
import io.casehub.neocortex.cognitive.tck.Kit;
import io.casehub.neocortex.cognitive.tck.RealModel;
import io.casehub.neocortex.cognitive.tck.Roles;
import io.casehub.neocortex.cognitive.tck.Runner;
import io.casehub.neocortex.cognitive.tck.Verdict;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What ties the cognitive TCK (module {@code cognitive-tck}) to the probes of this module that its first entries
 * came from. The kit's own checks are in its module ({@code CognitiveTckTest} there).
 *
 * <p>{@link #runs} makes real-model calls through the kit's {@code Runner}: {@code -Dtck.entry}, {@code -Dtck.arm}
 * (briefed, emergent or diagnosis), {@code -Drealmodel.model} for the model, 20 calls per form. It writes the data
 * file; the row of {@code results.yaml} is written by the kit's own command {@code run}.
 */
class CognitiveTckBridgeTest {

    static final int N = Verdict.N;

    /**
     * The cognitive system's own prompt for the two company entries, from this module's harness: the emergent arm
     * of the kit's runner until the kit builds it from the engine's public builder.
     */
    static final EmergentPrompt EMERGENT = new EmergentPrompt() {
        @Override public boolean covers(Entry entry) {return Set.of("GB-001", "GB-002").contains(entry.id());}

        @Override public String build(Entry entry, String form) {return NeedsProbeF.entry(form.equals("met"));}
    };

    static Kit kit;

    @BeforeAll
    static void load() {kit = Kit.open();}

    /** GB-001 is version 1 of section 46, word for word, so its results are those of 46.4. */
    @Test
    void theFirstEntryIsTheBriefThatWasRun() {
        Entry e = kit.entry("GB-001");
        assertThat(e.user()).isEqualTo(NeedsGoldenBriefTest.user());
        assertThat(e.forms().get("unmet")).isEqualTo(NeedsGoldenBriefTest.BRIEFS.get("v1")[0]);
        assertThat(e.forms().get("met")).isEqualTo(NeedsGoldenBriefTest.BRIEFS.get("v1")[1]);
        assertThat(kit.entry("GB-002").forms().get("unmet")).isEqualTo(NeedsGoldenBriefTest.BRIEFS.get("core")[0]);
    }

    @Test
    @EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() {
        String id = System.getProperty("tck.entry"), arm = System.getProperty("tck.arm", "briefed");
        Entry e = kit.entry(id);
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-tck");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(2 * N + 5));}
        var rm = RealModel.shared();
        var runner = new Runner(kit, name -> rm, EMERGENT, RealModel.parallelism());
        Runner.Run run = runner.run(e, arm, Roles.all(rm.model()));
        Report.println("golden brief " + run.summary());
        Report.println("wrote " + runner.write(run));
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
