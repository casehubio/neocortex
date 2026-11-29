package io.casehub.neocortex.cognition.relationship;

import io.casehub.neocortex.cognition.usermodel.RelationalTrust;
import io.casehub.neocortex.cognitive.index.ConflictInterpretation;
import io.casehub.neocortex.memory.relationship.QualitySignal;
import io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class RelationalSchemaWriterTest {

    static final Instant AT = Instant.parse("2026-01-01T00:00:00Z");

    @Test
    void theSchemaCarriesTheUserModelTrustOnItsOwnScale() {
        var store = new InMemoryMindMapStore();
        var trust = RelationalTrust.prior();
        for (int i = 0; i < 10; i++) {
            trust = trust.after(QualitySignal.POSITIVE, 0.6, 0.7, ConflictInterpretation.NEUTRAL, AT);
        }
        RelationalSchemaWriter.write(store, "ava", "sam", "t1", trust, null);
        var schema = new RelationalSchemaResolver(store).resolve("ava", "sam", "t1");
        assertThat(schema).isNotNull();
        assertThat(schema.trust()).isEqualTo(trust.signed());

        var betrayed = trust.after(QualitySignal.NEGATIVE, 0.85, 0.7, ConflictInterpretation.NEUTRAL, AT);
        RelationalSchemaWriter.write(store, "ava", "sam", "t1", betrayed, null);
        assertThat(new RelationalSchemaResolver(store).resolve("ava", "sam", "t1").trust()).isEqualTo(betrayed.signed());
        // one overlay, updated in place
        assertThat(store.search(io.casehub.neocortex.mindmap.MindMapQuery.of("t1", 100))
                        .stream().filter(n -> n.traits().contains("overlay")).count()).isEqualTo(1);
        // nobody else's view is written
        assertThat(new RelationalSchemaResolver(store).resolve("sam", "ava", "t1")).isNull();
    }
}
