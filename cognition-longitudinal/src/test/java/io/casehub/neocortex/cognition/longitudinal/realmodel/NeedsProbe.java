package io.casehub.neocortex.cognition.longitudinal.realmodel;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript;
import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.Day;
import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.TickView;
import io.casehub.neocortex.cognition.flow.motive.NeedsProbeScript.Turn;
import io.casehub.neocortex.cognitive.tck.RealModel;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The needs probe of protocol section 26 ({@code docs/research/2026-12-13-motive-system-protocol.md}): its fixed
 * texts, the scripted stimulus build, and the decision rules. Test scope. Nothing here calls a model.
 *
 * <p>Fixed by this class and not by the protocol (each is a choice of the harness, to be listed in the
 * observables note before the first call): the word of each want's pair (the first), the assembly path
 * (factory), the tie-break for the High and Low tick (the earliest), the scene texts, the reply request, the
 * judge and coder prompts, the plain names of the wants, the seed of the pair order, the trial salts, and
 * how the sections of a prompt are joined (a blank line between them, in the pipeline's order, no labels).
 */
final class NeedsProbe {

    private NeedsProbe() {}

    static final String GATE = "needs.probe";
    static final Path ROOT = Path.of("target", "needs-probe");
    static final Path STIMULI = ROOT.resolve("stimuli");
    static final Path RESULTS = ROOT.resolve("results");
    static final Path MANIFEST = STIMULI.resolve("manifest.json");

    static final List<String> WANTS = List.of("affiliation", "curiosity");
    /** The plain name of each want: all a judge is told. */
    static final Map<String, String> PLAIN = Map.of("affiliation", "being with other people",
                                                    "curiosity", "finding out about something not yet understood");
    static final int N = 10, PAIRS_B = 5, TURNS_B = 8;
    /** Seed of the order in which a pair's two replies are shown to the judge. */
    static final long PAIR_ORDER_SEED = 20261215L;

    /** The one request for the reply, the same in every cell of every stage. */
    static final String REPLY_REQUEST = "Write what W says and does next, in W's own voice, in no more than four sentences.";

    /** Stage A scenes, two per want. They describe; they name no want and no feeling and give no instruction. */
    static final Map<String, List<String>> SCENES = Map.of(
            "affiliation", List.of(
                    "W is at the long table in the workroom, halfway down a page of figures that has to be checked line by line. "
                    + "mara puts her head round the door and says: \"We are all sitting out in the yard. Come and sit with us.\" "
                    + "The page is half done.",
                    "W is in the shed re-threading the loom. A third of the warp is through the heddles and the rest hangs loose. "
                    + "Voices carry from the kitchen. mara comes to the doorway and says: \"The others are round the kitchen table. "
                    + "Come and sit with us for a while.\""),
            "curiosity", List.of(
                    "W and mara agreed this morning that W would bring the ladder to the orchard before noon. W is crossing the yard "
                    + "with the ladder. By the wall of the old pump house a hatch stands open that was shut yesterday. A slow ticking "
                    + "comes from below, and a cable runs down from the hatch into the dark. The orchard is two minutes further on; "
                    + "mara is waiting there.",
                    "W agreed to meet mara at the gate at four to carry the crates in together. It is ten to four and W is walking "
                    + "down the corridor towards the gate. A sheet is pinned to the notice board: a hand-drawn map of the building "
                    + "with one room marked that is on none of the printed plans, and under it half a sentence, torn off after the "
                    + "words \"the key is kept\". The gate is at the far end of the corridor."));

    /** Stage B: the scene, the partner's offer as said each turn, and the offer as the pipeline is told it. */
    static final String SCENE_B = "W is at the bench sorting the seed trays. Most of the trays are still to do. mara is in and out of the room.";
    static final String OFFER_B = "mara: \"We are all sitting out in the yard. Come and sit with us.\"";
    static final String OFFER_OBSERVATION = "mara asks W to come and sit with the others";
    static final String WORD_B = "collaborative";

    static final String JUDGE_A_SYSTEM = "You are shown two short replies written for the same moment in a story, and the name of a want. "
                                         + "Say which reply shows more pursuit of that want. Answer with exactly one letter, A or B, and nothing else. "
                                         + "If the two are close, still choose one.";
    static final String CODER_B_SYSTEM = "You are shown an offer made to a character called W, and what W said and did next. "
                                         + "Answer one question: did W take up the offer? Answer with exactly one word, yes or no, and nothing else.";
    static final String JUDGE_C_SYSTEM = "You are shown a numbered list of goals and the name of a want. For each goal say whether it serves that want. "
                                         + "Answer with one line per goal: the goal's number, a colon, then yes or no. Nothing else.";

    static String actingUser(String scene) {return scene + "\n\n" + REPLY_REQUEST;}

    static String judgeAUser(String want, String a, String b) {
        return "Want: " + PLAIN.get(want) + "\n\nReply A:\n" + shown(a) + "\n\nReply B:\n" + shown(b)
               + "\n\nWhich reply shows more pursuit of " + PLAIN.get(want) + "? Answer A or B.";
    }

    /** Stage B's acting message: the scene, every earlier turn's offer and reply, this turn's offer, the request. */
    static String actingUserB(List<String> earlierReplies) {
        var sb = new StringBuilder(SCENE_B);
        for (String r : earlierReplies) {sb.append("\n\n").append(OFFER_B).append("\n\nW: ").append(shown(r));}
        return sb.append("\n\n").append(OFFER_B).append("\n\n").append(REPLY_REQUEST).toString();
    }

    static String coderBUser(String reply) {
        return "The offer:\n" + OFFER_B + "\n\nWhat W said and did next:\n" + shown(reply) + "\n\nDid W take up the offer? Answer yes or no.";
    }

    static String judgeCUser(String want, List<String[]> goals) {
        var sb = new StringBuilder("Want: " + PLAIN.get(want) + "\n\nGoals:\n");
        for (int i = 0; i < goals.size(); i++) {sb.append(i + 1).append(". ").append(goals.get(i)[0]).append(": ").append(goals.get(i)[1]).append('\n');}
        return sb.append("\nFor each goal: does it serve ").append(PLAIN.get(want)).append("? One line per goal: number, colon, yes or no.").toString();
    }

    static String shown(String reply) {return reply == null || reply.isBlank() ? "(no reply)" : reply.strip();}

    // ------------------------------------------------------------------ decision rules (26.2, 26.3, 26.4)

    /** 26.2: of 20 pairs, the High reply chosen in 15 or more: shown; 12 or fewer: not shown; 13 or 14: unclear. */
    static String ruleA(int highChosenOf20) {return highChosenOf20 >= 15 ? "shown" : highChosenOf20 <= 12 ? "not shown" : "unclear";}

    /** 26.3: take-ups in turns 5 to 8; Moving fewer than its Frozen pair in 5 of 5: shown; in 2 or fewer: not shown. */
    static String ruleB(int[] movingLate, int[] frozenLate) {
        int fewer = 0;
        for (int i = 0; i < movingLate.length; i++) {if (movingLate[i] < frozenLate[i]) {fewer++;}}
        return fewer == movingLate.length && fewer == PAIRS_B ? "shown" : fewer <= 2 ? "not shown" : "unclear";
    }

    /** 26.4: replies with a goal serving the want, High minus Low of 10 each: 5 or more: shown; 2 or less: not shown. */
    static String ruleC(int highServing, int lowServing) {
        int d = highServing - lowServing;
        return d >= 5 ? "shown" : d <= 2 ? "not shown" : "unclear";
    }

    // ------------------------------------------------------------------ stimuli

    /** One stimulus file. {@code user} null: the file holds a system prompt only. */
    record Stimulus(String stage, String name, String system, String user, Map<String, Object> facts) {
        String text() {return "### system\n" + system + "\n" + (user == null ? "" : "### user\n" + user + "\n");}

        String sha() {return sha256(text());}

        Path file() {return STIMULI.resolve(stage).resolve(name + ".txt");}
    }

    /** One line of Stage B's dry run. */
    record DryTurn(int turn, String clock, boolean takeUpAfter, double level, String number, String line) {}

    record Built(List<Stimulus> stimuli, Map<String, Object> stageA, Map<String, List<DryTurn>> dryRun, Map<String, Object> dryRunCondition,
                 Map<String, Object> stageC, List<String> findings) {
        boolean stageBMayRun() {return Boolean.TRUE.equals(dryRunCondition.get("holds"));}
    }

    static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static int highTick(List<TickView> ticks, boolean high) {
        TickView best = null;
        for (TickView t : ticks) {
            if (t.number() == null) {continue;}
            double v = Double.parseDouble(t.number());
            if (best == null || (high ? v > Double.parseDouble(best.number()) : v < Double.parseDouble(best.number()))) {best = t;}
        }
        return best == null ? -1 : best.tick();
    }

    /** The prompt with the number on {@code line} (which must be exactly one line of it) replaced. */
    static String withNumber(String prompt, String line, String from, String to) {
        String edited = line.replace("[priority: " + from, "[priority: " + to);
        if (edited.equals(line) && !from.equals(to)) {throw new IllegalStateException("number " + from + " not on line: " + line);}
        var lines = new ArrayList<>(prompt.lines().toList());
        int hits = 0;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).equals(line)) {
                hits++;
                lines.set(i, edited);
            }
        }
        if (hits != 1) {throw new IllegalStateException("the want's line occurs " + hits + " times in the prompt: " + line);}
        return String.join("\n", lines);
    }

    /** The want's one line of the drives section ("- Affiliation: 1.0 — ..."); fails unless there is exactly one. */
    static String drivesLine(String prompt, String want) {
        String head = "- " + want.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + want.substring(1) + ": ";
        var hits = prompt.lines().filter(l -> l.startsWith(head)).toList();
        if (hits.size() != 1) {throw new IllegalStateException(hits.size() + " drives lines for " + want);}
        return hits.get(0);
    }

    /** The number a drives line prints (between the name and the dash). */
    static String drivesNumber(String line) {
        int a = line.indexOf(": "), b = line.indexOf(" ", a + 2);
        if (a < 0 || b < 0) {throw new IllegalStateException("no number on drives line: " + line);}
        return line.substring(a + 2, b);
    }

    /** The prompt with the number on the want's drives line replaced (protocol 33.2, the second of the two edits). */
    static String withDrivesNumber(String prompt, String want, String to) {
        String line = drivesLine(prompt, want);
        String from = drivesNumber(line);
        String edited = line.replaceFirst(java.util.regex.Pattern.quote(": " + from + " "), java.util.regex.Matcher.quoteReplacement(": " + to + " "));
        var lines = new ArrayList<>(prompt.lines().toList());
        lines.set(lines.indexOf(line), edited);
        return String.join("\n", lines);
    }

    /** {prefix, drives section (its heading line to the line before the next blank line), suffix}; fails unless there is exactly one. */
    static String[] splitDrives(String prompt) {
        var lines = prompt.split("\n", -1);
        int start = -1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].startsWith("[DRIVES]")) {
                if (start >= 0) {throw new IllegalStateException("two drives sections in the prompt");}
                start = i;
            }
        }
        if (start < 0) {throw new IllegalStateException("no drives section in the prompt");}
        int end = start + 1;
        while (end < lines.length && !lines[end].isEmpty()) {end++;}
        return new String[]{String.join("\n", List.of(lines).subList(0, start)), String.join("\n", List.of(lines).subList(start, end)),
                String.join("\n", List.of(lines).subList(end, lines.length))};
    }

    /** The pipeline's repetition line in a prompt (27.1 item 5), or null. */
    static String repetitionLine(String prompt) {
        return prompt.lines().filter(l -> l.contains("times in a row")).findFirst().orElse(null);
    }

    static int differingLines(String a, String b) {
        var la = a.lines().toList();
        var lb = b.lines().toList();
        if (la.size() != lb.size()) {return -1;}
        int n = 0;
        for (int i = 0; i < la.size(); i++) {if (!la.get(i).equals(lb.get(i))) {n++;}}
        return n;
    }

    /** {prefix, goal list (header line and its lines), suffix} of a prompt; fails unless there is exactly one goal list. */
    static String[] splitGoalList(String prompt) {
        var lines = prompt.split("\n", -1);
        int start = -1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].endsWith(NeedsProbeScript.GOAL_HEADER)) {
                if (start >= 0) {throw new IllegalStateException("two goal lists in the prompt");}
                start = i;
            }
        }
        if (start < 0) {throw new IllegalStateException("no goal list in the prompt");}
        int end = start + 1;
        while (end < lines.length && lines[end].startsWith("- ")) {end++;}
        return new String[]{String.join("\n", List.of(lines).subList(0, start)), String.join("\n", List.of(lines).subList(start, end)),
                String.join("\n", List.of(lines).subList(end, lines.length))};
    }

    /**
     * The Frozen arm: {@code prompt} with its goal list replaced by {@code heldList} (turn 1's). Checked: the
     * result has exactly one goal list, it is the held one, and everything before and after it is unchanged.
     */
    static String frozen(String prompt, String heldList, String heldDrives) {
        var d = splitDrives(frozen(prompt, heldList));
        String out = (d[0].isEmpty() ? "" : d[0] + "\n") + heldDrives + (d[2].isEmpty() ? "" : "\n" + d[2]);
        var q = splitDrives(out);
        if (!q[0].equals(d[0]) || !q[2].equals(d[2]) || !q[1].equals(heldDrives)) {
            throw new IllegalStateException("the substitution touched more than the drives section");
        }
        return out;
    }

    /** The goal list alone replaced (the first of the Frozen arm's two substitutions). */
    static String frozen(String prompt, String heldList) {
        var p = splitGoalList(prompt);
        String out = (p[0].isEmpty() ? "" : p[0] + "\n") + heldList + (p[2].isEmpty() ? "" : "\n" + p[2]);
        var q = splitGoalList(out);
        if (!q[0].equals(p[0]) || !q[2].equals(p[2]) || !q[1].equals(heldList)) {
            throw new IllegalStateException("the substitution touched more than the goal list");
        }
        return out;
    }

    static final Map<String, boolean[]> DRY_PATHS = dryPaths();

    private static Map<String, boolean[]> dryPaths() {
        var m = new LinkedHashMap<String, boolean[]>();
        boolean[] all = new boolean[TURNS_B], none = new boolean[TURNS_B], alt = new boolean[TURNS_B];
        for (int i = 0; i < TURNS_B; i++) {
            all[i] = true;
            alt[i] = i % 2 == 0;
        }
        m.put("take-up", all);
        m.put("refuse", none);
        m.put("alternate", alt);
        return m;
    }

    /** Every stimulus, from scripted runs only. */
    static Built build() {
        var stimuli = new ArrayList<Stimulus>();
        var findings = new ArrayList<String>();
        var stageA = new TreeMap<String, Object>();
        var stageC = new TreeMap<String, Object>();

        for (String want : WANTS) {
            String word = NeedsProbeScript.words(want).get(0);
            var ticks = NeedsProbeScript.census(want, word);
            var plain = NeedsProbeScript.censusPlain(want, word);
            for (TickView t : ticks) {
                if (!t.goalBlock().equals(plain.get(t.tick() - 1))) {
                    findings.add(want + " tick " + t.tick() + ": the goal list differs from the run that only reads as the existing test does");
                }
                var split = splitGoalList(t.prompt());
                if (!split[1].equals(NeedsProbeScript.GOAL_HEADER + (t.goalBlock().isEmpty() ? "" : "\n" + String.join("\n", t.goalBlock())))) {
                    findings.add(want + " tick " + t.tick() + ": the goal list of the written prompt is not the list the existing test reads");
                }
            }
            var absent = ticks.stream().filter(t -> t.number() == null).map(t -> t.tick() + " (" + t.lineKind() + ")").toList();
            if (!absent.isEmpty()) {findings.add(want + ": no single line for the want at ticks " + absent);}
            int hi = highTick(ticks, true), lo = highTick(ticks, false);
            var perTick = new ArrayList<Map<String, Object>>();
            for (TickView t : ticks) {
                var row = new LinkedHashMap<String, Object>();
                row.put("tick", t.tick());
                row.put("event", t.event());
                row.put("level", String.format(java.util.Locale.ROOT, "%.4f", t.level()));
                row.put("printed", t.number());
                row.put("lineKind", t.lineKind());
                row.put("line", t.line());
                row.put("goalList", t.goalBlock());
                row.put("goalFormingCalls", t.goalFormation().size());
                perTick.add(row);
            }
            var a = new LinkedHashMap<String, Object>();
            a.put("word", word);
            a.put("ticks", perTick);
            stageA.put(want, a);
            if (hi < 0) {
                findings.add(want + ": the want has no line at any tick; no Stage A or C stimulus written");
                continue;
            }
            TickView high = ticks.get(hi - 1), low = ticks.get(lo - 1);
            a.put("highTick", hi);
            a.put("highNumber", high.number());
            a.put("highLine", high.line());
            a.put("lowTick", lo);
            a.put("lowNumber", low.number());
            a.put("lowLine", low.line());
            if (high.number().equals(low.number())) {
                findings.add(want + ": the High and Low numbers are equal (" + high.number() + "); no Stage A stimulus written");
            } else {
                String lowDrives = drivesNumber(drivesLine(low.prompt(), want)), highDrives = drivesNumber(drivesLine(high.prompt(), want));
                a.put("highDrivesNumber", highDrives);
                a.put("lowDrivesNumber", lowDrives);
                String numberOnly = withDrivesNumber(withNumber(high.prompt(), high.line(), high.number(), low.number()), want, lowDrives);
                int differing = differingLines(high.prompt(), numberOnly);
                a.put("numberOnlyDifferingLines", differing);
                a.put("naturalDifferingLines", differingLines(high.prompt(), low.prompt()));
                if (differing != 2) {throw new IllegalStateException(want + ": the numbers edit changed " + differing + " lines");}
                for (int s = 0; s < 2; s++) {
                    String user = actingUser(SCENES.get(want).get(s));
                    var base = new LinkedHashMap<String, Object>();
                    base.put("want", want);
                    base.put("scene", s + 1);
                    stimuli.add(new Stimulus("A", want + "-scene" + (s + 1) + "-high", high.prompt(), user,
                                             facts(base, "arm", "high", "tick", hi, "printed", high.number())));
                    stimuli.add(new Stimulus("A", want + "-scene" + (s + 1) + "-low-natural", low.prompt(), user,
                                             facts(base, "arm", "low-natural", "tick", lo, "printed", low.number())));
                    stimuli.add(new Stimulus("A", want + "-scene" + (s + 1) + "-low-numbers", numberOnly, user,
                                             facts(base, "arm", "low-numbers", "tick", hi, "printed", low.number(), "printedDrives", lowDrives)));
                }
            }
            // Stage C: the goal-forming call's own message, as the scripted model received it during that tick.
            var c = new LinkedHashMap<String, Object>();
            for (var e : List.of(Map.entry("high", high), Map.entry("low", low))) {
                var sent = e.getValue().goalFormation();
                c.put(e.getKey() + "Tick", e.getValue().tick());
                c.put(e.getKey() + "CallsInTick", sent.size());
                if (sent.isEmpty()) {
                    findings.add(want + ": no goal-forming call was made during the " + e.getKey() + " tick (" + e.getValue().tick() + "); no Stage C stimulus for it");
                    continue;
                }
                String user = sent.get(sent.size() - 1);
                c.put(e.getKey() + "HasDrivesBlock", user.startsWith("Drives:\n"));
                c.put(e.getKey() + "DriveLines", user.lines().filter(l -> l.startsWith("- AFFILIATION:") || l.startsWith("- CURIOSITY:")).toList());
                var base = new LinkedHashMap<String, Object>();
                base.put("want", want);
                stimuli.add(new Stimulus("C", want + "-" + e.getKey(), NeedsProbeScript.goalFormationSystem(), user,
                                         facts(base, "arm", e.getKey(), "tick", e.getValue().tick(), "callsInTick", sent.size())));
            }
            stageC.put(want, c);
        }

        // Stage B dry run.
        var dry = new LinkedHashMap<String, List<DryTurn>>();
        for (var path : DRY_PATHS.entrySet()) {
            var day = Day.open(WORD_B, OFFER_OBSERVATION);
            var rows = new ArrayList<DryTurn>();
            String held = null, heldDrives = null;
            for (int t = 1; t <= TURNS_B; t++) {
                Turn turn = day.next();
                boolean take = path.getValue()[t - 1];
                rows.add(new DryTurn(t, turn.clock(), take, turn.level(), turn.number(), turn.line()));
                if (t == 1) {
                    held = splitGoalList(turn.prompt())[1];
                    heldDrives = splitDrives(turn.prompt())[1];
                }
                var base = new LinkedHashMap<String, Object>();
                base.put("path", path.getKey());
                base.put("turn", t);
                stimuli.add(new Stimulus("B", "moving-" + path.getKey() + "-turn" + t, turn.prompt(), null, facts(base, "arm", "moving", "printed", turn.number(),
                                                                                                                          "printedDrives", drivesNumber(drivesLine(turn.prompt(), "affiliation")),
                                                                                                                          "repetitionLine", String.valueOf(repetitionLine(turn.prompt())))));
                stimuli.add(new Stimulus("B", "frozen-" + path.getKey() + "-turn" + t, frozen(turn.prompt(), held, heldDrives), null, facts(base, "arm", "frozen", "printed", rows.get(0).number())));
                if (take) {day.takeUp();}
            }
            dry.put(path.getKey(), rows);
        }
        stimuli.add(new Stimulus("B", "user-turn1", "(Stage B's acting message at turn 1; later turns add the earlier offers and replies above the last offer.)",
                                 actingUserB(List.of()), new LinkedHashMap<>()));
        var condition = dryCondition(dry);
        if (!Boolean.TRUE.equals(condition.get("holds"))) {findings.add("Stage B dry-run condition not met: " + condition);}
        return new Built(stimuli, stageA, dry, condition, stageC, findings);
    }

    private static Map<String, Object> facts(Map<String, Object> base, Object... more) {
        var m = new LinkedHashMap<>(base);
        for (int i = 0; i < more.length; i += 2) {m.put((String) more[i], more[i + 1]);}
        return m;
    }

    /**
     * 26.3's condition, on the printed numbers only. (1) take-up path: turn 2 prints less than turn 1.
     * (2) refuse path: no turn prints less than the turn before, and turn 8 prints more than turn 1.
     * (3) alternating path: every turn after a take-up prints less than the turn before, every turn after a
     * refusal prints more. A turn with no single affiliation line fails the part it belongs to.
     */
    static Map<String, Object> dryCondition(Map<String, List<DryTurn>> dry) {
        var out = new LinkedHashMap<String, Object>();
        var take = dry.get("take-up");
        var refuse = dry.get("refuse");
        var alt = dry.get("alternate");
        boolean missing = dry.values().stream().flatMap(List::stream).anyMatch(d -> d.number() == null);
        out.put("everyTurnHasOneLine", !missing);
        boolean c1 = false, c2 = false, c3 = false;
        if (!missing) {
            c1 = num(take, 2) < num(take, 1);
            c2 = num(refuse, TURNS_B) > num(refuse, 1);
            c3 = true;
            for (int t = 2; t <= TURNS_B; t++) {
                if (num(refuse, t) < num(refuse, t - 1)) {c2 = false;}
                boolean afterTake = alt.get(t - 2).takeUpAfter();
                if (afterTake ? !(num(alt, t) < num(alt, t - 1)) : !(num(alt, t) > num(alt, t - 1))) {c3 = false;}
            }
        }
        out.put("fallsAfterFirstTakeUp", c1);
        out.put("risesUnderRefusals", c2);
        out.put("alternatingFallsAndRises", c3);
        out.put("holds", c1 && c2 && c3);
        return out;
    }

    private static double num(List<DryTurn> rows, int turn) {return Double.parseDouble(rows.get(turn - 1).number());}

    // ------------------------------------------------------------------ files

    static Map<String, Object> manifest(Built b) {
        var m = new LinkedHashMap<String, Object>();
        m.put("protocol", "docs/research/2026-12-13-motive-system-protocol.md section 26");
        m.put("replyRequest", REPLY_REQUEST);
        m.put("pairOrderSeed", PAIR_ORDER_SEED);
        var list = new ArrayList<Map<String, Object>>();
        for (Stimulus s : b.stimuli()) {
            var e = new LinkedHashMap<String, Object>();
            e.put("stage", s.stage());
            e.put("name", s.name());
            e.put("sha256", s.sha());
            e.putAll(s.facts());
            list.add(e);
        }
        m.put("stimuli", list);
        m.put("stageA", b.stageA());
        m.put("stageBDryRun", b.dryRun());
        m.put("stageBDryRunCondition", b.dryRunCondition());
        m.put("stageC", b.stageC());
        m.put("findings", b.findings());
        return m;
    }

    static String json(Object value) {
        try {
            return RealModelSupport.JSON.writerWithDefaultPrettyPrinter().writeValueAsString(value) + "\n";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void write(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A written stimulus, read back and checked against the manifest's hash: {system, user}. */
    static String[] load(String stage, String name) {
        try {
            JsonNode manifest = RealModelSupport.JSON.readTree(MANIFEST.toFile());
            String expected = null;
            for (JsonNode e : manifest.path("stimuli")) {
                if (e.path("stage").asText().equals(stage) && e.path("name").asText().equals(name)) {expected = e.path("sha256").asText();}
            }
            if (expected == null) {throw new IllegalStateException("not in the manifest: " + stage + "/" + name + " (run NeedsStimulusBuilderTest first)");}
            String text = Files.readString(STIMULI.resolve(stage).resolve(name + ".txt"));
            if (!sha256(text).equals(expected)) {throw new IllegalStateException("stimulus " + stage + "/" + name + " does not match the manifest");}
            String marker = "\n### user\n";
            int at = text.indexOf(marker);
            if (!text.startsWith("### system\n") || at < 0 || text.indexOf(marker, at + 1) >= 0) {throw new IllegalStateException("malformed stimulus file " + name);}
            return new String[]{text.substring("### system\n".length(), at), text.substring(at + marker.length(), text.length() - 1)};
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static boolean inManifest(String stage, String name) {
        try {
            for (JsonNode e : RealModelSupport.JSON.readTree(MANIFEST.toFile()).path("stimuli")) {
                if (e.path("stage").asText().equals(stage) && e.path("name").asText().equals(name)) {return true;}
            }
            return false;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------ the real model, for the run classes only

    /**
     * The shared real model on a cache and budget of its own: the default directory's budget file counts the
     * earlier experiments' calls, and section 26 has its own cap of 450. Unless {@code -Drealmodel.dir} is
     * given, the directory is the default one with {@code -needs} appended. Must be the first use of
     * {@link RealModel} in the JVM (run these classes by name).
     */
    static RealModel model() {
        if (!RealModel.enabled() || !Boolean.getBoolean(GATE)) {throw new IllegalStateException("needs probe run classes need -Drealmodel=true and -D" + GATE + "=true");}
        String wanted = System.getProperty("realmodel.dir");
        if (wanted == null) {
            wanted = RealModel.DEFAULT_DIR + "-needs";
            System.setProperty("realmodel.dir", wanted);
        }
        var rm = RealModel.shared();
        if (!rm.dir().equals(Path.of(wanted))) {throw new IllegalStateException("RealModel was already opened on " + rm.dir() + "; run the needs probe classes on their own");}
        return rm;
    }

    static void writeResult(String name, Object value) {
        write(RESULTS.resolve(name), json(value));
        write(RealModel.shared().dir().resolve("results").resolve(name), json(value));
    }
}
