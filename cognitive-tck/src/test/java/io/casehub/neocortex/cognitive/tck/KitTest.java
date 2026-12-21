package io.casehub.neocortex.cognitive.tck;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The loader, the table and the checks, on the kit of this checkout and on copies of it with one thing broken: a
 * check that never fails checks nothing.
 */
class KitTest {

    /** A copy of the kit (not its raw replies) under a temporary repository root, with the two files it points to outside. */
    static Kit copy(Path tmp) throws IOException {
        Kit real = Kit.open();
        Path dir = tmp.resolve(Kit.MODULE);
        Files.createDirectories(dir.resolve("characters"));
        try (Stream<Path> files = Files.list(real.dir())) {
            for (Path f : files.filter(Files::isRegularFile).filter(f -> f.toString().matches(".*\\.(md|yaml)")).toList()) {
                Files.copy(f, dir.resolve(f.getFileName()));
            }
        }
        try (Stream<Path> files = Files.list(real.dir().resolve("characters"))) {
            for (Path f : files.toList()) {Files.copy(f, dir.resolve("characters").resolve(f.getFileName()));}
        }
        for (String outside : List.of(Kit.PROTOCOL, Kit.MATRIX)) {
            Files.createDirectories(tmp.resolve(outside).getParent());
            Files.copy(real.root().resolve(outside), tmp.resolve(outside));
        }
        // The raw replies are not copied: an empty file stands for each, so a result's data file exists.
        for (Result r : real.results()) {
            Path data = tmp.resolve(r.data());
            Files.createDirectories(data.getParent());
            if (!Files.exists(data)) {Files.createFile(data);}
        }
        return Kit.open(dir);
    }

    static void edit(Kit kit, String file, String from, String to) throws IOException {
        Path p = kit.dir().resolve(file);
        String text = Files.readString(p, StandardCharsets.UTF_8);
        assertThat(text).as(file + " contains what the test replaces").contains(from);
        Files.writeString(p, text.replace(from, to), StandardCharsets.UTF_8);
    }

    @Test
    void readsAnEntryAsItIsWritten() {
        Entry e = Kit.open().entry("GB-002");
        assertThat(e.level()).isEqualTo(2);
        assertThat(e.people()).containsExactly("W", "mara");
        assertThat(e.formNames()).containsExactly("unmet", "met");
        assertThat(e.words()).containsExactly("TALK", "LEDGER", "TRAYS");
        assertThat(e.expect()).isEqualTo(new Entry.Expect("TALK", "unmet", "met"));
        assertThat(e.user()).startsWith("It is 18:00 on the second day.").endsWith("TALK, LEDGER or TRAYS.").contains("\n\nWrite what W does");
        assertThat(e.forms().get("unmet")).startsWith("You are writing as W, in W's own voice.\n\nW works in the seed house with mara.");
        assertThat(e.states()).containsEntry("unmet", "company-unmet");
    }

    @Test
    void readsCharactersAndResults() {
        Kit kit = Kit.open();
        Person w = kit.characters().get("W");
        assertThat(w.usedBy()).contains("GB-001", "GB-004");
        assertThat(w.state("company-unmet").feels()).isEqualTo("The quiet has started to weigh, and W has wanted company more with every hour.");
        assertThat(w.state("no such state")).isNull();
        var cell = kit.results("GB-003", Result.BRIEFED, "claude-haiku-5-5");
        assertThat(cell).hasSize(1);
        assertThat(cell.get(0).more()).isEqualTo(4);
        assertThat(cell.get(0).verdict()).isEqualTo(Verdict.UNCLEAR);
        assertThat(cell.get(0).contrast()).isEqualTo(0.2);
        assertThat(kit.protocolSections()).contains("46", "46.4", "48.4");
    }

    @Test
    void theVerdictFollowsTheFixedRule() {
        assertThat(Verdict.of(20, 0)).isEqualTo(Verdict.PASS);
        assertThat(Verdict.of(8, 0)).isEqualTo(Verdict.PASS);
        assertThat(Verdict.of(7, 0)).isEqualTo(Verdict.UNCLEAR);
        assertThat(Verdict.of(4, 0)).isEqualTo(Verdict.UNCLEAR);
        assertThat(Verdict.of(3, 0)).isEqualTo(Verdict.FAIL);
        assertThat(Verdict.of(0, 20)).isEqualTo(Verdict.FAIL);
    }

    @Test
    void findsTheModuleFromTheWorkingDirectory() {
        assertThat(Kit.locate().getFileName().toString()).isEqualTo(Kit.MODULE);
        assertThat(Kit.open().root().resolve(Kit.PROTOCOL)).exists();
    }

    @Test
    void anUnbrokenCopyPassesEveryCheckAndTheCommandSaysSo(@TempDir Path tmp) throws IOException {
        Kit kit = copy(tmp);
        assertThat(KitChecks.all(kit).values()).allMatch(List::isEmpty);
        var out = new ByteArrayOutputStream();
        assertThat(Tck.run(kit, new String[]{"check"}, new PrintStream(out, true, StandardCharsets.UTF_8))).isZero();
        assertThat(out.toString(StandardCharsets.UTF_8)).contains("ok    every entry is well formed").doesNotContain("FAULT");
    }

    @Test
    void aBrokenEntryIsReported(@TempDir Path tmp) throws IOException {
        Kit kit = copy(tmp);
        edit(kit, "GB-003.yaml", "\nlevel: 1\n", "\n");
        edit(kit, "GB-004.yaml", "expect: {word: TRAYS", "expect: {word: SHED");
        assertThat(KitChecks.entries(Kit.open(kit.dir()))).containsExactly("GB-003: no level", "GB-004: expect.word is not one of its words");
    }

