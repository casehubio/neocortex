package io.casehub.neocortex.cognitive.tck;

import io.casehub.neocortex.cognitive.tck.engine.Engine;
import io.casehub.neocortex.cognitive.tck.engine.EnginePrompt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The emergent arm: the engine's own prompt, built in this module through the engine's public builder. No model is
 * called. That the prompt is the one the first emergent runs were sent is checked where the harness of those runs
 * is ({@code CognitiveTckBridgeTest}, module {@code cognition-longitudinal}).
 */
class EnginePromptTest {

    static final EnginePrompt ENGINE = new EnginePrompt();

    @Test
    void theCompanyEntriesHaveAnEnginePromptAndTheOthersNotYet() {
        Kit kit = Kit.open();
        assertThat(kit.entries().values().stream().filter(ENGINE::covers).map(Entry::id)).containsExactly("GB-001", "GB-002");
    }

    @Test
    void theSameHistoryGivesTheSamePromptEveryTime() {
        Entry e = Kit.open().entry("GB-002");
        assertThat(ENGINE.build(e, "unmet")).isEqualTo(ENGINE.build(e, "unmet"));
    }

    @Test
    void theTwoStatesDifferInWhatTheEngineSaysOfTheWantForCompany() {
        Entry e = Kit.open().entry("GB-002");
        String unmet = ENGINE.build(e, "unmet"), met = ENGINE.build(e, "met");
        assertThat(unmet).isNotEqualTo(met);
        assertThat(line(unmet, "- Affiliation: ")).contains("longest without contact 2 days");
        assertThat(line(met, "- Affiliation: ")).contains("longest without contact 3 h");
        assertThat(line(unmet, "- Curiosity: ")).isEqualTo(line(met, "- Curiosity: ")).contains("the ledger from the old seed store");
    }

    /** The rule that does not bend: nothing from a brief is copied into an emergent character's prompt. */
    @Test
    void nothingOfTheBriefIsInTheEnginePrompt() {
        Entry e = Kit.open().entry("GB-001");
        for (String form : e.formNames()) {
            String prompt = ENGINE.build(e, form);
            for (String sentence : e.forms().get(form).split("(?<=[.;:])\\s+")) {
                assertThat(prompt).as(form).doesNotContain(sentence.strip());
            }
            assertThat(prompt).doesNotContain("You are writing as");
        }
    }

    @Test
    void theEnginesOwnModelSeamsAreFilledByTheStandInAndNoModel() {
        var engine = new Engine("W", Engine.neutral("collaborative", "principled", "measured", "semi-autonomous", "compromising"));
        engine.tickWith(Duration.ofHours(2), "mara", "note: mara talks about the beans", "mara talks about the beans", "I hear you.");
        engine.tick(Duration.ofHours(3));
        assertThat(engine.seamCalls()).containsKey("appraisal").doesNotContainKeys("regulation", "coping");
        assertThat(engine.prompt("mara")).contains("[DRIVES]");
    }

    @Test
    void theCommandRunsTheEmergentArmOnTheEngine(@TempDir Path tmp) throws IOException {
        Kit kit = KitTest.copy(tmp);
        Entry e = kit.entry("GB-002");
        String unmet = ENGINE.build(e, "unmet");
        var client = new RunnerTest.Scripted("scripted", system -> system.equals(unmet) ? "I go over to her. TALK" : "I take the ledger down. LEDGER", "scripted-1");
        var live = new Tck.Setup(name -> client, Tck.emergent(kit), true, 4, LocalDate.of(2030, 1, 2));

        assertThat(RunnerTest.command(kit, live, 0, "prompt", "GB-002", "emergent")).contains("### system, unmet\n\n" + unmet).contains("### user\n\n" + e.user());
        assertThat(RunnerTest.command(kit, live, 1, "prompt", "GB-003", "emergent")).contains("no emergent prompt for GB-003");
        assertThat(RunnerTest.command(kit, live, 0, "run", "GB-002", "emergent", "scripted", "48.4")).contains("TALK 20 against 0: pass");
        assertThat(client.calls).hasSize(40).allSatisfy(c -> assertThat(c[1]).isEqualTo(e.user()));
        Result row = Kit.open(kit.dir()).results("GB-002", Result.EMERGENT, "scripted-1").get(0);
        assertThat(row.roles()).containsEntry(Roles.CHARACTER, "scripted-1").containsEntry(Roles.ENGINE, Roles.SCRIPTED);
    }

    /** A prompt must reach the model as written: the engine's text has dashes that are not ASCII. */
    @Test
    void aPromptThatWouldBeAlteredOnItsWayIsRefused() {
        String prompt = ENGINE.build(Kit.open().entry("GB-002"), "unmet");
        assertThat(prompt.chars().anyMatch(c -> c > 127)).isTrue();
        assertThat(RealModel.argumentProblem(prompt, StandardCharsets.UTF_8)).isNull();
        assertThat(RealModel.argumentProblem(prompt, StandardCharsets.US_ASCII)).contains("into '?'").contains("LC_ALL=C.UTF-8");
        assertThat(RealModel.argumentProblem("plain", StandardCharsets.US_ASCII)).isNull();
    }

    private static String line(String prompt, String start) {
        List<String> lines = prompt.lines().filter(l -> l.startsWith(start)).toList();
        assertThat(lines).as(start).hasSize(1);
        return lines.get(0);
    }
}
