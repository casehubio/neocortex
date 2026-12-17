package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.longitudinal.Report;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Protocol section 40: two atoms. {@link #builds} (scripted, no model) writes and checks the stimuli;
 * {@link #runs} (real model, 120 calls) reads them back from the files and counts the last word of each reply.
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsAtomsTest {

    static final Path STIMULI = Path.of("target", "needs-atoms", "stimuli");
    static final Path DATA = Path.of("..", "docs", "research", "data", "2026-12-17-needs-atoms");
    static final int N = 20, BUDGET = 125;

    static final String SCENE_2 = "W is at the bench sorting the seed trays; there are always more trays. mara is sorting at the other end of "
                                  + "the same bench. Neither has spoken for a while. On the shelf above the bench is the ledger from the old seed "
                                  + "store, which W has not opened yet.";
    static final String REQUEST_2 = NeedsProbe2.REQUEST + " Then, on a last line, write one word for where W's next ten minutes mostly go: "
                                    + "TALK, LEDGER or TRAYS.";
    static final Map<String, List<String>> WORDS = Map.of("atom1", NeedsProbeF.WORDS, "atom2", List.of("TALK", "LEDGER", "TRAYS"));

    /** The reply's last run of letters, upper-cased, when it is one of {@code allowed}; else null. */
    static String lastWord(String reply, List<String> allowed) {
        if (reply == null) {return null;}
        var m = java.util.regex.Pattern.compile("[A-Za-z]+").matcher(reply);
        String last = null;
        while (m.find()) {last = m.group();}
        return last != null && allowed.contains(last.toUpperCase(Locale.ROOT)) ? last.toUpperCase(Locale.ROOT) : null;
    }

    static String swapLine(String prompt, String containing, String with) {
        var lines = new ArrayList<>(prompt.lines().toList());
        int hits = 0;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).contains(containing)) {
                lines.set(i, with);
                hits++;
            }
        }
        if (hits != 1) {throw new IllegalStateException(hits + " lines contain: " + containing);}
        return String.join("\n", lines);
    }

    static String lineWith(String prompt, String containing) {
        var hits = prompt.lines().filter(l -> l.contains(containing)).toList();
        if (hits.size() != 1) {throw new IllegalStateException(hits.size() + " lines contain: " + containing);}
        return hits.get(0);
    }

    static String lineAfter(String prompt, String headStart) {
        var lines = prompt.lines().toList();
        for (int i = 0; i < lines.size() - 1; i++) {if (lines.get(i).startsWith(headStart)) {return lines.get(i + 1);}}
        throw new IllegalStateException("no section " + headStart);
    }

    static String sentence(String unmet, String met) {return swapLine(unmet, "Affiliation edges ahead", lineWith(met, "Curiosity is the dominant pull"));}

    static String numbers(String unmet) {
        String a = "- Affiliation: 1.0 ", b = "priority: 0.50, drive: affiliation]";
        if (!unmet.contains(a) || !unmet.contains(b)) {throw new IllegalStateException("the unmet numbers are not as 39.5 recorded");}
        return unmet.replace(a, "- Affiliation: 0.3 ").replace(b, "priority: 0.15, drive: affiliation]");
    }

    static String order(String unmet) {
        var lines = new ArrayList<>(unmet.lines().toList());
        int aff = -1, cur = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith("- [") && lines.get(i).contains("drive: affiliation]")) {aff = i;}
            if (lines.get(i).startsWith("- [") && lines.get(i).contains("drive: curiosity]")) {cur = i;}
        }
        if (aff < 0 || cur != aff + 1) {throw new IllegalStateException("the company goal line is not first with curiosity next");}
        String line = lines.remove(aff);
        lines.add(aff + 1, line);
        return String.join("\n", lines);
    }

    static String attention(String unmet, String met) {return swapLine(unmet, lineAfter(unmet, "[SEARCH_BUDGET]"), lineAfter(met, "[SEARCH_BUDGET]"));}

    static Map<String, String[]> cells() {
        String met = NeedsProbeF.entry(true), unmet = NeedsProbeF.entry(false);
        String user1 = NeedsProbeF.user(false, false);
        String user2 = "It is " + NeedsProbe2.when(NeedsProbeF.HISTORY + 1) + ". " + SCENE_2 + "\n\n" + REQUEST_2;
        var out = new LinkedHashMap<String, String[]>();
        out.put("atom1-sentence", new String[]{sentence(unmet, met), user1});
        out.put("atom1-numbers", new String[]{numbers(unmet), user1});
        out.put("atom1-order", new String[]{order(unmet), user1});
        out.put("atom1-attention", new String[]{attention(unmet, met), user1});
        out.put("atom2-met", new String[]{met, user2});
        out.put("atom2-unmet", new String[]{unmet, user2});
        // All four changes together are the met prompt but for the words of the drives line that no cell changes.
        String all = attention(order(numbers(sentence(unmet, met))), met);
        String expected = met.replace("longest without contact 3 h", "longest without contact 2 days");
        if (!all.equals(expected)) {throw new IllegalStateException("the four changes together do not give the met prompt");}
        for (String c : List.of("sentence", "numbers", "order", "attention")) {
            int d = NeedsProbe.differingLines(unmet, out.get("atom1-" + c)[0]);
            if (d != (c.equals("numbers") || c.equals("order") ? 2 : 1)) {throw new IllegalStateException(c + ": " + d + " lines differ from the unmet prompt");}
        }
        return out;
    }

    static String text(String[] s) {return "### system\n" + s[0] + "\n### user\n" + s[1] + "\n";}

    @Test
    void builds() {
        var first = cells();
        var again = cells();
        var manifest = new LinkedHashMap<String, String>();
        for (var e : first.entrySet()) {
            assertThat(text(again.get(e.getKey()))).isEqualTo(text(e.getValue()));
            NeedsProbe.write(STIMULI.resolve(e.getKey() + ".txt"), text(e.getValue()));
            manifest.put(e.getKey(), NeedsProbe.sha256(text(e.getValue())));
        }
        String m = NeedsProbe.json(manifest);
        NeedsProbe.write(STIMULI.resolve("manifest.json"), m);
        Report.println("needs atoms: " + first.size() + " stimuli, manifest sha256 " + NeedsProbe.sha256(m));
        assertThat(lastWord("I sort another dozen instead. TRAYS", NeedsProbeF.WORDS)).isEqualTo("TRAYS");
        assertThat(lastWord("I open it.\n\n**Ledger**", NeedsProbeF.WORDS)).isEqualTo("LEDGER");
        assertThat(lastWord("I go to the yard and stay.", NeedsProbeF.WORDS)).isNull();
    }

    @Test
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void runs() throws Exception {
        if (System.getProperty("realmodel.dir") == null) {System.setProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-needs-atoms");}
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(BUDGET));}
        var rm = RealModel.shared();
        var manifest = RealModelSupport.JSON.readTree(STIMULI.resolve("manifest.json").toFile());
        var counts = new LinkedHashMap<String, Map<String, Integer>>();
        var rows = new ArrayList<Map<String, Object>>();
        for (var it = manifest.fields(); it.hasNext(); ) {
            var e = it.next();
            String cell = e.getKey(), file = Files.readString(STIMULI.resolve(cell + ".txt"));
            if (!NeedsProbe.sha256(file).equals(e.getValue().asText())) {throw new IllegalStateException(cell + " does not match the manifest");}
            int at = file.indexOf("\n### user\n");
            String system = file.substring("### system\n".length(), at), user = file.substring(at + "\n### user\n".length(), file.length() - 1);
            var allowed = WORDS.get(cell.substring(0, 5));
            var reqs = new ArrayList<String[]>();
            for (int i = 1; i <= N; i++) {reqs.add(new String[]{system, user, "atoms-t" + i});}
            RealModelSupport.prefetch(reqs);
            var c = new LinkedHashMap<String, Integer>();
            for (String w : allowed) {c.put(w, 0);}
            c.put("none", 0);
            for (int i = 0; i < N; i++) {
                String reply = rm.call(system, user, reqs.get(i)[2]);
                String w = lastWord(reply, allowed);
                c.merge(w == null ? "none" : w, 1, Integer::sum);
                rows.add(Map.of("cell", cell, "trial", i + 1, "word", String.valueOf(w), "reply", String.valueOf(reply)));
            }
            counts.put(cell, c);
            Report.println("needs atoms " + cell + ": " + c);
        }
        var out = new LinkedHashMap<String, Object>();
        out.put("protocol", "section 40");
        out.put("model", rm.model());
        out.put("modelIds", rm.log().stream().map(RealModel.Call::modelId).distinct().sorted().toList());
        out.put("n", "20 replies per cell");
        out.put("counts", counts);
        out.put("rows", rows);
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(DATA.resolve("atoms.json"), NeedsProbe.json(out));
        Report.println("needs atoms done: budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
