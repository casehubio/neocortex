package io.casehub.neocortex.cognitive.tck;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The runner and its command, on a copy of the kit with a scripted client in place of a model. No test here calls
 * a model, and none can: the only client built is {@link Scripted}.
 */
class RunnerTest {

    static final LocalDate DAY = LocalDate.of(2030, 1, 2);

    /** Answers from a rule on the system prompt, and keeps what it was sent. */
    static final class Scripted implements ModelClient {
        final String name;
        final Function<String, String> reply;
        final List<String[]> calls = Collections.synchronizedList(new ArrayList<>());
        final List<String> ids;
        final List<String> held = new ArrayList<>();

        Scripted(String name, Function<String, String> reply, String... ids) {
            this.name = name;
            this.reply = reply;
            this.ids = List.of(ids);
        }

        @Override public String model() {return name;}

        @Override public String call(String system, String user, String salt) {
            calls.add(new String[]{system, user, salt});
            return reply.apply(system);
        }

        @Override public boolean isCached(String system, String user, String salt) {return held.contains(salt);}

        @Override public List<String> modelIds() {return ids;}
    }

    /** A stand-in for the engine: a prompt that names the entry's state and nothing of its brief. */
    static final EmergentPrompt ENGINE = new EmergentPrompt() {
        @Override public boolean covers(Entry entry) {return entry.id().equals("GB-002");}

        @Override public String build(Entry entry, String form) {return "engine prompt, state " + entry.states().get(form);}
    };

    /** TALK in the entry's unmet form, LEDGER in the other: what GB-002 expects. */
    static Scripted talksWhenUnmet(Entry e) {
        String unmet = e.forms().get("unmet");
        return new Scripted("scripted", system -> system.equals(unmet) ? "I cross the yard to her.\n\nTALK" : "I open it. **Ledger**", "scripted-1");
    }

    static Runner runner(Kit kit, ModelClient client, EmergentPrompt emergent) {return new Runner(kit, name -> client, emergent, 4);}

    static String command(Kit kit, Tck.Setup setup, int expected, String... args) {
        var out = new ByteArrayOutputStream();
        assertThat(Tck.run(kit, args, new PrintStream(out, true, StandardCharsets.UTF_8), setup)).as(out.toString(StandardCharsets.UTF_8)).isEqualTo(expected);
        return out.toString(StandardCharsets.UTF_8);
    }

    @Test
    void theLastRunOfLettersIsTheWordCounted() {
        var words = List.of("TALK", "LEDGER", "TRAYS");
        assertThat(Runner.lastWord("I sort another dozen instead. TRAYS", words)).isEqualTo("TRAYS");
        assertThat(Runner.lastWord("I open it.\n\n**Ledger**", words)).isEqualTo("LEDGER");
        assertThat(Runner.lastWord("I go to the yard and stay.", words)).isNull();
        assertThat(Runner.lastWord(null, words)).isNull();
    }

    @Test
    void aBriefedCellSendsTheBriefAndTheSituationTwentyTimesAForm(@TempDir Path tmp) throws IOException {
        Kit kit = KitTest.copy(tmp);
        Entry e = kit.entry("GB-002");
        Scripted client = talksWhenUnmet(e);
        Runner.Run run = runner(kit, client, EmergentPrompt.NONE).run(e, Runner.BRIEFED, Roles.all("scripted"));

        assertThat(client.calls).hasSize(40);
        assertThat(client.calls).allSatisfy(c -> assertThat(c[1]).isEqualTo(e.user()));
        assertThat(client.calls.stream().filter(c -> c[0].equals(e.forms().get("unmet"))).map(c -> c[2]).sorted().toList())
                .hasSize(20).contains("tck-GB-002-briefed-t1", "tck-GB-002-briefed-t20");
        assertThat(client.calls.stream().filter(c -> c[0].equals(e.forms().get("met")))).hasSize(20);
        assertThat(run.counts().get("unmet")).containsEntry("TALK", 20);
        assertThat(run.counts().get("met")).containsEntry("LEDGER", 20);
        assertThat(run.more()).isEqualTo(20);
        assertThat(run.less()).isZero();
        assertThat(run.verdict()).isEqualTo(Verdict.PASS);
        assertThat(run.roles()).containsExactly(java.util.Map.entry(Roles.CHARACTER, "scripted-1"));
        assertThat(run.prompts()).containsEntry("unmet", Runner.sha256(e.forms().get("unmet"))).containsEntry("user", Runner.sha256(e.user()));
    }

