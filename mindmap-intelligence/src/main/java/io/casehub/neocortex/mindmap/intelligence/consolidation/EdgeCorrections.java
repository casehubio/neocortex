package io.casehub.neocortex.mindmap.intelligence.consolidation;

import java.util.List;

public record EdgeCorrections(List<CorrectionRule> rules) {

    public static final EdgeCorrections EMPTY = new EdgeCorrections(List.of());

    public record CorrectionRule(
            String matchType,
            String matchSource,
            String matchTarget,
            String matchTargetContains,
            String action,
            String newType
    ) {
        boolean matches(String edgeType, String sourceName, String targetName) {
            if (matchType != null && !matchType.equals(edgeType)) return false;
            if (matchSource != null && !matchSource.equals(sourceName)) return false;
            if (matchTarget != null && !matchTarget.equals(targetName)) return false;
            if (matchTargetContains != null
                    && (targetName == null || !targetName.contains(matchTargetContains)))
                return false;
            return true;
        }

        boolean isRetype() {
            return "retype".equals(action);
        }

        boolean isRemove() {
            return "remove".equals(action);
        }
    }
}
