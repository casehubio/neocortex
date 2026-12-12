package io.casehub.neocortex.mindmap.intelligence;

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
 * No string this module produces names a theory's owner or its initials, or carries an author-year citation.
 * The module's strings reach a sub-model two ways: as prompt text, and as the text of a memory or node that
 * is recalled into a prompt later. Sources belong in Javadoc. Every string literal of the module is scanned
 * (text blocks included); the patterns are those of the cognition module's prompt scan.
 */
class NoCitationInTextTest {

    static final Pattern CITATION = Pattern.compile(
            "\\b\\p{Lu}[\\p{L}'\\-]+(?: et al\\.?| (?:&|and) \\p{Lu}[\\p{L}'\\-]+)?,? \\(?(?:19|20)\\d{2}[a-z]?\\b");

    static final Pattern OWNER_LABEL = Pattern.compile(
            "\\b(?:Frijda|Scherer|Lazarus|Folkman|Ortony|Clore|Marsella|Gratch|Mehrabian|Plutchik|Ekman|Mischel|Shoda"
            + "|Bandura|Bowlby|Nathanson|Carver|Damasio|Kahneman|Tversky|Gebhard|OCC|SEC|SECs|EMA|ALMA|CARMA)\\b");

    private static final Pattern TEXT_BLOCK = Pattern.compile("\"\"\"(.*?)\"\"\"", Pattern.DOTALL);
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\\\n]|\\\\.)*)\"");
    private static final Pattern LINE_COMMENT = Pattern.compile("//[^\\n]*");
    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

    private static final Path ROOT = Path.of("src/main/java/io/casehub/neocortex/mindmap/intelligence");

    @Test
    void thePatternsCatchALabelAndACitation() {
        assertThat(OWNER_LABEL.matcher("OCC emotion: FEAR").find()).isTrue();
        assertThat(OWNER_LABEL.matcher("Emotion: FEAR").find()).isFalse();
        assertThat(CITATION.matcher("A rule (Author et al. 2001):").find()).isTrue();
        assertThat(CITATION.matcher("planful: strong (0.80)").find()).isFalse();
        assertThat(literals("class A { String a = \"one\"; /* \"no\" */ String b = \"\"\"\n two\"\"\"; } // \"three\""))
                .containsExactlyInAnyOrder("one", "\n two");
    }

    @Test
    void theClassesThatWriteRecalledTextAreScanned() throws IOException {
        assertThat(sources()).extracting(p -> p.getFileName().toString())
                .contains("GoalAffectPhase.java", "DriveDescriptionGenerationPhase.java");
    }

    @Test
    void noStringNamesATheoryOwnerOrItsInitials() throws IOException {
        assertThat(hits(OWNER_LABEL)).isEmpty();
    }

    @Test
    void noStringCarriesAnAuthorYearCitation() throws IOException {
        assertThat(hits(CITATION)).isEmpty();
    }

    private static List<String> hits(Pattern pattern) throws IOException {
        var found = new ArrayList<String>();
        for (var file : sources()) {
            for (var lit : literals(Files.readString(file))) {
                Matcher m = pattern.matcher(lit);
                while (m.find()) {
                    found.add(file.getFileName() + ": " + m.group() + " in \"" + lit.strip().lines().findFirst().orElse("") + "\"");
                }
            }
        }
        return found;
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

    private static List<Path> sources() throws IOException {
        assertThat(ROOT).isDirectory();
        try (Stream<Path> s = Files.walk(ROOT)) {
            return s.filter(p -> p.getFileName().toString().endsWith(".java")).sorted().toList();
        }
    }
}
