package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs after every other class of the module (class order by {@code @Order}, see
 * {@code junit-platform.properties}) and writes {@code target/longitudinal/host-path-comparison.md}: for
 * each scenario run in both assemblies ({@link HostPath}), its headline numbers hand-built against host path,
 * how many lines of its printed report differ, and the host-path journal totals that say which subsystem
 * was active on the host path only. Reads only what the scenarios wrote; asserts nothing about the numbers.
 * Skips itself when the scenarios did not run in this JVM (a single-class run).
 */
@Order(Integer.MAX_VALUE)
class HostPathComparisonTest {

    static final Path DIR = Path.of("target", "longitudinal");

    /** Columns compared at the last row, and the extreme compared over the run. */
    static final List<String> HEADLINE = List.of("P", "A", "D", "peak_intensity", "reg_after", "drive_composite",
            "drive_curiosity", "sb_breadth", "pool", "um_trust", "um_familiarity", "um_wariness", "tom_distressed",
            "sit_stress", "hab_max_count", "model_calls", "memories", "caps_sum_w", "caps_max_w",
            "experiences", "retired", "cognitive_nodes", "behavioral_nodes", "all_nodes");

    /** Journal hops shown in the attribution column (the rest are listed by count only). */
    static final List<String> ATTRIBUTING = List.of("mood.bias", "goal-emotion", "anticipation.pull", "social.exposure",
            "interaction-dynamics", "mood.signal", "mood.push", "regulation.outcome", "relational.schema", "caps.learning",
            "reply.", "appraisal.interaction-amplify");

    /** Differences smaller than this (on non-integer numbers) are counted, not listed. */
    static final double SHOWN = 0.005;

