package io.casehub.neocortex.cognitive.tck;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A real language model called through the Claude Code CLI ({@code claude -p --model haiku}), with a disk
 * cache. The kit's {@link ModelClient}; also used by the real-model probe tests of {@code cognition-longitudinal}
 * through {@link #shared()}. Nothing calls a model unless the run was given {@code -Drealmodel=true}.
 *
 * <p>Each call runs {@code claude -p --model <model> --system-prompt <system> --tools "" --no-session-persistence
 * --output-format json} from a scratch directory outside the repository, with the user message on stdin
 * (argument list, no shell). The reply text is the CLI's {@code result} field.
 *
 * <p>Cache: one JSON file per call in {@code <dir>/cache/}, named by the SHA-256 of
 * (model, system prompt, user message, trial salt). The salt is empty for an ordinary call; repeated trials of
 * an identical prompt use salts "t1", "t2", ... so that each trial is its own cached call and the prompt itself
 * is unchanged. A cached call is free and returns the recorded reply, so reruns reproduce.
 *
 * <p>Budget: uncached calls are counted in {@code <dir>/budget-used.txt} across JVM runs; a call that would
 * exceed {@code -Drealmodel.budget} (default 450) is refused ({@link BudgetExceeded}). At most
 * {@code -Drealmodel.parallel} (default 4) calls run at once.
 *
 * <p>Properties, read by {@link #shared()} and by the kit's command line: {@code realmodel.dir} (default
 * {@link #DEFAULT_DIR}), {@code realmodel.model} (default {@code haiku}), {@code realmodel.budget},
 * {@code realmodel.parallel}, {@code realmodel.offline=true} (cache only: an uncached call fails instead of
 * calling the model).
 */
public final class RealModel implements ModelClient {

    /**
     * Where the cache and the count of calls are kept unless {@code realmodel.dir} says otherwise: a directory
     * outside the repository, under the system's temporary directory. Callers add a suffix per piece of work.
     * (Until 2026-12-20 this was the scratchpad path of the session that made the first runs, a path that exists
     * only in that session's container. The replies of every run are in the repository's data files.)
     */
    public static final String DEFAULT_DIR = Path.of(System.getProperty("java.io.tmpdir"), "casehub-neocortex-realmodel").toString();

    /** Thrown (and recorded) when an uncached call would exceed the budget. */
    public static final class BudgetExceeded extends RuntimeException {
        BudgetExceeded(String m) {super(m);}
    }

    /** One call: what was sent, what came back. */
    public record Call(String key, String salt, String user, String reply, long latencyMs, boolean cached,
                       boolean transportError, String modelId) {}

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static volatile RealModel shared;

    private final Path dir;
    private final Path cacheDir;
    private final Path cwd;
    private final String model;
    private final int budget;
    private final boolean offline;
    private final Semaphore parallel;
    private final AtomicInteger cachedHits = new AtomicInteger();
    private final AtomicInteger uncachedThisRun = new AtomicInteger();
    private final List<Call> log = java.util.Collections.synchronizedList(new ArrayList<>());
    private volatile String budgetError;

    private RealModel() {
        this(Path.of(System.getProperty("realmodel.dir", DEFAULT_DIR)), System.getProperty("realmodel.model", "haiku"),
             Integer.getInteger("realmodel.budget", 450), Boolean.getBoolean("realmodel.offline"), parallelism());
    }

    /**
     * @param dir      where the cache and the count of uncached calls are kept
     * @param model    the model as the CLI is asked for it ({@code haiku}, {@code sonnet}, {@code opus}, or an id)
     * @param budget   the most uncached calls ever counted in {@code dir}; one more is refused
     * @param offline  cache only: an uncached call fails
     * @param parallel the most calls running at once
     */
    public RealModel(Path dir, String model, int budget, boolean offline, int parallel) {
        this.dir = dir;
        this.cacheDir = dir.resolve("cache");
        this.cwd = dir.resolve("cwd");
        this.model = model;
        this.budget = budget;
        this.offline = offline;
        this.parallel = new Semaphore(parallel);
        try {
            Files.createDirectories(cacheDir);
            Files.createDirectories(cwd);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static RealModel shared() {
        if (shared == null) {
            synchronized (RealModel.class) {
                if (shared == null) {shared = new RealModel();}
            }
        }
        return shared;
    }

    /** Whether this JVM was told it may call a model: {@code -Drealmodel=true}. */
    public static boolean enabled() {return Boolean.getBoolean("realmodel");}

    /** {@code -Drealmodel.parallel}, default 4. */
    public static int parallelism() {return Integer.getInteger("realmodel.parallel", 4);}

    /** The uncached calls counted in {@code dir} so far. */
    public static int used(Path dir) {
        try {
            var f = dir.resolve("budget-used.txt");
            return Files.exists(f) ? Integer.parseInt(Files.readString(f).trim()) : 0;
        } catch (IOException | NumberFormatException e) {
            return 0;
        }
    }

    @Override public String model() {return model;}

    /** The model ids the CLI reported for the calls of this run, sorted. */
    @Override public List<String> modelIds() {return log().stream().map(Call::modelId).distinct().sorted().toList();}

    public Path dir() {return dir;}

    public List<Call> log() {
        synchronized (log) {return List.copyOf(log);}
    }

    public int cachedHits() {return cachedHits.get();}

    public int uncachedThisRun() {return uncachedThisRun.get();}

    public String budgetError() {return budgetError;}

    public synchronized int budgetUsed() {return used(dir);}

    private synchronized void reserve() {
        int used = budgetUsed();
        if (used + 1 > budget) {
            budgetError = "budget of " + budget + " uncached calls reached (" + used + " used)";
            throw new BudgetExceeded(budgetError);
        }
        try {
            Files.writeString(dir.resolve("budget-used.txt"), Integer.toString(used + 1));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The user message with the lines of its "Drives:" block sorted. The appraisal prompt lists the drives in
     * the iteration order of an unordered map, which differs from one JVM to the next (finding of the first
     * real-model run), so the same prompt would miss the cache on every rerun. The key is taken over this form;
     * the message actually sent is the one the strategy built.
     */
    public static String canonicalUser(String user) {
        if (!user.startsWith("Drives:\n")) {return user;}
        int end = user.indexOf("\n\n");
        if (end < 0) {return user;}
        var lines = new ArrayList<>(List.of(user.substring("Drives:\n".length(), end).split("\n")));
        java.util.Collections.sort(lines);
        return "Drives:\n" + String.join("\n", lines) + user.substring(end);
    }

    public static String key(String model, String system, String user, String salt) {
        user = canonicalUser(user);
        try {
            var md = MessageDigest.getInstance("SHA-256");
            for (var part : new String[]{model, system, user, salt}) {
                md.update(part.getBytes(StandardCharsets.UTF_8));
                md.update((byte) 0);
            }
            return HexFormat.of().formatHex(md.digest());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * The system prompt goes to the CLI as a command-line argument, which the JVM writes in the platform's native
     * encoding ({@code sun.jnu.encoding}), not in UTF-8. Where that encoding has no code for a character (a JVM
     * started with no UTF-8 locale and a prompt with a dash that is not ASCII, say) the model would be sent "?"
     * in its place while the cache key and the data file say otherwise. Returns what is wrong, or null when
     * {@code text} arrives as written. A call that would be altered is refused before it is counted.
     */
    public static String argumentProblem(String text) {
        return argumentProblem(text, java.nio.charset.Charset.forName(System.getProperty("sun.jnu.encoding", "UTF-8")));
    }

    static String argumentProblem(String text, java.nio.charset.Charset argumentEncoding) {
        if (new String(text.getBytes(argumentEncoding), argumentEncoding).equals(text)) {return null;}
        long lost = text.codePoints().filter(c -> !new String(Character.toString(c).getBytes(argumentEncoding), argumentEncoding).equals(Character.toString(c))).count();
        return "this JVM passes command-line arguments as " + argumentEncoding + ", which would turn " + lost
               + " characters of the system prompt into '?' on its way to the model: start it under a UTF-8 locale (LC_ALL=C.UTF-8)";
    }

    /** Whether this exact call is already cached. */
    @Override public boolean isCached(String system, String user, String salt) {
        return Files.exists(cacheDir.resolve(key(model, system, user, salt) + ".json"));
    }

    /** The reply to (system, user); cached on disk. Returns null on a transport failure (after one retry). */
    @Override public String call(String system, String user, String salt) {
        String key = key(model, system, user, salt);
        Path file = cacheDir.resolve(key + ".json");
        if (Files.exists(file)) {
            try {
                JsonNode n = MAPPER.readTree(file.toFile());
                cachedHits.incrementAndGet();
                String reply = n.path("reply").isNull() ? null : n.path("reply").asText(null);
                log.add(new Call(key, salt, user, reply, n.path("latencyMs").asLong(), true,
                                 n.path("transportError").asBoolean(false), n.path("modelId").asText("")));
                return reply;
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
        if (offline) {throw new IllegalStateException("realmodel.offline and not cached: " + key);}
        String problem = argumentProblem(system);
        if (problem != null) {throw new IllegalStateException(problem);}
        reserve();
        uncachedThisRun.incrementAndGet();
        try {
            parallel.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        try {
            Result r = invoke(system, user);
            if (r.reply == null) {r = invoke(system, user);} // one retry on transport failure
            ObjectNode n = MAPPER.createObjectNode();
            n.put("model", model);
            n.put("modelId", r.modelId);
            n.put("salt", salt);
            n.put("systemSha", key(model, system, "", ""));
            n.put("user", user);
            if (r.reply != null) {n.put("reply", r.reply);} else {n.putNull("reply");}
            n.put("latencyMs", r.latencyMs);
            n.put("apiMs", r.apiMs);
            n.put("inputTokens", r.inputTokens);
            n.put("outputTokens", r.outputTokens);
            n.put("costUsd", r.costUsd);
            n.put("transportError", r.reply == null);
            n.put("stderr", r.stderr);
            Files.writeString(dir.resolve("system-" + key(model, system, "", "").substring(0, 12) + ".txt"), system);
            Files.writeString(file, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(n));
            log.add(new Call(key, salt, user, r.reply, r.latencyMs, false, r.reply == null, r.modelId));
            return r.reply;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } finally {
            parallel.release();
        }
    }

    private record Result(String reply, long latencyMs, long apiMs, long inputTokens, long outputTokens,
                          double costUsd, String modelId, String stderr) {}

    private Result invoke(String system, String user) {
        var cmd = List.of("claude", "-p", "--model", model, "--system-prompt", system, "--tools", "",
                          "--no-session-persistence", "--output-format", "json");
        long t0 = System.nanoTime();
        try {
            var pb = new ProcessBuilder(cmd).directory(cwd.toFile());
            Path err = Files.createTempFile(dir, "stderr", ".txt");
            pb.redirectError(err.toFile());
            Process p = pb.start();
            try (var in = p.getOutputStream()) {
                in.write(user.getBytes(StandardCharsets.UTF_8));
            }
            byte[] out = p.getInputStream().readAllBytes();
            boolean done = p.waitFor(180, TimeUnit.SECONDS);
            if (!done) {p.destroyForcibly();}
            long ms = (System.nanoTime() - t0) / 1_000_000;
            String stderr = Files.readString(err);
            Files.deleteIfExists(err);
            String stdout = new String(out, StandardCharsets.UTF_8);
            JsonNode n;
            try {
                n = MAPPER.readTree(stdout);
            } catch (IOException e) {
                return new Result(null, ms, 0, 0, 0, 0, "", "unparseable CLI output: " + stdout + " / " + stderr);
            }
            if (n.path("is_error").asBoolean(false) || !n.has("result")) {
                return new Result(null, ms, 0, 0, 0, 0, "", "CLI error: " + stdout + " / " + stderr);
            }
            String modelId = "";
            var mu = n.path("modelUsage");
            if (mu.isObject() && mu.fieldNames().hasNext()) {modelId = mu.fieldNames().next();}
            var u = n.path("usage");
            long input = u.path("input_tokens").asLong() + u.path("cache_creation_input_tokens").asLong()
                         + u.path("cache_read_input_tokens").asLong();
            return new Result(n.get("result").asText(), ms, n.path("duration_api_ms").asLong(), input,
                              u.path("output_tokens").asLong(), n.path("total_cost_usd").asDouble(), modelId, stderr);
        } catch (IOException | InterruptedException e) {
            long ms = (System.nanoTime() - t0) / 1_000_000;
            return new Result(null, ms, 0, 0, 0, 0, "", e.toString());
        }
    }
}
