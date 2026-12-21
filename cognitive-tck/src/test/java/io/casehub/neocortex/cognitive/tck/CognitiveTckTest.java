package io.casehub.neocortex.cognitive.tck;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The checks of the cognitive TCK, on the kit of this checkout (the module directory). No model calls. Each test is
 * one of {@link KitChecks}; its javadoc there says what fails the build. The same checks run from the command line
 * with the command {@code check} ({@link Tck}).
 */
class CognitiveTckTest {

    static Kit kit;

    @BeforeAll
    static void load() {kit = Kit.open();}

    @Test
    void everyEntryIsWellFormed() {assertThat(KitChecks.entries(kit)).isEmpty();}

    @Test
    void everyEntryHasItsCharacters() {assertThat(KitChecks.characters(kit)).isEmpty();}

    @Test
    void everyEntryStatesItsMappingToCognitiveScience() {assertThat(KitChecks.science(kit)).isEmpty();}

    @Test
    void everySentenceOfEveryBriefNamesItsConstructOfTheEngine() {assertThat(KitChecks.constructs(kit)).isEmpty();}

    @Test
    void everyResultHasItsEvidence() {assertThat(KitChecks.results(kit)).isEmpty();}

    @Test
    void theNotesAreNotBehindTheResults() {assertThat(KitChecks.notes(kit)).isEmpty();}

    @Test
    void everyFailedMatrixRowIsAmongTheDeadEnds() {assertThat(KitChecks.deadEnds(kit)).isEmpty();}

    @Test
    void everyReadyMatrixRowIsOnTheTodoList() {assertThat(KitChecks.todo(kit)).isEmpty();}

    @Test
    void theOrientationNamesEveryDocument() {assertThat(KitChecks.orientation(kit)).isEmpty();}

    @Test
    void theReadableTableMatchesTheKit() {assertThat(KitChecks.table(kit)).isEmpty();}
}
