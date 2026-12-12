package io.casehub.neocortex.cognition.longitudinal;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Printed scenario output, also written to {@code target/longitudinal/<calling class>.txt} so the numbers
 * a test prints (recovery times, tables, prompt samples) survive the run. Each file is truncated the first
 * time it is written in a JVM. While {@link HostPath} is on, names get a {@code -host} suffix.
 */
public final class Report {

    private static final Set<String> started = ConcurrentHashMap.newKeySet();

    private Report() {}

    public static void println(Object line) {
        String text = String.valueOf(line);
        System.out.println(text);
        String caller = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE)
                                   .walk(s -> s.map(StackWalker.StackFrame::getDeclaringClass)
                                               .filter(c -> c != Report.class).findFirst())
                                   .map(c -> c.getName().contains("$")
                                             ? c.getName().substring(c.getName().lastIndexOf('.') + 1, c.getName().indexOf('$'))
                                             : c.getSimpleName())
                                   .orElse("report");
        write(caller, text + "\n");
    }

    /** Appends to {@code target/longitudinal/<name>.txt}, or {@code <name>-host.txt} while {@link HostPath} is on. */
    public static synchronized void write(String name, String text) {
        writeRaw(name + HostPath.suffix(), text);
    }

    static synchronized void writeRaw(String name, String text) {
        var dir = Path.of("target", "longitudinal");
        try {
            Files.createDirectories(dir);
            var file = dir.resolve(name + ".txt");
            if (started.add(name)) {
                Files.writeString(file, text, StandardCharsets.UTF_8);
            } else {
                Files.writeString(file, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
