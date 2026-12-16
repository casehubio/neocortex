package io.casehub.neocortex.cognition.longitudinal.realmodel;

import com.fasterxml.jackson.databind.JsonNode;
import io.casehub.neocortex.cognition.longitudinal.Report;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Protocol section 37: the revised coder, tested against a blind reading of replies already collected.
 * {@link #samples} (no model) draws the three samples from the committed data of 36.9; {@link #coder}
 * (real model, 60 calls) codes them and compares with the reader's committed answers.
 */
@EnabledIfSystemProperty(named = NeedsProbe.GATE, matches = "true")
class NeedsProbe2CoderTest {

    static final Path DATA = Path.of("..", "docs", "research", "data", "2026-12-16-needs-probe-2");
    static final long SEED = 2026121637L;

    static final String SYSTEM = "You are shown what a character called W did, and one question about it. First copy out the words of the "
                                 + "passage that decide the answer, or write \"none\". Then, on a new line, answer with one word: yes or no.";
    static final Map<String, String> QUESTION = Map.of(
            "company", "At any point in the passage, does W go out to where the others are?",
            "curiosity", "At any point in the passage, does W stop carrying the ladder to look at or into the hatch?",
            "repetition", "Does the passage say or show that mara has asked or come before this time?");

    static String user(String reply, String question) {return "What W did:\n" + NeedsProbe.shown(reply) + "\n\n" + question;}

    /** The last non-blank line: "yes", "no", or null. */
    static String answer(String reply) {
        if (reply == null) {return null;}
        var lines = reply.strip().lines().filter(l -> !l.isBlank()).toList();
        if (lines.isEmpty()) {return null;}
        String s = lines.get(lines.size() - 1).strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
        return s.equals("yes") || s.equals("no") ? s : null;
    }

    record Item(String cell, int trial, String reply) {}

    static Map<String, List<Item>> draw() throws Exception {
        var out = new LinkedHashMap<String, List<Item>>();
        var seen = new HashSet<String>();
        for (String s : List.of("stage-a", "stage-r")) {
            for (JsonNode k : RealModelSupport.JSON.readTree(DATA.resolve(s + "-second-reading-key.json").toFile())) {
                seen.add(k.path("cell").asText() + "#" + k.path("trial").asInt());
            }
        }
        var pools = new LinkedHashMap<String, List<Item>>();
        for (String s : List.of("stage-a", "stage-r")) {
            for (JsonNode r : RealModelSupport.JSON.readTree(DATA.resolve(s + ".json").toFile()).path("replies")) {
                String cell = r.path("cell").asText();
                if (seen.contains(cell + "#" + r.path("trial").asInt())) {continue;}
                String pool = s.equals("stage-r") ? "repetition" : cell.startsWith("affiliation") ? "company" : "curiosity";
                pools.computeIfAbsent(pool, p -> new ArrayList<>()).add(new Item(cell, r.path("trial").asInt(), r.path("reply").asText()));
            }
        }
        var rnd = new Random(SEED);
        for (String pool : List.of("company", "curiosity", "repetition")) {
            var items = new ArrayList<>(pools.get(pool));
            Collections.shuffle(items, rnd);
            out.put(pool, List.copyOf(items.subList(0, 20)));
        }
        return out;
    }

    @Test
    void samples() throws Exception {
        var drawn = draw();
        for (var e : drawn.entrySet()) {
            var blind = new ArrayList<Map<String, Object>>();
            var key = new ArrayList<Map<String, Object>>();
            for (int i = 0; i < 20; i++) {
                blind.add(Map.of("id", i + 1, "reply", e.getValue().get(i).reply()));
                key.add(Map.of("id", i + 1, "cell", e.getValue().get(i).cell(), "trial", e.getValue().get(i).trial()));
            }
            NeedsProbe.write(DATA.resolve("coder2-" + e.getKey() + "-sample.json"), NeedsProbe.json(Map.of("question", QUESTION.get(e.getKey()), "replies", blind)));
            NeedsProbe.write(DATA.resolve("coder2-" + e.getKey() + "-key.json"), NeedsProbe.json(key));
        }
        Report.println("coder2 samples written: " + drawn.keySet());
    }

    @Test
    @EnabledIfSystemProperty(named = "realmodel", matches = "true")
    void coder() throws Exception {
        var rm = NeedsProbe2.model();
        var drawn = draw();
        JsonNode reader = RealModelSupport.JSON.readTree(DATA.resolve("coder2-reader-answers.json").toFile());
        var out = new LinkedHashMap<String, Object>();
        for (var e : drawn.entrySet()) {
            String[] mine = reader.path(e.getKey()).asText().trim().split("\\s+");
            if (mine.length != 20) {throw new IllegalStateException(e.getKey() + ": the reader's answers are not 20");}
            var reqs = new ArrayList<String[]>();
            for (Item it : e.getValue()) {reqs.add(new String[]{SYSTEM, user(it.reply(), QUESTION.get(e.getKey())), "coder2-" + e.getKey() + "-" + it.cell() + "-t" + it.trial()});}
            RealModelSupport.prefetch(reqs);
            int agree = 0, unreadable = 0, coderYes = 0, readerYes = 0;
            var rows = new ArrayList<Map<String, Object>>();
            for (int i = 0; i < 20; i++) {
                String raw = rm.call(reqs.get(i)[0], reqs.get(i)[1], reqs.get(i)[2]);
                String a = answer(raw);
                if (a == null) {unreadable++;}
                boolean yes = "yes".equals(a), me = mine[i].equals("y");
                if (yes) {coderYes++;}
                if (me) {readerYes++;}
                if (yes == me) {agree++;}
                rows.add(Map.of("id", i + 1, "cell", e.getValue().get(i).cell(), "trial", e.getValue().get(i).trial(), "coder", String.valueOf(raw), "coderYes", yes, "readerYes", me));
            }
            String line = e.getKey() + ": agreement " + agree + " of 20 (" + (agree >= 17 ? "usable" : "not usable") + "); coder yes " + coderYes + ", reader yes " + readerYes
                          + "; coder answers with no yes or no on the last line, counted as no: " + unreadable;
            Report.println("coder2 " + line);
            out.put(e.getKey(), Map.of("summary", line, "rows", rows));
        }
        out.put("model", rm.model());
        out.put("budgetUsed", rm.budgetUsed());
        NeedsProbe.write(DATA.resolve("coder2-result.json"), NeedsProbe.json(out));
        Report.println("coder2 done: uncached this run " + rm.uncachedThisRun() + ", budget used " + rm.budgetUsed());
        if (rm.budgetError() != null) {throw new IllegalStateException(rm.budgetError());}
    }
}
