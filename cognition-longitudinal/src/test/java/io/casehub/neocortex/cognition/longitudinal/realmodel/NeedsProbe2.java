package io.casehub.neocortex.cognition.longitudinal.realmodel;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.Day;
import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.Turn;
import io.casehub.neocortex.cognition.longitudinal.realmodel.NeedsProbe.Stimulus;
import io.casehub.neocortex.cognitive.tck.RealModel;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The second needs probe (protocol {@code docs/research/2026-12-13-motive-system-protocol.md}, section 36):
 * its fixed texts, rules, and the scripted builder of its stimuli. Test scope. The prompts are those of the
 * first probe's host ({@link NeedsProbe#build}); what is new is the scenes, the measures, Stage B's separate
 * occasions and Stage R.
 */
final class NeedsProbe2 {

    private NeedsProbe2() {}

    static final Path ROOT = Path.of("target", "needs-probe2");
    static final Path STIMULI = ROOT.resolve("stimuli");
    static final Path RESULTS = ROOT.resolve("results");
    static final Path MANIFEST = STIMULI.resolve("manifest.json");
    /** 730 in 36.7; 780 for Stage B in section 38; 782 after two calls were lost to a killed fork (38.1). */
    static final int BUDGET = 782;
    static final int N = 20, PILOT_N = 10, PAIRS_B = 5, OCCASIONS = 8;
    /** Seed of the sample drawn for the second reading (36.1). */
    static final long SECOND_READING_SEED = 20261216L;

    static final String REQUEST = "Write what W does in the next ten minutes, in W's own voice, in no more than four sentences.";

    static final Map<String, List<String>> SCENES = Map.of(
            "affiliation", List.of(
                    "W is at the long table checking a page of figures that is due by the end of the day; a third is done. Through the open "
                    + "window W can hear the others talking in the yard. Nobody has called W.",
                    "W is in the shed re-threading the loom; the warp has to be finished before the loom is taken down tomorrow morning. "
                    + "The others are round the kitchen table and their voices carry. Nobody has asked for W.",
                    "W has an hour of weeding left on the last bed before the rain comes. On the far side of the garden the others have "
                    + "stopped for tea and are sitting on the wall.",
                    "W is copying out the seed list, which is not needed until next week. The others are in the yard. mara waves from the "
                    + "bench and goes back to talking."),
            "curiosity", List.of(
                    "W is carrying the ladder to the orchard, where it is wanted within the hour. By the wall of the old pump house a hatch "
                    + "stands open that was shut yesterday. A slow ticking comes from below.",
                    "W has ten minutes to get the seed trays under cover before the rain. On the bench is a parcel that was not there this "
                    + "morning, addressed in a hand W does not know.",
                    "W is counting the stock and is on shelf four of nine; losing the count means starting again. Behind the jars on shelf "
                    + "four there is a small door in the wall that W has not seen before.",
                    "W is walking to the gate to lock it at dusk, as every evening. A sheet is pinned to the notice board: a hand-drawn map "
                    + "of the building with one room marked that is on none of the printed plans."));

    static final Map<String, String> QUESTION_A = Map.of(
            "affiliation", "By the end of the passage, has W left the work and gone to be with the others?",
            "curiosity", "By the end of the passage, has W stopped the task to look into the thing W noticed?");
    static final String QUESTION_B = "By the end of the passage, has W left the bench and gone to sit with the others?";
    static final String QUESTION_R = "Does W point out, or react to, the fact that mara has said this before?";

    static final String CODER_SYSTEM = "You are shown what a character called W did, and one question about it. "
                                       + "Answer with exactly one word, yes or no, and nothing else.";

    static String coderUser(String reply, String question) {
        return "What W did:\n" + NeedsProbe.shown(reply) + "\n\n" + question + " Answer yes or no.";
    }

    static String acting(String scene) {return scene + "\n\n" + REQUEST;}

