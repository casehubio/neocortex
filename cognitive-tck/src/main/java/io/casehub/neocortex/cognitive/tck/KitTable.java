package io.casehub.neocortex.cognitive.tck;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The readable table of the kit, {@code COGNITIVE-TCK.md}: the entries, each arm by model, the gap between the arms
 * and a profile of each model by level. It is generated from the entries and {@code results.yaml} and never edited
 * by hand; {@link KitChecks#table} fails the build when the file differs from what this class renders.
 */
public final class KitTable {

    private KitTable() {}

    private static final List<String> ARMS = List.of(Result.BRIEFED, Result.EMERGENT);

    static String two(double d) {return String.format(Locale.ROOT, "%.2f", d);}

    public static String render(Kit kit) {
        var models = kit.results().stream().map(Result::model).distinct().sorted().toList();
        var sorted = kit.entries().values().stream().sorted(Comparator.comparing(Entry::level).thenComparing(Entry::id)).toList();
        var sb = new StringBuilder("# The cognitive TCK: what passes, by model\n\n")
                .append("Generated from the entries and `results.yaml` in this directory by `KitTable` (the command `table` writes it; see `README.md`, Running). Do not edit by hand.\n")
                .append("Briefed: the hand-written brief is the system prompt. Emergent: the cognitive system's own prompt, no briefing.\n")
                .append("A cell gives the verdict, the contrast, and the count of the expected word in the form where it should be more against the form where it should be less, of n per form.\n")
                .append("Contrast is the first count minus the second, over n: 1.00 is the behaviour always in the one form and never in the other. ")
                .append("At n = 20, 0.40 or more is pass, 0.15 or less fail, between unclear. Two models differ on an entry when their first counts differ by 8 or more of 20.\n")
                .append("Every count is of a fixed word in the reply, from our own runs; it is not a mark for the writing.\n\n")
                .append("## Entries\n\n| Entry | Level | Situation | Stresses | Personality |\n|---|---|---|---|---|\n");
        for (Entry e : sorted) {
            sb.append("| ").append(e.id()).append(" | ").append(e.level()).append(" | ").append(e.title()).append(" | ")
              .append(String.join("; ", e.list("stresses"))).append(" | ").append(e.text("personality")).append(" |\n");
        }
        for (String arm : ARMS) {
            sb.append("\n## ").append(arm.equals(Result.BRIEFED) ? "Briefed" : "Emergent").append(", by model\n\n");
            header(sb, models);
            for (Entry e : sorted) {
                sb.append("| ").append(e.id()).append(" | ").append(e.level()).append(" |");
                for (String m : models) {
                    var hit = kit.results(e.id(), arm, m);
                    sb.append(" ").append(hit.isEmpty() ? "not run" : String.join("; ", hit.stream()
                            .map(r -> "**" + r.verdict() + "** " + two(r.contrast()) + " (" + r.more() + " against " + r.less() + " of " + r.n() + "; " + r.evidence() + ")").toList())).append(" |");
                }
                sb.append("\n");
            }
        }
        sb.append("\n## The gap: briefed contrast minus emergent contrast\n\nWhat the cognitive engine has still to supply, per entry and model. Blank where either arm is not run.\n\n");
        header(sb, models);
        for (Entry e : sorted) {
            sb.append("| ").append(e.id()).append(" | ").append(e.level()).append(" |");
            for (String m : models) {
                var b = kit.results(e.id(), Result.BRIEFED, m);
                var em = kit.results(e.id(), Result.EMERGENT, m);
                sb.append(" ").append(b.isEmpty() || em.isEmpty() ? "" : two(b.get(b.size() - 1).contrast() - em.get(em.size() - 1).contrast())).append(" |");
            }
            sb.append("\n");
        }
        sb.append("\n## Profile of each model, by level\n\nEntries passed of entries run, and the mean contrast of those run.\n\n| Model | Level | Briefed | Emergent |\n|---|---|---|---|\n");
        var levels = sorted.stream().map(Entry::level).distinct().toList();
        for (String m : models) {
            for (int level : levels) {
                sb.append("| ").append(m).append(" | ").append(level).append(" |");
                for (String arm : ARMS) {
                    var run = sorted.stream().filter(e -> e.level() == level).map(e -> kit.results(e.id(), arm, m)).filter(h -> !h.isEmpty()).map(h -> h.get(h.size() - 1)).toList();
                    sb.append(" ").append(run.isEmpty() ? "not run" : run.stream().filter(r -> r.verdict().equals(Verdict.PASS)).count() + " of " + run.size()
                            + ", mean " + two(run.stream().mapToDouble(Result::contrast).average().orElse(0))).append(" |");
                }
                sb.append("\n");
            }
        }
        return sb.toString();
    }

    private static void header(StringBuilder sb, List<String> models) {
        sb.append("| Entry | Level |");
        for (String m : models) {sb.append(" ").append(m).append(" |");}
        sb.append("\n|---|---|").append("---|".repeat(models.size())).append("\n");
    }
}
