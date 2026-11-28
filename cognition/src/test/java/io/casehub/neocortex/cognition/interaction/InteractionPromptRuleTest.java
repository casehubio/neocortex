package io.casehub.neocortex.cognition.interaction;

import io.casehub.neocortex.cognition.drive.CuriosityChannel;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import static io.casehub.neocortex.cognition.interaction.InteractionHarness.APOLOGY;
import static io.casehub.neocortex.cognition.interaction.InteractionHarness.DEMAND;
import static io.casehub.neocortex.cognition.interaction.InteractionHarness.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

/** The section states what is so; it never tells the actor what to do or how to speak. */
class InteractionPromptRuleTest {

    private static final List<String> BANNED = List.of(
            "you should", "you must", "you need to", "you ought", "try to", "make sure", "remember to",
            "be sure", "don't", "do not", "avoid", "respond", "reply", "answer with", "speak", "tone",
            "please", "consider", "let ", "instead", "keep calm", "stay ");

    /** Sentences may open only with a subject, never with a verb. */
    private static final Pattern ALLOWED_OPENER = Pattern.compile(
            "^(You|Your|This|Things|The|Some|Going|bob|carol|dave)\\b.*");

    private static List<String> renderedStates() {
        var out = new ArrayList<String>();
        var pestered = new InteractionHarness();
        for (int i = 0; i < 10; i++) {
            pestered.turn("alice", "bob", DEMAND);
            if (i % 2 == 0) {pestered.core.recordInteraction("alice", TENANT, "bob", DEMAND, "It is due on Friday.");}
            out.add(pestered.section("alice"));
        }
        pestered.turn("alice", "bob", APOLOGY);
        out.add(pestered.section("alice"));
        pestered.turn("alice", "carol", "Good morning.");
        out.add(pestered.section("alice"));
        pestered.clock.advance(Duration.ofHours(3));
        out.add(pestered.section("alice"));

        var tangents = new InteractionHarness();
        tangents.core.setConversationTopic("alice", TENANT, "bob", "the budget forecast");
        tangents.dynamics.setCuriosity(a -> new CuriosityChannel(CuriosityChannel.HedonicType.I_TYPE, 0.5,
                                                                 CuriosityChannel.FocusType.DIVERSIVE, 0.5));
        for (int i = 0; i < 6; i++) {
            tangents.turn("alice", "bob", "The weather is mild today.");
            out.add(tangents.section("alice"));
        }
        var hostile = new InteractionHarness(new InteractionHarness.Options().profile(InteractionHarness.hostile("alice")));
        for (int i = 0; i < 6; i++) {
            hostile.turn("alice", "bob", i % 2 == 0 ? DEMAND : "That is an insult, honestly.");
            out.add(hostile.section("alice"));
        }
        return out.stream().filter(s -> s != null && !s.isBlank()).toList();
    }

    @Test
    void everyRenderedStateIsDescriptionOnly() {
        var states = renderedStates();
        assertThat(states).hasSizeGreaterThan(10);
        for (var text : states) {
            var lower = text.toLowerCase(Locale.ROOT);
            for (var banned : BANNED) {
                assertThat(lower).as("banned phrase '%s' in: %s", banned, text).doesNotContain(banned);
            }
            for (var sentence : text.split("(?<=[.!?])\\s+")) {
                assertThat(sentence.trim()).as("sentence opener in: %s", text).matches(ALLOWED_OPENER);
                assertThat(sentence).as("no exclamations or questions").doesNotContain("!").doesNotContain("?");
            }
        }
    }

    @Test
    void theFourthAskIsDescribedAsStateAfterTwoAnswers() {
        var h = new InteractionHarness();
        for (int i = 0; i < 4; i++) {
            h.turn("alice", "bob", DEMAND);
            if (i < 2) {h.core.recordInteraction("alice", TENANT, "bob", DEMAND, "It is due on Friday.");}
        }
        var text = h.section("alice");
        System.out.println("[temporal] section after four asks: " + text);
        assertThat(text).contains("This is the fourth time bob has asked this.")
                        .contains("You have answered twice.")
                        .containsPattern("Your patience with bob is (running low|nearly gone)");
    }
}
