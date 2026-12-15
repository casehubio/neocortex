package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.Report;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Builds and freezes the stimuli of protocol section 26 from scripted runs only (no model call, no
 * {@code realmodel} gate). Run with
 * {@code mvn -o test -pl cognition-longitudinal -Dneeds.probe=true -Dtest=NeedsStimulusBuilderTest}.
 * Writes {@code target/needs-probe/stimuli/<stage>/<name>.txt} and {@code manifest.json} (name, SHA-256, and
 * for Stage A the printed numbers and tick indices). A manifest already on disk is compared with the new one
 * first, so a second run reports whether a fresh JVM gave the same hashes.
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsStimulusBuilderTest {

    @Test
    void buildsTheSameStimuliTwiceAndWritesThem() throws Exception {
        var first = NeedsProbe.build();
        var second = NeedsProbe.build();
        String manifest = NeedsProbe.json(NeedsProbe.manifest(first));
        String again = NeedsProbe.json(NeedsProbe.manifest(second));

        String previous = Files.exists(NeedsProbe.MANIFEST) ? Files.readString(NeedsProbe.MANIFEST) : null;
        for (var s : first.stimuli()) {NeedsProbe.write(s.file(), s.text());}
        NeedsProbe.write(NeedsProbe.MANIFEST, manifest);
        if (previous != null) {NeedsProbe.write(NeedsProbe.STIMULI.resolve("manifest-previous.json"), previous);}

        Report.println("needs probe: " + first.stimuli().size() + " stimuli, manifest " + NeedsProbe.MANIFEST + " sha256 " + NeedsProbe.sha256(manifest));
        Report.println("needs probe: two builds in this JVM identical: " + manifest.equals(again));
        Report.println("needs probe: manifest of the previous run on disk: " + (previous == null ? "none" : previous.equals(manifest) ? "identical" : "DIFFERENT"));
        for (var e : first.stageA().entrySet()) {Report.println("needs probe A " + e.getKey() + ": " + e.getValue());}
        for (var e : first.dryRun().entrySet()) {
            for (var d : e.getValue()) {
                Report.println(String.format(Locale.ROOT, "needs probe B %-9s turn %d %s level %.4f printed %s %s | %s", e.getKey(), d.turn(), d.clock(), d.level(),
                                             d.number(), d.takeUpAfter() ? "then take-up" : "then refusal", d.line()));
            }
        }
        Report.println("needs probe B condition: " + first.dryRunCondition());
        Report.println("needs probe C: " + first.stageC());
        Report.println("needs probe findings: " + first.findings());
        Report.println("needs probe planned uncached calls: A " + (2 * 2 * 3 * NeedsProbe.N + 2 * 2 * 2 * NeedsProbe.N) + ", B "
                       + (NeedsProbe.PAIRS_B * 2 * NeedsProbe.TURNS_B * 2) + ", C " + (2 * 2 * NeedsProbe.N * 2));

        assertThat(again).as("two builds in one JVM").isEqualTo(manifest);
        if (previous != null) {assertThat(manifest).as("this build against the manifest already on disk").isEqualTo(previous);}
    }

    @Test
    void theFrozenArmReplacesTheGoalListAndTheDrivesSectionOnly() {
        String one = "[DRIVES] pull:\n== State ==\n- Affiliation: 0.9 \u2014 a day\n\n[SOCIAL] x\n\nYour current goals:\n- a [priority: 0.45, drive: affiliation]\n\nLast: x";
        String two = "[DRIVES] pull:\n== State ==\n- Affiliation: 0.3 \u2014 6 h\n- Curiosity: 0.1 \u2014 none\n\n[SOCIAL] y\n\nYour current goals:\n- a [priority: 0.17, drive: affiliation]\n\nLast: y";
        assertThat(NeedsProbe.frozen(two, NeedsProbe.splitGoalList(one)[1], NeedsProbe.splitDrives(one)[1]))
                .isEqualTo("[DRIVES] pull:\n== State ==\n- Affiliation: 0.9 \u2014 a day\n\n[SOCIAL] y\n\nYour current goals:\n- a [priority: 0.45, drive: affiliation]\n\nLast: y");
        String numbers = NeedsProbe.withDrivesNumber(one, "affiliation", "0.3");
        assertThat(NeedsProbe.differingLines(one, numbers)).isEqualTo(1);
        assertThat(NeedsProbe.drivesNumber(NeedsProbe.drivesLine(numbers, "affiliation"))).isEqualTo("0.3");
        assertThat(NeedsProbe.repetitionLine("a\nIt has left the point 2 times in a row. x\nb")).contains("2 times");
        assertThat(NeedsProbe.repetitionLine(one)).isNull();
    }

    @Test
    void theFrozenArmReplacesOnlyTheGoalList() {
        String turn1 = "Mood: even\n\nYour current goals:\n- a [priority: 0.50, drive: affiliation]\n- b [priority: 0.10]\n\nLast: x";
        String later = "Mood: low\n\nYour current goals:\n- b [priority: 0.10]\n- a [priority: 0.03, drive: affiliation]\n- c [priority: 0.01]\n\nLast: y";
        String held = NeedsProbe.splitGoalList(turn1)[1];
        assertThat(NeedsProbe.frozen(later, held))
                .isEqualTo("Mood: low\n\nYour current goals:\n- a [priority: 0.50, drive: affiliation]\n- b [priority: 0.10]\n\nLast: y");
        assertThat(NeedsProbe.frozen(turn1, held)).isEqualTo(turn1);
        String edited = NeedsProbe.withNumber(turn1, "- a [priority: 0.50, drive: affiliation]", "0.50", "0.03");
        assertThat(NeedsProbe.differingLines(turn1, edited)).isEqualTo(1);
    }

    @Test
    void theDecisionRules() {
        assertThat(List.of(NeedsProbe.ruleA(15), NeedsProbe.ruleA(14), NeedsProbe.ruleA(13), NeedsProbe.ruleA(12)))
                .containsExactly("shown", "unclear", "unclear", "not shown");
        assertThat(NeedsProbe.ruleB(new int[]{0, 1, 2, 3, 0}, new int[]{1, 2, 3, 4, 1})).isEqualTo("shown");
        assertThat(NeedsProbe.ruleB(new int[]{0, 1, 2, 4, 1}, new int[]{1, 2, 3, 4, 1})).isEqualTo("unclear");
        assertThat(NeedsProbe.ruleB(new int[]{0, 1, 3, 4, 1}, new int[]{1, 2, 3, 4, 1})).isEqualTo("not shown");
        assertThat(List.of(NeedsProbe.ruleC(7, 2), NeedsProbe.ruleC(6, 2), NeedsProbe.ruleC(5, 2), NeedsProbe.ruleC(4, 2), NeedsProbe.ruleC(2, 6)))
                .containsExactly("shown", "unclear", "unclear", "not shown", "not shown");
    }
}
