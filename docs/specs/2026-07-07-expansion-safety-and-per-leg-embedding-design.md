# Expansion Safety Net and Per-Leg Embedding Separation

**Issues:** #119 (original query in expanded set), #113 (per-leg embedding separation)
**Date:** 2026-07-07
**Status:** Approved

## Context

Cross-module feedback from Hortora/engine integration identified two gaps in the
query expansion and hybrid retrieval pipeline:

1. `LlmQueryExpander` and `TemplateQueryExpander` return only expanded queries —
   the original query is absent from the result set. If the expansion drifts
   semantically, retrieval quality regresses with no safety net. `StepBackQueryExpander`
   already includes the original; the other expanders do not.

2. `HybridCaseRetriever` calls `embedder.embed(query.searchText())` once and uses
   the result for all legs — dense, sparse, ColBERT, and BM25. When expansion is
   active, `searchText()` returns the hypothetical document. Dense embeddings benefit
   from this (HyDE bridges the query-document semantic gap), but sparse and ColBERT
   are harmed — they need exact vocabulary from the original query.

## Design

### #119 — Original Query in Expanded Set

**Enforcement point:** the `QueryExpandingCaseRetriever` decorator (not the expander
implementations). The decorator always ensures the original query is present in the
expanded list before fan-out and RRF fusion.

**Mechanism:** after calling `expander.expand(query)`, check if any returned query has
`expandedText() == null` (which identifies the unmodified original). If not, prepend
the original query to the list.

```java
if (expanded.stream().noneMatch(q -> q.expandedText() == null)) {
    var withOriginal = new ArrayList<RetrievalQuery>(expanded.size() + 1);
    withOriginal.add(query);
    withOriginal.addAll(expanded);
    expanded = withOriginal;
}
```

**Impact per expander:**

| Expander | Current return | After decorator fix |
|----------|---------------|-------------------|
| `LlmQueryExpander` (n=1) | `[hydeQuery]` | `[original, hydeQuery]` |
| `LlmQueryExpander` (n=2) | `[hyde1, hyde2]` | `[original, hyde1, hyde2]` |
| `StepBackQueryExpander` | `[original, stepBack]` | `[original, stepBack]` (unchanged) |
| `TemplateQueryExpander` | `[expandedQuery]` | `[original, expandedQuery]` |
| `NoOpQueryExpander` | `[original]` | `[original]` (unchanged) |

Both `QueryExpandingCaseRetriever` and `ReactiveQueryExpandingCaseRetriever` get
this change. The single-query fast path (skip RRF) still applies when the list has
exactly one element — but with the prepend, that only happens when the expander
returns the original unmodified (NoOp case).

### #113 — Per-Leg Embedding Separation

**Config property:** `casehub.rag.retrieval.per-leg-embedding` (boolean, default `false`).

Added to `RagConfig.Retrieval`:
```java
@WithDefault("false")
boolean perLegEmbedding();
```

**Mechanism:** when enabled and expansion is active (`query.expandedText() != null`),
perform two embed calls:

```java
MultiModalEmbedding denseEmbedding = embedder.embed(query.searchText());
MultiModalEmbedding lexicalEmbedding;
if (config.retrieval().perLegEmbedding() && query.expandedText() != null) {
    lexicalEmbedding = embedder.embed(query.text());
} else {
    lexicalEmbedding = denseEmbedding;
}
```

**Routing per leg:**

| Leg | Embedding source | Text used |
|-----|-----------------|-----------|
| Dense | `denseEmbedding.dense()` | `searchText()` (expanded) |
| Sparse (SPLADE) | `lexicalEmbedding.sparse()` | `text()` (original) |
| ColBERT rerank | `lexicalEmbedding.colbert()` | `text()` (original) |
| BM25 | N/A (text-based) | `text()` (already correct) |

**Rationale for per-modality assignment:**

- **Dense** benefits from HyDE — bridges the query-document semantic gap.
- **Sparse (SPLADE)** needs exact vocabulary — hypothetical terms pollute term weights.
- **ColBERT** is a MaxSim reranker — shorter original query has better signal-to-noise
  ratio per token; MaxSim was designed to handle query-document asymmetry natively.
- **BM25** is pure lexical matching — already uses `query.text()`.

**Code paths affected** (in both `HybridCaseRetriever` and `ReactiveHybridCaseRetriever`):

1. Server-side fusion (RRF/DBSF with prefetch legs) — sparse prefetch and ColBERT
   outer query switch to `lexicalEmbedding`
2. CC fusion (`executeConvexCombinationFusion`) — sparse leg switches to
   `lexicalEmbedding`; ColBERT rerank is not supported in CC path
3. Dense-only mode — no change (no sparse/ColBERT legs)

**Short-circuit:** when `query.expandedText() == null` (no expansion active),
`lexicalEmbedding == denseEmbedding` — single embed call, zero extra cost.

**Cost when active:** 2x embedding latency per retrieval. This is why the feature
defaults to `false` — enable it to measure the retrieval quality improvement, then
decide whether the latency cost is justified.

## Testing

### #119 tests

- Blocking decorator: original query always present after expand for each expander type
- Reactive decorator: same
- `StepBackQueryExpander` does not get a duplicate original
- Single-query fast path still works for NoOp

### #113 tests

- `perLegEmbedding=false`: single embed call, current behaviour preserved
- `perLegEmbedding=true`, expansion active: two embed calls, correct text routed to each leg
- `perLegEmbedding=true`, no expansion: single embed call (short-circuit)
- Both blocking and reactive variants
- Server-side fusion and CC fusion paths

## ARC42STORIES

Update C11 to reflect per-leg embedding as a config-gated capability. The documented
intent (sparse uses original text) was correct — the code now matches when enabled.

## Out of Scope

- #120 (expansion drift metrics with auto-fallback) — separate issue, builds on these changes
- Changes to the `QueryExpander` SPI contract — expanders are unchanged
- Changes to `MultiModalEmbedder` SPI — no mode-specific embed methods
