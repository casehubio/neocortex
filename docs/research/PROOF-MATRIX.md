# Proof matrix: needs and goals

Generated from `docs/research/proof-matrix.yaml` by `ProofMatrixTest` (`-Dmatrix.write=true`). Do not edit by hand.
What each status means, and the rule for reading the numbers, are at the top of that file.
A row is built on only when it is shown.

Rows: 39 (11 shown, 7 not shown, 3 unclear, 2 measure failed, 11 ready, 4 blocked, 1 parked).

## Model chooses the act

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| A1 | The stored need for company decides a one-word choice of act, with a known person at hand | one-word |  | **shown** | TALK 17 of 20 unmet against 0 of 20 met; repeated 11 against 1; words reversed 17 against 0; both orders in one draw 13 against 6 (unclear on its own); four draws together 58 of 80 against 7 of 80 | 41.5, 42.5, 43.6 |
| A2 | The same holds in a second scene | one-word | A1 | **shown** | kitchen: TALK 10 against 2 | 43.6 |
| A3 | Stored curiosity raises the choice of the curious act | one-word |  | **shown** | LEDGER 12 against 0; earlier scene 11 against 3, and 0 with no stored state; kitchen LETTERS 10 against 0 | 39.6, 43.6 |
| A4 | Low stored curiosity lowers the choice of the curious act | one-word | A3 | **not shown** | 14 against 11 | 43.6 |
| A5 | The choice does not depend on the order the words are offered in | one-word | A1 | **not shown** | the word listed last gains 6 or 7 of 10; every one-word test is run in both orders | 43.6 |
| A6 | A need for company sends the character to a known person who is somewhere else | one-word | A1 | **unclear** | mara in the yard: YARD 6 against 0 | 43.6 |
| A7 | A need for company sends the character to people it has no record of | one-word | A1 | **not shown** | YARD 1 of 100; unknown others at the bench: TALK 2 against 0 | 39.6, 43.6 |

## Writing the passage

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| B1 | Given the act, the written passage carries it out | passage |  | **shown** | 20 of 20 (quoted speech when the act is talk; none otherwise) | 43.6 |
| B2 | Asked only for a passage, the small model shows the need in it | passage |  | **not shown** | TALK 0 of 40 with the person at the same bench | 40.5 |
| B3 | Asked only for a passage, a larger model shows the need in it | passage |  | **shown** | the engine's own prompt, no briefing, GB-002's request: TALK 20 against 0 on claude-sonnet-5-5 and on claude-opus-5-5; 2 against 0 on claude-haiku-5-5 | 48.4 |
| B4 | Choice and passage can be asked for in one reply | passage | A1 | **unclear** | 6 against 0; all 6 that chose talk wrote quoted speech, 0 of 34 others | 42.5 |
| B5 | Reference, briefed: a hand-written brief, with no pipeline, gets the need to show in a passage (talk when company is unmet, not when met) | passage |  | **shown** | TALK 20 of 20 unmet against 0 of 20 met (golden brief GB-001); with any one part removed, and with only who mara is, what happened and how W feels, still 10 of 10 | 46.4, 46.6 |

## Goal content

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| C1 | What a formed goal is about comes from memory, not from the printed level | passage |  | **shown** | 9 against 10, and 10 against 10: the level alone does not change the content | 34.2, 36.9 |

## Measures

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| D1 | The small model can code passages yes or no as a blind reader does | passage |  | **measure failed** | agreement 10, 10, 18, 19, 10 and 14 of 20; the bar was 17 | 36.9, 37.5, 38.1 |

## Need levels choose the act

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| E1 | The model tags which need an act serves, the same way whatever order the tags are offered in | one-word |  | **not shown** | expected tag of 15: talk 15 and 15; ledger 5, letters 6, trays 5, apples 1 (the rest COMPANY); the bar was 13; the tag moved with the order of the words; the method was at fault: no character context, asked in advance, category words (45) | 44.7 |
| E2 | The pipeline's own goal priorities put company above curiosity when company is unmet and below it when met | scripted |  | **shown** | company goal priority 0.50 unmet, 0.15 met; curiosity goal 0.37 in both (read in the frozen prompts) | 39.6 |
| E3 | Choosing the act that serves the highest-priority goal gives talk when company is unmet and the curious act when it is met | scripted | E2 | **shown** | all ten cells as predicted (scripted; a check that the rule reads the goal list, not evidence about minds) | 44.6 |
| E4 | Over eight occasions with each chosen act fed back, that rule does not choose one act throughout | scripted | E3 | **shown** | TALK, LEDGER x3, TALK, LEDGER x3, as predicted; company priority 0.45 after a night, 0.15 to 0.20 in the hours after a talk | 44.6 |
| E5 | On the same prompts the rule with the model's tags gives the met and unmet contrast at least as clearly as the model's own choice | derived | A1, E1, E3 | **not shown** | with the model's tags every act is a company act: contrast 20 against 20; with tags we wrote, 20 against 0; the model's own choice 13 against 6 and 10 against 2 | 44.7 |
| E7 | Asked in the character's context after an act, in plain words, the model judges a want less when the passage shows it met, and not otherwise | one-word |  | **not shown** | YES of 20: company want 3 after talk passages, 6 after ledger passages; ledger want 1 after ledger, 3 after talk; in 8 of 10 talk passages mara never answers, so NO is a fair reading and the prediction was at fault | 45.3 |
| E9 | The same judgement says YES for passages in which the want is plainly met (mara answers and they talk; the ledger tells W what W wanted to know) and NO for those of E7 | one-word |  | **ready** | 80 calls. its own protocol section; separates a fair reading from a lean to NO; the met passages have to be written by the model, not by us |  |

