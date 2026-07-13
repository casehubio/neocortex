# CBR Revise SPI — recordOutcome for CbrCaseMemoryStore

**Issue:** #140
**Date:** 2026-07-13
**Status:** Approved

## Problem

The CBR cycle implements Retrieve and Reuse but not Revise. Cases are stored with
`outcome` (String) and `confidence` (Double) fields, but these are write-once at
store time — never updated after the case is applied. Without Revise, CBR
recommendations are static: quality depends entirely on the initial case corpus.

casehub-desiredstate#76 added CBR outcome event emission (`io.casehub.cbr.outcome`
CloudEvents). Neocortex needs an SPI method to record those outcomes and adjust
case confidence.

## Design

### CbrOutcome (memory-api)

```java
public record CbrOutcome(
    Result result,
    double successRate,
    String detail,
    Instant observedAt
) {
    public enum Result { SUCCESS, PARTIAL, FAILURE }

    public CbrOutcome {
        Objects.requireNonNull(result);
        if (successRate < 0.0 || successRate > 1.0)
            throw new IllegalArgumentException("successRate must be in [0,1]");
        Objects.requireNonNull(observedAt);
    }

    public static CbrOutcome of(double successRate, String detail, Instant observedAt) {
        Result result = successRate == 1.0 ? Result.SUCCESS
                      : successRate == 0.0 ? Result.FAILURE
                      : Result.PARTIAL;
        return new CbrOutcome(result, successRate, detail, observedAt);
    }

    public static double adjustConfidence(Double oldConfidence, double successRate,
                                          double learningRate) {
        double old = oldConfidence != null ? oldConfidence : 1.0;
        return (1.0 - learningRate) * old + learningRate * successRate;
    }
}
```

**Outcome classification** from successRate (exact boundary thresholds, not configurable):
- `SUCCESS` — successRate = 1.0
- `FAILURE` — successRate = 0.0
- `PARTIAL` — 0.0 < successRate < 1.0

The `Result` enum classifies the observed result. The EMA formula uses `successRate`
directly — the enum does not affect the calculation.

`detail` is nullable — free-form context (e.g. node outcome summary from CloudEvent).

### SPI Methods

**CbrCaseMemoryStore:**

```java
void recordOutcome(String caseId, String caseType, String tenantId, CbrOutcome outcome);
```

**ReactiveCbrCaseMemoryStore:**

```java
Uni<Void> recordOutcome(String caseId, String caseType, String tenantId, CbrOutcome outcome);
```

No default methods — all implementations must handle it explicitly.

**Signature rationale:** `caseType` is needed to resolve the collection/table. `tenantId`
scopes the lookup. Without both, the store would scan all collections across all tenants.
The desiredstate spec's `CbrOutcomeData` carries `tenancyId` — the consumer maps it to
`tenantId`.

### CbrCase.withOutcome

Default method on `CbrCase` for immutable record reconstruction:

```java
default CbrCase withOutcome(String outcome, Double confidence) {
    return switch (this) {
        case FeatureVectorCbrCase f -> new FeatureVectorCbrCase(
            f.problem(), f.solution(), outcome, confidence, f.features());
        case PlanCbrCase p -> new PlanCbrCase(
            p.problem(), p.solution(), outcome, confidence, p.features(), p.planTraces());
        case TextualCbrCase t -> new TextualCbrCase(
            t.problem(), t.solution(), outcome, confidence);
        default -> throw new UnsupportedOperationException(
            "withOutcome not supported for " + getClass().getName());
    };
}
```

Used by the InMemory backend to replace stored cases with updated outcome/confidence.

### Confidence Adjustment

Standard exponential moving average:

```
newConfidence = (1 - learningRate) * oldConfidence + learningRate * successRate
```

- `learningRate` default: 0.2
- `oldConfidence` null: treated as 1.0 (unobserved case starts at full confidence)
- Bidirectional: SUCCESS increases, FAILURE decreases, converges toward observed rate

With learningRate=0.2 and oldConfidence=0.8:
- rate=1.0 → 0.84 (gradual increase)
- rate=0.5 → 0.74 (moderate decrease)
- rate=0.0 → 0.64 (significant decrease)

### Overwrite-in-Place

