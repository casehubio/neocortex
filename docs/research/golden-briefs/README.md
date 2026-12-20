# Golden briefs: a compatibility kit for characters

A golden brief is a prompt written by hand, with no cognitive system, and revised until a language model gives
the behaviour the situation calls for. Each entry here is one situation with one person in it, in two forms that
differ only in the state under test (a want unmet or met, for example), and a fixed way of counting the answer.

The kit answers two questions, entry by entry:

1. **Briefed: can this model do it at all when it is told?** Run on any model. An entry a model fails when briefed is
   a limit of that model, and no cognitive system will get it there. Across models this is a map of what each level
   of model can support.
2. **Emergent: does the cognitive system get there by itself?** The same situation and request, with the system
   prompt built by the pipeline from stored state and no briefing. An entry that passes briefed and fails emergent
   is work for the cognitive system: what the brief says that the pipeline's prompt does not.

## Levels

The kit starts with situations that should be easy and need little held in memory, and is built up in small steps.
Each entry states its level, the cognitive abilities it stresses, what of personality it leans on, and what has to
be held in memory for it. A level is opened only when the level below has entries that pass briefed.

| Level | What it adds | Held in memory |
|---|---|---|
| 1 | One want, the character alone, the present state only | one fact about now |
| 2 | One want that concerns a known person; the last few days matter | one relationship, recent history, a feeling about it |
| 3 | Two wants pulling different ways; which is stronger decides | two wants with their histories |
| 4 | What was tried before changes the act: not repeating, not waiting without end | what was done, and what came of it |
| 5 | Two different people in one situation act differently | personality, held as more than a label |
| 6 | Several people known differently; whom to turn to | several relationships, each with its history |
| 7 | An aim kept from others; what is said differs from what is wanted | own aims, and what others know |

Levels 3 to 7 are a plan, to be revised as entries are written. The first entries (GB-001, GB-002) are level 2;
level 1 entries are owed and come next.

Rules:

- An entry is added when a new situation or person is thought of, at the lowest level that fits. Entries are not removed; a retired entry is marked.
- A brief is the briefed kind of character. Nothing from a brief is copied into an emergent character's prompt.
- A brief may be revised until it works: its job is to find what is possible. Once an entry has a result its text
  is not edited; a changed brief is a new entry.
- The answer is counted by a fixed word, never by a model acting as coder.
- Results go in `results.yaml` with the model named, n, the date and the data file. `GOLDEN-BRIEFS.md` is the
  readable table, generated; `GoldenBriefTckTest` fails the build when an entry is malformed, a result names a
  missing entry, section or data file, or the table is out of date.

Running an entry (real-model calls: needs the owner's go-ahead, with the count stated):

    mvn -o test -pl cognition-longitudinal -Dneeds.probe=true -Drealmodel=true \
        -Dtck.entry=GB-001 -Dtck.arm=briefed -Dtest='GoldenBriefTckTest#runs'
