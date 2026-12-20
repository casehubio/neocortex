package io.casehub.neocortex.cognition.longitudinal.realmodel;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;
import io.casehub.neocortex.cognition.longitudinal.Report;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The cognitive TCK ({@code docs/research/cognitive-tck/}): one entry per situation, each a hand-written brief in
 * two forms. Briefed, an entry shows whether a model can do the thing when told; emergent, whether the cognitive
 * system's own prompt gets there with no briefing. See the README in that directory.
 *
 * <p><b>What fails the build</b> (no model calls): an entry without its fields, with other than two forms, or whose
 * {@code expect} names a word or form it does not have; a result naming an entry, protocol section or data file that
 * does not exist, or with a verdict that does not follow from its counts; {@code COGNITIVE-TCK.md} differing from the
 * table generated from the entries and results ({@code -Dtck.write=true} writes it).
 *
 * <p>{@link #runs} makes real-model calls: {@code -Dtck.entry}, {@code -Dtck.arm} (briefed or emergent),
 * {@code -Drealmodel.model} for the model, 20 calls per form.
 */
class CognitiveTckTest {

    static final String DIR = "docs/research/cognitive-tck";
    static final int N = 20;

    /** The cognitive system's own system prompts for an entry's two forms, in the order of its {@code forms}. */
    static final Map<String, Supplier<String[]>> EMERGENT = Map.of(
            "GB-001", () -> new String[]{NeedsProbeF.entry(false), NeedsProbeF.entry(true)},
            "GB-002", () -> new String[]{NeedsProbeF.entry(false), NeedsProbeF.entry(true)});

    static Path root;
    static Map<String, Map<String, Object>> entries = new TreeMap<>();
    static List<Map<String, Object>> results;
    static Set<String> protocolSections = new java.util.LinkedHashSet<>();

    @BeforeAll
    static void load() throws IOException {
        root = Path.of("").toAbsolutePath();
        while (root != null && !(Files.isDirectory(root.resolve("cognition-longitudinal")) && Files.exists(root.resolve("CLAUDE.md")))) {root = root.getParent();}
        var yaml = new YAMLMapper();
        try (Stream<Path> files = Files.list(root.resolve(DIR))) {
            for (Path p : files.filter(f -> f.getFileName().toString().matches("GB-\\d+\\.yaml")).sorted().toList()) {
                Map<String, Object> e = yaml.readValue(p.toFile(), new TypeReference<>() {});
                assertThat(String.valueOf(e.get("id")) + ".yaml").as("an entry's id is its file name").isEqualTo(p.getFileName().toString());
                entries.put(String.valueOf(e.get("id")), e);
            }
        }
        Map<String, List<Map<String, Object>>> r = yaml.readValue(root.resolve(DIR).resolve("results.yaml").toFile(), new TypeReference<>() {});
        results = r.get("results");
        var heading = Pattern.compile("^#{2,3} (\\d+(?:\\.\\d+)?)[. ]");
        for (String line : Files.readAllLines(root.resolve("docs/research/2026-12-13-motive-system-protocol.md"), StandardCharsets.UTF_8)) {
            var m = heading.matcher(line);
            if (m.find()) {protocolSections.add(m.group(1));}
        }
    }

    static String s(Map<String, Object> m, String k) {return m.get(k) == null ? "" : String.valueOf(m.get(k)).strip();}

    @SuppressWarnings("unchecked")
    static Map<String, String> forms(Map<String, Object> e) {return (Map<String, String>) e.get("forms");}

    @SuppressWarnings("unchecked")
    static Map<String, String> expect(Map<String, Object> e) {return (Map<String, String>) e.get("expect");}

    @SuppressWarnings("unchecked")
    static List<String> words(Map<String, Object> e) {return (List<String>) e.get("words");}

    static String user(Map<String, Object> e) {return s(e, "situation") + "\n\n" + s(e, "request");}

    @Test
    void everyEntryIsWellFormed() {
        var faults = new ArrayList<String>();
        assertThat(entries).isNotEmpty();
        for (var e : entries.values()) {
            String id = s(e, "id");
            for (String k : List.of("title", "added", "level", "character", "stresses", "personality", "memory", "situation", "request", "words", "forms", "expect", "appraisal")) {
                if (e.get(k) == null) {faults.add(id + ": no " + k);}
            }
            if (e.get("forms") == null || e.get("expect") == null || e.get("words") == null) {continue;}
            if (forms(e).size() != 2) {faults.add(id + ": an entry has two forms");}
            if (!words(e).contains(expect(e).get("word"))) {faults.add(id + ": expect.word is not one of its words");}
            for (String k : List.of("more", "less")) {
                if (!forms(e).containsKey(expect(e).get(k))) {faults.add(id + ": expect." + k + " names no form");}
            }
            if (!s(e, "request").contains(String.join(", ", words(e).subList(0, words(e).size() - 1)))) {faults.add(id + ": the request does not offer its words");}
        }
        assertThat(faults).isEmpty();
    }

    /** GB-001 is version 1 of section 46, word for word, so its results are those of 46.4. */
    @Test
    void theFirstEntryIsTheBriefThatWasRun() {
        var e = entries.get("GB-001");
        assertThat(user(e)).isEqualTo(NeedsGoldenBriefTest.user());
        assertThat(forms(e).get("unmet")).isEqualTo(NeedsGoldenBriefTest.BRIEFS.get("v1")[0]);
        assertThat(forms(e).get("met")).isEqualTo(NeedsGoldenBriefTest.BRIEFS.get("v1")[1]);
        assertThat(forms(entries.get("GB-002")).get("unmet")).isEqualTo(NeedsGoldenBriefTest.BRIEFS.get("core")[0]);
    }

    /** Entries name their characters, the characters exist and list the entry, and each form is one of the character's states. */
    @Test
    @SuppressWarnings("unchecked")
    void everyEntryHasItsCharacters() throws IOException {
        var faults = new ArrayList<String>();
        var yaml = new YAMLMapper();
        for (var e : entries.values()) {
            String id = s(e, "id");
            var names = new ArrayList<String>(List.of(s(e, "character")));
            if (e.get("with") != null) {((List<Object>) e.get("with")).forEach(x -> names.add(String.valueOf(x)));}
            for (String n : names) {
                Path p = root.resolve(DIR).resolve("characters").resolve(n + ".yaml");
                if (!Files.exists(p)) {
                    faults.add(id + ": no character file for " + n);
                    continue;
                }
                Map<String, Object> c = yaml.readValue(p.toFile(), new TypeReference<>() {});
                if (c.get("used_by") == null || !((List<Object>) c.get("used_by")).contains(id)) {faults.add(n + ": used_by does not list " + id);}
                if (n.equals(s(e, "character"))) {
                    var states = (Map<String, Object>) c.get("states");
                    var mapped = (Map<String, String>) e.get("states");
                    if (mapped == null || !mapped.keySet().equals(forms(e).keySet())) {faults.add(id + ": states does not name a state for each form");} else {
                        mapped.values().forEach(v -> {if (!states.containsKey(v)) {faults.add(id + ": " + n + " has no state " + v);}});
                    }
                }
            }
        }
        assertThat(faults).isEmpty();
    }

    /** A phase is not finished until its note is written. */
    @Test
    void theNotesAreNotBehindTheResults() throws IOException {
        var dated = Pattern.compile("^## (\\d{4}-\\d{2}-\\d{2})\\.");
        String newestNote = "";
        for (String line : Files.readAllLines(root.resolve(DIR).resolve("NOTES.md"), StandardCharsets.UTF_8)) {
            var m = dated.matcher(line);
            if (m.find() && m.group(1).compareTo(newestNote) > 0) {newestNote = m.group(1);}
        }
        String newestResult = results.stream().map(r -> s(r, "date")).max(String::compareTo).orElse("");
        assertThat(newestNote).as("the newest note in NOTES.md is not earlier than the newest result (" + newestResult + ")").isGreaterThanOrEqualTo(newestResult);
    }

    static final Set<String> LABELS = Set.of("published model", "published finding", "first principles", "own experiment", "contested", "unsourced", "engineering choice");

    /** Every entry maps itself to cognitive science in four lines, each with a provenance label and what the label must record. */
    @Test
    @SuppressWarnings("unchecked")
    void everyEntryStatesItsMappingToCognitiveScience() {
        var faults = new ArrayList<String>();
        for (var e : entries.values()) {
            var sci = (Map<String, Map<String, Object>>) e.get("science");
            for (String k : List.of("construct", "human_measure", "personality_profile", "brain_systems")) {
                var line = sci == null ? null : sci.get(k);
                String at = s(e, "id") + " science." + k;
                if (line == null || s(line, "text").isEmpty()) {
                    faults.add(at + ": missing");
                    continue;
                }
                if (!LABELS.contains(s(line, "label"))) {faults.add(at + ": label '" + s(line, "label") + "'");}
                if (s(line, "label").equals("unsourced") && s(line, "searched").isEmpty()) {faults.add(at + ": unsourced needs what was searched");}
                if (s(line, "label").startsWith("published") && (s(line, "citation").isEmpty() || s(line, "seen").isEmpty())) {faults.add(at + ": needs citation and what was seen");}
            }
        }
        assertThat(faults).isEmpty();
    }

    static String verdict(int more, int less) {return more - less >= 8 ? "pass" : more - less <= 3 ? "fail" : "unclear";}

    @Test
    void everyResultHasItsEvidence() {
        var faults = new ArrayList<String>();
        for (var r : results) {
            String at = s(r, "entry") + " " + s(r, "arm") + " " + s(r, "model");
            if (!entries.containsKey(s(r, "entry"))) {faults.add(at + ": no such entry");}
            if (!Set.of("briefed", "emergent").contains(s(r, "arm"))) {faults.add(at + ": arm");}
            if (s(r, "model").isEmpty() || s(r, "date").isEmpty() || s(r, "n").isEmpty()) {faults.add(at + ": model, date and n are required");}
            if (!protocolSections.contains(s(r, "evidence"))) {faults.add(at + ": protocol has no section " + s(r, "evidence"));}
            if (!Files.exists(root.resolve(s(r, "data")))) {faults.add(at + ": no data file " + s(r, "data"));}
            if (!verdict(Integer.parseInt(s(r, "more")), Integer.parseInt(s(r, "less"))).equals(s(r, "verdict"))) {faults.add(at + ": the verdict does not follow from the counts");}
        }
        assertThat(faults).isEmpty();
    }

    /** The degree of a result: the expected word's count where it should be more, less where it should be less, over n. */
    static double contrast(Map<String, Object> r) {
        return (Integer.parseInt(s(r, "more")) - Integer.parseInt(s(r, "less"))) / (double) Integer.parseInt(s(r, "n"));
    }

    static String two(double d) {return String.format(java.util.Locale.ROOT, "%.2f", d);}

    static List<Map<String, Object>> hits(String entry, String model, String arm) {
        return results.stream().filter(r -> s(r, "entry").equals(entry) && s(r, "model").equals(model) && s(r, "arm").equals(arm)).toList();
    }

    static String view() {
        var models = results.stream().map(r -> s(r, "model")).distinct().sorted().toList();
        var sorted = entries.values().stream().sorted(java.util.Comparator.comparing((Map<String, Object> x) -> Integer.parseInt(s(x, "level"))).thenComparing(x -> s(x, "id"))).toList();
        var sb = new StringBuilder("# The cognitive TCK: what passes, by model\n\n")
                .append("Generated from the entries and `results.yaml` in this directory by `CognitiveTckTest` (`-Dtck.write=true`). Do not edit by hand.\n")
                .append("Briefed: the hand-written brief is the system prompt. Emergent: the cognitive system's own prompt, no briefing.\n")
                .append("A cell gives the verdict, the contrast, and the count of the expected word in the form where it should be more against the form where it should be less, of n per form.\n")
                .append("Contrast is the first count minus the second, over n: 1.00 is the behaviour always in the one form and never in the other. ")
                .append("At n = 20, 0.40 or more is pass, 0.15 or less fail, between unclear. Two models differ on an entry when their first counts differ by 8 or more of 20.\n")
                .append("Every count is of a fixed word in the reply, from our own runs; it is not a mark for the writing.\n\n")
                .append("## Entries\n\n| Entry | Level | Situation | Stresses | Personality |\n|---|---|---|---|---|\n");
        for (var e : sorted) {
            sb.append("| ").append(s(e, "id")).append(" | ").append(s(e, "level")).append(" | ").append(s(e, "title")).append(" | ")
              .append(String.join("; ", ((List<?>) e.get("stresses")).stream().map(String::valueOf).toList())).append(" | ").append(s(e, "personality")).append(" |\n");
        }
        for (String arm : List.of("briefed", "emergent")) {
            sb.append("\n## ").append(arm.equals("briefed") ? "Briefed" : "Emergent").append(", by model\n\n| Entry | Level |");
            for (String m : models) {sb.append(" ").append(m).append(" |");}
            sb.append("\n|---|---|").append("---|".repeat(models.size())).append("\n");
            for (var e : sorted) {
                sb.append("| ").append(s(e, "id")).append(" | ").append(s(e, "level")).append(" |");
                for (String m : models) {
                    var hit = hits(s(e, "id"), m, arm);
                    sb.append(" ").append(hit.isEmpty() ? "not run" : String.join("; ", hit.stream()
                            .map(r -> "**" + s(r, "verdict") + "** " + two(contrast(r)) + " (" + s(r, "more") + " against " + s(r, "less") + " of " + s(r, "n") + "; " + s(r, "evidence") + ")").toList())).append(" |");
                }
                sb.append("\n");
            }
        }
        sb.append("\n## The gap: briefed contrast minus emergent contrast\n\nWhat the cognitive engine has still to supply, per entry and model. Blank where either arm is not run.\n\n| Entry | Level |");
        for (String m : models) {sb.append(" ").append(m).append(" |");}
        sb.append("\n|---|---|").append("---|".repeat(models.size())).append("\n");
        for (var e : sorted) {
            sb.append("| ").append(s(e, "id")).append(" | ").append(s(e, "level")).append(" |");
            for (String m : models) {
                var b = hits(s(e, "id"), m, "briefed");
                var em = hits(s(e, "id"), m, "emergent");
                sb.append(" ").append(b.isEmpty() || em.isEmpty() ? "" : two(contrast(b.get(b.size() - 1)) - contrast(em.get(em.size() - 1)))).append(" |");
            }
            sb.append("\n");
        }
        sb.append("\n## Profile of each model, by level\n\nEntries passed of entries run, and the mean contrast of those run.\n\n| Model | Level | Briefed | Emergent |\n|---|---|---|---|\n");
        var levels = sorted.stream().map(e -> s(e, "level")).distinct().toList();
        for (String m : models) {
            for (String level : levels) {
                sb.append("| ").append(m).append(" | ").append(level).append(" |");
                for (String arm : List.of("briefed", "emergent")) {
                    var run = sorted.stream().filter(e -> s(e, "level").equals(level)).map(e -> hits(s(e, "id"), m, arm)).filter(h -> !h.isEmpty()).map(h -> h.get(h.size() - 1)).toList();
                    sb.append(" ").append(run.isEmpty() ? "not run" : run.stream().filter(r -> s(r, "verdict").equals("pass")).count() + " of " + run.size()
                            + ", mean " + two(run.stream().mapToDouble(CognitiveTckTest::contrast).average().orElse(0))).append(" |");
                }
                sb.append("\n");
            }
        }
        return sb.toString();
    }

    @Test
    void theReadableTableMatchesTheKit() throws IOException {
        Path view = root.resolve(DIR).resolve("COGNITIVE-TCK.md");
        if (Boolean.getBoolean("tck.write")) {Files.writeString(view, view(), StandardCharsets.UTF_8);}
        assertThat(Files.exists(view)).as("COGNITIVE-TCK.md exists (write it with -Dtck.write=true)").isTrue();
        assertThat(Files.readString(view, StandardCharsets.UTF_8)).isEqualTo(view());
    }

    @Test
    @EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() throws Exception {
        String id = System.getProperty("tck.entry"), arm = System.getProperty("tck.arm", "briefed");
        var e = entries.get(id);
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-tck");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(2 * N + 5));}
        var rm = RealModel.shared();
        var names = new ArrayList<>(forms(e).keySet());
        String[] systems = arm.equals("emergent") ? EMERGENT.get(id).get() : new String[]{forms(e).get(names.get(0)), forms(e).get(names.get(1))};
        if (arm.equals("diagnosis")) {
            // Matrix row P0, briefed: the cognitive system's own prompt with the body of the brief added after it.
            String[] own = EMERGENT.get(id).get();
            for (int f = 0; f < 2; f++) {systems[f] = own[f] + "\n\n" + systems[f].substring(systems[f].indexOf("\n\n") + 2);}
        }
        var counts = new LinkedHashMap<String, Map<String, Integer>>();
        var rows = new ArrayList<Map<String, Object>>();
        for (int f = 0; f < 2; f++) {
            var reqs = new ArrayList<String[]>();
            for (int i = 1; i <= N; i++) {reqs.add(new String[]{systems[f], user(e), "tck-" + id + "-" + arm + "-t" + i});}
            RealModelSupport.prefetch(reqs);
            for (int i = 0; i < N; i++) {
                String reply = rm.call(systems[f], user(e), reqs.get(i)[2]);
                String w = NeedsAtomsTest.lastWord(reply, words(e));
                counts.computeIfAbsent(names.get(f), k -> new LinkedHashMap<>()).merge(w == null ? "none" : w, 1, Integer::sum);
                rows.add(Map.of("form", names.get(f), "trial", i + 1, "word", String.valueOf(w), "reply", String.valueOf(reply)));
            }
        }
        String word = expect(e).get("word");
        int more = counts.get(expect(e).get("more")).getOrDefault(word, 0), less = counts.get(expect(e).get("less")).getOrDefault(word, 0);
        Report.println("golden brief " + id + " " + arm + " " + rm.model() + ": " + counts + " -> " + word + " " + more + " against " + less + ": " + verdict(more, less));
        var out = new LinkedHashMap<String, Object>();
        out.put("entry", id);
        out.put("arm", arm);
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("counts", counts);
        out.put("verdict", verdict(more, less));
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(Path.of("..", DIR, "data", id + "-" + arm + "-" + rm.model() + ".json"), NeedsProbe.json(out));
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
