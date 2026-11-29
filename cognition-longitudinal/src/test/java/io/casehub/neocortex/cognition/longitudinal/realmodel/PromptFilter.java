package io.casehub.neocortex.cognition.longitudinal.realmodel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.function.BiFunction;

/**
 * Test-only edit of the appraisal user message between the real {@code LlmAppraisalStrategy} and the model,
 * so that one block of the real prompt can be removed, replaced or added while the strategy, its parser and
 * everything downstream stay real. Used by {@link WhereItActsTest}.
 *
 * <p>The message is a sequence of blocks separated by a blank line, each starting with a header line
 * ("Drives:", "Situation:", "Current mood ...", "Disposition:", "Relationship with X:", "Personality traits:",
 * "Appraisal biases:", ...). Every condition first canonicalises the "Drives:" block: its lines are sorted
 * by drive name and each intensity is printed with two decimals (the strategy printed them in the iteration
 * order of an unordered map, with 17 digits; finding 2 of the first real-model run). Since fix 1 the strategy
 * itself prints the drives sorted by name with two decimals, so this step is a no-op on its output (it is
 * idempotent: it re-parses two-decimal values and re-sorts sorted lines) and is kept so the recorded runs of
 * 2026-11-29b replay with the same filter.
 *
 * <p>Each application returns what was sent and a description of every edit, recorded per call.
 */
public final class PromptFilter {

    /** What was sent and what was changed. */
    public record Applied(String sent, List<String> edits) {}

    private final List<BlockEdit> edits;
    private final String name;
    private final List<String[]> systemEdits;

    private PromptFilter(String name, List<BlockEdit> edits) {
        this(name, edits, List.of());
    }

    private PromptFilter(String name, List<BlockEdit> edits, List<String[]> systemEdits) {
        this.name = name;
        this.edits = List.copyOf(edits);
        this.systemEdits = List.copyOf(systemEdits);
    }

    /** Replaces {@code from} by {@code to} in the system prompt (must occur; checked on use). */
    public PromptFilter systemReplacing(String from, String to) {
        var l = new ArrayList<>(systemEdits);
        l.add(new String[]{from, to});
        return new PromptFilter(name, edits, l);
    }

    /** The system prompt after this filter's system edits, and a record of them. */
    public Applied applySystem(String system) {
        var log = new ArrayList<String>();
        for (var e : systemEdits) {
            if (!system.contains(e[0])) {throw new IllegalStateException("system prompt does not contain: " + e[0]);}
            system = system.replace(e[0], e[1]);
            log.add("system: '" + e[0] + "' -> '" + e[1] + "'");
        }
        return new Applied(system, log);
    }

    public String name() {return name;}

    /** Only canonicalises the drives. */
    public static PromptFilter canonical(String name) {return new PromptFilter(name, List.of());}

    /** Removes every block whose header starts with one of {@code headers}. */
    public PromptFilter removing(String... headers) {
        var l = new ArrayList<>(edits);
        for (var h : headers) {l.add(new BlockEdit(Kind.REMOVE, h, null, null));}
        return new PromptFilter(name, l, systemEdits);
    }

    /** Replaces a block whose header starts with {@code header} by {@code block}, or inserts it before {@code before}. */
    public PromptFilter settingBlock(String header, String block, String before) {
        var l = new ArrayList<>(edits);
        l.add(new BlockEdit(Kind.SET, header, block, before));
        return new PromptFilter(name, l, systemEdits);
    }

    enum Kind {REMOVE, SET}

    record BlockEdit(Kind kind, String header, String block, String before) {}

    public Applied apply(String user) {
        var log = new ArrayList<String>();
        var blocks = new ArrayList<>(List.of(user.split("\n\n", -1)));
        for (int i = 0; i < blocks.size(); i++) {
            if (blocks.get(i).startsWith("Drives:\n")) {
                String c = canonicalDrives(blocks.get(i));
                if (!c.equals(blocks.get(i))) {log.add("drives canonicalised (sorted, 2 decimals)");}
                blocks.set(i, c);
            }
        }
        for (var e : edits) {
            if (e.kind == Kind.REMOVE) {
                for (int i = blocks.size() - 1; i >= 0; i--) {
                    if (blocks.get(i).startsWith(e.header)) {
                        log.add("removed: " + blocks.get(i).replace("\n", " / "));
                        blocks.remove(i);
                    }
                }
            } else {
                boolean done = false;
                for (int i = 0; i < blocks.size(); i++) {
                    if (blocks.get(i).startsWith(e.header)) {
                        log.add("replaced: " + blocks.get(i).replace("\n", " / ") + " -> " + e.block.replace("\n", " / "));
                        blocks.set(i, e.block);
                        done = true;
                        break;
                    }
                }
                if (!done) {
                    int at = blocks.size();
                    if (e.before != null) {
                        for (int i = 0; i < blocks.size(); i++) {
                            if (blocks.get(i).startsWith(e.before)) {at = i; break;}
                        }
                    }
                    blocks.add(at, e.block);
                    log.add("inserted: " + e.block.replace("\n", " / "));
                }
            }
        }
        return new Applied(String.join("\n\n", blocks), log);
    }

    static String canonicalDrives(String block) {
        var lines = new ArrayList<String>();
        for (var line : block.substring("Drives:\n".length()).split("\n")) {
            int colon = line.lastIndexOf(": ");
            if (line.startsWith("- ") && colon > 0) {
                try {
                    double v = Double.parseDouble(line.substring(colon + 2).trim());
                    line = line.substring(0, colon) + ": " + String.format(Locale.ROOT, "%.2f", v);
                } catch (NumberFormatException ignored) {
                    // leave as is
                }
            }
            lines.add(line);
        }
        Collections.sort(lines);
        return "Drives:\n" + String.join("\n", lines);
    }

    /** One recorded call through a filter. */
    public record Sent(String system, String user, String salt, List<String> edits) {}

    /** An appraiser that sends the filtered message to {@code target} and records each call in {@code log}. */
    public BiFunction<String, String, String> around(BiFunction<String, String, String> target, List<Sent> log,
                                                     String salt) {
        return (system, user) -> {
            var a = apply(user);
            var sys = applySystem(system);
            var all = new ArrayList<>(a.edits());
            all.addAll(sys.edits());
            if (log != null) {log.add(new Sent(sys.sent(), a.sent(), salt, all));}
            return target.apply(sys.sent(), a.sent());
        };
    }
}