Each `recordOutcome` overwrites the `outcome` field with the latest `Result` name and
recalculates `confidence` via EMA. No outcome history is stored — confidence encodes
history implicitly via the EMA formula. Outcome history/traceability is #84's concern.

### Implementations

**NoOpCbrCaseMemoryStore:** No-op, returns immediately.

**InMemoryCbrCaseMemoryStore:** Find StoredCase by caseId + tenantId, reconstruct
CbrCase via `withOutcome()`, replace entry.

**QdrantCbrCaseMemoryStore:** Payload-only update — no re-embedding needed:
1. Scroll by caseId + tenantId filter on the caseType collection
2. Read current `confidence` from payload
3. Compute new confidence via EMA
4. `setPayload` to update: `outcome`, `confidence`, `outcome_detail`, `last_outcome_at`

Case not found is silently ignored — the consumer may receive outcomes for erased cases
or cases in a different backend.

**JpaCbrCaseMemoryStore:** Find entity by caseId + tenantId, update outcome/confidence
fields, persist.

**RerankingCbrCaseMemoryStore (+ reactive):** Pass-through to delegate.

**BlockingToReactiveCbrBridge:** Wraps blocking call in `Uni`.

### Qdrant Payload Fields

| Field | Type | Value |
|-------|------|-------|
| `outcome` | string | `"SUCCESS"` / `"PARTIAL"` / `"FAILURE"` |
| `confidence` | double | EMA-adjusted value |
| `outcome_detail` | string | Nullable detail from CbrOutcome |
| `last_outcome_at` | string | ISO-8601 timestamp of observation |

### Contract Tests (CbrCaseMemoryStoreContractTest)

| Test | What it verifies |
|------|-----------------|
| `recordOutcome_updatesOutcomeAndConfidence` | Store with confidence 0.8, SUCCESS rate=1.0 → confidence=0.84, outcome="SUCCESS" |
| `recordOutcome_partialResult` | PARTIAL rate=0.5 → proportional confidence adjustment |
| `recordOutcome_failure_decreasesConfidence` | FAILURE rate=0.0 → confidence decreases |
| `recordOutcome_multipleOutcomes_emaConverges` | 5 consecutive outcomes → confidence converges toward observed rate |
| `recordOutcome_nullInitialConfidence_treatsAsOne` | No initial confidence → baseline 1.0 |
| `recordOutcome_unknownCaseId_silentlyIgnored` | Non-existent caseId → no exception |
| `recordOutcome_preservesOtherFields` | problem/solution/features unchanged after outcome update |
| `recordOutcome_detail_persisted` | Detail string round-trips through store and retrieve |

## Scope

**In scope (#140):**
- `CbrOutcome` record + `Result` enum in memory-api
- `CbrOutcome.adjustConfidence()` static EMA method
- `CbrCase.withOutcome()` default method
- `CbrCaseMemoryStore.recordOutcome()` + reactive parity
- All 6 implementations (NoOp, InMemory, Qdrant, JPA, reranking decorator, bridge)
- Contract tests (8 new)
- CLAUDE.md module description update

**Out of scope (follow-on issues):**
- CloudEvent consumer for `io.casehub.cbr.outcome` — Quarkus CDI integration in a
  runtime module, depends on CloudEvents SDK and platform event routing. Separate
  architectural layer from the SPI.
- Outcome-weighted retrieval (#84) — using recorded outcomes to rank results
- Outcome history / audit trail (#84) — traceability
- Configurable learning rate per case type (#84)

## Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| Outcome model | Overwrite-in-place | EMA encodes history implicitly; audit trail is #84 |
| Confidence baseline | 1.0 for null | Unobserved = full confidence; first outcome adjusts |
| Learning rate | Hardcoded 0.2 | Sufficient for Revise; configurable per case type in #84 |
| Case not found | Silent ignore | Consumer may receive outcomes for erased or cross-backend cases |
| Signature | caseId + caseType + tenantId | Backend needs collection/table scope; avoids full scan |
| EMA location | Static on CbrOutcome | Pure function, testable in isolation, shared across backends |
| withOutcome | Default on CbrCase | Keeps records immutable; runtime guard for unknown subtypes |
| CloudEvent consumer | Separate issue | Different layer (CDI wiring) from SPI (data model + storage) |