    /**
     * The cause of each scenario's differences, from single-subsystem ablations: every host-path scenario was
     * rerun with {@code -Dlongitudinal.host.without=<addition>} for each of the ten host-path additions, and a
     * difference is attributed to the addition whose removal closes it (brings the host number back to the
     * hand-built one). The mechanism named after the attribution is read from the journal totals below it.
     * Additions that closed nothing anywhere: social inference, cognitive goals and the goal-emotion bridge,
     * curiosity, sub-thoughts, deterministic ids, cache eviction (after the two eviction fixes).
     */
    static final Map<String, String> ATTRIBUTION = Map.ofEntries(
            Map.entry("S01IdleTest", "none; nothing happens, and nothing the host path adds acts on an idle agent."),
            Map.entry("S02SteadyStreamTest", "interaction dynamics (every listed difference closes without it). "
                    + "Irritation sets a standing mood bias (mood.bias[interaction-irritation]: P down, A and D up) and "
                    + "amplifies the felt appraisal of each negative exchange (appraisal.interaction-amplify), so the "
                    + "negative streams reach deeper P and higher A and peak intensity. In the regulated stream the "
                    + "amplified emotions reach coping's threshold, and coping takes the episode when it finds "
                    + "something to work on (EmotionRegulationTickParticipant), so the coping path runs instead "
                    + "(reply.coping: the 297 extra model calls) and the regulation path that teaches CAPS runs 3 "
                    + "times (regulation.outcome x3; FINDING capsWeightsConverge). On the positive stream the same exchange is repeated (sameActRun up to "
                    + "12) and P, A peak lower."),
            Map.entry("S03AlternatingTest", "interaction dynamics for the mood extremes (the negative half is "
                    + "amplified and leaves an irritation bias) and for the balance: |mean P| over the stream is 0.166 "
                    + "against |mean| < 0.1 (FINDING equalAndOppositeEventsBalance). The final wariness (+0.126) closes without the host appraisal "
                    + "(relationship history declared to the appraisal). Final trust (-0.055) closes with no single "
                    + "addition removed: it is the joint effect of the host appraisal and interaction dynamics."),
            Map.entry("S04ShockRecoveryTest", "interaction dynamics: the shock is amplified (situational stress peak "
                    + "+0.061) and mood takes longer to come back (P at baseline 80 minutes after the shock against "
                    + "72, A 88 against 82; the printed recovery lines). Before the recoveries list was cleared "
                    + "between the two runs, the host-path tests read the hand-built recoveries."),
            Map.entry("S05RepetitionTest", "interaction dynamics: the repeated insult sensitises instead of "
                    + "habituating (peak at the 50th 0.4976 against < 0.02), so every insult is regulated and the "
                    + "effort does not fall (three FINDINGs). This is the wired behaviour S05b documents."),
            Map.entry("S05bRepetitionWithInteractionDynamicsTest", "none: the scenario chooses interaction dynamics "
                    + "itself in both assemblies, and the host path's other additions change nothing here."),
            Map.entry("S06TwoAgentIsolationTest", "interaction dynamics (ben's aversive stream amplified, ava's "
                    + "mild positive one peaks lower, as in S02). Isolation holds on the host path after the two "
                    + "eviction fixes; before them ben's appraisal and irritation state were evicted while he was "
                    + "still ticking, at a time set by ava's ticks."),
            Map.entry("S07PersonalityContrastTest", "interaction dynamics, for every profile and stream, as in S02 "
                    + "(negative, repeated and shock streams amplified; positive stream peaks lower)."),
            Map.entry("S07bSustainedProvocationTest", "none: the scenario chooses interaction dynamics itself."),
            Map.entry("S08LearningTest", "interaction dynamics: the regulation-learning stream ends at P -0.49 "
                    + "instead of -0.20, A +0.61 instead of +0.18, with the irritation bias active; CAPS weight sum "
                    + "ends 0.38 lower."),
            Map.entry("S09ConsolidationTest", "cognitive profile and domain activation: the builder registers "
                    + "domain activation's experience reader with a 7-day window, so hygiene retires nothing in the "
                    + "scenario's span (210 kept, 0 retired, against 80 and 130; FINDING)."),
            Map.entry("S10RelationshipArcTest", "interaction dynamics for mood (the friendly phase peaks at P 0.185 "
                    + "against 0.201: FINDING friendshipBuildsFamiliarityAndWarmMood) and the trust minimum; the "
                    + "host appraisal for the final trust (+0.056): with the relationship history declared, repair "
                    + "is not discounted by wariness (the S10b declared case)."),
            Map.entry("S10bRelationshipHistoryOnceTest", "interaction dynamics: the appraised size of the repair "
                    + "is no longer the scripted size, so the closed-form expectations miss by 0.0016 to 0.0075 "
                    + "(three FINDINGs). The scenario sets the declaration explicitly on both paths."),
            Map.entry("S11PromptOverTimeTest", "no recorded numbers. The rendered prompt is larger on the host path "
                    + "(s05 at row 9: 2052 characters against 1527) because the host-path subsystems add sections "
                    + "(InteractionDynamicsPromptSection among them) and more sections vary over the run."),
            Map.entry("S12AnticipationTest", "none in the headline numbers: every variant chooses interaction "
                    + "dynamics and anticipation itself. Before the scenario said so explicitly, the host path wired a "
                    + "second anticipation participant on top of the scenario's own (13 extra memories in A, B, C and "
                    + "E) and one into D, which is meant to have none. The 5 differing report lines are the state "
                    + "census (the host path holds more kinds of per-agent state)."),
            Map.entry("S13ExperienceHygieneTest", "cognitive profile and domain activation for the experience count "
                    + "(1008 kept after a week, against 240: FINDING), as in S09; interaction dynamics for the mood "
                    + "minimum."),
            Map.entry("S14ReactionSizeTest", "the host appraisal (relationship history declared): trust +0.064 and "
                    + "wariness +0.070 at the end."),
            Map.entry("S15HabitDynamicsTest", "no recorded numbers; all assertions pass on both paths."),
            Map.entry("S16ImplementationIntentionTest", "no recorded numbers; all assertions pass on both paths."),
            Map.entry("S17HabitFingerprintValidationTest", "no recorded numbers; all assertions pass on both paths."),
            Map.entry("S18OutcomeFeedbackTest", "no recorded numbers; all assertions pass on both paths."));

