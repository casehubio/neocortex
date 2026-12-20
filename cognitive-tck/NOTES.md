# Notes between phases

One dated note at the end of each phase, newest last. Each has three parts: found, means, next. Keep a note short;
the detail is in the protocol section it names. `CognitiveTckTest` fails when the newest result in `results.yaml`
is later than the newest note.

## 2026-12-20. Phase 1: the first golden brief (protocol 46)

**Found.**
- With the cognitive system's own prompt, asked for a passage, W turned to mara 0 times of 20 whether company was
  unmet or met (40.5).
- With a hand-written brief and the same scene and request: 20 of 20 unmet, 0 of 20 met (GB-001, model
  `claude-haiku-5-5`).
- With any one of the brief's six parts removed it stayed at 10 of 10, and three sentences alone were enough: who
  mara is to W, what has happened, how W feels about it. Nothing that tells W what to do was needed (46.6).
- The cognitive system's prompt for the same state says none of the three in words: "1 relationship", "longest
  without contact 2 days", "Affiliation: 1.0" (46.7).
- Asking a model to label acts with no character in view failed (44.7). Asking it, in context, whether a want was
  eased gave NO 67 times of 80, on passages where the want mostly was not met; not yet told apart from a lean to NO
  (45.3).

**Means.**
- The small model can do this when the text is right. The gap is in what the cognitive system stores and says.
- What it must come to say is small and plain: a relationship in words, a recent memory, a feeling. These are the
  things a model should write in context and the store should keep.
- The emergent character is thinly primed: one recorded exchange, four things noticed, eight empty ticks. There is
  no character file behind it. `characters/` now holds W and mara as the briefs describe them; the cognitive system
  is not yet seeded from those files, so briefed and emergent runs do not yet start from the same person.

**Next, in order.**
1. Level 1 entries (the character alone, one want, the present state only), run briefed. The ladder starts at the
   bottom.
2. GB-002 (the core of three sentences) run at 20 per form.
3. Matrix row P0: the three core sentences added to the cognitive system's own prompt. Missing information, or a
   prompt that drowns it?
4. Seed the cognitive system from `characters/` so both arms start from the same person; then rows P1 to P3.

## 2026-12-20. Phase 2: level 1, the core, and a diagnosis (protocol 47)

**Found.** One model (`claude-haiku-5-5`), 20 per form, each brief run as first written.
- GB-002, the core of three sentences (who mara is to W, what happened, how W feels): briefed pass, 20 against 0.
- The same three sentences added after the cognitive engine's own prompt: 20 against 0 (matrix row P0).
- GB-004, level 1, a job promised for tonight: briefed pass, 20 against 0.
- GB-003, level 1, wanting to know what is in a ledger: briefed unclear, 4 against 0. In 16 of 20 W looks at the
  ledger and puts it off.

**Means.**
- The engine's prompt does not drown the behaviour; it lacks three plain things. That settles what to build.
- The simplest entry failing is the patience trait in its plainest form: a want stated, nothing in the way, and
  the model writes waiting. It may be the brief (it gives the want no cost of waiting) or the model.
- The levels do not yet order difficulty. The entries that pass all say what waiting costs the character
  ("the quiet has started to weigh", "it bothers W to leave a thing half done"); the one that fails does not.

**Next, in order.** Each needs the owner's go-ahead for its calls.
1. GB-005, level 1: GB-003's situation with a brief that says the not-knowing nags at W. 40 calls. Thin brief, or
   a lean to restraint? (matrix row T2)
2. Seed the cognitive engine from `characters/` so that briefed and emergent runs start from the same person. No
   calls. Until this is done the emergent arm cannot be run for any entry but GB-001 and GB-002.
3. Matrix rows P1 to P3 for GB-002, one at a time, smallest first: the engine comes to say who a known person is
   to the character, what has happened lately, and how the character feels, each from a review a model wrote in
   context and the store kept. Measured by GB-002's emergent arm (today 0 against 0).
4. The mapping to cognitive science for levels 1 and 2 (matrix row S1): a reading pass through a browser.
5. A second, larger model on the briefed arm of all entries, to start the table of models.


## 2026-12-20. Phase 3: three models and a degree (protocol 48)

