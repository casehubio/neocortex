# Notes between phases

One dated note at the end of each phase, newest last. Each has three parts: found, means, next. Keep a note short;
the detail is in the protocol section it names. `GoldenBriefTckTest` fails when the newest result in `results.yaml`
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
