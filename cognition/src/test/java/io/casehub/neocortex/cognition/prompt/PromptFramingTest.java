package io.casehub.neocortex.cognition.prompt;

import io.casehub.neocortex.cognition.appraisal.AppraisalTickParticipant;
import io.casehub.neocortex.cognition.appraisal.ChannelWeightProfile;
import io.casehub.neocortex.cognition.appraisal.NoOpAppraisalStrategy;
import io.casehub.neocortex.cognition.appraisal.NoOpSalienceStrategy;
import io.casehub.neocortex.cognition.core.CognitionConfig;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Prompt sections describe the character's state; they do not instruct the actor or the model
 * (audit finding 16). Every preface, the preamble and the channel lines are rendered with state that
 * makes them appear, and every string literal in the prompt-rendering sources is scanned, so a new
 * instruction cannot slip in unnoticed.
 */
class PromptFramingTest {

    private static final CognitionRenderContext CTX = new CognitionRenderContext("a1", "t1", null);

    @Test
    void theInstructionPatternsCatchTheOldPrefaces() {
        // The checker itself: each of these was in the prompt before finding 16 was fixed.
        for (var old : List.of(
                "Consider this context in your response:",
                "The strongest drive should steer what you choose to talk about",
                "Adjust your tone and depth accordingly",
                "Foreground the channels marked below — let them shape your internal monologue",
                "- Foreground your somatic: physical sensations.",
                "Let these feelings color your response naturally:",
                "These are interaction strategies you have learned work well. Apply them:",
                "A quick scan for the socially relevant signal, then move.",
                "This is your current reality — do not comment on or explain it.",
                "Your emotional state colours how you respond — let it shape your tone and choices.",
                "formed from observation — act on them, update them when evidence contradicts.",
                "The urgency is real — act first, reflect later.",
                "Attention required:")) {
            assertThat(PromptFraming.instructionsIn(old)).as(old).isNotEmpty();
        }
        // ...and leaves description alone, including second person describing the character.
        for (var fine : List.of(
                "You feel strong fear. You want to get away from mara.",
                "Final exam has happened and you do not yet know how it went.",
                "Your belief that x pulls against your belief that y — they don't fit together.",
                "You keep coming back to this. Other thoughts won't stick.",
                "Avoids: \"basically\"")) {
            assertThat(PromptFraming.instructionsIn(fine)).as(fine).isEmpty();
        }
    }

    @Test
    void everyDirectivePrefaceDescribes() {
        for (var name : DirectiveSection.knownSections()) {
            var rendered = DirectiveSection.directiveFor(name);
            assertThat(PromptFraming.instructionsIn(rendered)).as(name + ": " + rendered).isEmpty();
        }
        var fallback = DirectiveSection.directiveFor("SomeHostSection");
        assertThat(PromptFraming.instructionsIn(fallback)).as(fallback).isEmpty();
    }

    @Test
    void aWrappedSectionRendersWithoutInstructions() {
        CognitionPromptRenderer host = c -> "Something is the case.";
        var wrapped = DirectiveSection.wrap(host).render(CTX);
        assertThat(wrapped).contains("Something is the case.");
        assertThat(PromptFraming.instructionsIn(wrapped)).isEmpty();
    }

    @Test
    void thePreambleDescribes() {
        var preamble = CognitivePreambleGenerator.generate(CognitionConfig.all());
        assertThat(preamble).startsWith("You have an inner life.");
        assertThat(PromptFraming.instructionsIn(preamble)).as(preamble).isEmpty();
    }

    @Test
    void channelLinesDescribe() {
        for (var w : List.of(new ChannelWeightProfile(0.35, 0.10, 0.15, 0.40),
                             new ChannelWeightProfile(0.10, 0.40, 0.35, 0.15))) {
            var rendered = new ChannelEmphasisPromptSection(participantReturning(w)).render(CTX);
            assertThat(rendered).isNotNull();
            assertThat(PromptFraming.instructionsIn(rendered)).as(rendered).isEmpty();
            var wrapped = DirectiveSection.wrap(new ChannelEmphasisPromptSection(participantReturning(w))).render(CTX);
            assertThat(PromptFraming.instructionsIn(wrapped)).as(wrapped).isEmpty();
        }
    }

    @Test
    void noStringLiteralInThePromptSourcesInstructs() throws IOException {
        var found = new ArrayList<String>();
        for (var file : promptSources()) {
            String src = Files.readString(file);
            Matcher m = LITERAL.matcher(src);
            while (m.find()) {
                String lit = m.group(1).replace("\\n", "\n");
                for (var hit : PromptFraming.instructionsIn(lit)) {
                    found.add(file.getFileName() + ": \"" + lit.strip() + "\" (" + hit + ")");
                }
            }
        }
        assertThat(found).isEmpty();
    }

    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)*)\"");

    /** Every class that renders text the actor sees: the prompt package and every *PromptSection. */
    private static List<Path> promptSources() throws IOException {
        var root = Path.of("src/main/java/io/casehub/neocortex/cognition");
        assertThat(root).isDirectory();
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> p.getParent().getFileName().toString().equals("prompt")
                                 || p.getFileName().toString().endsWith("PromptSection.java"))
                    // the checker itself holds the patterns as literals
                    .filter(p -> !p.getFileName().toString().equals("PromptFraming.java"))
                    .sorted()
                    .toList();
        }
    }

    private static AppraisalTickParticipant participantReturning(@Nullable ChannelWeightProfile weights) {
        return new AppraisalTickParticipant(new NoOpSalienceStrategy(), new NoOpAppraisalStrategy(),
                                            null, null, null, CognitionConfig.none()) {
            @Override
            public Optional<ChannelWeightProfile> currentChannelWeights(String agentId, String tenantId) {
                return Optional.ofNullable(weights);
            }
        };
    }
}
