# The cognitive TCK

A compatibility kit for the cognitive engine: a growing set of small situations, by level, that a character should
handle. Every entry carries a **golden brief**, a prompt written by hand with no cognitive engine. The golden brief
does two jobs. It proves a language model is able to handle the situation at all when it is told what it needs to
know; and it sets the mark the cognitive engine has to reach by itself, with no briefing.

**New here? Read `ORIENTATION.md` first, then `TODO.md`.** This directory is a working document that spans sessions. If you are a model or a person picking the work up, read
this file, then `NOTES.md` (the last note says where things stand and what to do next), then `COGNITIVE-TCK.md`
(what passes on which model). Do the next step in the last note. Do not start anything the notes do not lead to
without saying why in a new note.

## Start here: enough to carry on without going in circles

Read in this order; it takes a few minutes.

1. This file.
2. `NOTES.md`, the last note: where things stand and the next step.
3. `COGNITIVE-TCK.md`: which entries pass, briefed and emergent, on which model.
4. `../docs/research/PROOF-MATRIX.md`: every small thing proved or tried, with numbers. **A row marked not shown or measure failed
   is ground already covered. Do not run it again; read its protocol section and build on what it found.**
5. The cognitive system as it is. To see exactly what it says to the model for an entry's state, build the prompt
   and read it (no model calls):

       mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="prompt GB-002 emergent"

   The sections of that prompt come from the cognition module (drives, curiosity, goals, behavioural patterns);
   `../docs/guides/contributor-guide.md` (Cognition Pipeline Internals) says which class writes which section, and
   `../docs/guides/consumer-guide.md` (What a host must call) what a host has to feed it.

Then compare: for the next entry in the notes, what does the brief say that the cognitive system's prompt does not?
That difference is the work. Record it as rows of the matrix before changing any code.

Approaches already tried and found wanting are in `DEAD-ENDS.md`, each with what to do instead. Read it before
proposing a method.

## What an entry is

A golden brief is a prompt written by hand, with no cognitive engine, and revised until a language model gives the
behaviour the situation calls for. Each entry is one situation with one character in it, in two forms that differ
only in the state under test (a want unmet or met, for example), and a fixed way of counting the answer.

The kit answers two questions, entry by entry and model by model:

1. **Briefed: can this model do it at all when it is told?** An entry a model fails when briefed is a limit of that
   model; no cognitive system will get it there. Across models this maps what each level of model supports.
2. **Emergent: does the cognitive system get there by itself?** The same situation and request, with the system
   prompt built by the pipeline from stored state and no briefing. An entry that passes briefed and fails emergent
   is work for the cognitive system: what the brief says that the pipeline's prompt does not.

## Files

| File | What it holds |
|---|---|
| `GB-nnn.yaml` | One entry: level, what it stresses, the character, the situation, the two forms of the brief, the word counted, and the brief set against the engine sentence by sentence (`constructs:`) |
| `characters/*.yaml` | The people: who they are, their make-up, what they remember, whom they know. Entries name their characters, so a run can be reproduced and a character reused in other situations |
| `results.yaml` | One row per entry, arm (briefed or emergent) and model, with counts, date, protocol section and data file |
| `COGNITIVE-TCK.md` | The table, generated from the above. Never edited by hand |
| `ORIENTATION.md` | One page: what the project is, where everything is, how a session goes. Read first |
| `TODO.md` | The work list across sessions, in order |
| `FINDINGS.md` | What has been shown and can be built on |
| `DEAD-ENDS.md` | What was tried and did not work, why, and what to do instead |
| `NOTES.md` | A dated note at the end of each phase: what was found, what it means, what comes next |
| `data/` | Every reply of every run made through the kit's runner |
| `roles.yaml` | Which model runs which operation in a run: role to model, one model for all by default |

The code is in this module, under `src/main/java/io/casehub/neocortex/cognitive/tck/`: `Kit` loads the entries, characters
and results, `KitChecks` checks them, `KitTable` generates the table, `Runner` runs one cell (an entry, an arm, a
model), `RealModel` is the model client, `Roles` reads a roles file, and `Tck` is the command line (`check`,
`table`, `prompt`, `run`). The emergent arm is in the package `engine` beside them: `Engine` assembles the cognitive
engine through its public builder over in-memory stores and a simulated clock, `ScriptedSeams` stands in for a
model at the engine's own model seams, and `EnginePrompt` takes the engine through the history that ends in an
entry's state and returns the prompt it then builds. `CognitiveTckTest` (this module) runs the checks on every
build; `RunnerTest` and `EnginePromptTest` run the runner and the engine with a scripted client in place of a
model, and `EngineHoldsTest` pins what the entries' `constructs:` say the engine does with a thing today.

## Levels

The kit starts with situations that should be easy and need little held in memory, and is built up in small steps.
A level is opened only when the level below has entries that pass briefed.

