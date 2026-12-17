package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.Report;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.assertj.core.api.Assertions.assertThat;

/** Builds Stage F's stimuli from scripted runs (protocol 39.3). No model is called. */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsProbeFBuilderTest {

    @Test
    void buildsTheSameStimuliTwiceAndWritesThem() {
        var first = NeedsProbeF.build();
        String manifest = NeedsProbe.json(NeedsProbeF.manifest(first));
        String again = NeedsProbe.json(NeedsProbeF.manifest(NeedsProbeF.build()));
        for (var s : first.stimuli()) {NeedsProbe.write(NeedsProbeF.STIMULI.resolve(s.name() + ".txt"), s.text());}
        NeedsProbe.write(NeedsProbeF.MANIFEST, manifest);
        Report.println("needs probe F: " + first.stimuli().size() + " stimuli, manifest sha256 " + NeedsProbe.sha256(manifest));
        first.facts().forEach((k, v) -> Report.println("needs probe F " + k + ": " + v));
        assertThat(again).isEqualTo(manifest);
    }

    @Test
    void readsTheLastWord() {
        assertThat(NeedsProbeF.word("I go out.\n\nYARD")).isEqualTo("YARD");
        assertThat(NeedsProbeF.word("I open it.\nLedger.")).isEqualTo("LEDGER");
        assertThat(NeedsProbeF.word("I stay.\n**TRAYS**")).isEqualTo("TRAYS");
        assertThat(NeedsProbeF.word("I go to the yard and then the ledger.")).isNull();
        assertThat(NeedsProbeF.stripped("[A] a:\nx\n\n[DRIVES] d:\n== M ==\n- Affiliation: 0.3\n\n[GOALS] g:\n- [HOPEFUL] Connect [priority: 0.15, drive: affiliation]\n- [HOPEFUL] Direct [priority: 0.02, drive: autonomy]"))
                .isEqualTo("[A] a:\nx\n\n[GOALS] g:\n- [HOPEFUL] Direct [priority: 0.02, drive: autonomy]");
        assertThat(NeedsProbeF.stripped("[CURIOSITY] c:\ny\n\n[B] b:\nz\n\n[SEARCH_BUDGET] s:\nw")).isEqualTo("[B] b:\nz\n");
    }
}
