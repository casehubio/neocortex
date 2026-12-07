# HANDOFF — casehub-neocortex

## Last Session (2026-12-07)

### What Was Done

**#578 — Reimport Frida corpus + #577 — Convert Napoleon corpus: COMPLETE (all 6 subjects)**

Hardened `convert_corpus.py` and converted all 6 biographical corpora from `engram.json` to import-ready YAML. Seven converter bugs found and fixed — all stemming from LLM output format drift (the extraction prompts specify one structure, the LLM returns something close but structurally different).

| Subject | Nodes | Edges | Memories |
|---------|-------|-------|----------|
| Frida Kahlo | 215 | 522 | 392 |
| Darwin | 234 | 616 | 438 |
| Napoleon | 269 | 569 | 425 |
| Marcus Aurelius | 238 | 624 | 806 |
| Atticus Finch | 325 | 774 | 985 |
| Hermione Granger | 188 | 455 | 337 |

### Converter Bugs Fixed (7)

1. **None-handling on confidence** — `dict.get("confidence", {})` returns `None` when key exists with null value (same root cause as 3 extraction pipeline bugs from prior session)
2. **Confidence as bare float** — Marcus Aurelius corpus stores confidence as a number, not `{origin, value}` dict
3. **Nested input_activations** — LLM categorises CAPS activations into groups (`{threat: {agency_denied: 0.8}}`), Java expects flat `Map<String, Double>`
4. **Text notes in numeric maps** — `caps_input_note` string embedded alongside numeric activation values
5. **action_tendencies as dict** — LLM returns `{dominant: {type, intensity}, secondary: [...]}` instead of flat list
6. **YAML anchors/aliases** — PyYAML creates anchor/alias references for shared Python list objects; Jackson YAML parser doesn't resolve them
7. **Blank attractor names** — Entity enrichment with empty name string rejected by `NodeInput.of()`

Also added 5 subgraph type mappings: `artwork→project`, `event/historical_event→activity`, `place/gathering space→place`, `organization→organisation`.

### Test

`FridaCorpusImportTest` — 8 tests verifying full end-to-end import through all 18 biography handlers: YAML parsing, node creation by type (places, persons, goals, orgs), experience memory storage with enrichments, entity enrichment application (drive baselines, CAPS patterns), CAPS weight seeding, personality profile storage. All 163 memory-seeding tests pass.

### Key Finding

The converter is now a normalisation boundary between LLM output and Java import. The pattern: don't trust LLM output to match a schema exactly. Accept structural variants, flatten nested maps, strip non-numeric values from numeric fields, normalise list-vs-dict formats, and reject genuinely invalid data (blank names). Every enrichment field gets this treatment.

Unmapped subgraph types remain for Marcus Aurelius (15 warnings: `practice`, `condition`) and Atticus Finch (3 warnings: `activity/event`, `coping_mechanism`, `developmental_process`). These are LLM-invented types for domain-specific concepts. Worth a type normalisation table as the corpus grows.

## Current State

**Branch:** `issue-578-reimport-frida-corpus` (all work for both #578 and #577 is on this branch)
**Active queue item:** #543 — Affinity profile YAML for synthetic cognitive agents (M/Med) — not started
**Queue position:** 26/28

## Next Steps

1. **#543 — Affinity profile YAML** — synthetic cognitive agent personality configuration
2. **#490 — Belief-entrenchment** (M/Med) — last item in queue
3. **Pipeline observability** (#1314) — structured progress events and fault recovery (spec written, implementation not started)
4. **New subject authoring** (#1321-#1326) — Confucius, Wu Zetian, Ban Zhao, Genghis Khan, Marie Curie, Margaret Thatcher
5. **Integration gaps** (#1317-#1320) — biographical drives, trust defaults, conversation-as-observation, contradiction pairs