    @Test
    void writeTheComparison() throws IOException {
        List<Path> journals;
        try (Stream<Path> s = Files.exists(DIR) ? Files.list(DIR) : Stream.empty()) {
            journals = s.filter(p -> p.getFileName().toString().endsWith("-host-journal.txt")).sorted().toList();
        }
        org.junit.jupiter.api.Assumptions.assumeFalse(journals.isEmpty(), "no host-path scenario ran in this JVM");
        var md = new StringBuilder("# Host path against hand-built assembly\n\n"
                + "Generated by `HostPathComparisonTest` from the reports in `target/longitudinal`. For each scenario: the "
                + "headline numbers that differ (last row; `min`/`max` = over the run), the number of report lines that "
                + "differ, and the host-path journal totals (signal hops seen only where the host-path subsystems run). "
                + "CSV values are printed to four decimals, so differences below 1e-4 do not show.\n");
        for (var j : journals) {
            var lines = Files.readAllLines(j, StandardCharsets.UTF_8);
            String scenario = lines.get(0).substring("scenario ".length());
            List<String> csvs = lines.get(1).length() > 4 ? List.of(lines.get(1).substring(4).split(" ")) : List.of();
            md.append("\n## ").append(scenario).append("\n\n");
            md.append("Report lines differing: ").append(reportDiff(scenario)).append("\n\n");
            var rows = new ArrayList<String>();
            int same = 0, small = 0;
            for (var csv : csvs) {
                var a = read(DIR.resolve(csv + ".csv"));
                var b = read(DIR.resolve(csv + "-host.csv"));
                if (a == null || b == null) {
                    rows.add("| " + csv + " | (missing " + (a == null ? "hand-built" : "host") + " CSV) | | | |");
                    continue;
                }
                for (var c : HEADLINE) {
                    if (!a.containsKey(c) || !b.containsKey(c)) {continue;}
                    for (var stat : stats(c)) {
                        double x = stat(a.get(c), stat), y = stat(b.get(c), stat);
                        if (Double.isNaN(x) && Double.isNaN(y)) {continue;}
                        if (Math.abs(x - y) < 5e-5) {same++; continue;}
                        if (Math.abs(x - y) < SHOWN && x != Math.rint(x)) {small++; continue;}
                        rows.add(String.format(Locale.ROOT, "| %s | %s%s | %s | %s | %s |", csv, c,
                                               stat.equals("last") ? "" : " (" + stat + ")", fmt(x), fmt(y), fmt(y - x)));
                    }
                }
                int other = 0;
                for (var c : a.keySet()) {
                    if (HEADLINE.contains(c) || !b.containsKey(c)) {continue;}
                    if (!a.get(c).equals(b.get(c))) {other++;}
                }
                if (other > 0) {rows.add("| " + csv + " | other columns differing | " + other + " | | |");}
            }
            if (rows.isEmpty()) {
                md.append("Headline numbers: identical (").append(same).append(" compared");
                if (small > 0) {md.append("; ").append(small).append(" differ by less than ").append(SHOWN);}
                md.append(").\n");
            } else {
                md.append("| csv | number | hand-built | host path | host - hand |\n|---|---|---|---|---|\n");
                rows.forEach(r -> md.append(r).append('\n'));
                md.append("\n(").append(same).append(" further headline numbers identical; ").append(small)
                  .append(" differ by less than ").append(SHOWN).append(".)\n");
            }
            md.append("\nAttributed cause: ").append(ATTRIBUTION.getOrDefault(scenario, "(none recorded)")).append('\n');
            md.append("\nHost-path journal (attributing hops; value = mean [min, max] over the hop's firings; "
                      + "hops whose values were all zero are listed as inert):\n\n```\n");
            journal(lines, md);
            md.append("```\n");
        }
        Files.writeString(DIR.resolve("host-path-comparison.md"), md.toString(), StandardCharsets.UTF_8);
        assertThat(md).isNotEmpty();
    }

