package io.casehub.neocortex.cognition.memory;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class NarrativeClassificationTest {

    @Test
    void emptyConstantHasAllFieldsNullOrEmpty() {
        var empty = NarrativeClassification.EMPTY;
        assertThat(empty.narrativeRole()).isNull();
        assertThat(empty.agencyThemes()).isEmpty();
        assertThat(empty.communionThemes()).isEmpty();
        assertThat(empty.reasoningLevel()).isNull();
    }

    @Test
    void isEmptyReturnsTrueForEmpty() {
        assertThat(NarrativeClassification.EMPTY.isEmpty()).isTrue();
    }

    @Test
    void isEmptyReturnsFalseWhenNarrativeRoleSet() {
        var c = new NarrativeClassification("turning-point", Set.of(), Set.of(), null);
        assertThat(c.isEmpty()).isFalse();
    }

    @Test
    void isEmptyReturnsFalseWhenAgencyThemesNonEmpty() {
        var c = new NarrativeClassification(null, Set.of("self-mastery"), Set.of(), null);
        assertThat(c.isEmpty()).isFalse();
    }

    @Test
    void isEmptyReturnsFalseWhenCommunionThemesNonEmpty() {
        var c = new NarrativeClassification(null, Set.of(), Set.of("dialogue"), null);
        assertThat(c.isEmpty()).isFalse();
    }

    @Test
    void isEmptyReturnsFalseWhenReasoningLevelSet() {
        var c = new NarrativeClassification(null, Set.of(), Set.of(), "lesson");
        assertThat(c.isEmpty()).isFalse();
    }

    @Test
    void setsAreDefensiveCopies() {
        var mutable = new java.util.HashSet<>(Set.of("self-mastery"));
        var c = new NarrativeClassification(null, mutable, Set.of(), null);
        mutable.add("achievement");
        assertThat(c.agencyThemes()).containsExactly("self-mastery");
    }
}
