# HANDOFF — casehub-connectors

## Last Session

**#412 — Signal zero-config (done, landed).** Replaced HTTP/REST transport with Unix socket JSON-RPC. Transport, health checks, platform wiring, goal YAMLs — all complete and landed on main.

**#410 — Setup wizard cascade (active, design + plan complete).** Hybrid cascade design: server sends edge metadata (`ImpactKind` per dependency), browser classifies cascades locally via BFS walk. 6 decisions, spec written, plan written (2 batches, 3 tasks). Ready for implementation.

## Immediate Next

**Execute the #410 implementation plan.** Start with `work continue`, read `docs/plans/2026-12-07-setup-wizard-cascade.md`. The plan has 2 batches:

1. **Server** — `SetupEdge` in `SetupStatusResult` + invalidation engine in credential endpoints
2. **Browser** — adjacency map, BFS cascade classification, 3 transient visual states, reconciliation

**Key implementation details:**
- `SetupStatusResult` gains `List<SetupEdge> edges` — backward-compatible with `List.of()` default
- `CredentialFormEndpoint` clear-credentials must return `SetupStatusResult` (currently returns `{"deleted": field}`)
- setup-wizard.js: 2 round trips → 1 (POST returns settled graph)
- `ResolvedGoalGraph` from goal resolver CDI bean — check injection in `ConnectorLifecycleOperations`

**Design artifacts:**
- Spec: `docs/specs/issue-410-setup-wizard-cascade/2026-12-07-setup-wizard-cascade-design.md`
- Decisions: `docs/specs/issue-410-setup-wizard-cascade/decisions.md`
- Plan: `docs/plans/2026-12-07-setup-wizard-cascade.md`

## Open Issues

| Issue | Repo | Status |
|-------|------|--------|
| #410 | connectors | Active — design + plan complete, implementation next |
| #284 | casehub-desiredstate | Open — json-rpc step type socket parameter |
