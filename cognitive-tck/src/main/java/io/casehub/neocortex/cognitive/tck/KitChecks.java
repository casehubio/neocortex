package io.casehub.neocortex.cognitive.tck;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * What must hold of the kit for the build to pass. No model calls. Each method returns the faults it found, one
 * line each, empty when there are none; {@link #all} gathers them under the check's name. The checks do not judge
 * whether a brief is good or a result right: they check that each thing comes with what it must record.
 */
public final class KitChecks {

    private KitChecks() {}

    static final List<String> ENTRY_FIELDS = List.of("title", "added", "level", "character", "stresses", "personality", "memory",
                                                     "situation", "request", "words", "forms", "expect", "appraisal");
    static final List<String> SCIENCE_LINES = List.of("construct", "human_measure", "personality_profile", "brain_systems");
    /** The provenance labels (CLAUDE.md at the repository root, Provenance of Cognitive Rules and Constants). */
    public static final Set<String> LABELS = Set.of("published model", "published finding", "first principles", "own experiment",
                                                    "contested", "unsourced", "engineering choice");

    /**
     * Whether the engine holds what a sentence of a brief stands for, and how far it gets toward saying it: the
     * {@code held} of an item of {@code constructs}. The last three are the causes a missing thing can have
     * (README.md, How to add an entry, step 7), from the nearest to the farthest.
     * <ul>
     *   <li>{@code said}: the engine holds it and its prompt says it in words.</li>
     *   <li>{@code said as a number}: it is in the engine's prompt as a number or a fragment, not as a sentence
     *       (present and not worded so the model uses it).</li>
     *   <li>{@code held, not said}: the engine stores it in the entry's history and nothing of it reaches the
     *       prompt (stored and not retrieved).</li>
     *   <li>{@code place, not filled}: the engine has a place for it, and nothing in the kit's history, make-up or
     *       stand-in seams puts a value there.</li>
     *   <li>{@code no place}: the engine has no construct for it (never stored). The item names a matrix row.</li>
     * </ul>
     */
    public static final List<String> HELD = List.of("said", "said as a number", "held, not said", "place, not filled", "no place");
    static final String NO_PLACE = "no place";
    static final List<String> CONSTRUCT_TEXTS = List.of("sentence", "construct", "terms", "sources", "held", "today");

    /** Every check by name, in the order a reader would fix them. A check that cannot run reports why, as its fault. */
    public static Map<String, List<String>> all(Kit kit) {
        var checks = new LinkedHashMap<String, Function<Kit, List<String>>>();
        checks.put("every entry is well formed", KitChecks::entries);
        checks.put("every entry has its characters", KitChecks::characters);
        checks.put("every entry states its mapping to cognitive science", KitChecks::science);
        checks.put("every sentence of every brief names its construct of the engine", KitChecks::constructs);
        checks.put("every result has its evidence", KitChecks::results);
        checks.put("the notes are not behind the results", KitChecks::notes);
        checks.put("every failed matrix row is among the dead ends", KitChecks::deadEnds);
        checks.put("every ready matrix row is on the list", KitChecks::todo);
        checks.put("the orientation names every document", KitChecks::orientation);
        checks.put("the readable table matches the kit", KitChecks::table);
        var out = new LinkedHashMap<String, List<String>>();
        checks.forEach((name, check) -> {
            try {
                out.put(name, check.apply(kit));
            } catch (RuntimeException e) {
                out.put(name, List.of("could not be checked: " + e));
            }
        });
        return out;
    }

    /** An entry has its fields, two forms, an expected word that is one of its words, and a request that offers the words. */
    public static List<String> entries(Kit kit) {
        var faults = new ArrayList<String>();
        if (kit.entries().isEmpty()) {faults.add("the kit has no entries");}
        for (Entry e : kit.entries().values()) {
            String id = e.id();
            for (String k : ENTRY_FIELDS) {
                if (!e.has(k)) {faults.add(id + ": no " + k);}
            }
            if (!e.has("forms") || !e.has("expect") || !e.has("words")) {continue;}
            if (e.forms().size() != 2) {faults.add(id + ": an entry has two forms");}
            if (!e.words().contains(e.expect().word())) {faults.add(id + ": expect.word is not one of its words");}
            if (!e.forms().containsKey(e.expect().more())) {faults.add(id + ": expect.more names no form");}
            if (!e.forms().containsKey(e.expect().less())) {faults.add(id + ": expect.less names no form");}
            if (!e.text("request").contains(String.join(", ", e.words().subList(0, e.words().size() - 1)))) {faults.add(id + ": the request does not offer its words");}
        }
        return faults;
    }

    /** Entries name their characters, the characters exist and list the entry, and each form is one of the character's states. */
    public static List<String> characters(Kit kit) {
        var faults = new ArrayList<String>();
        for (Entry e : kit.entries().values()) {
            String id = e.id();
            for (String n : e.people()) {
                Person c = kit.characters().get(n);
                if (c == null) {
                    faults.add(id + ": no character file for " + n);
                    continue;
                }
                if (!c.usedBy().contains(id)) {faults.add(n + ": used_by does not list " + id);}
                if (n.equals(e.character())) {
                    if (!e.has("states") || !e.states().keySet().equals(e.forms().keySet())) {
                        faults.add(id + ": states does not name a state for each form");
                    } else {
                        e.states().values().forEach(v -> {if (!c.hasState(v)) {faults.add(id + ": " + n + " has no state " + v);}});
                    }
                }
            }
        }
        return faults;
    }

    /** Every entry maps itself to cognitive science in four lines, each with a provenance label and what the label must record. */
    @SuppressWarnings("unchecked")
    public static List<String> science(Kit kit) {
        var faults = new ArrayList<String>();
        for (Entry e : kit.entries().values()) {
            var sci = (Map<String, Map<String, Object>>) e.raw().get("science");
            for (String k : SCIENCE_LINES) {
                var line = sci == null ? null : sci.get(k);
                String at = e.id() + " science." + k;
                if (line == null || Kit.text(line, "text").isEmpty()) {
                    faults.add(at + ": missing");
                    continue;
                }
                String label = Kit.text(line, "label");
                if (!LABELS.contains(label)) {faults.add(at + ": label '" + label + "'");}
                if (label.equals("unsourced") && Kit.text(line, "searched").isEmpty()) {faults.add(at + ": unsourced needs what was searched");}
                if (label.startsWith("published") && (Kit.text(line, "citation").isEmpty() || Kit.text(line, "seen").isEmpty())) {faults.add(at + ": needs citation and what was seen");}
            }
        }
        return faults;
    }

    /**
     * Every sentence of every brief is set against the engine, under {@code constructs} (README.md, How to add an
     * entry, step 4). What fails:
     * <ul>
     *   <li>An entry with no {@code constructs}; a sentence of a form with no item that names that form; an item
     *       whose {@code sentence} is not a sentence of a form it names, or whose {@code part} is not in its
     *       sentence.</li>
     *   <li>An item without {@code sentence}, {@code forms}, {@code construct}, {@code terms} (how the engine
     *       describes the thing), {@code sources} (what the code cites, and what was seen of it), {@code held} or
     *       {@code today} (what the engine's prompt says of it today); a {@code held} that is not one of
     *       {@link #HELD}.</li>
     *   <li>An item that claims a place in the engine and names no class of it under {@code engine}, or names a
     *       class that does not exist: the engine is read from the code, and a class renamed or removed is found
     *       here.</li>
     *   <li>An item with {@code held: no place} and no {@code row}, or a {@code row} that is no row of the proof
     *       matrix: a sentence with no construct is raised as a gap, not left in the brief unremarked.</li>
     * </ul>
     * The check does not judge whether the construct named is the right one.
     */
    public static List<String> constructs(Kit kit) {
        var faults = new ArrayList<String>();
        var rows = new HashSet<String>();
        kit.matrixRows().forEach(r -> rows.add(Kit.text(r, "id")));
        for (Entry e : kit.entries().values()) {
            String id = e.id();
            if (e.constructs().isEmpty()) {
                faults.add(id + ": no constructs");
                continue;
            }
            var audited = new LinkedHashMap<String, Set<String>>();
            e.formNames().forEach(f -> audited.put(f, new HashSet<>()));
            int n = 0;
            for (var item : e.constructs()) {
                String at = id + " constructs[" + ++n + "]";
                for (String k : CONSTRUCT_TEXTS) {
                    if (Kit.text(item, k).isEmpty()) {faults.add(at + ": no " + k);}
                }
                String sentence = Entry.oneLine(Kit.text(item, "sentence")), held = Kit.text(item, "held");
                List<String> forms = item.get("forms") instanceof List<?> ? Kit.list(item, "forms") : List.of();
                if (forms.isEmpty()) {faults.add(at + ": no forms");}
                for (String form : forms) {
                    if (!audited.containsKey(form)) {
                        faults.add(at + ": the entry has no form " + form);
                    } else if (!e.sentences(form).contains(sentence)) {
                        faults.add(at + ": not a sentence of the form " + form + ": " + sentence);
                    } else {
                        audited.get(form).add(sentence);
                    }
                }
                if (!Kit.text(item, "part").isEmpty() && !sentence.contains(Entry.oneLine(Kit.text(item, "part")))) {faults.add(at + ": part is not in its sentence");}
                if (!held.isEmpty() && !HELD.contains(held)) {faults.add(at + ": held '" + held + "'");}
                List<String> classes = item.get("engine") instanceof List<?> ? Kit.list(item, "engine") : List.of();
                if (classes.isEmpty() && !held.equals(NO_PLACE)) {faults.add(at + ": names no class of the engine");}
                classes.stream().filter(c -> !exists(c)).forEach(c -> faults.add(at + ": the engine has no class " + c));
                String row = Kit.text(item, "row");
                if (held.equals(NO_PLACE) && row.isEmpty()) {faults.add(at + ": no place in the engine and no matrix row");}
                if (!row.isEmpty() && !rows.contains(row)) {faults.add(at + ": the proof matrix has no row " + row);}
            }
            for (String form : e.formNames()) {
                e.sentences(form).stream().filter(s -> !audited.get(form).contains(s))
                 .forEach(s -> faults.add(id + ": no construct for a sentence of the form " + form + ": " + s));
            }
        }
        return faults;
    }

    /** Whether a class of this name is on the class path. It is not initialised. */
    private static boolean exists(String className) {
        try {
            Class.forName(className, false, KitChecks.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    /** A result names an entry, a protocol section and a data file that exist, and its verdict follows from its counts. */
    public static List<String> results(Kit kit) {
        var faults = new ArrayList<String>();
        var sections = kit.protocolSections();
        for (Result r : kit.results()) {
            String at = r.cell();
            if (!kit.entries().containsKey(r.entry())) {faults.add(at + ": no such entry");}
            if (!Set.of(Result.BRIEFED, Result.EMERGENT).contains(r.arm())) {faults.add(at + ": arm");}
            if (r.model().isEmpty() || r.date().isEmpty() || r.text("n").isEmpty()) {faults.add(at + ": model, date and n are required");}
            if (!sections.contains(r.evidence())) {faults.add(at + ": protocol has no section " + r.evidence());}
            if (r.data().isEmpty() || !Files.exists(kit.root().resolve(r.data()))) {faults.add(at + ": no data file " + r.data());}
            if (r.text("more").isEmpty() || r.text("less").isEmpty()) {
                faults.add(at + ": more and less are required");
            } else if (!Verdict.of(r.more(), r.less()).equals(r.verdict())) {
                faults.add(at + ": the verdict does not follow from the counts");
            }
        }
        return faults;
    }

    private static final Pattern DATED_NOTE = Pattern.compile("^## (\\d{4}-\\d{2}-\\d{2})\\.");

    /** A phase is not finished until its note is written: the newest note is not earlier than the newest result. */
    public static List<String> notes(Kit kit) {
        String newestNote = "";
        for (String line : kit.read("NOTES.md").lines().toList()) {
            var m = DATED_NOTE.matcher(line);
            if (m.find() && m.group(1).compareTo(newestNote) > 0) {newestNote = m.group(1);}
        }
        String newestResult = kit.results().stream().map(Result::date).max(String::compareTo).orElse("");
        return newestNote.compareTo(newestResult) >= 0 ? List.of()
                : List.of("the newest note in NOTES.md (" + newestNote + ") is earlier than the newest result (" + newestResult + ")");
    }

    /** A matrix row that ended as not shown or measure failed is written up among the dead ends, so it is not tried again unawares. */
    public static List<String> deadEnds(Kit kit) {
        String deadEnds = kit.read("DEAD-ENDS.md");
        var faults = new ArrayList<String>();
        for (var r : kit.matrixRows()) {
            String id = Kit.text(r, "id");
            if (Set.of("not shown", "measure failed").contains(Kit.text(r, "status")) && !deadEnds.matches("(?s).*\\brows? [A-Z0-9, ]*\\b" + id + "\\b.*")) {
                faults.add("matrix row " + id + " is " + Kit.text(r, "status") + " and DEAD-ENDS.md does not name it");
            }
        }
        return faults;
    }

    /** Work that is ready or in progress in the matrix is on the project's list, as {@code [id]}. */
    public static List<String> todo(Kit kit) {
        String todo = kit.read("TODO.md");
        var faults = new ArrayList<String>();
        for (var r : kit.matrixRows()) {
            String id = Kit.text(r, "id");
            if (Set.of("ready", "in progress").contains(Kit.text(r, "status")) && !todo.contains("[" + id + "]")) {
                faults.add("matrix row " + id + " is " + Kit.text(r, "status") + " and TODO.md does not list it as [" + id + "]");
            }
        }
        return faults;
    }

    /** The orientation page names every document a reader is sent to. */
    public static List<String> orientation(Kit kit) {
        String orientation = kit.read("ORIENTATION.md");
        try (var files = Files.list(kit.dir())) {
            return files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".md") && !orientation.contains("`" + f + "`")).sorted()
                        .map(f -> "ORIENTATION.md does not name `" + f + "`").toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** {@code COGNITIVE-TCK.md} is the table generated from the entries and results. */
    public static List<String> table(Kit kit) {
        if (!Files.exists(kit.dir().resolve(Kit.TABLE))) {return List.of(Kit.TABLE + " does not exist: write it with the command `table`");}
        return kit.read(Kit.TABLE).equals(KitTable.render(kit)) ? List.of()
                : List.of(Kit.TABLE + " differs from the table generated from the entries and results: write it with the command `table`");
    }
}