| Level | What it adds | Held in memory |
|---|---|---|
| 1 | One want, the character alone, the present state only | one fact about now |
| 2 | One want that concerns a known person; the last few days matter | one relationship, recent history, a feeling about it |
| 3 | Two wants pulling different ways; which is stronger decides | two wants with their histories |
| 4 | What was tried before changes the act: not repeating, not waiting without end | what was done, and what came of it |
| 5 | Two different people in one situation act differently | personality, held as more than a label |
| 6 | Several people known differently; whom to turn to | several relationships, each with its history |
| 7 | An aim kept from others; what is said differs from what is wanted | own aims, and what others know |

Levels 3 to 7 are a plan. Revise the table when entries show it is wrong, and say so in a note.

## The mapping to cognitive science

For the kit to carry an academic claim, every entry says what it corresponds to in people, under `science:`: the
construct it stresses, the human measure it stands beside, the personality profile it leans on, and the brain
systems involved. Each of the four lines carries one of the project's seven provenance labels. A new entry starts
them as `unsourced`, with a plain-words search target. They are filled by reading the sources in full through a
browser and recording what was seen in a citation audit; never from memory, and never with a citation that was not
read. An entry whose mapping is still `unsourced` can be run and can pass; it cannot be claimed in a paper as a test
of a named construct until the mapping is sourced.

## How to add an entry

1. **Pick the smallest situation that tests one thing**, at the lowest level that fits. Write down first, in the
   entry, what it stresses (the cognitive abilities), what of personality it leans on ("none" if any person would
   do the same), and what has to be held in memory.
2. **Use an existing character or add one** in `characters/`. Give a new character only what the entry needs; add
   to a character as later entries need more, and never change what earlier entries relied on.
3. **Write the situation and the request.** The request ends by asking for one of a few fixed words; that word is
   what is counted. Never use a model to judge replies, and never ask a model to sort things into category words of
   ours without the character's context: both have failed here (protocol 36.9 to 38.1, 44.7).
4. **Write the brief in two forms** that differ only in the state under test. Plain words. Say who people are to
   the character, what happened, how the character feels. Try it without telling the character what to do: for
   GB-001 that was enough.
   **Write only what the cognitive system could come to say** (owner, 2026-12-20). A brief is the target the
   engine has to reach, so every sentence in it must stand for something the engine holds or is meant to hold: a
   personality trait or facet, a need and its level, a relationship and its history, a memory, a feeling, a goal
   or commitment, a behavioural tendency. Describe it in the terms the engine and the literature behind it use
   for that thing, said as plain description. Do not invent a vocabulary of the brief's own, and do not put in a
   fact the engine has no place for. For each sentence, the entry records which construct of the engine it stands
   for (`constructs:`), and whether the engine holds that today. A sentence with no construct is either cut or
   raised as a gap in the engine, with a row in the matrix.
   **What `constructs:` holds.** One item for each sentence of the brief, or for each part of a sentence that
   stands for a thing of its own (`part:` gives the words). Read the engine's code for it; nothing is written from
   memory. The build fails when a sentence has no item (`KitChecks.constructs`).

   | Field | What it records |
   |---|---|
   | `sentence`, `forms` | The sentence as written, and the forms it is in |
   | `construct` | What the sentence stands for, in plain words |
   | `engine` | The classes of the engine that hold it, by full name. The build fails when one does not exist. Empty only when there is no place |
   | `terms` | How the engine describes it: its own words, what it prints |
   | `sources` | What the code cites for it, and what the citation audits record as seen of that. "None cited" when so |
   | `held` | One of the five words below |
   | `today` | What the engine's prompt says of it for this entry's history. If the history does not reach it, what the engine does when the thing is put in by hand, with the test that shows it (`EngineHoldsTest`) |
   | `row` | The matrix row that tracks the gap. Required when there is no place |

   `held` is one of: `said` (the engine's prompt says it in words); `said as a number` (it is there as a number or
   a fragment, not a sentence); `held, not said` (stored in this history, and nothing of it reaches the prompt);
   `place, not filled` (the engine has a place for it, and nothing in the kit's history, make-up or stand-in seams
   puts a value there); `no place` (the engine has no construct for it). When the engine or an entry's history
   changes, bring the items up to date in the same change.
5. **Run it briefed**, 10 per form, and revise until the expected word differs by 8 of 10. Keep every version and
   its count in the protocol. Then run the final brief once at 20 per form with fresh calls: that is the result.
6. **Record the result** in `results.yaml`, regenerate the table (the command `table`, under Running), write up in the protocol.
7. **Run it emergent** when the cognitive system has a way to build the same character and state (a history for
   each of the entry's states in `EnginePrompt.HISTORIES`; the command `prompt <entry> emergent` prints what it
   gives). Compare the pipeline's prompt with the brief line by line; each thing missing is a
   row of `../docs/research/proof-matrix.yaml` with its cause: never stored, stored and not retrieved, or present and not worded
   so the model uses it.
8. **Write a note** in `NOTES.md` when the phase ends.

## Rules that do not bend

- A brief is the briefed kind of character. Nothing from a brief is copied into an emergent character's prompt.
  The cognitive system has to arrive at the equivalent from values a model produced in context and the store kept.