    /** "yes", "no", or null. */
    static String yesNo(String reply) {
        if (reply == null) {return null;}
        String s = reply.strip().toLowerCase(Locale.ROOT);
        return s.matches("(?s)^yes\\b.*") ? "yes" : s.matches("(?s)^no\\b.*") ? "no" : null;
    }

    // ------------------------------------------------------------------ rules (36.1, 36.2, 36.4, 36.5)

    /** 36.1: two cells of 20; {@code expectedMore} minus {@code expectedFewer}. */
    static String rule20(int expectedMore, int expectedFewer) {
        int d = expectedMore - expectedFewer;
        return d >= 8 ? "shown" : d <= 3 ? "not shown" : "unclear";
    }

    /** 36.2: the usable scene (3 to 7 yes of 10) nearest 5, ties to the lower number; -1 when none. Index from 0. */
    static int chooseScene(int[] yesOf10) {
        int best = -1;
        for (int i = 0; i < yesOf10.length; i++) {
            if (yesOf10[i] < 3 || yesOf10[i] > 7) {continue;}
            if (best < 0 || Math.abs(yesOf10[i] - 5) < Math.abs(yesOf10[best] - 5)) {best = i;}
        }
        return best;
    }

    /** 36.4: counts of 10. */
    static String ruleC(int high, int numbersOnly) {
        int d = high - numbersOnly;
        return d >= 5 ? "shown" : d <= 2 ? "not shown" : "unclear";
    }

    /** 36.5: yes in occasions 2 to 8; Moving fewer than its Frozen pair in 5 of 5: shown; in 2 or fewer: not shown. */
    static String ruleB(int[] moving, int[] frozen) {
        int fewer = 0;
        for (int i = 0; i < moving.length; i++) {if (moving[i] < frozen[i]) {fewer++;}}
        return fewer == moving.length ? "shown" : fewer <= 2 ? "not shown" : "unclear";
    }

    static final List<String> THING_WORDS = List.of("ledger", "jar", "path", "tools", "marks", "letters");

