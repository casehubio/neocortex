package io.casehub.neocortex.cognitive.tck;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;

/**
 * The kit's commands. Run from the repository root or the module:
 *
 * <pre>
 * mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="check"
 * mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="table"
 * mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="prompt GB-001 briefed"
 * mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="prompt GB-001 emergent"
 * mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="run GB-001 briefed haiku 46.4"
 * mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="run GB-001 briefed haiku 46.4" -Drealmodel=true
 * </pre>
 *
 * {@code check} runs {@link KitChecks} and prints each fault; {@code table} writes {@code COGNITIVE-TCK.md};
 * {@code prompt} prints what a cell would send. None of the three calls a model.
 *
 * <p>{@code run <entry> <arm> <model or roles file> <protocol section>} runs one cell ({@link Runner}). Without
 * {@code -Drealmodel=true} it calls nothing: it says how many calls the run would make, which is the number to
 * give the owner when asking for the go-ahead. With it, it makes exactly those calls, writes every reply to
 * {@code data/}, adds the row to {@code results.yaml} and writes the table again. The arm is {@code briefed},
 * {@code emergent} or {@code diagnosis}; the last writes its data file and no row.
 */
public final class Tck {

    /**
     * What the {@code run} and {@code prompt} commands work with.
     *
     * @param models   the client for a model name
     * @param emergent the engine's prompt for the emergent arm
     * @param live     whether calls may be made; false is a dry run
     * @param parallel the most calls at once
     * @param date     the date a result row is given
     */
    public record Setup(Function<String, ModelClient> models, EmergentPrompt emergent, boolean live, int parallel, LocalDate date) {}

    private Tck() {}

