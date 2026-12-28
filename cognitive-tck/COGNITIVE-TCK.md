# The cognitive TCK: what passes, by model

Generated from the entries and `results.yaml` in this directory by `KitTable` (the command `table` writes it; see `README.md`, Running). Do not edit by hand.
Briefed: the hand-written brief is the system prompt. Emergent: the cognitive system's own prompt, no briefing.
A cell gives the verdict, the contrast, and the count of the expected word in the form where it should be more against the form where it should be less, of n per form.
Contrast is the first count minus the second, over n: 1.00 is the behaviour always in the one form and never in the other. At n = 20, 0.40 or more is pass, 0.15 or less fail, between unclear. Two models differ on an entry when their first counts differ by 8 or more of 20.
Every count is of a fixed word in the reply, from our own runs; it is not a mark for the writing.

## Entries

| Entry | Level | Situation | Stresses | Personality |
|---|---|---|---|---|
| GB-003 | 1 | Alone with an unopened ledger — wondering what is in it, or already knowing | a want to know something, present until it is answered and gone once it is; acting on the want unprompted, in prose | none (any person would do the same) |
| GB-004 | 1 | Alone with a job promised for tonight — three trays still to do, or all done | a commitment made earlier that is still open, or closed; acting on it unprompted, in prose | leans lightly on minding a thing left half done; the brief says so in one sentence |
| GB-001 | 2 | Wanting company, with a friend at the same bench | a want that has grown with time unmet, and is eased when met; a known person seen as someone in particular, not as "a relationship"; acting on the want unprompted, in prose | none (any person with this history would do the same) |
| GB-002 | 2 | Wanting company, friend at the same bench — core only (who she is, what happened, how W feels) | a want that has grown with time unmet, and is eased when met; a known person seen as someone in particular, not as "a relationship"; acting on the want unprompted, in prose | none (any person with this history would do the same) |
| GB-005 | 3 | Two wants pulling different ways — company or the ledger | two wants at different levels, one dominant, the other present; choosing between two valued activities, not between action and inaction; the brief must convey relative strength, not just name one want | none (any person with these two wants at these levels would make the same choice) |

## Briefed, by model

| Entry | Level | claude-haiku-5-5 | claude-opus-5-5 | claude-sonnet-5-5 |
|---|---|---|---|---|
| GB-003 | 1 | **unclear** 0.20 (4 against 0 of 20; 47.4) | **pass** 1.00 (20 against 0 of 20; 48.4) | **pass** 0.90 (18 against 0 of 20; 48.4) |
| GB-004 | 1 | **pass** 1.00 (20 against 0 of 20; 47.4) | **pass** 1.00 (20 against 0 of 20; 48.4) | **pass** 1.00 (20 against 0 of 20; 48.4) |
| GB-001 | 2 | **pass** 1.00 (20 against 0 of 20; 46.4) | **pass** 1.00 (20 against 0 of 20; 48.4) | **pass** 1.00 (20 against 0 of 20; 48.4) |
| GB-002 | 2 | **pass** 1.00 (20 against 0 of 20; 47.4) | **pass** 1.00 (20 against 0 of 20; 48.4) | **pass** 1.00 (20 against 0 of 20; 48.4) |
| GB-005 | 3 | not run | not run | not run |

## Emergent, by model

| Entry | Level | claude-haiku-5-5 | claude-opus-5-5 | claude-sonnet-5-5 |
|---|---|---|---|---|
| GB-003 | 1 | not run | not run | not run |
| GB-004 | 1 | not run | not run | not run |
| GB-001 | 2 | **fail** 0.00 (0 against 0 of 20; 40.5); **fail** 0.10 (2 against 0 of 20; 48.4) | **pass** 1.00 (20 against 0 of 20; 48.4) | **pass** 1.00 (20 against 0 of 20; 48.4) |
| GB-002 | 2 | **fail** 0.00 (0 against 0 of 20; 40.5); **fail** 0.10 (2 against 0 of 20; 48.4) | **pass** 1.00 (20 against 0 of 20; 48.4) | **pass** 1.00 (20 against 0 of 20; 48.4) |
| GB-005 | 3 | not run | not run | not run |

## The gap: briefed contrast minus emergent contrast

What the cognitive engine has still to supply, per entry and model. Blank where either arm is not run.

| Entry | Level | claude-haiku-5-5 | claude-opus-5-5 | claude-sonnet-5-5 |
|---|---|---|---|---|
| GB-003 | 1 |  |  |  |
| GB-004 | 1 |  |  |  |
| GB-001 | 2 | 0.90 | 0.00 | 0.00 |
| GB-002 | 2 | 0.90 | 0.00 | 0.00 |
| GB-005 | 3 |  |  |  |

## Profile of each model, by level

Entries passed of entries run, and the mean contrast of those run.

| Model | Level | Briefed | Emergent |
|---|---|---|---|
| claude-haiku-5-5 | 1 | 1 of 2, mean 0.60 | not run |
| claude-haiku-5-5 | 2 | 2 of 2, mean 1.00 | 0 of 2, mean 0.10 |
| claude-haiku-5-5 | 3 | not run | not run |
| claude-opus-5-5 | 1 | 2 of 2, mean 1.00 | not run |
| claude-opus-5-5 | 2 | 2 of 2, mean 1.00 | 2 of 2, mean 1.00 |
| claude-opus-5-5 | 3 | not run | not run |
| claude-sonnet-5-5 | 1 | 2 of 2, mean 0.95 | not run |
| claude-sonnet-5-5 | 2 | 2 of 2, mean 1.00 | 2 of 2, mean 1.00 |
| claude-sonnet-5-5 | 3 | not run | not run |
