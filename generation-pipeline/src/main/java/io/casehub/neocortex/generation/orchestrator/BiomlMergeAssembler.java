package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.PeriodSpec;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BiomlMergeAssembler {

    private static final Pattern WHEN_PATTERN = Pattern.compile("(?m)^\\s+when:\\s*(.+)");

    public static String merge(String subject,
                               List<PeriodSpec> periods,
                               Map<String, List<String>> eventFragmentsByPeriod,
                               List<String> cognitiveFragments,
                               List<String> reflectionFragments,
                               List<String> relationshipFragments) {
        var sb = new StringBuilder();

        sb.append("@bioml\n");
        sb.append("  version: 1\n");
        sb.append("  subject: ").append(subject).append("\n");
        sb.append("  sources: orchestrated-seed\n");
        sb.append("  pipeline-status: seed: complete\n");
        sb.append("\n");

        for (PeriodSpec period : periods) {
            sb.append("@period ").append(period.id())
                    .append(" (").append(period.start()).append(" to ").append(period.end()).append(")\n");
            sb.append("  description: ").append(period.description()).append("\n");

            List<String> events = eventFragmentsByPeriod.getOrDefault(period.id(), List.of());
            List<String> sorted = sortEventsByWhen(events);
            for (String eventFragment : sorted) {
                sb.append(indent(eventFragment, 2)).append("\n");
            }
        }

        for (String fragment : cognitiveFragments) {
            sb.append(fragment).append("\n");
        }

        for (String fragment : reflectionFragments) {
            sb.append(fragment).append("\n");
        }

        for (String fragment : relationshipFragments) {
            sb.append(fragment).append("\n");
        }

        return sb.toString();
    }

    private static List<String> sortEventsByWhen(List<String> eventFragments) {
        var withWhen = new ArrayList<>(eventFragments.stream()
                .map(f -> Map.entry(extractWhen(f), f))
                .toList());
        withWhen.sort(Comparator.comparing(Map.Entry::getKey));
        return withWhen.stream().map(Map.Entry::getValue).toList();
    }

    static String extractWhen(String fragment) {
        Matcher m = WHEN_PATTERN.matcher(fragment);
        if (m.find()) {
            return m.group(1).trim();
        }
        return "9999";
    }

    private static String indent(String text, int spaces) {
        String prefix = " ".repeat(spaces);
        var sb = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            if (!line.isBlank()) {
                sb.append(prefix).append(line);
            }
            sb.append("\n");
        }
        String result = sb.toString();
        if (result.endsWith("\n")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
