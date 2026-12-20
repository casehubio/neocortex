package io.casehub.neocortex.cognitive.tck;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The kit's commands. Run from the repository root or the module:
 *
 * <pre>
 * mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="check"
 * mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="table"
 * </pre>
 *
 * {@code check} runs {@link KitChecks} and prints each fault; {@code table} writes {@code COGNITIVE-TCK.md}.
 * Neither calls a model.
 */
public final class Tck {

    private Tck() {}

    public static void main(String[] args) {
        int status = run(Kit.open(), args, System.out);
        if (status != 0) {System.exit(status);}
    }

    /** Runs one command on {@code kit}; returns 0 when it succeeded. */
    public static int run(Kit kit, String[] args, PrintStream out) {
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
            default -> {
                out.println("commands: check | table");
                return 2;
            }
        }
    }
}
