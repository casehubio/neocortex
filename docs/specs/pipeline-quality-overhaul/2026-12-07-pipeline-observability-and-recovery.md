# Pipeline Observability and Fault Recovery

**Date:** 2026-12-07
**Status:** Spec (not yet implemented)
**Motivation:** The extraction pipeline runs for 30-60 minutes per biography through multiple LLM-intensive steps. During this session, 5 pipelines crashed on the same None-handling bug at different points, requiring manual diagnosis and restart. The pipeline emits unstructured stdout markers that cannot be consumed by a UI. Recovery works at step granularity but loses sub-step progress when the manifest doesn't track item-level state.

## Problem

### 1. Observability

The pipeline currently emits:
```
=== Pass 1: Initial Extraction ===
--- Step 5a: Passage-Level Enrichment ---
  [85/127] p-012: Marcus Aurelius developed a daily philosophical...
```

This is human-readable stdout. No structured format. No timestamps. No durations. No error classification. A UI polling for progress must parse free text, which is fragile and lossy.

### 2. Recovery

The manifest tracks step-level completion:
```json
{"steps_complete": ["chunk", "nlp_extract", "gap_sweep", "extract_structure"]}
```

If `enrich_cognitive` crashes at item 85/127, the manifest says the step is not complete. On resume, the enrichment script internally checks which memories have enrichment data and skips them — but this recovery logic is embedded in each script independently, not in the pipeline framework.

Failure modes observed in this session:
- LLM returns `None` for enrichment dict → crashes `validate_enrichment`
- LLM returns `null` for list fields → crashes iteration in downstream scripts
- Stale corpus files from prior runs → `KeyError` on schema mismatch
- Pipeline exit code masked by `tee` piping → false "success" notification

## Design

### Structured Progress Events

Every pipeline operation emits a JSON-line event to `corpus/progress.jsonl` (append-only). Events are the pipeline's audit trail and a UI's data source.

#### Event Schema

```json
{
  "ts": "2026-12-07T10:23:45.123Z",
  "event": "step_start | step_complete | item_start | item_complete | item_skip | item_error | pass_start | pass_complete | converged | pipeline_complete | pipeline_error",
  "pass": 1,
  "step": "enrich_cognitive",
  "item": {
    "index": 85,
    "total": 127,
    "id": "p-012",
    "label": "Marcus Aurelius developed a daily philosophical..."
  },
  "duration_ms": 2341,
  "error": null,
  "metrics": {}
}
```

#### Event Types

| Event | When | Payload |
|-------|------|---------|
| `pipeline_start` | Pipeline invocation | source path, output dir, mode, max_passes |
| `pass_start` | New pass begins | pass number |
| `step_start` | Step begins | step name, expected item count (if known) |
| `item_start` | Individual item processing begins | item index, total, ID, truncated label |
| `item_complete` | Item processed successfully | duration_ms, output metrics (entities/edges/memories produced) |
| `item_skip` | Item skipped (already processed) | reason |
| `item_error` | Item failed but pipeline continues | error class, message, retryable flag |
| `item_retry` | Item being retried after transient error | attempt number, max attempts |
| `step_complete` | Step finished | total items, successes, skips, errors, duration_ms |
| `pass_complete` | Pass finished | new_memories, new_entities, new_edges |
| `converged` | No new memories → convergence | total passes |
| `pipeline_complete` | All post-convergence steps done | total duration, summary stats |
| `pipeline_error` | Unrecoverable error | error class, message, last successful step |

#### Timing and ETA

Each `item_complete` event carries `duration_ms`. A UI can compute:
- Rolling average item duration
- ETA = avg_duration × remaining_items
- Per-step throughput (items/minute)
- Total elapsed and estimated remaining

The pipeline itself does not compute ETAs — that's a UI concern. The events provide the data.

#### Metrics Per Item

Enrichment items include:
```json
"metrics": {
  "pad_present": true,
  "occ_emotions_count": 3,
  "sec_present": true,
  "sub_thoughts_count": 5,
  "defense_mechanisms_count": 1,
  "theory_of_mind_count": 0,
  "validation_errors": 0,
  "retries": 0,
  "llm_tokens_in": 2341,
  "llm_tokens_out": 1876
}
```

Extraction items include:
```json
"metrics": {
  "entities_extracted": 12,
  "edges_extracted": 8,
  "memories_extracted": 5,
  "dedup_merges": 2
}
```

### Enhanced Manifest

The manifest gains sub-step state:

```json
{
  "passes": [{
    "pass": 1,
    "status": "in_progress",
    "steps_complete": ["chunk", "nlp_extract", "gap_sweep"],
    "current_step": {
      "name": "enrich_cognitive",
      "started_at": "2026-12-07T10:20:00Z",
      "items_done": 85,
      "items_total": 127,
      "items_errored": 1,
      "last_item_id": "p-012"
    }
  }]
}
```

The `current_step` block is written atomically (write to temp, rename) after each item completes. This gives any observer — a UI, a resume operation, or a human reading the file — sub-step visibility.

### Fault Recovery

#### Layer 1: Item-Level Retry

Each LLM call gets a retry wrapper:

```python
@retry(max_attempts=3, backoff=[2, 5, 10], retryable=[APIError, TimeoutError, NoneResponseError])
def call_llm(client, prompt):
    response = client.messages.create(...)
    if response is None:
        raise NoneResponseError("LLM returned None")
    return response
```