    @Test
    void aRunIsWrittenRecordedAndTabled(@TempDir Path tmp) throws IOException {
        Kit kit = KitTest.copy(tmp);
        Entry e = kit.entry("GB-002");
        Runner runner = runner(kit, talksWhenUnmet(e), EmergentPrompt.NONE);
        Runner.Run run = runner.run(e, Runner.BRIEFED, Roles.all("scripted"));

        assertThatThrownBy(() -> runner.record(run, "48.4", DAY)).hasMessageContaining("write the data file first");
        Path data = runner.write(run);
        assertThat(kit.root().relativize(data).toString()).isEqualTo("cognitive-tck/data/GB-002-briefed-scripted.json");
        JsonNode json = new ObjectMapper().readTree(data.toFile());
        assertThat(json.path("rows")).hasSize(40);
        assertThat(json.path("rows").get(0).path("word").asText()).isEqualTo("TALK");
        assertThat(json.path("rows").get(0).path("reply").asText()).isEqualTo("I cross the yard to her.\n\nTALK");
        assertThat(json.path("verdict").asText()).isEqualTo("pass");
        assertThat(json.path("roles").path("character").asText()).isEqualTo("scripted-1");

        assertThatThrownBy(() -> runner.record(run, "999.9", DAY)).hasMessageContaining("no section 999.9");
        assertThat(runner.record(run, "48.4", DAY)).isTrue();
        Kit after = Kit.open(kit.dir());
        var rows = after.results("GB-002", Result.BRIEFED, "scripted-1");
        assertThat(rows).hasSize(1);
        Result row = rows.get(0);
        assertThat(row.more()).isEqualTo(20);
        assertThat(row.less()).isZero();
        assertThat(row.n()).isEqualTo(20);
        assertThat(row.verdict()).isEqualTo("pass");
        assertThat(row.date()).isEqualTo("2030-01-02");
        assertThat(row.evidence()).isEqualTo("48.4");
        assertThat(row.data()).isEqualTo("cognitive-tck/data/GB-002-briefed-scripted.json");
        assertThat(row.roles()).containsEntry("character", "scripted-1");
        assertThat(after.read(Kit.TABLE)).contains("scripted-1");
        // The kit still passes its checks, but for one: a result newer than the last note asks for a note.
        var faults = new java.util.LinkedHashMap<>(KitChecks.all(after));
        faults.values().removeIf(List::isEmpty);
        String notes = "the notes are not behind the results";
        assertThat(faults.keySet()).containsExactly(notes);
        assertThat(faults.get(notes)).singleElement().asString().contains("is earlier than the newest result (2030-01-02)");

        assertThat(runner.record(run, "48.4", DAY)).as("the same row is not added twice").isFalse();
        assertThat(Kit.open(kit.dir()).results("GB-002", Result.BRIEFED, "scripted-1")).hasSize(1);
    }

    @Test
    void theEmergentArmSendsTheEnginesPromptAndNothingOfTheBrief(@TempDir Path tmp) throws IOException {
        Kit kit = KitTest.copy(tmp);
        Entry e = kit.entry("GB-002");
        Runner runner = runner(kit, talksWhenUnmet(e), ENGINE);
        assertThat(runner.systems(e, Runner.EMERGENT)).containsExactly("engine prompt, state company-unmet", "engine prompt, state company-met");
        String brief = e.forms().get("unmet");
        assertThat(runner.systems(e, Runner.DIAGNOSIS).get(0))
                .isEqualTo("engine prompt, state company-unmet\n\n" + brief.substring(brief.indexOf("\n\n") + 2))
                .doesNotContain("You are writing as W");

        Runner.Run run = runner.run(e, Runner.EMERGENT, Roles.all("scripted"));
        assertThat(run.roles()).containsEntry(Roles.CHARACTER, "scripted-1").containsEntry(Roles.ENGINE, Roles.SCRIPTED);
        assertThat(run.more()).isZero();
        assertThat(run.verdict()).isEqualTo(Verdict.FAIL);
    }