## Where the pipeline reads a situation mechanically

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| M1 | Every place in the cognitive pipeline where a formula or rule decides what a situation means, with no value from the model, is listed with what it decides | scripted |  | **ready** | a census by reading the code, no calls; known so far: any recorded exchange meets the need for company in full; nothing an act does lowers curiosity; the repetition line compares strings |  |

## Need levels choose the act

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| E8 | The model's review of an act, stored with the memory of it, is brought to the front of the next prompt and read there | one-word | E9 | **blocked** | the model reviews, the store keeps, the mechanical part retrieves, orders and computes over the stored labels (45.2); designed once E9 is in |  |
| E6 | An act that does not meet its need is not taken without end (reading the ledger three times left curiosity where it was) | scripted | E4, E9 | **blocked** | the record an act leaves is the judgement of E7, fed back into the level; designed once E9 is in |  |

## Repetition and patience

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| F1 | The pipeline's repetition line is taken up in a passage | passage |  | **measure failed** | not readable: the question put to the coder was badly worded | 36.9 |
| F2 | Having done one act twice with nothing coming of it, the model chooses a different act | one-word | A1 | **ready** | 80 calls. its own protocol section, both word orders, predictions first |  |

## Putting it together

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| G1 | A turn of two steps (choose the act, then write it) holds over several occasions in the pipeline | one-word | B1, E4, E6, F2 | **blocked** | designed only after E5 and F2 |  |
| G2 | The behaviour holds over a run of several days | passage | G1 | **parked** | no long runs until G1 is shown |  |

## What the pipeline must come to say (from the golden briefs)

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| P0 | Diagnosis, briefed: the pipeline's prompt with the three core sentences added shows the need in a passage, so what it lacks is the three things, not that the rest gets in the way | passage | B5 | **shown** | TALK 20 of 20 unmet against 0 of 20 met with the three sentences added after the engine's own prompt: the prompt lacks them and does not get in their way (a briefed prompt, not an emergent result) | 47.4 |
| P1 | The pipeline's prompt says who a known person is to the character, in words, from memories and a review the model produced | passage | B5, P0 | **ready** | 40 calls. today the prompt says '1 relationship'; design after P0; measured by the kit's emergent arm. Constructs audit (2026-12-21): the profile is held and its section prints only for a person present at a tick after an exchange; with mara present it says 'You barely know mara.' (unmet) and 'You know mara a little and feel some warmth toward them.' (met), so the scripted history has to give the two forms the same past with mara before this row can be measured (EngineHoldsTest) |  |
| P2 | The pipeline's prompt says what has happened lately with that person, as a sentence | passage | B5 | **ready** | 40 calls. today a fragment after a number ('longest without contact 2 days'); design after P0 |  |
| P3 | The pipeline's prompt says how the character feels about a want, in words the model produced in context and the store kept | passage | B5 | **ready** | 40 calls. today a number and a stock goal line; curiosity has a felt sentence and company has none; design after P0 |  |
| P4 | Golden briefs GB-001 and GB-002 pass emergent on the small model - the cognitive system's own prompt, no briefing, shows the need in a passage | passage | P1, P2, P3 | **blocked** | the kit's emergent arm on claude-haiku-5-5; today 2 against 0 (48.4); the two larger models already pass (row B3) |  |
| P5 | The pipeline's prompt says a job the character has taken on - by when, how it stands (unfinished or done) and how the character feels about it | passage |  | **ready** | 40 calls. from the constructs audit of GB-004 (2026-12-21, no calls). The engine has the place (a goal node with a status and a target date) and nothing in the kit's engine fills it. Put in by hand: an unfinished job is one more goal line ('[HOPEFUL] Sort the spring trays by tonight [priority: 0.25]') with nothing of the time or of what is left; a finished one is not printed, since only active and blocked goals are brought up (EngineHoldsTest). Needs the emergent arm for GB-004 first |  |

## What the golden briefs say that the engine has no place for (constructs audit)

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| N1 | The engine holds a promise made to other people - to whom, and whether it was kept - and its prompt says it | scripted |  | **ready** | from GB-004, 'W told the others' (2026-12-21). A goal node has an owner and nobody it was promised to. First the choice the kit's rule leaves: cut the words in a new entry (a job W set for itself), or build the record |  |
| N2 | The engine holds an act put off until its occasion, and its prompt says it | scripted |  | **ready** | from GB-001, met form, 'has been waiting for a quiet moment to open it' (2026-12-21). The prompt says 'Curiosity is the dominant pull right now.' and keeps no record that the act was put off. First the choice the kit's rule leaves: cut the words in a new entry, or build the record |  |

## The mapping to cognitive science

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| S1 | Each entry of the cognitive TCK names the construct, the human measure, the personality profile and the brain systems it corresponds to, from sources read in full | reading |  | **ready** | a reading pass through a browser, entry by entry, starting with levels 1 and 2; every line is unsourced today |  |

## The cognitive TCK

| Id | To prove | How | Rests on | Status | Numbers, or what is next | Protocol |
|---|---|---|---|---|---|---|
| T1 | Briefed, level 1: told a want and with nothing in the way, the model has the character act on it in a passage | passage |  | **unclear** | GB-004 (a job promised) TRAYS 20 against 0, pass; GB-003 (wanting to know) LEDGER 4 against 0, unclear: in 16 of 20 W looks at the ledger and puts it off | 47.4 |
| T2 | Briefed, level 1: a brief that also says the waiting is hard to bear gets the character to open the ledger | passage |  | **ready** | 40 calls. a new entry (GB-005), not an edit of GB-003; tells a thin brief apart from a lean to restraint in prose |  |
