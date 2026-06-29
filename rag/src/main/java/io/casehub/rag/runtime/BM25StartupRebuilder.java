package io.casehub.rag.runtime;

import io.casehub.rag.CorpusRef;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.JsonWithInt.Value;
import io.qdrant.client.grpc.Points.RetrievedPoint;
import io.qdrant.client.grpc.Points.ScrollPoints;
import io.qdrant.client.grpc.Points.ScrollResponse;
import io.quarkus.runtime.StartupEvent;
import jakarta.annotation.Priority;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Rebuilds the in-process BM25 index at startup by scrolling Qdrant collections.
 * Runs at {@code @Priority(15)} — after collection creation/migration (10)
 * but before the ingestion sync (20) picks up new changes.
 */
@ApplicationScoped
public class BM25StartupRebuilder {

    private static final Logger LOG = Logger.getLogger(BM25StartupRebuilder.class.getName());
    private static final Set<String> SKIP_KEYS = Set.of("content", "sourceDocumentId", "tenantId");

    @Inject BM25IndexRegistry registry;
    @Inject QdrantClient client;
    @Inject RagConfig config;
    @Inject Instance<CorpusIngestionBinding> bindings;

    void onStartup(@Observes @Priority(15) StartupEvent event) {
        if (!config.bm25Enabled()) {
            return;
        }
        for (CorpusIngestionBinding binding : bindings) {
            CorpusRef corpus = binding.corpusRef();
            String collection = config.tenancyStrategy().collectionName(corpus);
            try {
                if (!client.collectionExistsAsync(collection).get()) continue;
                rebuildFromQdrant(corpus, collection);
            } catch (Exception e) {
                LOG.log(Level.WARNING,
                    "BM25 rebuild failed for " + collection
                        + " — keyword search degraded until next restart", e);
            }
        }
    }

    private void rebuildFromQdrant(CorpusRef corpus, String collection) throws Exception {
        registry.clear(corpus);
        io.qdrant.client.grpc.Common.PointId offset = null;
        int count = 0;

        while (true) {
            ScrollPoints.Builder scroll = ScrollPoints.newBuilder()
                .setCollectionName(collection)
                .setLimit(100)
                .setWithPayload(io.qdrant.client.WithPayloadSelectorFactory.enable(true));
            if (offset != null) scroll.setOffset(offset);

            ScrollResponse response = client.scrollAsync(scroll.build()).get();

            for (RetrievedPoint point : response.getResultList()) {
                Map<String, Value> payload = point.getPayloadMap();
                String content = extractString(payload, "content");
                String docId = extractString(payload, "sourceDocumentId");
                if (content == null || docId == null) continue;

                Map<String, String> metadata = new HashMap<>();
                Map<String, List<String>> listMetadata = new HashMap<>();
                for (Map.Entry<String, Value> entry : payload.entrySet()) {
                    if (SKIP_KEYS.contains(entry.getKey())) continue;
                    Value v = entry.getValue();
                    if (v.hasStringValue()) {
                        metadata.put(entry.getKey(), v.getStringValue());
                    } else if (v.hasListValue()) {
                        listMetadata.put(entry.getKey(),
                            v.getListValue().getValuesList().stream()
                                .filter(Value::hasStringValue)
                                .map(Value::getStringValue)
                                .toList());
                    }
                }
                registry.addChunk(corpus, docId, content, metadata, listMetadata);
                count++;
            }

            if (!response.hasNextPageOffset()) break;
            offset = response.getNextPageOffset();
        }
        LOG.info("BM25 index rebuilt for " + collection + ": " + count + " chunks");
    }

    private static String extractString(Map<String, Value> payload, String key) {
        Value v = payload.get(key);
        return v != null && v.hasStringValue() ? v.getStringValue() : null;
    }
}