    /** Writes one line per attributing hop that fired, and one line naming the attributing hops that stayed at zero. */
    static void journal(List<String> lines, StringBuilder md) {
        var inert = new ArrayList<String>();
        for (int i = 2; i < lines.size(); i++) {
            String l = lines.get(i);
            if (!l.startsWith("hop ")) {continue;}
            String h = l.substring(4);
            String name = h.substring(0, h.lastIndexOf(" x"));
            if (ATTRIBUTING.stream().noneMatch(name::startsWith)) {continue;}
            var values = new ArrayList<String>();
            boolean any = false;
            for (int k = i + 1; k < lines.size() && lines.get(k).startsWith("    "); k++) {
                var m = java.util.regex.Pattern.compile("^    (\\S+): n=(\\d+) sum=(\\S+) min=(\\S+) max=(\\S+)$").matcher(lines.get(k));
                if (!m.matches()) {continue;}
                double n = Double.parseDouble(m.group(2)), sum = Double.parseDouble(m.group(3));
                double min = Double.parseDouble(m.group(4)), max = Double.parseDouble(m.group(5));
                if (min != 0 || max != 0) {any = true;}
                values.add(String.format(Locale.ROOT, "%s %.3f [%.3f, %.3f]", m.group(1), sum / n, min, max));
            }
            if (!values.isEmpty() && !any) {inert.add(h); continue;}
            md.append(h);
            if (!values.isEmpty()) {md.append(": ").append(String.join("; ", values));}
            md.append('\n');
        }
        if (!inert.isEmpty()) {md.append("inert: ").append(String.join(", ", inert)).append('\n');}
    }

    static List<String> stats(String column) {
        return switch (column) {
            case "P", "D" -> List.of("last", "min", "max");
            case "A", "peak_intensity", "sit_stress", "um_wariness", "tom_distressed", "drive_composite" -> List.of("last", "max");
            case "um_trust" -> List.of("last", "min");
            default -> List.of("last");
        };
    }

    static double stat(List<String> values, String stat) {
        double out = stat.equals("min") ? Double.POSITIVE_INFINITY : stat.equals("max") ? Double.NEGATIVE_INFINITY : Double.NaN;
        if (stat.equals("last")) {return values.isEmpty() ? Double.NaN : num(values.get(values.size() - 1));}
        boolean any = false;
        for (var v : values) {
            double d = num(v);
            if (Double.isNaN(d)) {continue;}
            any = true;
            out = stat.equals("min") ? Math.min(out, d) : Math.max(out, d);
        }
        return any ? out : Double.NaN;
    }

    static double num(String v) {
        if (v == null || v.isEmpty()) {return Double.NaN;}
        if (v.equals("true")) {return 1;}
        if (v.equals("false")) {return 0;}
        try {
            return Double.parseDouble(v);
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    static String fmt(double v) {
        if (Double.isNaN(v)) {return "NaN";}
        return v == Math.rint(v) && Math.abs(v) < 1e9 ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.4f", v);
    }

    /** Column name to its values, in row order; null when the file is missing. */
    static Map<String, List<String>> read(Path file) throws IOException {
        if (!Files.exists(file)) {return null;}
        var lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        var out = new LinkedHashMap<String, List<String>>();
        if (lines.isEmpty()) {return out;}
        var header = lines.get(0).split(",", -1);
        for (var h : header) {out.put(h, new ArrayList<>());}
        for (int i = 1; i < lines.size(); i++) {
            var cells = lines.get(i).split(",", -1);
            for (int k = 0; k < header.length; k++) {out.get(header[k]).add(k < cells.length ? cells[k] : "");}
        }
        return out;
    }

    static String reportDiff(String scenario) throws IOException {
        var a = DIR.resolve(scenario + ".txt");
        var b = DIR.resolve(scenario + "-host.txt");
        if (!Files.exists(a) || !Files.exists(b)) {return "(no report file)";}
        var x = Files.readAllLines(a, StandardCharsets.UTF_8);
        var y = Files.readAllLines(b, StandardCharsets.UTF_8);
        int differ = 0;
        for (int i = 0; i < Math.max(x.size(), y.size()); i++) {
            String u = i < x.size() ? x.get(i) : null, v = i < y.size() ? y.get(i) : null;
            if (u == null || !u.equals(v)) {differ++;}
        }
        return differ + " of " + x.size() + " (hand-built) / " + y.size() + " (host)";
    }
}
