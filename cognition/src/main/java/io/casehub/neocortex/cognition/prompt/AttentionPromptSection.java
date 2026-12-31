package io.casehub.neocortex.cognition.prompt;

import io.casehub.neocortex.mindmap.AttentionBriefing;
import io.casehub.neocortex.mindmap.AttentionSignal;
import io.casehub.neocortex.mindmap.SignalCategory;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.stream.Collectors;

public class AttentionPromptSection implements CognitionPromptRenderer {

    private final AttentionBriefing briefing;

    public AttentionPromptSection(AttentionBriefing briefing) {
        this.briefing = briefing;
    }

    @Override
    public @Nullable String render(CognitionRenderContext context) {
        var signals = briefing.signals();
        if (signals.isEmpty()) return null;
        // A thing the agent has turned away from (coping by no longer watching a threat) has not caught its
        // attention, whatever else reported it: it is described as turned away from, and only there.
        var turnedFrom = signals.stream().filter(s -> s.category() == SignalCategory.COPING_SUPPRESS).toList();
        var names = turnedFrom.stream().map(AttentionPromptSection::key).collect(Collectors.toSet());
        var caught = signals.stream().filter(s -> !names.contains(key(s))).toList();

        var sb = new StringBuilder();
        if (!caught.isEmpty()) {sb.append("What has caught your attention:");}
        for (var signal : caught) {
            sb.append("\n- [").append(signal.category().name()).append("] ")
              .append(signal.sourceName());
            if (signal.significance() > 0) {
                sb.append(" (").append(String.format("%.2f", signal.significance())).append(")");
            }
            sb.append(": ").append(signal.reason());
        }
        if (!turnedFrom.isEmpty()) {
            if (!caught.isEmpty()) {sb.append("\n\n");}
            sb.append("What you have turned your attention away from:");
            for (var signal : turnedFrom) {
                sb.append("\n- ").append(signal.sourceName());
                if (signal.reason() != null && !signal.reason().isBlank()) {sb.append(": ").append(signal.reason());}
            }
        }
        return sb.toString();
    }

    private static String key(AttentionSignal signal) {
        return signal.sourceName() == null ? "" : signal.sourceName().strip().toLowerCase(Locale.ROOT);
    }
}
