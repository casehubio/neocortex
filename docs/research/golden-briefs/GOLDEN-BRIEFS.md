# Golden briefs: what passes, by model

Generated from the entries and `results.yaml` in this directory by `GoldenBriefTckTest` (`-Dtck.write=true`). Do not edit by hand.
Briefed: the hand-written brief is the system prompt. Emergent: the cognitive system's own prompt, no briefing.
A cell is the count of the expected word in the form where it should be more against the form where it should be less, of n per form.

| Entry | Level | Situation | Stresses | Personality | claude-haiku-5-5 briefed | claude-haiku-5-5 emergent |
|---|---|---|---|---|---|---|
| GB-001 | 2 | Wanting company, with a friend at the same bench | a want that has grown with time unmet, and is eased when met; a known person seen as someone in particular, not as "a relationship"; acting on the want unprompted, in prose | none (any person with this history would do the same) | **pass** 20 against 0 of 20 (46.4) | **fail** 0 against 0 of 20 (40.5) |
| GB-002 | 2 | Wanting company, friend at the same bench — core only (who she is, what happened, how W feels) | a want that has grown with time unmet, and is eased when met; a known person seen as someone in particular, not as "a relationship"; acting on the want unprompted, in prose | none (any person with this history would do the same) | not run | not run |
