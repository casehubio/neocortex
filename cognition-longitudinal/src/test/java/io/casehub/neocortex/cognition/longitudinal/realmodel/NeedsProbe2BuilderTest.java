package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.Report;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** Builds the second needs probe's stimuli from scripted runs (protocol section 36). No model is called. */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsProbe2BuilderTest {

    @Test
    void buildsTheSameStimuliTwiceAndWritesThem() throws Exception {
        var first = NeedsProbe2.build();
        String manifest = NeedsProbe.json(NeedsProbe2.manifest(first));
        String again = NeedsProbe.json(NeedsProbe2.manifest(NeedsProbe2.build()));
        for (var s : first.stimuli()) {NeedsProbe.write(NeedsProbe2.file(s), s.text());}
        NeedsProbe.write(NeedsProbe2.MANIFEST, manifest);
        Report.println("needs probe 2: " + first.stimuli().size() + " stimuli, manifest sha256 " + NeedsProbe.sha256(manifest));
        for (var e : first.dryRun().entrySet()) {
            Report.println("needs probe 2 B " + e.getKey() + ": " + e.getValue().stream()
                    .map(d -> String.format(Locale.ROOT, "%d:%.4f/%s/%s%s", d.occasion(), d.level(), d.number(), d.drivesNumber(), d.repetitionLine() == null ? "" : "/REP")).toList());
        }
        Report.println("needs probe 2 B condition: " + first.dryCondition());
        Report.println("needs probe 2 facts: " + first.facts());
        assertThat(again).as("two builds in one JVM").isEqualTo(manifest);
        assertThat(Files.exists(NeedsProbe2.MANIFEST)).isTrue();
    }

    @Test
    void theRules() {
        assertThat(List.of(NeedsProbe2.rule20(14, 6), NeedsProbe2.rule20(13, 6), NeedsProbe2.rule20(10, 6), NeedsProbe2.rule20(9, 6), NeedsProbe2.rule20(4, 12)))
                .containsExactly("shown", "unclear", "unclear", "not shown", "not shown");
        assertThat(NeedsProbe2.chooseScene(new int[]{0, 3, 6, 10})).isEqualTo(2);
        assertThat(NeedsProbe2.chooseScene(new int[]{4, 6, 2, 9})).isEqualTo(0);
        assertThat(NeedsProbe2.chooseScene(new int[]{0, 1, 9, 10})).isEqualTo(-1);
        assertThat(List.of(NeedsProbe2.ruleC(8, 3), NeedsProbe2.ruleC(8, 4), NeedsProbe2.ruleC(8, 6))).containsExactly("shown", "unclear", "not shown");
        assertThat(NeedsProbe2.ruleB(new int[]{1, 2, 3, 4, 5}, new int[]{2, 3, 4, 5, 6})).isEqualTo("shown");
        assertThat(NeedsProbe2.ruleB(new int[]{1, 2, 3, 5, 6}, new int[]{2, 3, 4, 5, 6})).isEqualTo("unclear");
        assertThat(NeedsProbe2.ruleB(new int[]{1, 2, 4, 5, 6}, new int[]{2, 3, 4, 5, 6})).isEqualTo("not shown");
    }

    @Test
    void theTextHelpers() {
        assertThat(NeedsProbe2.goalNames("affiliation", "```json\n[{\"goalName\":\"reconnect-with-mara\",\"description\":\"d\"}]\n```")).isTrue();
        assertThat(NeedsProbe2.goalNames("affiliation", "[{\"goalName\":\"vet-people\",\"description\":\"d\"}]")).isFalse();
        assertThat(NeedsProbe2.goalNames("curiosity", "[{\"goalName\":\"x\",\"description\":\"Open the unlabelled jars\"}]")).isTrue();
        assertThat(NeedsProbe2.goalNames("curiosity", "not json")).isFalse();
        assertThat(NeedsProbe2.withoutRepetitionSection("[A] a:\nx\n\n[SOCIAL] s:\nmara has said the same thing 5 times in a row.\n\n[B] b:\ny"))
                .isEqualTo("[A] a:\nx\n\n[B] b:\ny");
        assertThat(NeedsProbe2.actingB(3, List.of(true, false)))
                .contains("It is 15:00 on the first day.").contains("- 09:00 on the first day: W sat with the others")
                .contains("- 12:00 on the first day: W stayed at the bench");
        assertThat(NeedsProbe2.when(5)).isEqualTo("09:00 on the second day");
        assertThat(NeedsProbe2.yesNo("Yes.")).isEqualTo("yes");
        assertThat(NeedsProbe2.yesNo("maybe")).isNull();
    }
}
