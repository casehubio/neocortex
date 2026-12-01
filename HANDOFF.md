# HANDOFF — casehub-neocortex

## Last Session

Landed #761 (transcript provenance links) and #963 (bridge facet-mapped events). Cleaned up 5 stale branches.

### #761 — Transcript provenance links (landed)

- `TranscriptRef` NodeRef scheme in mindmap-api — `of(entryPath)`, `ofRange(start, end)`, extractors
- `transcript-ref` / `transcript-ref-end` attribute keys in ExperienceAttributeKeys
- `ConversationBridge.process()` accepts optional transcript ref (backward-compatible 5-arg overload)
- `ExperienceConsolidationPhase` propagates transcript-ref from source memories to graduated nodes (range by timestamp)
- `SubThoughtConsolidationPhase` propagates transcript-ref from first source memory to graduated nodes

### #963 — Bridge onFacetMapped events (landed)

- Found unlanded from prior session. Cherry-picked to canonical, published.
- `onFacetMapped` added to `DerivationObserver`, wired in `EidosCognitiveProfileBridge`

### Branch cleanup

- `issue-1065`, `issue-1226`: 0 commits ahead — stale pointers
- `issue-548`: content already on main via earlier landing
- `issue-1253`: net-zero revert chain
- `issue-963`: landed this session

## Decisions

- TranscriptRef coordinate: ZIP entry path as `NodeRef(scheme="transcript", id=path, qualifier=endPath)` — maps to `CorpusReader.read(path)`
- Types-and-convention approach — no enrichment step; agency populates refs at recording time
- Range sorted by memory timestamp, not path string

## Next

- #571 (active) — Third biography happy for OCC gap (S/Med)

## References

| Artifact | Path |
|----------|------|
| Design spec | `docs/specs/issue-761-provenance-links-memory/2026-12-01-transcript-provenance-links-design.md` |
| Plan | `wsp/plans/2026-12-01-transcript-provenance-links.md` |
| Blog | `docs/blog/2026-12-01-mdp01-transcript-provenance-links.md` |
| Research | `docs/research/tiered-memory-architecture-research-2026-10-31.md` |