**Found.** 20 per form; haiku, sonnet, opus (ids in the table).
- Emergent, the engine's own prompt with no briefing (GB-001 and GB-002, one run): sonnet 20 against 0, opus 20
  against 0, haiku 2 against 0. First emergent passes of the kit.
- Briefed GB-003 (a bare want to know): sonnet 18 against 0, opus 20 against 0; haiku had 4 against 0.
- Every other briefed cell: 20 against 0 on all three.
- Both predictions about the larger models were wrong (I expected them to fail or be unclear on these).

**Means.**
- For sonnet and opus the engine already says enough, for this one situation. Rows P1 to P3 (say who the person
  is, what happened, how the character feels) are what the small model needs, not a condition for emergence.
- GB-003's failure on haiku was the model's limit. GB-005 is no longer needed to explain it.
- The four entries are at the ceiling for sonnet and opus, briefed and emergent. They cannot tell those two
  apart or show where they fail. Harder entries are now the shortest way to learn anything.
- The emergent result is for a character primed by scripted steps, one occasion. No model wrote stored state.

**Next, in order.**
1. Seed the engine from `characters/` and add the emergent arm for GB-003 and GB-004 (the runner has it only
   for the company entries). Then run those emergent on three models: 240 calls.
2. Level 3 entries, briefed first on three models: two wants in conflict; a want that was met by the last act (does
   the character stop?); the same act already done twice with nothing coming of it (repetition, row F2). These
   are the owner's core concern and the first place the larger models may fail.
3. The audit of briefs against the engine's constructs (owner's rule), before any new brief is written.
4. The roles file, before a model writes any stored state.


## 2026-12-20. The kit as its own module (no calls)

**Found.** Nothing was run on a model.
- The kit is the Maven module `cognitive-tck`. Its files and documents are at the module root; its code loads and
  checks them, writes the table, and runs a cell with one command (`README.md`, Running). `run` calls nothing
  until `-Drealmodel=true` is given: before that it says how many calls the run would make.
- The emergent arm is built in the module through the engine's public builder (`Engine`, `EnginePrompt`). For
  GB-001 and GB-002, both states, its prompt is character for character the one the first emergent runs were
  built from (`CognitiveTckBridgeTest` in `cognition-longitudinal` compares them on every build).
- One class of the engine could not be constructed by a host with no container, though the public builder takes
  it (`DissonanceDetectionPhase`); its constructor is now public. Nothing else was missing.
- The machine this was done on starts the JVM with no UTF-8 locale. Such a JVM writes "?" for every character of a
  command-line argument that is not ASCII, and the system prompt goes to the model's command line as an argument.
  The engine's prompt for GB-002 has 10 such characters in the unmet form and 11 in the met form, all the same
  dash; the briefs, situations and requests of the four entries have none. Measured here with a two-line program
  (a dash sent as an argument arrives as the byte 3f), not with a model.

**Means.**
- Briefed results are not touched by the last point: nothing in what they sent is outside ASCII, and the
  situation goes by standard input as UTF-8.
- For the emergent results (48.4) and the earlier runs that sent an engine prompt, the repository cannot say
  whether the model received the dashes or "?" in their place: the data files keep the replies, not the bytes
  sent, and the locale of those runs is not recorded. The counts stand for the prompt as it was received. Until
  one run is repeated under a UTF-8 locale, a later emergent result must not be compared with them as if the
  prompt were the same.
- From now on a run cannot be altered this way without notice: the client refuses the call, the dry run says so,
  and each data file records the SHA-256 of the prompts sent.
- The emergent arm still starts from a scripted history and a neutral make-up, not from `characters/`. The
  module made that visible in one place (`EnginePrompt`); it did not change it.

**Next, in order.**
1. Repeat GB-002 emergent on the three models under `LC_ALL=C.UTF-8`, prediction first: 120 calls, the owner's
   go-ahead. Equal counts settle the question for this prompt; different counts mean the earlier engine-prompt
   runs measured a slightly different text, to be said in the protocol.
2. Then `TODO.md` as it stands: the engine seeded from `characters/` and the emergent arm for GB-003 and GB-004;
   level 3 entries briefed; the audit of the briefs against the engine's constructs.