A `NoneResponseError` is a new exception class for the case where the LLM returns a syntactically valid response that parses to `None`. Currently this crashes the pipeline; with retry, it gets 3 attempts with backoff before failing.

#### Layer 2: Item-Level Skip-on-Failure

If an item exhausts retries, it is skipped rather than crashing the pipeline:

```python
try:
    enrichment = enrich_single_memory(client, passage, memory)
    emit_event("item_complete", ...)
except RetryExhausted as e:
    emit_event("item_error", error=str(e), retryable=False)
    skipped_items.append(memory_id)
    continue
```

Skipped items are recorded in the manifest and the progress log. A post-pipeline report lists them with their error details so they can be manually retried or investigated.

#### Layer 3: Step-Level Checkpoint Resume

The manifest's `current_step.items_done` enables resume at the item level, not just the step level. On restart:

1. Read manifest → find `current_step`
2. Load the output file (e.g., `enriched.json`)
3. Skip to `items_done + 1`
4. Continue processing

This is what the enrichment script already does informally (by checking which memories have enrichment data). The improvement is making it explicit in the manifest and consistent across all scripts.

#### Layer 4: Pipeline-Level Recovery

```bash
# Resume a crashed pipeline — same command, automatic recovery
./run_pipeline.sh biography.md output-dir

# Force restart from a specific step (clears that step's output + all subsequent)
./run_pipeline.sh biography.md output-dir --restart-from enrich_cognitive

# Retry only the failed items from the last run
./run_pipeline.sh biography.md output-dir --retry-failed
```

The `--restart-from` flag clears the specified step and all subsequent steps from the manifest, forcing re-execution. The `--retry-failed` flag reads the manifest's error list and re-processes only those items.

#### Layer 5: Exit Code Integrity

The current pipeline uses `set -euo pipefail` but pipes to `tee`, which can mask exit codes in some shell configurations. Fix:

```bash
# Replace: cmd 2>&1 | tee log
# With: cmd 2>&1 | tee log; exit ${PIPESTATUS[0]}
```

Or better: have each Python script write its own exit status to the manifest, and have `run_pipeline.sh` read the manifest rather than relying on exit codes.

### Defensive Coding: The None Guard Pattern

The root cause of this session's crashes was explicit `None` values in LLM-returned dicts. The pattern `dict.get(key, default)` does NOT protect against explicit None — it only provides a default when the key is ABSENT.

**Convention:** Every pipeline script that iterates over LLM-returned fields must use the `or` coalescing pattern:

```python
# WRONG — crashes when field is explicitly None
for item in data.get("theory_of_mind", []):

# RIGHT — handles both absent and None
for item in data.get("theory_of_mind") or []:
```

This should be enforced by a pre-commit lint or a shared utility:

```python
def safe_list(data: dict, key: str) -> list:
    """Get a list field from an LLM response, handling None."""
    return data.get(key) or []

def safe_dict(data: dict, key: str) -> dict:
    """Get a dict field from an LLM response, handling None."""
    return data.get(key) or {}
```

### UI Integration Patterns

#### Pattern 1: File Tail

The simplest UI reads `progress.jsonl` via tail:

```bash
tail -f corpus/progress.jsonl | jq --unbuffered '.event, .item.index, .item.total'
```

Each line is a self-contained JSON event. No parsing state required.

#### Pattern 2: Manifest Poll

A dashboard polls `manifest.json` on an interval (e.g., 5s):

```
Pass 1 — Step 5a: Passage Enrichment [85/127] ████████████░░░░ 67%
  Avg: 2.3s/item | ETA: 1m 37s | Errors: 1 | Skipped: 0
```

The manifest provides the coarse state; the progress.jsonl provides item-level detail if needed.

#### Pattern 3: WebSocket Bridge

For a web UI, a small bridge process tails `progress.jsonl` and forwards events over WebSocket:

```python
async def bridge(ws, progress_file):
    async for line in tail_file(progress_file):
        event = json.loads(line)
        await ws.send(json.dumps(event))
```

The bridge is stateless — it just forwards. The UI maintains its own state from the event stream.

### Summary of Changes

| Component | Change | Effort |
|-----------|--------|--------|
| All Python scripts | Emit JSON-line events to progress.jsonl | M |
| All Python scripts | Use `safe_list`/`safe_dict` for LLM fields | S |
| `enrich_cognitive.py` | Item-level retry with backoff | S |
| `enrich_cognitive.py` | Skip-on-failure with error recording | S |
| `extract_structure.py` | Same retry + skip pattern | S |
| `synthesize_trajectories.py` | Same None guards | S |
| `dimensional_richness.py` | Same None guards | S |
| `pipeline_state.py` | Add `current_step` sub-step tracking | S |
| `run_pipeline.sh` | `--restart-from` and `--retry-failed` flags | S |
| `run_pipeline.sh` | Fix exit code integrity with PIPESTATUS | XS |
| New: `pipeline_events.py` | Shared event emitter module | S |
| New: `pipeline_safety.py` | Shared `safe_list`/`safe_dict`/retry decorator | S |

Total: ~M (mostly mechanical — the patterns are uniform across scripts).
