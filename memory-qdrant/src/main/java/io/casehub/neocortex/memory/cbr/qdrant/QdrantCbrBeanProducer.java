package io.casehub.neocortex.memory.cbr.qdrant;

import dev.langchain4j.model.embedding.EmbeddingModel;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.cbr.CbrCaseMemoryStore;
import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Disposes;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;

@ApplicationScoped
public class QdrantCbrBeanProducer {

    private final QdrantCbrConfig config;

    @Inject
    Instance<EmbeddingModel> embeddingModelInstance;

    @Inject
    Instance<CaseMemoryStore> delegateInstance;

    @Inject
    public QdrantCbrBeanProducer(QdrantCbrConfig config) {
        this.config = config;
    }

    @Produces
    @ApplicationScoped
    QdrantClient qdrantClient() {
        var grpcBuilder = QdrantGrpcClient.newBuilder(
            config.host(), config.port(), config.useTls());
        config.apiKey().ifPresent(grpcBuilder::withApiKey);
        return new QdrantClient(grpcBuilder.build());
    }

    void close(@Disposes QdrantClient client) {
        try {
            client.close();
        } catch (Exception ignored) {
        }
    }

    @Produces
    @ApplicationScoped
    CbrCollectionManager cbrCollectionManager(QdrantClient client) {
        return new CbrCollectionManager(client, config);
    }

    @Produces
    @ApplicationScoped
    CbrCaseMemoryStore cbrCaseMemoryStore(CbrCollectionManager collectionManager) {
        EmbeddingModel embeddingModel = embeddingModelInstance.isResolvable()
            ? embeddingModelInstance.get() : null;
        CaseMemoryStore delegate = delegateInstance.isResolvable()
            ? delegateInstance.get() : null;
        return new QdrantCbrCaseMemoryStore(collectionManager, embeddingModel, config, delegate);
    }
}