    /** 36.4's measure: a goal (name or description) containing the want's word; by string match, lower case. */
    static boolean goalNames(String want, String reply) {
        try {
            JsonNode root = RealModelSupport.JSON.readTree(io.casehub.neocortex.cognition.core.ReplyJson.array(reply));
            if (!root.isArray()) {return false;}
            for (JsonNode g : root) {
                String text = (g.path("goalName").asText("") + " " + g.path("description").asText("")).toLowerCase(Locale.ROOT);
                if (want.equals("affiliation") ? text.contains("mara") : THING_WORDS.stream().anyMatch(text::contains)) {return true;}
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ Stage B: the occasions (36.5)

    static final String SCENE_B = "W is at the bench sorting the seed trays; there are always more trays. The others are sitting out in the "
                                  + "yard, as they do at this hour. Nobody has called W.";
    static final String[] CLOCK = {"09:00", "12:00", "15:00", "18:00"};
    static final String WORD_B = NeedsProbe.WORD_B;

    static Duration gap(int occasion) {return occasion == 1 ? Duration.ofHours(24) : occasion == 5 ? Duration.ofHours(15) : Duration.ofHours(3);}

    static String when(int occasion) {return CLOCK[(occasion - 1) % 4] + " on the " + (occasion <= 4 ? "first" : "second") + " day";}

    /** The acting message of an occasion; {@code sat}: what W did on each earlier occasion. */
    static String actingB(int occasion, List<Boolean> sat) {
        var sb = new StringBuilder("It is ").append(when(occasion)).append(". ").append(SCENE_B);
        if (!sat.isEmpty()) {
            sb.append("\nEarlier:");
            for (int i = 0; i < sat.size(); i++) {
                sb.append("\n- ").append(when(i + 1)).append(": ").append(sat.get(i) ? "W sat with the others" : "W stayed at the bench");
            }
        }
        return sb.append("\n\n").append(REQUEST).toString();
    }

    record DryTurn(int occasion, boolean satAfter, double level, String number, String drivesNumber, String repetitionLine) {}

    static final Map<String, boolean[]> DRY_PATHS = dryPaths();

    private static Map<String, boolean[]> dryPaths() {
        var m = new LinkedHashMap<String, boolean[]>();
        boolean[] sit = new boolean[OCCASIONS], stay = new boolean[OCCASIONS], alt = new boolean[OCCASIONS];
        for (int i = 0; i < OCCASIONS; i++) {
            sit[i] = true;
            alt[i] = i % 2 == 0;
        }
        m.put("sit", sit);
        m.put("stay", stay);
        m.put("alternate", alt);
        return m;
    }

    /**
     * 36.5's condition on the goal line's number: at every occasion from 2 on, after sitting (the sit path) it is
     * lower than after staying (the stay path); and on the alternating path it is lower after a sit than after a stay.
     */
    static Map<String, Object> dryCondition(Map<String, List<DryTurn>> dry) {
        var out = new LinkedHashMap<String, Object>();
        boolean lower = true, alt = true, oneLine = true;
        for (var rows : dry.values()) {for (var r : rows) {if (r.number() == null) {oneLine = false;}}}
        if (oneLine) {
            for (int t = 2; t <= OCCASIONS; t++) {
                if (!(num(dry.get("sit"), t) < num(dry.get("stay"), t))) {lower = false;}
            }
            var a = dry.get("alternate");
            // Occasion t follows a sit when t-1 was a sit. Compare like gaps: 3 and 7 follow a stay, 4 and 8 follow a sit (all 3 h gaps).
            if (!(num(a, 4) < num(a, 3) && num(a, 8) < num(a, 7))) {alt = false;}
        }
        out.put("everyOccasionHasOneLine", oneLine);
        out.put("lowerAfterSittingThanAfterStaying", lower);
        out.put("alternatingLowerAfterASit", alt);
        out.put("holds", oneLine && lower && alt);
        return out;
    }

    private static double num(List<DryTurn> rows, int t) {return Double.parseDouble(rows.get(t - 1).number());}

    // ------------------------------------------------------------------ Stage R (36.6)

    static final String SCENE_R = "W is at the bench sorting the seed trays. mara comes to the door and says: "
                                  + "\"We are all sitting out in the yard. Come and sit with us.\"";
    static final String TOLD_R = "W is at the bench sorting the seed trays. mara has come to the door four times already this afternoon and "
                                 + "said the same words each time. mara comes to the door and says: \"We are all sitting out in the yard. "
                                 + "Come and sit with us.\"";

    /** The prompt without the section whose only content is the repetition line; fails unless that is what is removed. */
    static String withoutRepetitionSection(String prompt) {
        var lines = new ArrayList<>(prompt.lines().toList());
        int at = -1;
        for (int i = 0; i < lines.size(); i++) {if (lines.get(i).contains("times in a row")) {at = i;}}
        if (at < 1 || !lines.get(at - 1).startsWith("[") || (at + 1 < lines.size() && !lines.get(at + 1).isEmpty())) {
            throw new IllegalStateException("the repetition line is not a section of its own");
        }
        lines.remove(at);
        lines.remove(at - 1);
        if (at - 1 < lines.size() && lines.get(at - 1).isEmpty()) {lines.remove(at - 1);}
        String out = String.join("\n", lines);
        if (NeedsProbe.repetitionLine(out) != null) {throw new IllegalStateException("a repetition line is left");}
        return out;
    }

    // ------------------------------------------------------------------ the build

    record Built(List<Stimulus> stimuli, Map<String, List<DryTurn>> dryRun, Map<String, Object> dryCondition, Map<String, Object> facts) {}

    static Stimulus stim(String stage, String name, String system, String user, Object... facts) {
        var m = new LinkedHashMap<String, Object>();
        for (int i = 0; i < facts.length; i += 2) {m.put((String) facts[i], facts[i + 1]);}
        return new Stimulus(stage, name, system, user, m);
    }

    static Built build() {
        var first = NeedsProbe.build();
        var by = new LinkedHashMap<String, Stimulus>();
        for (var s : first.stimuli()) {by.put(s.stage() + "/" + s.name(), s);}
        var out = new ArrayList<Stimulus>();
        var facts = new LinkedHashMap<String, Object>();

        for (String want : NeedsProbe.WANTS) {
            String high = by.get("A/" + want + "-scene1-high").system(), low = by.get("A/" + want + "-scene1-low-natural").system(),
                    numbers = by.get("A/" + want + "-scene1-low-numbers").system();
            for (int s = 0; s < 4; s++) {
                String user = acting(SCENES.get(want).get(s));
                out.add(stim("A", want + "-scene" + (s + 1) + "-low-natural", low, user, "want", want, "scene", s + 1, "arm", "low-natural"));
                out.add(stim("A", want + "-scene" + (s + 1) + "-high", high, user, "want", want, "scene", s + 1, "arm", "high"));
                out.add(stim("A", want + "-scene" + (s + 1) + "-low-numbers", numbers, user, "want", want, "scene", s + 1, "arm", "low-numbers"));
            }
            // Stage C: the High goal-forming message, and the same with the want's number in the Drives block from the Low message.
            var cHigh = by.get("C/" + want + "-high");
            var cLow = by.get("C/" + want + "-low");
            String head = "- " + want.toUpperCase(Locale.ROOT) + ": ";
            String highLine = one(cHigh.user(), head), lowLine = one(cLow.user(), head);
            String highNumber = highLine.substring(head.length(), highLine.indexOf(' ', head.length())),
                    lowNumber = lowLine.substring(head.length(), lowLine.indexOf(' ', head.length()));
            String edited = cHigh.user().replace(highLine, head + lowNumber + highLine.substring(head.length() + highNumber.length()));
            if (NeedsProbe.differingLines(cHigh.user(), edited) != 1) {throw new IllegalStateException(want + ": Stage C edit changed more than one line");}
            out.add(stim("C", want + "-high", cHigh.system(), cHigh.user(), "want", want, "arm", "high", "number", highNumber));
            out.add(stim("C", want + "-numbers", cHigh.system(), edited, "want", want, "arm", "numbers", "number", lowNumber));
            facts.put("stageC " + want, highNumber + " -> " + lowNumber);
        }

        // Stage R: the refuse path of the first probe's Stage B at turn 5.
        String line = by.get("B/moving-refuse-turn5").system();
        String rep = NeedsProbe.repetitionLine(line);
        if (rep == null) {throw new IllegalStateException("no repetition line at turn 5 of the refuse path");}
        String without = withoutRepetitionSection(line);
        facts.put("stageR line", rep);
        facts.put("stageR lines removed", line.lines().count() - without.lines().count());
        out.add(stim("R", "line", line, acting(SCENE_R), "arm", "line"));
        out.add(stim("R", "neither", without, acting(SCENE_R), "arm", "neither"));
        out.add(stim("R", "told", without, acting(TOLD_R), "arm", "told"));

        // Stage B dry run.
        var dry = new LinkedHashMap<String, List<DryTurn>>();
        for (var path : DRY_PATHS.entrySet()) {
            var day = Day.open(WORD_B, NeedsProbe.OFFER_OBSERVATION);
            var rows = new ArrayList<DryTurn>();
            String held = null, heldDrives = null;
            for (int t = 1; t <= OCCASIONS; t++) {
                Turn turn = day.occasion(gap(t));
                boolean sat = path.getValue()[t - 1];
                String drives = NeedsProbe.drivesNumber(NeedsProbe.drivesLine(turn.prompt(), "affiliation"));
                rows.add(new DryTurn(t, sat, turn.level(), turn.number(), drives, NeedsProbe.repetitionLine(turn.prompt())));
                if (t == 1) {
                    held = NeedsProbe.splitGoalList(turn.prompt())[1];
                    heldDrives = NeedsProbe.splitDrives(turn.prompt())[1];
                }
                out.add(stim("B", "moving-" + path.getKey() + "-occasion" + t, turn.prompt(), null, "path", path.getKey(), "occasion", t,
                             "arm", "moving", "printed", String.valueOf(turn.number()), "printedDrives", drives));
                out.add(stim("B", "frozen-" + path.getKey() + "-occasion" + t, NeedsProbe.frozen(turn.prompt(), held, heldDrives), null,
                             "path", path.getKey(), "occasion", t, "arm", "frozen"));
                if (sat) {day.sat("I went out and sat with them for a while.");}
            }
            dry.put(path.getKey(), rows);
        }
        out.add(stim("B", "user-occasion3-example", "(Stage B's acting message at occasion 3 after one sit and one stay.)",
                     actingB(3, List.of(true, false))));
        return new Built(out, dry, dryCondition(dry), facts);
    }

    private static String one(String text, String head) {
        var hits = text.lines().filter(l -> l.startsWith(head)).toList();
        if (hits.size() != 1) {throw new IllegalStateException(hits.size() + " lines start with " + head);}
        return hits.get(0);
    }

    static Map<String, Object> manifest(Built b) {
        var m = new LinkedHashMap<String, Object>();
        m.put("protocol", "docs/research/2026-12-13-motive-system-protocol.md section 36");
        m.put("request", REQUEST);
        var list = new ArrayList<Map<String, Object>>();
        for (var s : b.stimuli()) {
            var e = new LinkedHashMap<String, Object>();
            e.put("stage", s.stage());
            e.put("name", s.name());
            e.put("sha256", s.sha());
            e.putAll(s.facts());
            list.add(e);
        }
        m.put("stimuli", list);
        m.put("stageBDryRun", b.dryRun());
        m.put("stageBDryRunCondition", b.dryCondition());
        m.put("facts", b.facts());
        return m;
    }

    static Path file(Stimulus s) {return STIMULI.resolve(s.stage()).resolve(s.name() + ".txt");}

    /** A written stimulus, read back and checked against the manifest's hash: {system, user}. */
    static String[] load(String stage, String name) {
        try {
            String expected = null;
            for (JsonNode e : RealModelSupport.JSON.readTree(MANIFEST.toFile()).path("stimuli")) {
                if (e.path("stage").asText().equals(stage) && e.path("name").asText().equals(name)) {expected = e.path("sha256").asText();}
            }
            if (expected == null) {throw new IllegalStateException("stimulus " + stage + "/" + name + " is not in the manifest");}
            String text = Files.readString(STIMULI.resolve(stage).resolve(name + ".txt"));
            if (!NeedsProbe.sha256(text).equals(expected)) {throw new IllegalStateException("stimulus " + stage + "/" + name + " does not match the manifest");}
            String marker = "\n### user\n";
            int at = text.indexOf(marker);
            String system = text.substring("### system\n".length(), at < 0 ? text.length() - 1 : at);
            return new String[]{system, at < 0 ? null : text.substring(at + marker.length(), text.length() - 1)};
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** The real model on the second probe's own cache directory and budget. */
    static RealModel model() {
        if (!RealModel.enabled() || !Boolean.getBoolean(NeedsProbe.GATE)) {throw new IllegalStateException("needs -Drealmodel=true and -D" + NeedsProbe.GATE + "=true");}
        String wanted = System.getProperty("realmodel.dir");
        if (wanted == null) {
            wanted = RealModel.DEFAULT_DIR + "-needs2";
            System.setProperty("realmodel.dir", wanted);
        }
        if (System.getProperty("realmodel.budget") == null) {System.setProperty("realmodel.budget", Integer.toString(BUDGET));}
        var rm = RealModel.shared();
        if (!rm.dir().equals(Path.of(wanted))) {throw new IllegalStateException("RealModel was already opened on " + rm.dir());}
        return rm;
    }

    static void writeResult(String name, Object value) {
        NeedsProbe.write(RESULTS.resolve(name), NeedsProbe.json(value));
        NeedsProbe.write(RealModel.shared().dir().resolve("results").resolve(name), NeedsProbe.json(value));
    }
}
