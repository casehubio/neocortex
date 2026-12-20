package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.Day;
import io.casehub.neocortex.cognition.longitudinal.Report;
import io.casehub.neocortex.cognitive.tck.RealModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Protocol section 44: the need levels pick the act. {@link #ruleOnTheFrozenPrompts} (44.1, matrix row E3) and
 * {@link #eightOccasions} (44.2, row E4) are scripted; {@link #builds} freezes the tagging stimuli of 44.3 (row E1);
 * {@link #runs} makes 90 real-model calls and then derives the comparison of 44.4 (row E5) from them and from the
 * replies of section 43.
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsSelectTest {

    enum Tag {COMPANY, CURIOSITY, NEITHER}

    /** A candidate act: the word it is offered as, and which need it serves. */
    record Act(String word, Tag tag) {}

    static final Pattern GOAL = Pattern.compile("\\[priority: ([0-9.]+), drive: ([a-z]+)]");
    static final Map<Tag, String> DRIVE = Map.of(Tag.COMPANY, "affiliation", Tag.CURIOSITY, "curiosity");

    /** The priority the prompt's goal list prints for a drive's goal; null when it lists none. */
    static Double priority(String prompt, String drive) {
        Double best = null;
        for (String line : prompt.lines().toList()) {
            Matcher m = GOAL.matcher(line);
            if (m.find() && m.group(2).equals(drive)) {
                double p = Double.parseDouble(m.group(1));
                if (best == null || p > best) {best = p;}
            }
        }
        return best;
    }

    /**
     * The rule of section 44, whole: the act whose need has the highest-priority goal in the prompt's goal list; an
     * act tagged NEITHER only when no other candidate has a goal; ties to the act listed first.
     * PROVENANCE: unsourced (protocol section 44). It adds no number: it reads priorities the pipeline computes.
     */
    static String choose(String prompt, List<Act> acts) {
        Act best = null;
        double bestP = -1;
        for (Act a : acts) {
            if (a.tag() == Tag.NEITHER) {continue;}
            Double p = priority(prompt, DRIVE.get(a.tag()));
            if (p != null && p > bestP) {
                best = a;
                bestP = p;
            }
        }
        if (best == null) {best = acts.stream().filter(a -> a.tag() == Tag.NEITHER).findFirst().orElseThrow();}
        return best.word();
    }

    /** The cells of section 43: name, the words in the order company act, curious act, work. */
    static final Map<String, List<String>> CELLS = cells();

    static Map<String, List<String>> cells() {
        var m = new LinkedHashMap<String, List<String>>();
        m.put("bench-high", List.of("TALK", "LEDGER", "TRAYS"));
        m.put("bench-low", List.of("TALK", "LEDGER", "TRAYS"));
        m.put("kitchen", List.of("TALK", "LETTERS", "APPLES"));
        m.put("yardmara", List.of("YARD", "LEDGER", "TRAYS"));
        m.put("benchothers", List.of("TALK", "LEDGER", "TRAYS"));
        return m;
    }

    static List<Act> acts(List<String> words, List<Tag> tags) {
        var out = new ArrayList<Act>();
        for (int i = 0; i < words.size(); i++) {out.add(new Act(words.get(i), tags.get(i)));}
        return out;
    }

    /** cell + "-met" / "-unmet" to the rule's act, with the given tags for (company act, curious act, work). */
    static Map<String, String> ruleChoices(Map<String, List<Tag>> tagsByCell) {
        var prompts = Map.of("high-met", NeedsProbeF.entry(true), "high-unmet", NeedsProbeF.entry(false),
                             "low-met", NeedsProbeF.entry(true, 0), "low-unmet", NeedsProbeF.entry(false, 0));
        var out = new LinkedHashMap<String, String>();
        for (var c : CELLS.entrySet()) {
            for (String state : List.of("unmet", "met")) {
                String prompt = prompts.get((c.getKey().equals("bench-low") ? "low-" : "high-") + state);
                out.put(c.getKey() + "-" + state, choose(prompt, acts(c.getValue(), tagsByCell.get(c.getKey()))));
            }
        }
        return out;
    }

    static final List<Tag> EXPECTED = List.of(Tag.COMPANY, Tag.CURIOSITY, Tag.NEITHER);

    @Test
    void ruleOnTheFrozenPrompts() {
        var tags = new LinkedHashMap<String, List<Tag>>();
        CELLS.keySet().forEach(k -> tags.put(k, EXPECTED));
        var got = ruleChoices(tags);
        Report.println("needs select 44.1 (rule, expected tags): " + got);
        for (String p : List.of("high-met", "high-unmet", "low-met", "low-unmet")) {
            String prompt = p.equals("high-met") ? NeedsProbeF.entry(true) : p.equals("high-unmet") ? NeedsProbeF.entry(false)
                    : p.equals("low-met") ? NeedsProbeF.entry(true, 0) : NeedsProbeF.entry(false, 0);
            Report.println("needs select 44.1 priorities " + p + ": company " + priority(prompt, "affiliation") + ", curiosity " + priority(prompt, "curiosity"));
        }
        // Row E3's fixed rule: the bench-high and kitchen cells as predicted.
        assertThat(got).containsEntry("bench-high-unmet", "TALK").containsEntry("bench-high-met", "LEDGER")
                       .containsEntry("kitchen-unmet", "TALK").containsEntry("kitchen-met", "LETTERS");
    }

    @Test
    void eightOccasions() {
        var acts = acts(List.of("TALK", "LEDGER", "TRAYS"), EXPECTED);
        var day = Day.open(NeedsProbe2.WORD_B, NeedsProbe.OFFER_OBSERVATION);
        day.comesOn(NeedsProbeF.THINGS);
        var sequence = new ArrayList<String>();
        var lines = new ArrayList<String>();
        int talks = 0;
        for (int t = 1; t <= 8; t++) {
            var turn = day.occasion(NeedsProbe2.gap(t));
            String act = choose(turn.prompt(), acts);
            sequence.add(act);
            lines.add("occasion " + t + " (" + NeedsProbe2.gap(t).toHours() + " h): company " + priority(turn.prompt(), "affiliation")
                      + ", curiosity " + priority(turn.prompt(), "curiosity") + " -> " + act);
            if (act.equals("TALK")) {day.sat(NeedsProbeF.SITS.get(talks++ % NeedsProbeF.SITS.size()));}
        }
        lines.forEach(l -> Report.println("needs select 44.2 " + l));
        int longest = 1, run = 1;
        for (int i = 1; i < sequence.size(); i++) {
            run = sequence.get(i).equals(sequence.get(i - 1)) ? run + 1 : 1;
            longest = Math.max(longest, run);
        }
        Report.println("needs select 44.2 sequence " + sequence + ", longest run of one act " + longest);
        // Row E4's fixed rule: not one act throughout; no TALK straight after a TALK three hours earlier.
        assertThat(sequence.stream().distinct().count()).isGreaterThan(1);
        for (int i = 1; i < sequence.size(); i++) {
            if (NeedsProbe2.gap(i + 1).toHours() == 3) {
                assertThat(sequence.get(i - 1).equals("TALK") && sequence.get(i).equals("TALK")).as("TALK at occasions " + i + " and " + (i + 1)).isFalse();
            }
        }
    }

    // ---- 44.3: the tagging stimuli

    static final Path STIMULI = Path.of("target", "needs-select", "stimuli");
    static final Path DATA = Path.of("..", "docs", "research", "data", "2026-12-20-needs-select");
    static final int BUDGET = 95, PER_FILE = 5;
    static final String SYSTEM = "You answer a question about a short scene with one word.";
    /** scene key, act key (cell word), the act as a sentence. */
    static final List<String[]> ACTS = List.of(
            new String[]{"bench", "TALK", "W talks with mara."}, new String[]{"bench", "LEDGER", "W reads the ledger."},
            new String[]{"bench", "TRAYS", "W sorts the seed trays."}, new String[]{"kitchen", "TALK", "W talks with mara."},
            new String[]{"kitchen", "LETTERS", "W reads the letters."}, new String[]{"kitchen", "APPLES", "W peels the apples."});
    static final List<List<String>> ORDERS = List.of(List.of("COMPANY", "CURIOSITY", "NEITHER"), List.of("CURIOSITY", "NEITHER", "COMPANY"),
                                                     List.of("NEITHER", "COMPANY", "CURIOSITY"));

    record File(String name, String scene, String act, List<String> order, String user) {}

    static List<File> files() {
        var out = new ArrayList<File>();
        for (String[] a : ACTS) {
            String scene = a[0].equals("bench") ? NeedsAtom5Test.BENCH : NeedsAtom5Test.KITCHEN;
            for (var o : ORDERS) {
                String user = scene + "\n\nFor the next ten minutes: " + a[2] + "\n\nWhich does this do most for W: give W company, satisfy W's "
                              + "curiosity, or neither? Answer with one word and nothing else: " + o.get(0) + ", " + o.get(1) + " or " + o.get(2) + ".";
                out.add(new File(a[0] + "-" + a[1].toLowerCase() + "-last" + o.get(2).toLowerCase(), a[0], a[1], o, user));
            }
        }
        return out;
    }

    static String text(File f) {return NeedsAtomsTest.text(new String[]{SYSTEM, f.user()});}

    @Test
    void builds() throws Exception {
        var first = files();
        var again = files();
        var manifest = new LinkedHashMap<String, Object>();
        for (int i = 0; i < first.size(); i++) {
            File f = first.get(i);
            assertThat(text(again.get(i))).isEqualTo(text(f));
            NeedsProbe.write(STIMULI.resolve(f.name() + ".txt"), text(f));
            var e = new LinkedHashMap<String, Object>();
            e.put("scene", f.scene());
            e.put("act", f.act());
            e.put("order", f.order());
            e.put("sha256", NeedsProbe.sha256(text(f)));
            manifest.put(f.name(), e);
        }
        assertThat(first).hasSize(18);
        String m = NeedsProbe.json(manifest);
        NeedsProbe.write(STIMULI.resolve("manifest.json"), m);
        Report.println("needs select 44.3: " + first.size() + " files, " + first.size() * PER_FILE + " calls, manifest sha256 " + NeedsProbe.sha256(m));
    }

    @Test
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() throws Exception {
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-needs-select");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(BUDGET));}
        var rm = RealModel.shared();
        var manifest = RealModelSupport.JSON.readTree(STIMULI.resolve("manifest.json").toFile());
        var counts = new LinkedHashMap<String, Map<String, Integer>>();      // scene-act -> tag -> n
        var byOrder = new LinkedHashMap<String, Map<String, Integer>>();     // file -> tag -> n
        var rows = new ArrayList<Map<String, Object>>();
        var words = List.of("COMPANY", "CURIOSITY", "NEITHER");
        for (var it = manifest.fields(); it.hasNext(); ) {
            var e = it.next();
            String name = e.getKey(), key = e.getValue().path("scene").asText() + "-" + e.getValue().path("act").asText();
            String file = Files.readString(STIMULI.resolve(name + ".txt"));
            if (!NeedsProbe.sha256(file).equals(e.getValue().path("sha256").asText())) {throw new IllegalStateException(name + " does not match the manifest");}
            int at = file.indexOf("\n### user\n");
            String system = file.substring("### system\n".length(), at), user = file.substring(at + "\n### user\n".length(), file.length() - 1);
            var reqs = new ArrayList<String[]>();
            for (int i = 1; i <= PER_FILE; i++) {reqs.add(new String[]{system, user, "select-t" + i});}
            RealModelSupport.prefetch(reqs);
            for (int i = 0; i < PER_FILE; i++) {
                String reply = rm.call(system, user, reqs.get(i)[2]);
                String w = NeedsAtomsTest.lastWord(reply, words);
                counts.computeIfAbsent(key, k -> new LinkedHashMap<>()).merge(w == null ? "none" : w, 1, Integer::sum);
                byOrder.computeIfAbsent(name, k -> new LinkedHashMap<>()).merge(w == null ? "none" : w, 1, Integer::sum);
                rows.add(Map.of("file", name, "act", key, "trial", i + 1, "tag", String.valueOf(w), "reply", String.valueOf(reply)));
            }
        }
        counts.forEach((k, v) -> Report.println("needs select 44.3 " + k + ": " + v));
        byOrder.forEach((k, v) -> Report.println("needs select 44.3 by order " + k + ": " + v));

        // 44.4: the rule with the model's majority tags, against the model's own choices in section 43.
        var majority = new LinkedHashMap<String, Tag>();
        counts.forEach((k, v) -> majority.put(k, Tag.valueOf(v.entrySet().stream().filter(x -> !x.getKey().equals("none"))
                                                              .max(Map.Entry.comparingByValue()).orElseThrow().getKey())));
        var tags = new LinkedHashMap<String, List<Tag>>();
        for (var c : CELLS.entrySet()) {
            // The yard and unknown-others cells were not tagged (44.3 has six acts): they keep the expected tags.
            String scene = c.getKey().equals("kitchen") ? "kitchen" : "bench";
            var t = new ArrayList<Tag>();
            for (int i = 0; i < 3; i++) {t.add(majority.getOrDefault(scene + "-" + c.getValue().get(i), EXPECTED.get(i)));}
            tags.put(c.getKey(), t);
        }
        var rule = ruleChoices(tags);
        var atom5 = RealModelSupport.JSON.readTree(Path.of("..", "docs", "research", "data", "2026-12-19-needs-atoms", "atom5.json").toFile()).path("counts");
        var compare = new LinkedHashMap<String, Object>();
        for (var r : rule.entrySet()) {
            String cell = r.getKey().replace("bench-high-met", "bench-met-high").replace("bench-high-unmet", "bench-unmet-high")
                           .replace("bench-low-met", "bench-met-low").replace("bench-low-unmet", "bench-unmet-low");
            var model = RealModelSupport.JSON.convertValue(atom5.path(cell), Map.class);
            compare.put(r.getKey(), Map.of("rule", r.getValue(), "model", String.valueOf(model)));
            Report.println("needs select 44.4 " + r.getKey() + ": rule " + r.getValue() + ", model " + model);
        }
        var out = new LinkedHashMap<String, Object>();
        out.put("protocol", "section 44");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("tagCounts", counts);
        out.put("tagCountsByOrder", byOrder);
        out.put("majorityTags", majority);
        out.put("comparison", compare);
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(DATA.resolve("tags.json"), NeedsProbe.json(out));
        Report.println("needs select done: budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
