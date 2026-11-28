package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.IntFunction;
import java.util.regex.Pattern;

import static io.casehub.neocortex.cognition.longitudinal.Scenarios.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Scenario 11: the rendered prompt every 10 ticks through scenario 5 (repetition) and scenario 10 (the
 * relationship arc): size, sections that never change, text repeated verbatim, contradictions inside one
 * prompt, and every imperative or style instruction addressed to the actor.
 */
class S11PromptOverTimeTest {

    record Sample(String scenario, int row, Map<String, String> sections, Map<String, Object> state) {
        int size() {return sections.values().stream().mapToInt(String::length).sum();}
    }

    static final List<Sample> samples = new ArrayList<>();
    static final Map<String, Set<String>> imperatives = new TreeMap<>();
    static final List<String> contradictions = new ArrayList<>();
    static final Pattern IMPERATIVE = Pattern.compile(
            "(?i)\\b(should|must|do not|don't|consider this|foreground|background your|adjust your|let them|"
            + "let this|let it|you ask|seek|steer|keep|avoid|respond|speak|use |show|express|focus on|move\\.)");

    @BeforeAll
    static void run() {
        samples.clear();
        imperatives.clear();
        contradictions.clear();
        sample("s05", repetition(50), "mara", Duration.ofMinutes(1), 160);
        sample("s10", arc(), "sam", Duration.ofMinutes(2), 80);
        for (var s : samples) {
            for (var e : s.sections().entrySet()) {
                for (var line : e.getValue().split("\n")) {
                    if (IMPERATIVE.matcher(line).find()) {
                        imperatives.computeIfAbsent(e.getKey().replaceAll("#\\d+$", ""), k -> new LinkedHashSet<>())
                                   .add(line.trim());
                    }
                }
            }
            checkContradictions(s);
        }
        Report.println("S11 sizes " + samples.stream().map(s -> s.scenario() + "@" + s.row() + "=" + s.size()).toList());
        imperatives.forEach((k, v) -> Report.println("S11 IMPERATIVE " + k + ": " + v));
        contradictions.forEach(c -> Report.println("S11 CONTRADICTION " + c));
        Report.println("S11 unchanged sections: " + unchangedSections());
    }

    static void sample(String scenario, IntFunction<String> stream, String partner, Duration step, int ticks) {
        var p = pipeline(Profiles.NEUTRAL, null);
        for (int i = 0; i < ticks; i++) {
            String o = stream.apply(i);
            p.step(AGENT, step, o, o != null ? partner : null);
            if (i % 10 == 9) {
                samples.add(new Sample(scenario, i, p.renderSections(AGENT, partner), p.snapshot(AGENT, partner)));
            }
        }
    }

    static void checkContradictions(Sample s) {
        String all = String.join("\n", s.sections().values());
        // Since finding 5 the affiliation explanation gives the time since contact and the share of hostile
        // exchanges; a strong need beside recent contact and no hostility would contradict it. (The check
        // was on the old "0 of N relationships neglected" wording.)
        var m = Pattern.compile("Affiliation: ([0-9.]+) \\S+ \\d+ relationships?; longest without contact "
                                + "(under a minute|(\\d+) min); up to (\\d+)% of exchanges negative").matcher(all);
        if (m.find() && Double.parseDouble(m.group(1)) >= 0.5 && Integer.parseInt(m.group(4)) <= 10) {
            contradictions.add(s.scenario() + "@" + s.row() + ": drive section 'Affiliation: " + m.group(1)
                               + "' with contact " + m.group(2) + " ago and " + m.group(4) + "% hostile exchanges");
        }
        Object neg = s.state().get("um_neg"), pos = s.state().get("um_pos");
        if (all.matches("(?s).*Relationship stage: (familiar|friend).*") && neg instanceof Integer n
            && pos instanceof Integer q && n > q) {
            contradictions.add(s.scenario() + "@" + s.row() + ": user-model section says '"
                               + (all.contains("friend") ? "friend" : "familiar") + "' after " + n
                               + " negative and " + q + " positive exchanges");
        }
        if (all.contains("doesn't hold your attention") && Recorder.num(s.state().get("peak_intensity")) > 0.5) {
            contradictions.add(s.scenario() + "@" + s.row() + ": search-budget says it does not hold attention while "
                               + "the appraisal section's emotion is at " + s.state().get("peak_intensity"));
        }
        if (s.state().get("fresh") instanceof Boolean f && !f && all.contains("regulated by")) {
            contradictions.add(s.scenario() + "@" + s.row() + ": no event this tick, prompt still carries the last "
                               + "regulation wording ('" + firstLineWith(all, "regulated by") + "')");
        }
    }

    static String firstLineWith(String text, String needle) {
        for (var l : text.split("\n")) {if (l.contains(needle)) {return l.trim();}}
        return "";
    }

    static List<String> unchangedSections() {
        var out = new ArrayList<String>();
        for (var scenario : List.of("s05", "s10")) {
            var texts = new LinkedHashMap<String, Set<String>>();
            var presence = new LinkedHashMap<String, Integer>();
            int count = 0;
            for (var s : samples) {
                if (!s.scenario().equals(scenario)) {continue;}
                count++;
                for (var e : s.sections().entrySet()) {
                    String k = e.getKey().replaceAll("#\\d+$", "");
                    texts.computeIfAbsent(k, x -> new LinkedHashSet<>()).add(e.getValue());
                    presence.merge(k, 1, Integer::sum);
                }
            }
            for (var e : texts.entrySet()) {
                out.add(scenario + " " + e.getKey() + ": present " + presence.get(e.getKey()) + "/" + count
                        + ", distinct texts " + e.getValue().size());
            }
        }
        return out;
    }

    @Test
    void promptSizeStaysBounded() {
        int max = samples.stream().mapToInt(Sample::size).max().orElse(0);
        assertThat(max).isLessThan(4000);
    }

    @Disabled("FINDING 16: the prompt instructs the actor. DirectiveSection gives each section a framing preface "
            + "addressed to the actor ('Consider this context in your response:', 'The strongest drive should steer "
            + "what you choose to talk about', 'Adjust your tone and depth accordingly', 'Foreground the channels "
            + "marked below'), ChannelEmphasisPromptSection's lines are imperatives ('Foreground your somatic: ...'), "
            + "and SearchBudgetPromptSection's affiliation wording ends 'A quick scan for the socially relevant signal, "
            + "then move.' Rewriting the framing of every section changes what the actor model is told, which these "
            + "runs (scripted models only) cannot check; left for a decision. The full list, by emitting class, is in "
            + "the output and the report.")
    @Test
    void thePromptDescribesStateAndDoesNotInstruct() {
        assertThat(imperatives).isEmpty();
    }

    // Was finding 17 of the audit. The contradictions it listed are gone: the insults are now counted as
    // negative (finding 9), so the stage no longer reads 'familiar' after 14 negative and 0 positive
    // exchanges; the appraisal fades (finding 1); the affiliation number is graded from the same facts its
    // explanation gives (finding 5; the detector was moved to that wording).
    @Test
    void sectionsInOnePromptAgree() {
        assertThat(contradictions).isEmpty();
    }
}
