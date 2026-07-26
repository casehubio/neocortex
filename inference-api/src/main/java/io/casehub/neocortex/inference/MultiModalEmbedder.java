package io.casehub.neocortex.inference;

import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Embedder that produces multi-modal output — dense, sparse, and/or ColBERT representations.
 * <p>
 * All embedders produce dense vectors. Sparse and ColBERT are optional capabilities
 * reported by {@link #supportedModes()}.
 */
public interface MultiModalEmbedder {
    /**
     * Embed a single text.
     *
     * @param text Input text
     * @return Multi-modal embedding
     */
    MultiModalEmbedding embed(String text);

    /**
     * Embed a batch of texts.
     *
     * <p><strong>Batch-composition warning:</strong> ONNX transformer models may produce
     * different embeddings for the same text at different batch sizes due to
     * padding/attention-mask tensor shape differences. See
     * {@link InferenceModel#runBatch} for details.
     *
     * @param texts Input texts
     * @return Multi-modal embeddings in the same order as inputs
     */
    List<MultiModalEmbedding> embedBatch(List<String> texts);

    /**
     * Embed with per-leg text separation: dense embedding from {@code denseText},
     * sparse and ColBERT from {@code nonDenseText}. This is the canonical API for
     * query embedding when query expansion produces different text for dense vs
     * sparse/ColBERT legs.
     *
     * <p>Preserves batch composition by delegating to {@link #embedBatch} when texts
     * differ, ensuring both texts are processed in a single forward pass (batch=2).
     * When texts are equal, short-circuits to {@link #embed(String)} (batch=1).
     *
     * @param denseText    text for dense embedding (e.g., expanded query)
     * @param nonDenseText text for sparse and ColBERT embeddings (e.g., original query)
     * @return combined embedding: dense from denseText, sparse/colbert from nonDenseText
     */
    default MultiModalEmbedding embedSeparate(String denseText, String nonDenseText) {
        Objects.requireNonNull(denseText, "denseText must not be null");
        Objects.requireNonNull(nonDenseText, "nonDenseText must not be null");
        if (denseText.equals(nonDenseText)) {return embed(denseText);}
        List<MultiModalEmbedding> batch          = embedBatch(List.of(denseText, nonDenseText));
        MultiModalEmbedding       denseResult    = batch.get(0);
        MultiModalEmbedding       nonDenseResult = batch.get(1);
        return new MultiModalEmbedding(
                denseResult.dense(),
                nonDenseResult.sparse(),
                nonDenseResult.colbert());
    }


    /**
     * @return Embedding modes produced by this embedder (always includes {@code DENSE})
     */
    Set<EmbeddingMode> supportedModes();

    /**
     * @return Dense vector dimension
     */
    int denseDimension();

    /**
     * @return ColBERT token dimension (empty if ColBERT not supported)
     */
    OptionalInt colbertDimension();

    /**
     * @return Maximum token sequence length — bounds ColBERT output rows per point
     */
    int maxSequenceLength();
}
