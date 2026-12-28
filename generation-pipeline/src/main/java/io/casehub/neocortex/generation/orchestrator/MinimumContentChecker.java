package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.bioml.BiomlBlock;
import io.casehub.neocortex.generation.bioml.BiomlDocument;
import io.casehub.neocortex.generation.bioml.BiomlParser;

import java.util.regex.Pattern;

public class MinimumContentChecker {

    private static final Pattern FELT_PATTERN = Pattern.compile("(?m)^\\s+felt:\\s*\\S");
    private static final Pattern TARGET_PATTERN = Pattern.compile("(?m)^\\s+target:\\s*\\S");
    private static final Pattern TYPE_PATTERN = Pattern.compile("(?m)^\\s+type:\\s*\\S");

    public static ContentCheckResult check(String fragment, String contentType) {
        if (fragment == null || fragment.isBlank()) {
            return ContentCheckResult.fail("empty fragment");
        }
        return switch (contentType) {
            case "event" -> checkEvent(fragment);
            case "goal" -> checkCognitive(fragment, "goal");
            case "belief" -> checkBelief(fragment);
            case "fear" -> checkCognitive(fragment, "fear");
            case "reflection" -> checkCognitive(fragment, "reflection");
            case "relationship" -> checkRelationship(fragment);
            default -> ContentCheckResult.PASS;
        };
    }

    private static ContentCheckResult checkEvent(String fragment) {
        try {
            String wrapped = FragmentWrapper.wrap(fragment, "check");
            BiomlDocument doc = BiomlParser.parse(wrapped);
            if (doc.periods().isEmpty() || doc.periods().get(0).events().isEmpty()) {
                return ContentCheckResult.fail("no parseable event block");
            }
            BiomlBlock.Event event = doc.periods().get(0).events().get(0);
            if (event.participants().isEmpty()) {
                return ContentCheckResult.fail("event has no participants");
            }
            boolean anyFelt = event.participants().stream()
                    .anyMatch(p -> p.psychBlocks().stream()
                            .anyMatch(ps -> !ps.felt().isEmpty()));
            if (!anyFelt) {
                return ContentCheckResult.fail("no participant has felt items");
            }
            return ContentCheckResult.PASS;
        } catch (Exception e) {
            return ContentCheckResult.fail("parse error: " + e.getMessage());
        }
    }

    private static ContentCheckResult checkCognitive(String fragment, String expectedKind) {
        try {
            String wrapped = FragmentWrapper.wrap(fragment, "check");
            BiomlDocument doc = BiomlParser.parse(wrapped);
            if (doc.cognitiveEntries().isEmpty()) {
                return ContentCheckResult.fail("no parseable " + expectedKind + " block");
            }
            BiomlBlock.Cognitive entry = doc.cognitiveEntries().get(0);
            if (entry.content().isBlank()) {
                return ContentCheckResult.fail(expectedKind + " has empty content");
            }
            if (entry.holder().isBlank()) {
                return ContentCheckResult.fail(expectedKind + " has empty holder");
            }
            return ContentCheckResult.PASS;
        } catch (Exception e) {
            return ContentCheckResult.fail("parse error: " + e.getMessage());
        }
    }

    private static ContentCheckResult checkBelief(String fragment) {
        try {
            String wrapped = FragmentWrapper.wrap(fragment, "check");
            BiomlDocument doc = BiomlParser.parse(wrapped);
            if (doc.cognitiveEntries().isEmpty()) {
                return ContentCheckResult.fail("no parseable belief block");
            }
            BiomlBlock.Cognitive entry = doc.cognitiveEntries().get(0);
            if (entry.content().isBlank()) {
                return ContentCheckResult.fail("belief has empty content");
            }
            if (entry.holder().isBlank()) {
                return ContentCheckResult.fail("belief has empty holder");
            }
            if (entry.confidence().isBlank()) {
                return ContentCheckResult.fail("belief has empty confidence");
            }
            return ContentCheckResult.PASS;
        } catch (Exception e) {
            return ContentCheckResult.fail("parse error: " + e.getMessage());
        }
    }

    private static ContentCheckResult checkRelationship(String fragment) {
        if (!TARGET_PATTERN.matcher(fragment).find()) {
            return ContentCheckResult.fail("relationship has no target");
        }
        if (!TYPE_PATTERN.matcher(fragment).find()) {
            return ContentCheckResult.fail("relationship has no type");
        }
        if (!FELT_PATTERN.matcher(fragment).find()) {
            return ContentCheckResult.fail("relationship has no felt items");
        }
        return ContentCheckResult.PASS;
    }
}
