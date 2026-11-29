package io.casehub.neocortex.cognition.prompt;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Text sent to a sub-model carries no author–year citations. A model does not need a citation to
 * follow a rule, and a citation that does not support the rule is a false statement in the prompt
 * (citation audit 2026-11-29). Sources belong in Javadoc, where they can be labelled.
 *
 * <p>Scans every string literal, text blocks included, in the regulation and coping generation
 * phases and in every other class of this module that builds a sub-model prompt
 * ({@code *GenerationPhase}, {@code Llm*}).
 */
class PromptCitationTest {

    /** Author, optional "et al." or "& Author", then a year: "Gross 1998", "Webb et al. 2012", "Gross & John (2003)". */
    static final Pattern CITATION = Pattern.compile(
            "\\b\\p{Lu}[\\p{L}'\\-]+(?: et al\\.?| (?:&|and) \\p{Lu}[\\p{L}'\\-]+)?,? \\(?(?:19|20)\\d{2}[a-z]?\\b");

    private static final Pattern TEXT_BLOCK = Pattern.compile("\"\"\"(.*?)\"\"\"", Pattern.DOTALL);
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)*)\"");
    private static final Pattern LINE_COMMENT = Pattern.compile("//[^\\n]*");
    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

    private static final Path ROOT = Path.of("src/main/java/io/casehub/neocortex/cognition");

    @Test
    void thePatternCatchesTheOldCitations() {
        for (var old : List.of(
                "Strategy selection factors (Petter et al. 2025):",
                "Shame compounding (Gross & John 2003): ",
                "Pure suppression leaves the self-evaluation unaddressed (Webb et al. 2012). ",
                "The 16 EMA coping strategies (Marsella & Gratch 2009), by mental representation:",
                "Coping tendencies (personality-derived, Connor-Smith & Flachsbart 2007):",
                "The five regulation strategies (Gross 1998 process model):",
                "Avoidant shame response (Nathanson 1992 compass of shame): ")) {
            assertThat(CITATION.matcher(old).find()).as(old).isTrue();
        }
        for (var fine : List.of(
                "Current emotions (post-appraisal):",
                "planful: strong (0.80)",
                "The five regulation strategies (process model):",
                "Cognitive load: HIGH")) {
            assertThat(CITATION.matcher(fine).find()).as(fine).isFalse();
        }
    }

    @Test
    void theRegulationAndCopingPhasesAreScanned() throws IOException {
        assertThat(promptSources()).extracting(p -> p.getFileName().toString())
                .contains("EmotionRegulationGenerationPhase.java", "CopingGenerationPhase.java");
    }

    @Test
    void noPromptLiteralCarriesAnAuthorYearCitation() throws IOException {
        var found = new ArrayList<String>();
        for (var file : promptSources()) {
            for (var lit : literals(Files.readString(file))) {
                Matcher m = CITATION.matcher(lit);
                while (m.find()) {
                    found.add(file.getFileName() + ": " + m.group());
                }
            }
        }
        assertThat(found).isEmpty();
    }

    private static List<String> literals(String src) {
        var out = new ArrayList<String>();
        Matcher tb = TEXT_BLOCK.matcher(src);
        while (tb.find()) {
            out.add(tb.group(1));
        }
        String rest = TEXT_BLOCK.matcher(src).replaceAll("");
        rest = BLOCK_COMMENT.matcher(LINE_COMMENT.matcher(rest).replaceAll("")).replaceAll("");
        Matcher m = LITERAL.matcher(rest);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    private static List<Path> promptSources() throws IOException {
        assertThat(ROOT).isDirectory();
        try (Stream<Path> s = Files.walk(ROOT)) {
            return s.filter(p -> {
                        String n = p.getFileName().toString();
                        return n.endsWith("GenerationPhase.java") || (n.startsWith("Llm") && n.endsWith(".java"));
                    })
                    .sorted()
                    .toList();
        }
    }
}
