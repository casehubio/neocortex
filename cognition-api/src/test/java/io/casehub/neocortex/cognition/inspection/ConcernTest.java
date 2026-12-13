package io.casehub.neocortex.cognition.inspection;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConcernTest {

    @Test
    void concernIdentityDeterministicId() {
        var id1 = new ConcernIdentity(FindingCategory.ORPHANED_NODE,
                new TreeSet<>(Set.of("node-1", "node-2")), "desc".hashCode());
        var id2 = new ConcernIdentity(FindingCategory.ORPHANED_NODE,
                new TreeSet<>(Set.of("node-2", "node-1")), "desc".hashCode());
        assertThat(id1.concernId()).isEqualTo(id2.concernId());
    }

    @Test
    void concernIdentityDifferentDescriptionHashesDiffer() {
        var id1 = new ConcernIdentity(FindingCategory.KNOWLEDGE_GAP,
                new TreeSet<>(Set.of("node-1")), "missing birth date".hashCode());
        var id2 = new ConcernIdentity(FindingCategory.KNOWLEDGE_GAP,
                new TreeSet<>(Set.of("node-1")), "missing nationality".hashCode());
        assertThat(id1.concernId()).isNotEqualTo(id2.concernId());
    }

    @Test
    void concernIdentityDifferentCategoriesDiffer() {
        var id1 = new ConcernIdentity(FindingCategory.ORPHANED_NODE,
                new TreeSet<>(Set.of("node-1")), "desc".hashCode());
        var id2 = new ConcernIdentity(FindingCategory.NOISE_NODE,
                new TreeSet<>(Set.of("node-1")), "desc".hashCode());
        assertThat(id1.concernId()).isNotEqualTo(id2.concernId());
    }

    @Test
    void concernRecordRejectsNulls() {
        assertThatThrownBy(() -> new Concern(null, FindingCategory.ORPHANED_NODE,
                ConcernStatus.OPEN, ConcernRecommendation.REMOVE_NODE,
                "desc", "question", "response", List.of("n1"),
                Map.of(), Instant.now(), Instant.now()))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void concernRecordDefensiveCopies() {
        var ids = new ArrayList<>(List.of("n1"));
        var ctx = new HashMap<>(Map.of("k", "v"));
        var concern = new Concern("c1", FindingCategory.ORPHANED_NODE,
                ConcernStatus.OPEN, ConcernRecommendation.REMOVE_NODE,
                "desc", "question", "response", ids, ctx,
                Instant.now(), Instant.now());
        ids.add("n2");
        ctx.put("k2", "v2");
        assertThat(concern.affectedEntityIds()).hasSize(1);
        assertThat(concern.context()).hasSize(1);
    }

    @Test
    void concernStatusTerminalStates() {
        assertThat(ConcernStatus.APPLIED.isTerminal()).isTrue();
        assertThat(ConcernStatus.REJECTED.isTerminal()).isTrue();
        assertThat(ConcernStatus.OPEN.isTerminal()).isFalse();
        assertThat(ConcernStatus.REVIEWED.isTerminal()).isFalse();
        assertThat(ConcernStatus.ACCEPTED.isTerminal()).isFalse();
    }

    @Test
    void concernSnapshotDefensiveCopy() {
        var entries = new ArrayList<>(List.of(
                new ConcernEntry("c1", ConcernStatus.OPEN,
                        ConcernRecommendation.REMOVE_NODE)));
        var snapshot = new ConcernSnapshot("tenant", Instant.now(), entries);
        entries.add(new ConcernEntry("c2", ConcernStatus.OPEN,
                ConcernRecommendation.KEEP_WITH_CAVEAT));
        assertThat(snapshot.entries()).hasSize(1);
    }
}
