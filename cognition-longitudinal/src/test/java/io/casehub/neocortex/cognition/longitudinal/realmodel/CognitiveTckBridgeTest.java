package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognitive.tck.Entry;
import io.casehub.neocortex.cognitive.tck.Kit;
import io.casehub.neocortex.cognitive.tck.engine.EnginePrompt;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What ties the cognitive TCK (module {@code cognitive-tck}) to the probes of this module that its first entries
 * came from: the briefs are the ones that were run here, and the kit's emergent prompt is the one this module's
 * harness builds. No model is called. The kit's own checks, its runner and its command are in its module.
 */
class CognitiveTckBridgeTest {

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

    /**
     * The kit's own emergent prompt (built in its module through the engine's public builder) is, character for
     * character, the one this module's factory-path harness builds for the same history: the prompt the emergent
     * results on file were measured with.
     */
    @Test
    void theKitsEnginePromptIsTheOneTheProbeBuilds() {
        var engine = new EnginePrompt();
        for (String id : List.of("GB-001", "GB-002")) {
            Entry e = kit.entry(id);
            assertThat(engine.covers(e)).isTrue();
            assertThat(engine.build(e, "unmet")).as(id + " unmet").isEqualTo(NeedsProbeF.entry(false));
            assertThat(engine.build(e, "met")).as(id + " met").isEqualTo(NeedsProbeF.entry(true));
        }
        assertThat(engine.covers(kit.entry("GB-003"))).isFalse();
    }
}
