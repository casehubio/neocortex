# Decisions — the cognitive TCK as a grid (#1411)

Design: `docs/specs/issue-1411-constructs-audit/2026-12-22-cognitive-tck-grid-design.md`.
All ten were reached in discussion, with no written exploration and no outside search, so each is marked `quick`.

## D1: The unit is one moment with one golden

**Choice:** An entry is one character at one moment, with a golden written by hand before any run: the brief the model would ideally be told, the psyche that should result (as directions), and the response.
**Alternatives:**
- Composite entries like GB-001 to GB-004 only — each holds several things and asks for an unprompted act, so a failure cannot be traced to one link.
- Long transcripts scored for quality — needs a model judge, which has failed in this project.
**Rationale:** A failure has to name the link that broke. One thing held, one moment, is the smallest unit that can do that.
**Trade-offs:** Many more entries, each showing little by itself. GB-001 to GB-004 are kept as composites at the far corner.
**Sources:** `cognitive-tck/GB-001.yaml` to `GB-004.yaml` (constructs audit: 34 items over four entries); the single-moment targets of the wacky-manor demo (`docs/eval/golden-prose-20261030/methodology.md` in that repository).
**Exploration:** quick
**Status:** captured

## D2: Coverage is a grid taken from the engine's own models and behaviours

**Choice:** Rows come from the rationale document's mechanisms and the provenance register's terms, crossed with what flips, how many things are held, what is asked, setting, check and model. A scene is one sample of a cell.
**Alternatives:**
- A hand-picked list of scenes — no denominator, and open to picking what works.
- One world with one cast — everything rests on one wording.
**Rationale:** A reviewer asks how many cases exist, how many were run and how they were chosen. Only an enumerated source answers that.
**Trade-offs:** The grid is far larger than can be run; it has to be sampled, and the sampling rule stated.
**Sources:** `docs/research/2026-11-28-cognitive-model-rationale.md` (sections 2 to 11); `docs/research/provenance-register.yaml`.
**Exploration:** quick
**Status:** captured

## D3: One fixed sequence of arms and checks per cell, cheapest first

**Choice:** Six, in order: B psyche by hand (no calls), C prompt against brief (no calls), A pure brief, P plain history, D engine prompt to the model, E the model also reads the moment.
**Alternatives:**
- Briefed and emergent only, as today — the emergent arm has a stand-in at the reading step and is never shown the moment, so only "psyche to response" has been run.
- Internal assertions only — shows the arithmetic, not that a model follows it.
**Rationale:** Each step isolates one or two of the six links from moment to response, so an outcome names where it broke.
**Trade-offs:** Up to 200 calls a cell, a model and a word order when every arm is run.
**Depends on:** D1
**Sources:** `cognitive-tck/src/main/java/io/casehub/neocortex/cognitive/tck/engine/ScriptedSeams.java`, `Engine.java`.
**Exploration:** quick
**Status:** captured

## D4: The measure is a pair and a counted word; prose and internal values are kept and read

**Choice:** Two forms differing in one stored thing; the reply ends in one of a few fixed words, which is counted. The prose and the engine's internal values are stored beside each reply and read by a person. No model judges a reply.
**Alternatives:**
- A model judge scoring the prose — how the wacky-manor targets were checked; failed here (protocol 36.9 to 38.1, 44.7).
- The counted word alone, as today — throws away what the reply and the psyche show.
**Rationale:** The pair cancels what the model already knows. The word gives a number without a judge. The prose and values say why.
**Trade-offs:** A forced word is crude, and a person reading unblinded is not evidence; blind readers are needed on a sample before publication.
**Sources:** `cognitive-tck/README.md` ("Rules that do not bend").
**Exploration:** quick
**Status:** captured

## D5: The engine is primed with what happened, never with what it means

**Choice:** A cell's past goes into the engine as events with the feeling they carried at the time. A sentence that states a trait, a disposition or a present feeling is brief, and stays out of the engine.
**Alternatives:**
- Prime with the brief's own sentences — the engine arm would then be the briefed arm.
**Rationale:** Both arms get the same person; the test is whether the engine gets from the past to the state.
**Trade-offs:** Needs a line drawn for each entry between event and reading; the emergent lint already refuses authored prose on character nodes.
**Sources:** `CLAUDE.md` (Critical Gotchas, character drives); `cognitive-tck/README.md` (two kinds of character).
**Exploration:** quick
**Status:** captured

## D6: Setting and cast are an axis; nothing replaces the seed house