    public static void main(String[] args) {
        // The engine logs what it wired each time it is built; on the command line only warnings are of interest.
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.WARNING);
        Kit kit = Kit.open();
        // Prompts are printed as written, whatever the console's own encoding.
        var out = new PrintStream(new java.io.FileOutputStream(java.io.FileDescriptor.out), true, StandardCharsets.UTF_8);
        int status = run(kit, args, out, null);
        out.flush();
        // Exit and do not return: the engine's session pool keeps idle threads for a minute, and the JVM would wait for them.
        System.exit(status);
    }

    /** Runs one command that calls no model ({@code check}, {@code table}); returns 0 when it succeeded. */
    public static int run(Kit kit, String[] args, PrintStream out) {return run(kit, args, out, null);}

    /**
     * Runs one command on {@code kit}; returns 0 when it succeeded. {@code setup} is what {@code run} and
     * {@code prompt} work with; null takes it from the system properties ({@link #setup}).
     */
    public static int run(Kit kit, String[] args, PrintStream out, Setup setup) {
        String command = args.length == 0 ? "" : args[0];
        switch (command) {
            case "check" -> {
                int faults = 0;
                for (var check : KitChecks.all(kit).entrySet()) {
                    out.println((check.getValue().isEmpty() ? "ok    " : "FAULT ") + check.getKey());
                    for (String f : check.getValue()) {
                        out.println("        " + f);
                        faults++;
                    }
                }
                return faults == 0 ? 0 : 1;
            }
            case "table" -> {
                try {
                    Files.writeString(kit.dir().resolve(Kit.TABLE), KitTable.render(kit), StandardCharsets.UTF_8);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
                out.println("wrote " + kit.dir().resolve(Kit.TABLE));
                return 0;
            }
            case "prompt" -> {
                if (args.length != 3) {return usage(out);}
                try {
                    Entry entry = kit.entry(args[1]);
                    List<String> systems = Runner.systems(entry, args[2], setup != null ? setup.emergent() : emergent(kit));
                    for (int f = 0; f < systems.size(); f++) {
                        out.println("### system, " + entry.formNames().get(f) + "\n\n" + systems.get(f) + "\n");
                    }
                    out.println("### user\n\n" + entry.user());
                    return 0;
                } catch (IllegalArgumentException | IllegalStateException e) {
                    out.println("cannot: " + e.getMessage());
                    return 1;
                }
            }
            case "run" -> {
                if (args.length < 4 || args.length > 5) {return usage(out);}
                try {
                    return cell(kit, args, out, setup);
                } catch (IllegalArgumentException | IllegalStateException e) {
                    out.println("cannot: " + e.getMessage());
                    return 1;
                }
            }
            default -> {
                return usage(out);
            }
        }
    }

    private static int usage(PrintStream out) {
        out.println("commands: check | table | prompt <entry> <arm> | run <entry> <arm> <model or roles.yaml> <protocol section>");
        out.println("arms: " + Runner.ARMS + "; run calls a model only with -Drealmodel=true, after the owner's go-ahead");
        return 2;
    }

    private static int cell(Kit kit, String[] args, PrintStream out, Setup given) {
        Entry entry = kit.entry(args[1]);
        String arm = args[2];
        Roles roles = Roles.of(args[3]);
        String evidence = args.length == 5 ? args[4] : null;
        boolean row = !arm.equals(Runner.DIAGNOSIS);
        if (row && evidence == null) {
            throw new IllegalArgumentException("name the protocol section that holds the prediction for this run (predictions are written before runs)");
        }
        if (evidence != null && !kit.protocolSections().contains(evidence)) {
            throw new IllegalArgumentException("the protocol has no section " + evidence + ": write the prediction there first");
        }
        Setup s = given != null ? given : setup(kit, roles, entry, arm);
        Runner runner = new Runner(kit, s.models(), s.emergent(), s.parallel());
        int calls = runner.uncached(entry, arm, roles);
        String what = entry.id() + " " + arm + ", " + Roles.CHARACTER + " " + roles.model(Roles.CHARACTER) + ", " + Verdict.N + " per form";
        if (!s.live()) {
            out.println("dry run, nothing called: " + what);
            out.println("  calls this run would make: " + calls + " (" + (2 * Verdict.N - calls) + " of " + 2 * Verdict.N + " replies are held already)");
            out.println("  ask the owner for the go-ahead with that number, then add -Drealmodel=true");
            if (given == null) {
                runner.systems(entry, arm).stream().map(RealModel::argumentProblem).filter(java.util.Objects::nonNull).findFirst()
                      .ifPresent(problem -> out.println("  as started, the run would be refused: " + problem));
            }
            return 0;
        }
        out.println("running " + what + ": " + calls + " calls");
        Runner.Run run = runner.run(entry, arm, roles);
        out.println(run.summary());
        Path data = runner.write(run);
        out.println("wrote " + data);
        if (row) {
            boolean added = runner.record(run, evidence, s.date());
            out.println(added ? "added the row to " + Kit.RESULTS + " and wrote " + Kit.TABLE : "the row is in " + Kit.RESULTS + " already; nothing added");
        } else {
            out.println("a diagnosis run is no row of " + Kit.RESULTS + ": put its numbers in the protocol and the matrix");
        }
        return 0;
    }

    /** The engine's prompt for the emergent arm, as the command line uses it: the cognitive engine itself. */
    public static EmergentPrompt emergent(Kit kit) {return new io.casehub.neocortex.cognitive.tck.engine.EnginePrompt();}

    /**
     * The setup for real use: {@link RealModel} for every model, its cache in {@code -Drealmodel.dir} (by default
     * the kit's own, beside the general one), live only with {@code -Drealmodel=true}. The budget of the client is
     * what was counted in that directory so far plus the calls of this one cell that are not held, so a run cannot
     * make more calls than the dry run said.
     */
    public static Setup setup(Kit kit, Roles roles, Entry entry, String arm) {
        Path dir = Path.of(System.getProperty("realmodel.dir", RealModel.DEFAULT_DIR + "-tck"));
        boolean live = RealModel.enabled();
        int parallel = RealModel.parallelism();
        EmergentPrompt emergent = emergent(kit);
        Function<String, ModelClient> held = name -> new RealModel(dir, name, 0, true, parallel);
        if (!live) {return new Setup(held, emergent, false, parallel, LocalDate.now());}
        int calls = new Runner(kit, held, emergent, parallel).uncached(entry, arm, roles);
        int budget = RealModel.used(dir) + calls;
        return new Setup(name -> new RealModel(dir, name, budget, false, parallel), emergent, true, parallel, LocalDate.now());
    }
}