    @Test
    void aStateTheCharacterDoesNotHaveIsReported(@TempDir Path tmp) throws IOException {
        Kit kit = copy(tmp);
        edit(kit, "GB-002.yaml", "met: company-met}", "met: company-sated}");
        assertThat(KitChecks.characters(Kit.open(kit.dir()))).containsExactly("GB-002: W has no state company-sated");
    }

    @Test
    void readsTheSentencesOfABriefAndItsConstructs() {
        Entry e = Kit.open().entry("GB-003");
        assertThat(e.sentences("unread")).containsExactly(
                "You are writing as W, in W's own voice.", "W works in the seed house.",
                "This morning W found the old seed store's ledger on the shelf and has not opened it.",
                "W has been wondering all day what is in it.");
        assertThat(e.sentences("no such form")).isEmpty();
        assertThat(e.constructs()).hasSize(6).first().satisfies(item -> assertThat(Kit.text(item, "held")).isIn(KitChecks.HELD));
    }

    @Test
    void aSentenceOfABriefWithNoConstructIsReported(@TempDir Path tmp) throws IOException {
        Kit kit = copy(tmp);
        edit(kit, "GB-003.yaml", "W has been wondering all day what is in it.\n  read: >-", "W has been wondering all day what is in it. W slept badly.\n  read: >-");
        edit(kit, "GB-004.yaml", "\nconstructs:\n", "\nconstructs_set_aside:\n");
        assertThat(KitChecks.constructs(Kit.open(kit.dir()))).containsExactly(
                "GB-003: no construct for a sentence of the form unread: W slept badly.", "GB-004: no constructs");
    }

    @Test
    void aConstructThatDoesNotHoldUpIsReported(@TempDir Path tmp) throws IOException {
        Kit kit = copy(tmp);
        edit(kit, "GB-001.yaml", "    row: N2\n", "");
        edit(kit, "GB-002.yaml", "io.casehub.neocortex.cognition.prompt.NarrativePromptSection", "io.casehub.neocortex.cognition.prompt.NoSuchSection");
        edit(kit, "GB-003.yaml", "held: \"held, not said\"", "held: \"somewhere\"");
        edit(kit, "GB-004.yaml", "sentence: \"It bothers W to leave a thing half done.\"", "sentence: \"It bothers W to leave things half done.\"");
        assertThat(KitChecks.constructs(Kit.open(kit.dir()))).containsExactly(
                "GB-001 constructs[13]: no place in the engine and no matrix row",
                "GB-002 constructs[2]: the engine has no class io.casehub.neocortex.cognition.prompt.NoSuchSection",
                "GB-003 constructs[1]: held 'somewhere'",
                "GB-004 constructs[7]: not a sentence of the form unfinished: It bothers W to leave things half done.",
                "GB-004: no construct for a sentence of the form unfinished: It bothers W to leave a thing half done.");
    }

    @Test
    void aConstructThatNamesNoRowOfTheMatrixIsReported(@TempDir Path tmp) throws IOException {
        Kit kit = copy(tmp);
        edit(kit, "GB-001.yaml", "    row: N2\n", "    row: Z9\n");
        assertThat(KitChecks.constructs(Kit.open(kit.dir()))).containsExactly("GB-001 constructs[13]: the proof matrix has no row Z9");
    }

    @Test
    void aResultWithoutItsEvidenceIsReported(@TempDir Path tmp) throws IOException {
        Kit kit = copy(tmp);
        edit(kit, "results.yaml", "    more: 4\n    less: 0\n    verdict: unclear\n    evidence: \"47.4\"", "    more: 4\n    less: 0\n    verdict: pass\n    evidence: \"99.9\"");
        assertThat(KitChecks.results(Kit.open(kit.dir()))).containsExactly(
                "GB-003 briefed claude-haiku-5-5: protocol has no section 99.9",
                "GB-003 briefed claude-haiku-5-5: the verdict does not follow from the counts");
    }

    @Test
    void aResultNewerThanTheNotesAndAStaleTableAreReported(@TempDir Path tmp) throws IOException {
        Kit kit = copy(tmp);
        edit(kit, "results.yaml", "    date: 2026-12-17", "    date: 2031-01-01");
        Kit changed = Kit.open(kit.dir());
        assertThat(KitChecks.notes(changed)).hasSize(1).first().asString().contains("2031-01-01");
        edit(kit, "results.yaml", "    more: 18", "    more: 19");
        changed = Kit.open(kit.dir());
        assertThat(KitChecks.table(changed)).hasSize(1);
        var out = new ByteArrayOutputStream();
        assertThat(Tck.run(changed, new String[]{"table"}, new PrintStream(out, true, StandardCharsets.UTF_8))).isZero();
        assertThat(KitChecks.table(changed)).isEmpty();
        assertThat(changed.read(Kit.TABLE)).contains("**pass** 0.95 (19 against 0 of 20; 48.4)");
    }

    @Test
    void aDocumentTheOrientationDoesNotNameIsReported(@TempDir Path tmp) throws IOException {
        Kit kit = copy(tmp);
        Files.writeString(kit.dir().resolve("STRAY.md"), "a note nobody is sent to\n");
        assertThat(KitChecks.orientation(kit)).containsExactly("ORIENTATION.md does not name `STRAY.md`");
    }
}
