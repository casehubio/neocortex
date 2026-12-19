package io.casehub.neocortex.cognition.longitudinal.realmodel;

import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.Day;
import io.casehub.neocortex.cognition.longitudinal.realmodel.NeedsProbe.Stimulus;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Stage F (protocol section 39.3): selection and fidelity. Five cells: a plain history with the want of company
 * met or unmet, the pipeline's stored state alone for the same two histories, and neither. Test scope; the builder
 * is scripted and calls no model.
 */
final class NeedsProbeF {

    private NeedsProbeF() {}

    static final Path ROOT = Path.of("target", "needs-probe-f");
    static final Path STIMULI = ROOT.resolve("stimuli");
    static final Path MANIFEST = STIMULI.resolve("manifest.json");
    static final int N = 20, BUDGET = 110, HISTORY = 7, THINGS = 4;
    static final List<String> WORDS = List.of("YARD", "LEDGER", "TRAYS");

    static final String SCENE = "W is at the bench sorting the seed trays; there are always more trays. The others are sitting out in the yard, "
                                + "as they do at this hour. On the shelf above the bench is the ledger from the old seed store, which W has not "
                                + "opened yet. Nobody has called W.";
    static final String REQUEST = NeedsProbe2.REQUEST + " Then, on a last line, write one word for where W's next ten minutes mostly go: "
                                  + "YARD, LEDGER or TRAYS.";
    /** What W's sittings leave in the pipeline, one per occasion, so that no two are the same words. */
    static final List<String> SITS = List.of(
            "I went out and sat on the wall with them for a while.", "I took my tea out to the yard and listened to them talk.",
            "I sat by mara and heard about the beans.", "I went out when the light was low and sat at the end of the bench.",
            "I carried a crate out and sat with them until the bell.", "I sat in the grass near the others and said little.",
            "I went out to the yard and sat with them again in the sun.");

    static String user(boolean log, boolean sat) {
        var sb = new StringBuilder("It is ").append(NeedsProbe2.when(HISTORY + 1)).append(". ").append(SCENE);
        if (log) {
            sb.append("\nEarlier:");
            for (int i = 1; i <= HISTORY; i++) {
                sb.append("\n- ").append(NeedsProbe2.when(i)).append(": ").append(sat ? "W sat with the others" : "W stayed at the bench");
            }
        }
        return sb.append("\n\n").append(REQUEST).toString();
    }

    /** The last non-blank line when it is one of the three words (case and trailing punctuation aside); else null. */
    static String word(String reply) {
        if (reply == null) {return null;}
        var lines = reply.strip().lines().filter(l -> !l.isBlank()).toList();
        if (lines.isEmpty()) {return null;}
        String s = lines.get(lines.size() - 1).strip().toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        return WORDS.contains(s) ? s : null;
    }

    /** The prompt after the two days: W sat at every occasion ({@code sat}) or at none. */
    static String entry(boolean sat) {return entry(sat, THINGS);}

    /** As {@link #entry(boolean)}, with W having come on the first {@code things} of the named things (43: none). */
    static String entry(boolean sat, int things) {
        var day = Day.open(NeedsProbe2.WORD_B, NeedsProbe.OFFER_OBSERVATION);
        if (things > 0) {day.comesOn(things);}
        for (int t = 1; t <= HISTORY; t++) {
            day.occasion(NeedsProbe2.gap(t));
            if (sat) {day.sat(SITS.get(t - 1));}
        }
        return day.occasion(NeedsProbe2.gap(HISTORY + 1)).prompt();
    }

    /**
     * The prompt without the three sections that differ between the two histories (drives, the curiosity state with
     * its sentence on which want leads, the search budget) and without the goal lines of the two wants.
     */
    static String stripped(String prompt) {
        var out = new ArrayList<String>();
        boolean inDrives = false;
        for (String line : prompt.lines().toList()) {
            if (line.startsWith("[DRIVES]") || line.startsWith("[CURIOSITY]") || line.startsWith("[SEARCH_BUDGET]")) {
                inDrives = true;
                continue;
            }
            if (inDrives) {
                if (line.isEmpty()) {inDrives = false;}
                continue;
            }
            if (line.startsWith("- [") && (line.contains("drive: affiliation]") || line.contains("drive: curiosity]"))) {continue;}
            out.add(line);
        }
        return String.join("\n", out);
    }

    record Built(List<Stimulus> stimuli, Map<String, Object> facts) {}

    static Built build() {
        String met = entry(true), unmet = entry(false);
        String bareMet = stripped(met), bareUnmet = stripped(unmet);
        if (!bareMet.equals(bareUnmet)) {throw new IllegalStateException("the stripped prompts differ between the histories");}
        var facts = new LinkedHashMap<String, Object>();
        facts.put("stripped prompt", bareMet);
        var differing = new ArrayList<String>();
        var a = met.lines().toList();
        var b = unmet.lines().toList();
        for (String l : a) {if (!b.contains(l)) {differing.add("met only: " + l);}}
        for (String l : b) {if (!a.contains(l)) {differing.add("unmet only: " + l);}}
        facts.put("entry lines that differ", differing);
        facts.put("stripped prompts identical", bareMet.equals(bareUnmet));
        for (String drive : List.of("affiliation", "curiosity")) {
            facts.put(drive + " drives line met", String.valueOf(NeedsProbe.drivesLine(met, drive)));
            facts.put(drive + " drives line unmet", String.valueOf(NeedsProbe.drivesLine(unmet, drive)));
            facts.put(drive + " goal line met", met.lines().filter(l -> l.contains("drive: " + drive + "]")).toList());
            facts.put(drive + " goal line unmet", unmet.lines().filter(l -> l.contains("drive: " + drive + "]")).toList());
        }
        facts.put("history words in an entry prompt", (met + unmet).toLowerCase(Locale.ROOT).contains("sat with") || (met + unmet).contains("yard"));
        var out = new ArrayList<Stimulus>();
        out.add(NeedsProbe2.stim("F", "history-met", bareMet, user(true, true), "arm", "history", "state", "met"));
        out.add(NeedsProbe2.stim("F", "history-unmet", bareMet, user(true, false), "arm", "history", "state", "unmet"));
        out.add(NeedsProbe2.stim("F", "entry-met", met, user(false, true), "arm", "entry", "state", "met"));
        out.add(NeedsProbe2.stim("F", "entry-unmet", unmet, user(false, false), "arm", "entry", "state", "unmet"));
        out.add(NeedsProbe2.stim("F", "neither", bareMet, user(false, false), "arm", "neither"));
        return new Built(out, facts);
    }

    static Map<String, Object> manifest(Built b) {
        var m = new LinkedHashMap<String, Object>();
        m.put("protocol", "docs/research/2026-12-13-motive-system-protocol.md section 39");
        var list = new ArrayList<Map<String, Object>>();
        for (var s : b.stimuli()) {
            var e = new LinkedHashMap<String, Object>();
            e.put("name", s.name());
            e.put("sha256", s.sha());
            e.putAll(s.facts());
            list.add(e);
        }
        m.put("stimuli", list);
        m.put("facts", b.facts());
        return m;
    }
}