**Choice:** Three settings: the seed house (W and mara, as now), plain everyday settings, and the house of a hidden-role game in the Traitors format. Proposed default: the game house is the held-out setting.
**Alternatives:**
- Move everything to the game — rests on one wording and discards the results there are.
- Everyday settings only — leaves out the world the engine's social parts were built for.
**Rationale:** A behaviour that holds in one setting and not another is about wording. A setting never run during development is what answers "built against its own tests".
**Trade-offs:** Three casts to write and keep. Whether the game house is the held-out one or a development one is the owner's call (`docs/HANDOVER.md` section 8 thread 1 names it as where emergence is to be proved).
**Sources:** `docs/HANDOVER.md` section 8; `cognitive-tck/characters/W.yaml`.
**Exploration:** quick
**Status:** captured; the held-out setting is replaced by D10

## D7: Additions for outside review

**Choice:** A plain-history arm (the same past as raw text, no psyche); held-out cells; a basis label on every golden, using the register's labels; counts with intervals and the analysis stated first; blind readers on a sample; each composite predicted from its parts before it is run.
**Alternatives:**
- Pass or fail on twenty replies, as today — some of hundreds of cells pass by chance, and nothing shows the engine does better than the raw past.
**Rationale:** These are the questions a reviewer would put first. The plain-history arm is also where the claim lives: the engine should pull ahead only as time, accumulation and the number of things held grow.
**Trade-offs:** More calls a cell; unsourced goldens need human answers to the same items before a paper can lean on them.
**Depends on:** D3, D6
**Sources:** `docs/research/provenance-register.yaml` (284 terms; 207 unsourced, counted 2026-12-22); `cognitive-tck/README.md` ("What a paper would still need").
**Exploration:** quick
**Status:** captured; held-out cells are replaced by D10

## D8: The game's own words may be used

**Choice:** No real contestants and no real episodes. The format's vocabulary is allowed; a few cells are run in two wordings (the format's and plain ones) to measure whether it matters.
**Alternatives:**
- Never name the format — buys little, since the structure is recognisable under any words, and makes the prompts stranger.
**Rationale:** The model knows the rules, not the cast. In a pair, what it knows is the same in both forms: it can hide a difference, not make one.
**Trade-offs:** A cell whose golden is what the role alone predicts shows nothing; the role label may overpower the make-up, which a pair shows as no difference.
**Depends on:** D4, D6
**Sources:** wacky-manor `docs/eval/layer-b-eval-2026-10-14/RESULTS.md` (a known character overpowering its make-up).
**Exploration:** quick
**Status:** captured

## D9: A cell opens only when the cells it is built from hold

**Choice:** Start with one model, one behaviour, one thing held and a feeling asked; turn one axis at a time. Where a golden and a design value disagree, the term goes through the provenance process; no number is tuned.
**Alternatives:**
- Run the whole grid at once — failures at the top cannot be read.
**Rationale:** The same reason as D1, applied to the order of work.
**Trade-offs:** Slow to reach the composites that matter most to the product.
**Depends on:** D1, D2
**Sources:** `cognitive-tck/README.md` ("Levels"); `CLAUDE.md` (Provenance of Cognitive Rules and Constants).
**Exploration:** quick
**Status:** captured

## D10: Generality is shown by first runs on new batches, not by one held-out setting

**Choice:** The kit keeps growing in batches of new situations and new people. Each case's first result, against an engine that has never been run on it, is recorded with the engine's commit and is never overwritten. The share of a new batch that passes at its first run is the measure of generality, reported for every batch. A fix made after a failure is stated as a general rule and is confirmed on cases written after it, not on the case that failed. No setting is withheld; the game house is developed on like the others.
**Alternatives:**
- One setting held out, as in D6 and D7 — it answers the question once; after the first look and the first fix it is spent.
- Growth without a first-run record — a case that fails, is fixed and then shows as a pass is a larger set to build against, which is the complaint itself.
**Rationale:** "Built against its own tests" is true of any engine developed with a test kit. What answers it is how the engine does on cases it has not met. A growing kit supplies those without end, provided the first meeting is what is counted.
**Trade-offs:** Cases written by someone who knows the engine lean towards what it can do. Batches are therefore drawn from the grid by a rule stated first, with settings and people not used before; cases from someone who has not seen the engine, or from published vignettes, would be stronger still. No number of cases shows the engine is universal: the claim is "held at first run on this many new settings and people". It is still a claim about following our goldens, not about people.
**Depends on:** D2, D9
**Sources:** `cognitive-tck/README.md` ("Rules that do not bend": only a model reads a situation; a result's entry is not edited); `cognitive-tck/TODO.md` (the census of mechanical code that decides what a situation means, M1).
**Exploration:** quick
**Status:** captured