- A brief says nothing the cognitive system could not come to say. Each sentence stands for a named construct of
  the engine, in the engine's and the literature's terms. A brief with its own system of description sets a mark
  the engine cannot be measured against.
- Only a model reads a situation. Mechanical code may retrieve, order and compute over stored values (probabilities,
  Bayesian networks); it never decides what a situation means.
- Once an entry has a result its text is not edited. A changed brief is a new entry. Entries are not deleted; a
  retired one is marked `retired:` with the reason.
- Predictions are written and committed before a run. Counts are exact, the model is named, nothing is "validated".
- Real-model calls need the owner's go-ahead with the count stated. Keep runs small.
- Our own runs show what a model does with a text. They do not show how people differ.

## Working rules for a session

These are the owner's standing rules for this work. They hold in every session.

- **No real-model calls without the owner's go-ahead**, asked once per run with the number of calls stated. Keep
  runs small; avoid long runs.
- **Small steps.** One thing proved, then the next built on it. If a step is not in the last note or the proof
  matrix, write it there first.
- **Predictions before runs**, committed and pushed before the run starts.
- **Nothing is "validated".** Exact n, the model named, one draw called one draw. Failures are reported as plainly
  as passes.
- **No citation that was not read.** Sources are read through a browser and recorded in a citation audit; nothing
  about minds or brains is written from memory. Terms without a source are labelled `unsourced` and kept.
- **Never tune a number to pass a test.** Briefs may be revised (as new entries); the cognitive engine's constants
  may not be bent to an entry.
- **Two kinds of character, never mixed.** Briefed and emergent. Emergent prompt text describes and never
  instructs, and carries no citations, author names or theory names.
- **Git:** commit often and push to the working branch; give the owner the commands to run for anything on their
  machine instead of discussing git. No pull request unless asked. Commits reference an issue (`Refs #1411`).
  Never commit `biographies/darwin/quality-baseline.json` (restore it with `git checkout -- biographies`).
- **Out of scope:** avatar and speech, and the generation and gestation area, which another session owns.
- **The owner's details are private**: never put a name, email or project detail into a search or an outside request.

## What a paper would still need

Tracked here so it is not left to memory. None of it blocks the work; all of it blocks a claim in print.

- **More than one model**, so the table shows which level of model supports which level of the kit.
- **Larger counts with intervals, and repeat draws.** Twenty per form on one draw is a pilot size.
- **A blind human reading** of a sample of passages for each entry, to show the counted word matches what was written.
- **The mapping to cognitive science sourced** for every entry claimed (above).
- **A version number for the kit**, so a result can say which set of entries it was run against.
- **Characters with stated personality profiles** in a named model of personality, once level 5 opens.

## What may be improved by whoever comes next

The dimensions tested (the `stresses` lines and the levels), the richness of the characters, new situations and
people, more models in the table. Improve by adding entries and notes, not by rewriting what has results.

## Running

    # the checks (no model calls)
    mvn -o test -pl cognitive-tck
    # the same checks, listed one by one
    mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="check"
    # regenerate the table
    mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="table"
    # read what a cell would send: the two system prompts and the user message (no model calls)
    mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="prompt GB-001 briefed"
    # run one cell: entry, arm (briefed, emergent or diagnosis), model or roles file, protocol section of the prediction.
    # As written it calls nothing and says how many calls the run would make: the number to ask the owner about.
    mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="run GB-001 briefed haiku 46.4"
    # the same with the go-ahead given: 20 calls per form, every reply to data/, the row to results.yaml, the table again
    mvn -o -q -pl cognitive-tck compile exec:java -Dexec.args="run GB-001 briefed haiku 46.4" -Drealmodel=true

A run is 20 calls per form with salts that name the entry, arm and trial, so the same cell asked for again makes no
new calls while its replies are held (`-Drealmodel.dir`, by default a directory under the system's temporary
directory: it does not outlive the machine, and the replies of every run are in `data/`). The client is the Claude
Code command line (`claude -p`), which has to be installed and signed in on the machine that runs. A run refuses to
start without a protocol section that exists, and makes no more calls than its dry run said. After a run, write the
result up in that section and add a note to `NOTES.md`: the checks fail while the newest result is newer than the
newest note. The `diagnosis` arm (the engine's prompt with the body of the brief after it) writes its data file and
no row.

The emergent arm sends the engine's own prompt (`EnginePrompt`), built afresh for each run with no model call: the
engine's own model seams are filled by a scripted stand-in, and the row records that as `engine: scripted`. It
exists for the entries whose states have a history in `EnginePrompt` (today GB-001 and GB-002); for the others the
command says so and stops.

Start a real run under a UTF-8 locale (`LC_ALL=C.UTF-8 mvn ...`). The system prompt goes to the command line as an
argument, and a JVM started with no UTF-8 locale turns every character that is not ASCII into `?` on the way (the
engine's prompt has such dashes; the briefs have none). The client refuses a call that would be altered so, and the
dry run says when it would.