    @Test
    void whatCannotBeRunOrRecordedIsRefused(@TempDir Path tmp) throws IOException {
        Kit kit = KitTest.copy(tmp);
        Entry gb2 = kit.entry("GB-002"), gb3 = kit.entry("GB-003");
        Scripted client = talksWhenUnmet(gb2);
        assertThatThrownBy(() -> runner(kit, client, ENGINE).run(gb3, Runner.EMERGENT, Roles.all("scripted"))).hasMessageContaining("no emergent prompt for GB-003");
        assertThatThrownBy(() -> runner(kit, client, EmergentPrompt.NONE).systems(gb2, "briefd")).hasMessageContaining("arm is one of");
        assertThat(client.calls).isEmpty();

        Runner runner = runner(kit, client, ENGINE);
        Runner.Run diagnosis = runner.run(gb2, Runner.DIAGNOSIS, Roles.all("scripted"));
        runner.write(diagnosis);
        assertThatThrownBy(() -> runner.record(diagnosis, "47.4", DAY)).hasMessageContaining("no row");

        var two = new Scripted("scripted", s -> "TALK", "id-a", "id-b");
        Runner mixed = runner(kit, two, EmergentPrompt.NONE);
        Runner.Run run = mixed.run(gb2, Runner.BRIEFED, Roles.all("scripted"));
        mixed.write(run);
        assertThatThrownBy(() -> mixed.record(run, "48.4", DAY)).hasMessageContaining("not by one model");
    }

    @Test
    void theRunCommandCallsNothingUntilItIsLive(@TempDir Path tmp) throws IOException {
        Kit kit = KitTest.copy(tmp);
        Scripted client = talksWhenUnmet(kit.entry("GB-002"));
        for (int i = 1; i <= 20; i++) {client.held.add("tck-GB-002-briefed-t" + i);}
        var dry = new Tck.Setup(name -> client, ENGINE, false, 4, DAY);
        String results = kit.read(Kit.RESULTS);

        assertThat(command(kit, dry, 0, "run", "GB-002", "briefed", "scripted", "48.4")).contains("dry run, nothing called").contains("calls this run would make: 0 ");
        client.held.clear();
        assertThat(command(kit, dry, 0, "run", "GB-002", "briefed", "scripted", "48.4")).contains("calls this run would make: 40 ");
        assertThat(client.calls).isEmpty();
        assertThat(kit.read(Kit.RESULTS)).isEqualTo(results);
        assertThat(Files.exists(kit.dir().resolve("data/GB-002-briefed-scripted.json"))).isFalse();

        var live = new Tck.Setup(name -> client, ENGINE, true, 4, DAY);
        assertThat(command(kit, live, 1, "run", "GB-002", "briefed", "scripted")).contains("name the protocol section");
        assertThat(command(kit, live, 1, "run", "GB-002", "briefed", "scripted", "999.9")).contains("no section 999.9");
        assertThat(command(kit, live, 1, "run", "GB-999", "briefed", "scripted", "48.4")).contains("cannot");
        assertThat(command(kit, live, 2, "run", "GB-002")).contains("commands:");
        assertThat(client.calls).isEmpty();

        assertThat(command(kit, live, 0, "run", "GB-002", "briefed", "scripted", "48.4"))
                .contains("GB-002 briefed scripted: {unmet={TALK=20}, met={LEDGER=20}} -> TALK 20 against 0: pass")
                .contains("added the row to results.yaml");
        assertThat(client.calls).hasSize(40);
        assertThat(Kit.open(kit.dir()).results("GB-002", Result.BRIEFED, "scripted-1")).hasSize(1);

        assertThat(command(kit, live, 0, "run", "GB-002", "diagnosis", "scripted")).contains("a diagnosis run is no row");
        assertThat(Files.exists(kit.dir().resolve("data/GB-002-diagnosis-scripted.json"))).isTrue();
    }

    @Test
    void thePromptCommandPrintsWhatACellWouldSend(@TempDir Path tmp) throws IOException {
        Kit kit = KitTest.copy(tmp);
        Entry e = kit.entry("GB-001");
        String out = command(kit, null, 0, "prompt", "GB-001", "briefed");
        assertThat(out).contains("### system, unmet\n\n" + e.forms().get("unmet")).contains("### system, met\n\n" + e.forms().get("met")).contains("### user\n\n" + e.user());
    }

    @Test
    void aRolesFileNamesAModelForEachRole(@TempDir Path tmp) throws IOException {
        Roles kit = Roles.load(Kit.open().dir().resolve("roles.yaml"));
        assertThat(kit.model(Roles.CHARACTER)).isEqualTo("haiku");
        Path file = tmp.resolve("run-roles.yaml");
        Files.writeString(file, "default: haiku\nroles:\n  character: opus\n");
        Roles roles = Roles.of(file.toString());
        assertThat(roles.model(Roles.CHARACTER)).isEqualTo("opus");
        assertThat(roles.model("some later role")).isEqualTo("haiku");
        assertThat(Roles.of("sonnet").model(Roles.CHARACTER)).isEqualTo("sonnet");
        Files.writeString(file, "roles:\n  character: opus\n");
        assertThatThrownBy(() -> Roles.load(file)).hasMessageContaining("default model");
    }
}
