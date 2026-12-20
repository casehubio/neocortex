package io.casehub.neocortex.cognitive.tck;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Runs one cell of the kit: an entry, on one arm, with one model, {@link Verdict#N} calls per form. The system
 * prompt is the entry's brief (briefed), the engine's own prompt (emergent), or the engine's prompt with the body
 * of the brief after it (diagnosis: matrix row P0). The user message is the entry's situation and request. The
 * last word of each reply is counted when it is one of the entry's words.
 *
 * <p>{@link #run} makes the calls; {@link #write} keeps every reply in {@code data/}; {@link #record} adds the row
 * to {@code results.yaml} and writes the table again. Nothing here decides whether a run may be made: that is the
 * owner's go-ahead, and the command line ({@link Tck}) asks for it.
 */
public final class Runner {

    public static final String BRIEFED = Result.BRIEFED, EMERGENT = Result.EMERGENT, DIAGNOSIS = "diagnosis";
    public static final List<String> ARMS = List.of(BRIEFED, EMERGENT, DIAGNOSIS);
    /** What a reply counts as when its last word is none of the entry's words, or there was no reply. */
    public static final String NONE = "none";

    /** One reply. {@code word} is the counted word, or "null" when the last word was none of the entry's. */
    public record Trial(String form, int trial, String word, String reply) {}

    /**
     * What a run gave. {@code counts}: form to word to count, in the entry's order of forms. {@code more} and
     * {@code less}: the expected word's count in the form where it should come more often, and in the other.
     * {@code prompts}: form to the SHA-256 of the system prompt sent, and "user" to that of the user message.
     */
    public record Run(Entry entry, String arm, String model, List<String> modelIds, Map<String, String> roles,
                      Map<String, Map<String, Integer>> counts, int more, int less, List<Trial> trials, Map<String, String> prompts) {

        public String verdict() {return Verdict.of(more, less);}

        /** "GB-001 briefed haiku: {unmet={TALK=20}, met={LEDGER=20}} -> TALK 20 against 0: pass" */
        public String summary() {
            return entry.id() + " " + arm + " " + model + ": " + counts + " -> " + entry.expect().word() + " " + more + " against " + less + ": " + verdict();
        }
    }

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Pattern WORD = Pattern.compile("[A-Za-z]+");

    private final Kit kit;
    private final Function<String, ModelClient> models;
    private final EmergentPrompt emergent;
    private final int parallel;

    /**
     * @param models   the client for a model name, as a roles file names it
     * @param emergent the engine's prompt for the emergent and diagnosis arms
     * @param parallel the most calls made at once
     */
    public Runner(Kit kit, Function<String, ModelClient> models, EmergentPrompt emergent, int parallel) {
        this.kit = kit;
        this.models = models;
        this.emergent = emergent;
        this.parallel = Math.max(1, parallel);
    }

    /**
     * The last run of letters in the reply, in capitals, when it is one of {@code allowed}; else null. The last
     * line is not enough: replies end "… instead. TRAYS" (protocol 39.6).
     */
    public static String lastWord(String reply, List<String> allowed) {
        if (reply == null) {return null;}
        var m = WORD.matcher(reply);
        String last = null;
        while (m.find()) {last = m.group();}
        return last != null && allowed.contains(last.toUpperCase(Locale.ROOT)) ? last.toUpperCase(Locale.ROOT) : null;
    }

    /** The system prompts of the entry's two forms on {@code arm}, in the entry's order of forms. */
    public List<String> systems(Entry entry, String arm) {return systems(entry, arm, emergent);}

    /** As {@link #systems(Entry, String)}, with the emergent arm's prompt from {@code emergent}. */
    public static List<String> systems(Entry entry, String arm, EmergentPrompt emergent) {
        if (!ARMS.contains(arm)) {throw new IllegalArgumentException("arm is one of " + ARMS + ", not '" + arm + "'");}
        var out = new ArrayList<String>();
        for (String form : entry.formNames()) {
            String brief = entry.forms().get(form);
            if (arm.equals(BRIEFED)) {
                out.add(brief);
                continue;
            }
            if (!emergent.covers(entry)) {
                throw new IllegalStateException("no emergent prompt for " + entry.id() + " yet: the engine cannot be given its character and states (see TODO.md)");
            }
            String own = emergent.build(entry, form);
            // Diagnosis: the engine's own prompt, then the brief without its opening paragraph (who is writing).
            out.add(arm.equals(EMERGENT) ? own : own + "\n\n" + brief.substring(brief.indexOf("\n\n") + 2));
        }
        return out;
    }

    /** The salt of trial {@code i} (from 1) of a cell: what tells one trial of a prompt from the next. */
    public static String salt(Entry entry, String arm, int i) {return "tck-" + entry.id() + "-" + arm + "-t" + i;}

    /** How many of the cell's calls are not held yet, so would be made. */
    public int uncached(Entry entry, String arm, Roles roles) {
        ModelClient client = models.apply(roles.model(Roles.CHARACTER));
        int n = 0;
        for (String system : systems(entry, arm)) {
            for (int i = 1; i <= Verdict.N; i++) {
                if (!client.isCached(system, entry.user(), salt(entry, arm, i))) {n++;}
            }
        }
        return n;
    }

    /** Makes the cell's calls ({@link Verdict#N} per form; held replies are not asked for again) and counts the word. */
    public Run run(Entry entry, String arm, Roles roles) {
        ModelClient client = models.apply(roles.model(Roles.CHARACTER));
        List<String> systems = systems(entry, arm), names = entry.formNames();
        String user = entry.user();
        var counts = new LinkedHashMap<String, Map<String, Integer>>();
        var trials = new ArrayList<Trial>();
        var prompts = new LinkedHashMap<String, String>();
        var pool = Executors.newFixedThreadPool(parallel);
        try {
            for (int f = 0; f < names.size(); f++) {
                String system = systems.get(f), form = names.get(f);
                prompts.put(form, sha256(system));
                var replies = new ArrayList<Future<String>>();
                for (int i = 1; i <= Verdict.N; i++) {
                    String salt = salt(entry, arm, i);
                    replies.add(pool.submit(() -> client.call(system, user, salt)));
                }
                counts.put(form, new LinkedHashMap<>());
                for (int i = 0; i < replies.size(); i++) {
                    String reply = replies.get(i).get();
                    String word = lastWord(reply, entry.words());
                    counts.get(form).merge(word == null ? NONE : word, 1, Integer::sum);
                    trials.add(new Trial(form, i + 1, String.valueOf(word), String.valueOf(reply)));
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (ExecutionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } finally {
            pool.shutdownNow();
        }
        prompts.put("user", sha256(user));
        var expect = entry.expect();
        int more = counts.get(expect.more()).getOrDefault(expect.word(), 0), less = counts.get(expect.less()).getOrDefault(expect.word(), 0);
        var used = new LinkedHashMap<String, String>();
        var ids = client.modelIds();
        used.put(Roles.CHARACTER, ids.size() == 1 ? ids.get(0) : client.model());
        if (!arm.equals(BRIEFED)) {used.put(Roles.ENGINE, Roles.SCRIPTED);}
        return new Run(entry, arm, client.model(), ids, used, counts, more, less, List.copyOf(trials), prompts);
    }

    /** The data file of a cell, as a path from the repository root. */
    public String dataPath(Run run) {
        return kit.root().relativize(kit.dir().resolve(Kit.DATA).resolve(run.entry().id() + "-" + run.arm() + "-" + run.model() + ".json")).toString().replace('\\', '/');
    }

    /** Writes every reply of the run to its data file and returns the file. */
    public Path write(Run run) {
        var out = new LinkedHashMap<String, Object>();
        out.put("entry", run.entry().id());
        out.put("arm", run.arm());
        out.put("model", run.model());
        out.put("modelIds", run.modelIds());
        out.put("roles", run.roles());
        out.put("counts", run.counts());
        out.put("verdict", run.verdict());
        out.put("promptSha256", run.prompts());
        var rows = new ArrayList<Map<String, Object>>();
        for (Trial t : run.trials()) {
            var row = new LinkedHashMap<String, Object>();
            row.put("form", t.form());
            row.put("trial", t.trial());
            row.put("word", t.word());
            row.put("reply", t.reply());
            rows.add(row);
        }
        out.put("rows", rows);
        Path file = kit.root().resolve(dataPath(run));
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, JSON.writerWithDefaultPrettyPrinter().writeValueAsString(out) + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return file;
    }

    /**
     * Adds the run's row to {@code results.yaml} and writes the table again. {@code evidence} is the protocol
     * section that holds the prediction and will hold the result; it has to exist. Returns false, changing
     * nothing, when the file already has a row for the same cell, date and section.
     *
     * @throws IllegalStateException for the diagnosis arm (it is no cell of the table), when the data file is not
     *                               written, or when the run was not served by exactly one model id
     */
    public boolean record(Run run, String evidence, LocalDate date) {
        if (run.arm().equals(DIAGNOSIS)) {throw new IllegalStateException("a diagnosis run is no row of results.yaml: its numbers go in the protocol and the matrix");}
        if (!kit.protocolSections().contains(evidence)) {throw new IllegalStateException("the protocol has no section " + evidence);}
        if (run.modelIds().size() != 1) {
            throw new IllegalStateException("the run was served by " + run.modelIds() + ", not by one model: read the data file and write the row by hand");
        }
        if (!Files.exists(kit.root().resolve(dataPath(run)))) {throw new IllegalStateException("write the data file first");}
        String model = run.modelIds().get(0);
        Kit now = Kit.open(kit.dir());
        boolean there = now.results(run.entry().id(), run.arm(), model).stream().anyMatch(r -> r.date().equals(date.toString()) && r.evidence().equals(evidence));
        if (there) {return false;}
        var roles = new ArrayList<String>();
        run.roles().forEach((role, m) -> roles.add(role + ": " + m));
        String row = "  - entry: " + run.entry().id() + "\n"
                     + "    arm: " + run.arm() + "\n"
                     + "    model: " + model + "\n"
                     + "    roles: {" + String.join(", ", roles) + "}\n"
                     + "    date: " + date + "\n"
                     + "    n: " + Verdict.N + "\n"
                     + "    more: " + run.more() + "\n"
                     + "    less: " + run.less() + "\n"
                     + "    verdict: " + run.verdict() + "\n"
                     + "    evidence: \"" + evidence + "\"\n"
                     + "    data: " + dataPath(run) + "\n";
        Path results = kit.dir().resolve(Kit.RESULTS);
        try {
            String text = Files.readString(results, StandardCharsets.UTF_8);
            Files.writeString(results, (text.endsWith("\n") ? text : text + "\n") + row, StandardCharsets.UTF_8);
            Files.writeString(kit.dir().resolve(Kit.TABLE), KitTable.render(Kit.open(kit.dir())), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return true;
    }

    public static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
