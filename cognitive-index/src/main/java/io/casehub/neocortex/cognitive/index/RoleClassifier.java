package io.casehub.neocortex.cognitive.index;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Map;

public final class RoleClassifier {

    private static final double STICKINESS_BONUS = 0.3;

    private final RoleHierarchy hierarchy;

    public RoleClassifier(RoleHierarchy hierarchy) {
        this.hierarchy = hierarchy;
    }

    public String classify(String currentRole, double trust, double intimacy,
                           double utility, double powerAsymmetry) {
        return classify(currentRole, trust, intimacy, utility, powerAsymmetry, Map.of());
    }

    public String classify(String currentRole, double trust, double intimacy,
                           double utility, double powerAsymmetry,
                           Map<String, Map<String, SignalCondition>> conditionOverrides) {
        var currentDef = hierarchy.resolve(currentRole);
        boolean currentIsAdversarial = hierarchy.hasTag(currentRole, "adversarial");

        if (currentIsAdversarial && currentDef != null) {
            var currentConditions = conditionOverrides.containsKey(currentRole)
                ? conditionOverrides.get(currentRole) : currentDef.conditions();
            if (!conditionsSatisfied(currentConditions, trust, intimacy, utility, powerAsymmetry)) {
                return "stranger";
            }
        }

        double[] signals = {trust, intimacy, utility, powerAsymmetry};
        var candidates = new ArrayList<ScoredCandidate>();

        for (var def : hierarchy.allRoles()) {
            if ("person".equals(def.name())) continue;

            var conditions = conditionOverrides.containsKey(def.name())
                ? conditionOverrides.get(def.name())
                : def.conditions();

            if (!conditionsSatisfied(conditions, trust, intimacy, utility, powerAsymmetry)) {
                continue;
            }

            if (!hierarchy.children(def.name()).isEmpty()) {
                boolean anyChildMatches = false;
                for (var childName : hierarchy.children(def.name())) {
                    var childDef = hierarchy.resolve(childName);
                    if (childDef != null) {
                        var childConditions = conditionOverrides.containsKey(childName)
                            ? conditionOverrides.get(childName)
                            : childDef.conditions();
                        if (conditionsSatisfied(childConditions, trust, intimacy,
                                                utility, powerAsymmetry)) {
                            anyChildMatches = true;
                            break;
                        }
                    }
                }
                if (anyChildMatches) continue;
            }

            if (currentIsAdversarial && hierarchy.hasTag(def.name(), "in-group")) {
                continue;
            }

            double tightness = computeTightness(conditions, trust, intimacy, utility, powerAsymmetry);
            candidates.add(new ScoredCandidate(def, tightness));
        }

        if (candidates.isEmpty()) return currentRole;

        var currentTags = currentDef != null ? currentDef.tags() : java.util.Set.<String>of();

        double bestScore = Double.NEGATIVE_INFINITY;
        ScoredCandidate best = null;
        double secondBest = Double.NEGATIVE_INFINITY;

        for (var candidate : candidates) {
            var candTags = candidate.def.tags();
            double tagProx;
            if (!currentTags.isEmpty() && candTags.containsAll(currentTags)) {
                tagProx = 1.0;
            } else {
                tagProx = hierarchy.tagOverlap(currentRole, candidate.def.name());
            }

            double sticky = candidate.def.name().equals(currentRole) ? STICKINESS_BONUS : 0.0;
            double score = candidate.tightness + 0.5 * tagProx + sticky;

            if (score > bestScore) {
                secondBest = bestScore;
                bestScore = score;
                best = candidate;
            } else if (score > secondBest) {
                secondBest = score;
            }
        }

        if (best == null) return currentRole;
        if (best.def.name().equals(currentRole)) return currentRole;

        double hysteresis = currentDef != null ? currentDef.hysteresis() : 0.1;
        if (bestScore - secondBest < hysteresis) {
            if (hierarchy.depth(best.def.name()) > hierarchy.depth(currentRole)) {
                return best.def.name();
            }
            return currentRole;
        }

        return best.def.name();
    }

    private double computeTightness(Map<String, SignalCondition> conditions,
                                     double trust, double intimacy,
                                     double utility, double powerAsymmetry) {
        if (conditions.isEmpty()) return 0.0;
        double totalOvershoot = 0.0;
        for (var entry : conditions.entrySet()) {
            double value = signalValue(entry.getKey(), trust, intimacy, utility, powerAsymmetry);
            var cond = entry.getValue();
            if (cond.min() != null) totalOvershoot += Math.max(0, value - cond.min());
            if (cond.max() != null) totalOvershoot += Math.max(0, cond.max() - value);
        }
        return conditions.size() / (1.0 + totalOvershoot);
    }

    private boolean conditionsSatisfied(Map<String, SignalCondition> conditions,
                                         double trust, double intimacy,
                                         double utility, double powerAsymmetry) {
        if (conditions.isEmpty()) return true;
        for (var entry : conditions.entrySet()) {
            double value = signalValue(entry.getKey(), trust, intimacy, utility, powerAsymmetry);
            if (!entry.getValue().isSatisfied(value)) return false;
        }
        return true;
    }

    private static double signalValue(String name, double trust, double intimacy,
                                       double utility, double powerAsymmetry) {
        return switch (name) {
            case "trust" -> trust;
            case "intimacy" -> intimacy;
            case "utility" -> utility;
            case "powerAsymmetry" -> powerAsymmetry;
            default -> 0.0;
        };
    }

    private record ScoredCandidate(RoleDefinition def, double tightness) {}
}
