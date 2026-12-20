# TODO

The work list of this project, across sessions. Take the first open item under **Next**. Keep it in order; when an
item is done move it to **Done** with the date and where the result is. Ids in brackets are rows of
`../docs/research/proof-matrix.yaml`; "calls" are real-model calls and need the owner's go-ahead, asked once per run.
`CognitiveTckTest` fails the build when a matrix row that is ready or in progress is not listed here.

## Next, in order

- [ ] **The TCK as its own Maven module, `cognitive-tck`** (owner, 2026-12-20), no calls. So that the kit, its
      code and its documents are one self-contained thing and no session rebuilds the runner. Design:
      - *Contents of this folder move into the module*: entries, `characters/`, `results.yaml`, `data/`, and all the
        documents (`ORIENTATION.md` at the module root). The proof matrix and protocol sections from 34 on follow.
      - *Main code, not tests*: a loader for entries, characters and results; the table generator; the model client
        (today `RealModel`, in the tests of `cognition-longitudinal`); the runner for a (entry, arm, model) cell;
        the roles file (role to model). One command runs a cell and writes its data file and result row.
      - *Briefed arm* needs nothing of the engine. *Emergent arm* goes through one interface, "build the engine's
        prompt for this entry and form", whose implementation seeds the engine from `characters/` and the entry's
        state. Today that is `NeedsProbeF.entry` for the company entries only, written against the longitudinal
        harness; it has to be rewritten against the engine's public builder so the module depends on `cognition`
        and not on another module's tests.
      - *Checks* (`CognitiveTckTest`, the TCK half of `ProofMatrixTest`) move with it; `ResearchStatusTest`,
        `CLAUDE.md` and `claude-md.yaml` point to the new paths.
      - Do it in steps that each leave the build green: module and documents first, then loader and table, then
        runner and model client, then the emergent interface.
- [ ] **Emergent arm for GB-003 and GB-004**: seed the engine from `characters/` so briefed and emergent start
      from the same person, add both entries to the runner's `EMERGENT` map, then run emergent on three models,
      240 calls.
- [ ] **Level 3 entries, briefed first on three models.** Two wants in conflict; a want just met by the last act
      (does the character stop?); an act done twice with nothing coming of it [F2]. The four entries so far are at
      the ceiling for sonnet and opus; these are where they may first fail. About 120 calls an entry.
- [ ] **Audit the four briefs against the engine's constructs**, no calls (owner's rule, 2026-12-20; `README.md`,
      How to add an entry, step 4). For each sentence of GB-001 to GB-004: which construct of the engine it stands
      for, read from the code and not from memory, in what terms the engine and its sources describe it, and
      whether the engine holds it today. Add `constructs:` to each entry and make `CognitiveTckTest` require it.
      A sentence with no construct becomes a matrix row. Entries with results are not reworded: a brief brought
      into line is a new entry, run again.
- [ ] **Seed the engine from `characters/`**, no calls. Briefed and emergent runs must start from the same person.
      Until then the emergent arm runs only for GB-001 and GB-002.
- [ ] **A roles file for the runner** (part of the module above), no calls. The cognitive modules have no one place that says which model
      runs which operation: each is a seam the host fills (`SituationClassifier`, `AppraisalStrategy`,
      `SalienceStrategy`, `ConsolidationSummariser`, `SignificanceExtractor`, `MindMapExtractor`,
      `GraduationClassifier`, reflection, inception review; found by search 2026-12-20, not a full census). Test
      scope: a small file per run, role to model, default one model for all; the runner hands each seam a client
      for its role; every result row records the model per role. Needed before P1, when a second role first exists.
- [ ] **The engine says who a known person is to the character** [P1], 40 calls. In words, from memories and a
      review a model wrote in context and the store kept. Measured by GB-002's emergent arm (today 0 against 0).
- [ ] **The engine says what has happened lately with that person** [P2], 40 calls.
- [ ] **The engine says how the character feels about a want** [P3], 40 calls.
- [ ] **GB-001 and GB-002 pass emergent on the small model** [P4]. Waits on P1 to P3. Sonnet and opus pass already.

## Open, not yet ordered

- [ ] GB-005 [T2], 40 calls: GB-003 with a brief that says the not-knowing nags. Only of interest for the small
      model now: sonnet and opus pass GB-003 as it is.
- [ ] Mapping to cognitive science for levels 1 and 2 [S1]: a reading pass through a browser, no calls. Every
      `science:` field is `unsourced` today. A paper needs this.
- [ ] Which model each role needs: hold the reader fixed and vary the writer of reviews, then the reverse; later
      the same for consolidation. Only after the one-model column exists for each model. A briefed pass says
      nothing about this.
- [ ] Control for the in-context judgement [E9], 80 calls: passages where the want is plainly met.
- [ ] Census of every place mechanical code decides what a situation means [M1], no calls.
- [ ] Repetition as a decision [F2], 80 calls: an act done twice with nothing coming of it.
- [ ] Summarise the dead ends of protocol sections 1 to 33 in `DEAD-ENDS.md`.
- [ ] New entries: level 1 with a second character; level 3 (two wants in conflict). Add by the steps in `README.md`.
- [ ] Draw the rest of the project into this folder (see `ORIENTATION.md`, Still outside this folder): the matrix
      first, then the protocol sections from 34 on.

## Waiting on something else

- [ ] A stored review of an act is brought to the front of the next prompt [E8]. Waits on E9.
- [ ] An act that does not meet its need is not taken without end [E6]. Waits on E8.
- [ ] A turn of two steps holds over several occasions in the engine [G1].
- [ ] Runs of several days [G2]. Parked until the single entries hold.

## Faults known in the engine, not fixed

Listed in `../docs/research/STATUS.md` (known and not fixed). The two that bear on this list: any recorded exchange counts as
company had in full; nothing an act does lowers curiosity.

## Done

- [x] 2026-12-20. Golden brief v1, GB-001: briefed pass, 20 against 0 (protocol 46.4). Ablations (46.6).
- [x] 2026-12-20. GB-002 core, GB-003, GB-004 briefed; diagnosis P0 (protocol 47.4, `NOTES.md` phase 2).
- [x] 2026-12-20. `DEAD-ENDS.md`, `FINDINGS.md`, `ORIENTATION.md`, this file.
- [x] 2026-12-20. Three models and a degree [B3], 440 calls (protocol 48.4, `NOTES.md` phase 3): emergent passes on
      sonnet and opus, 20 against 0; GB-003 briefed passes on both.
