package io.casehub.neocortex.generation.orchestrator;

public class InnerStateCondenser {

    public static String condense(InnerStateSkeleton skeleton) {
        var sb = new StringBuilder();
        sb.append(skeleton.type()).append(":").append(skeleton.id())
                .append(" | ").append(skeleton.content() != null ? skeleton.content() : "")
                .append(" | holder:").append(skeleton.holder() != null ? skeleton.holder() : "?")
                .append(" | scope:").append(skeleton.scope() != null ? skeleton.scope() : "unknown")
                .append("\n");

        if (!skeleton.relatedEventIds().isEmpty()) {
            sb.append("  related-events: ")
                    .append(String.join(", ", skeleton.relatedEventIds()))
                    .append("\n");
        }

        return sb.toString();
    }
}
