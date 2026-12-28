package io.casehub.neocortex.generation.orchestrator;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class EventCondenser {

    private static final Pattern FELT_PATTERN = Pattern.compile("felt:\\s*(.+)");
    private static final Pattern PATTERN_PATTERN = Pattern.compile("pattern:\\s*(.+)");
    private static final Pattern MECHANISM_PATTERN = Pattern.compile("mechanism:\\s*(.+)");

    public static String condense(EventSkeleton skeleton, String proseOutput) {
        var sb = new StringBuilder();
        sb.append("event:").append(skeleton.id())
                .append(" | ").append(skeleton.when() != null ? skeleton.when() : "?")
                .append(" | ").append(skeleton.description()).append("\n");

        sb.append("  participants: ");
        sb.append(String.join(", ", skeleton.participantRefs()
                .stream().map(ref -> ref + " (participant)").toList()));
        sb.append("\n");

        List<String> feltItems = extractAll(proseOutput, FELT_PATTERN);
        String firstPattern = extractFirst(proseOutput, PATTERN_PATTERN);
        String firstMechanism = extractFirst(proseOutput, MECHANISM_PATTERN);

        if (!feltItems.isEmpty() || firstPattern != null || firstMechanism != null) {
            sb.append("  psych:");
            if (!feltItems.isEmpty()) {
                List<String> topFelt = feltItems.stream()
                        .flatMap(f -> splitCommaSeparated(f).stream())
                        .limit(3)
                        .toList();
                sb.append(" felt:").append(String.join(", ", topFelt));
            }
            if (firstPattern != null) {
                sb.append(" | pattern:").append(firstPattern.trim());
            }
            if (firstMechanism != null) {
                sb.append(" | mechanism:").append(firstMechanism.trim());
            }
            sb.append("\n");
        }

        return sb.toString();
    }

    private static List<String> extractAll(String text, Pattern pattern) {
        List<String> results = new ArrayList<>();
        Matcher m = pattern.matcher(text);
        while (m.find()) results.add(m.group(1).trim());
        return results;
    }

    private static String extractFirst(String text, Pattern pattern) {
        Matcher m = pattern.matcher(text);
        return m.find() ? m.group(1).trim() : null;
    }

    private static List<String> splitCommaSeparated(String value) {
        List<String> items = new ArrayList<>();
        for (String item : value.split(",")) {
            String trimmed = item.trim();
            if (!trimmed.isEmpty()) items.add(trimmed);
        }
        return items;
    }
}
