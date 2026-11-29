package io.casehub.neocortex.cognition.longitudinal.realmodel;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks one raw appraisal reply against the schema {@code LlmAppraisalStrategy}'s system prompt asks for,
 * using the strategy's own extraction rule (first '{' to last '}'). Observation only; nothing here changes
 * what the strategy does with the reply.
 */
public final class ReplyAudit {

    public static final List<String> DIMS = List.of("relevance", "conduciveness", "controllability", "novelty",
            "urgency", "internal-standards", "external-standards", "self-agency", "other-agency");
    private static final Set<String> TENDENCIES = Set.of("approach", "avoidance", "attending", "rejection",
            "antagonism", "interruption", "submission", "dominance");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public record Result(boolean transportError, boolean jsonFound, boolean parsed, boolean hasDimensions,
                         List<String> missing, List<String> outOfRange, List<String> nonNumeric,
                         List<String> extraDims, boolean narrative, boolean textOutsideJson,
                         List<String> unknownTendencies, Map<String, Double> dims) {
        public boolean clean() {
            return !transportError && parsed && hasDimensions && missing.isEmpty() && outOfRange.isEmpty()
                   && nonNumeric.isEmpty() && narrative;
        }

        /** What the strategy does with it: EMPTY (no result), NO_DIMS (habituation only), DIMS (emotions mapped). */
        public String strategyOutcome() {
            if (transportError || !jsonFound || !parsed) {return "EMPTY";}
            return hasDimensions ? "DIMS" : "NO_DIMS";
        }
    }

    private ReplyAudit() {}

    public static Result audit(String reply) {
        var missing = new ArrayList<String>();
        var out = new ArrayList<String>();
        var nonNum = new ArrayList<String>();
        var extra = new ArrayList<String>();
        var unknownT = new ArrayList<String>();
        var dims = new LinkedHashMap<String, Double>();
        if (reply == null) {
            return new Result(true, false, false, false, missing, out, nonNum, extra, false, false, unknownT, dims);
        }
        int s = reply.indexOf('{'), e = reply.lastIndexOf('}');
        if (s < 0 || e <= s) {
            return new Result(false, false, false, false, missing, out, nonNum, extra, false, true, unknownT, dims);
        }
        boolean outside = !reply.substring(0, s).isBlank() || !reply.substring(e + 1).isBlank();
        JsonNode root;
        try {
            root = MAPPER.readTree(reply.substring(s, e + 1));
        } catch (Exception ex) {
            return new Result(false, true, false, false, missing, out, nonNum, extra, false, outside, unknownT, dims);
        }
        boolean narrative = root.hasNonNull("narrative") && !root.get("narrative").asText("").isBlank();
        var d = root.path("dimensions");
        boolean hasDims = d.isObject();
        if (hasDims) {
            for (var name : DIMS) {
                var v = d.get(name);
                if (v == null || v.isNull()) {missing.add(name); continue;}
                if (!v.isNumber()) {nonNum.add(name); continue;}
                double x = v.asDouble();
                dims.put(name, x);
                double lo = name.equals("conduciveness") ? -1.0 : 0.0;
                if (x < lo || x > 1.0) {out.add(name + "=" + x);}
            }
            d.fieldNames().forEachRemaining(n -> {if (!DIMS.contains(n)) {extra.add(n);}});
        }
        var t = root.path("action_targets");
        if (t.isObject()) {
            t.fieldNames().forEachRemaining(n -> {if (!TENDENCIES.contains(n.toLowerCase())) {unknownT.add(n);}});
        }
        return new Result(false, true, true, hasDims, missing, out, nonNum, extra, narrative, outside, unknownT, dims);
    }
}
