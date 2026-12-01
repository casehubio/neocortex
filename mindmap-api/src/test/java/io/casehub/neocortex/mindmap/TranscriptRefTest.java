package io.casehub.neocortex.mindmap;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.platform.api.identity.PrincipalId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class TranscriptRefTest {

    @Test
    void ofCreatesNodeRefWithTranscriptScheme() {
        NodeRef ref = TranscriptRef.of("ticks/agent-1/tick-42.json");
        assertThat(ref.scheme()).isEqualTo("transcript");
        assertThat(ref.id()).isEqualTo("ticks/agent-1/tick-42.json");
        assertThat(ref.qualifier()).isNull();
    }

    @Test
    void ofRangeCreatesNodeRefWithEndPath() {
        NodeRef ref = TranscriptRef.ofRange("ticks/agent-1/tick-42.json", "ticks/agent-1/tick-78.json");
        assertThat(ref.scheme()).isEqualTo("transcript");
        assertThat(ref.id()).isEqualTo("ticks/agent-1/tick-42.json");
        assertThat(ref.qualifier()).isEqualTo("ticks/agent-1/tick-78.json");
    }

    @Test
    void entryPathExtractsFromNode() {
        var node = stubNode(Set.of(TranscriptRef.of("ticks/agent-1/tick-42.json")));
        assertThat(TranscriptRef.entryPath(node)).isEqualTo(Optional.of("ticks/agent-1/tick-42.json"));
    }

    @Test
    void endPathExtractsFromRangeNode() {
        var node = stubNode(Set.of(TranscriptRef.ofRange("ticks/agent-1/tick-42.json", "ticks/agent-1/tick-78.json")));
        assertThat(TranscriptRef.endPath(node)).isEqualTo(Optional.of("ticks/agent-1/tick-78.json"));
    }

    @Test
    void endPathEmptyForSingleRef() {
        var node = stubNode(Set.of(TranscriptRef.of("ticks/agent-1/tick-42.json")));
        assertThat(TranscriptRef.endPath(node)).isEmpty();
    }

    @Test
    void isRangeTrueForRangeRef() {
        var node = stubNode(Set.of(TranscriptRef.ofRange("start.json", "end.json")));
        assertThat(TranscriptRef.isRange(node)).isTrue();
    }

    @Test
    void isRangeFalseForSingleRef() {
        var node = stubNode(Set.of(TranscriptRef.of("single.json")));
        assertThat(TranscriptRef.isRange(node)).isFalse();
    }

    @Test
    void emptyWhenNoTranscriptRef() {
        var node = stubNode(Set.of(new NodeRef("other", "id", null)));
        assertThat(TranscriptRef.entryPath(node)).isEmpty();
        assertThat(TranscriptRef.endPath(node)).isEmpty();
        assertThat(TranscriptRef.isRange(node)).isFalse();
    }

    @Test
    void coexistsWithOtherRefSchemes() {
        var node = stubNode(Set.of(
            SubThoughtRef.of("mem-1", 0),
            TranscriptRef.of("ticks/agent-1/tick-42.json")));
        assertThat(TranscriptRef.entryPath(node)).isEqualTo(Optional.of("ticks/agent-1/tick-42.json"));
        assertThat(SubThoughtRef.memoryId(node)).isEqualTo(Optional.of("mem-1"));
    }

    private MindMapNode stubNode(Set<NodeRef> refs) {
        return new MindMapNode() {
            @Override public String subgraphType() { return "cognitive"; }
            @Override public String id() { return "n1"; }
            @Override public String name() { return "test"; }
            @Override public String subgraphId() { return "sg1"; }
            @Override public Confidence confidence() { return null; }
            @Override public String provenance() { return null; }
            @Override public Instant createdAt() { return null; }
            @Override public Instant updatedAt() { return null; }
            @Override public Instant validFrom() { return null; }
            @Override public Instant validUntil() { return null; }
            @Override public Set<String> traits() { return Set.of(); }
            @Override public Set<NodeRef> refs() { return refs; }
            @Override public Double pleasure() { return null; }
            @Override public Double arousal() { return null; }
            @Override public Double dominance() { return null; }
            @Override public Optional<String> property(String key) { return Optional.empty(); }
            @Override public Map<String, String> properties() { return Map.of(); }
            @Override public PrincipalId principalId() { return null; }
            @Override public Set<String> sharedWith() { return Set.of(); }
        };
    }
}
