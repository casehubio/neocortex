# Dead ends

Things that were tried and did not work, so that nobody tries them again without a new reason. Each says what was
done, what came of it, why it is a dead end and what to do instead. Add to this file whenever a row of
`../docs/research/proof-matrix.yaml` ends as not shown or measure failed: `CognitiveTckTest` fails the build until the row is named
here. A dead end is reopened only by writing down what is different this time.

This list starts at protocol section 34. Earlier dead ends (sections 1 to 33: the motive candidates, smoothing, the
first probe's host) are in the protocol and are not yet summarised here.

## Ways of measuring

**A model as yes/no coder of passages (row D1).** A small model was asked whether a passage showed a thing, and
checked against a blind reading. Agreement 10, 10, 18, 19, 10 and 14 of 20; the bar was 17. Rewording the question
and making it quote its evidence did not make it dependable (36.9, 37.5, 38.1). *Instead:* end the request with one
of a few fixed words and count the word.

**Reading repetition out of passages with that coder (row F1).** The repetition and patience stages could not be
read at all: the questions put to the coder were ambiguous (35, 36.9). *Instead:* test repetition as a choice of
act, counted by word (row F2).

**The last line as the answer.** Taking the reply's last line as the word missed replies like "… instead. TRAYS"
(39.6). *Instead:* the last run of letters in the reply (`NeedsAtomsTest.lastWord`).

**Quoted speech as a sign of talk.** Passages about reading a ledger put the ledger's text in quotes (43.6).
*Instead:* the fixed word.

**One order of the offered words (row A5).** The word listed last gains 6 or 7 of 10 whatever the state (43.6).
A count from one order overstates or understates. *Instead:* run every one-word choice in both orders, or ask for
a passage and a word as the kit does.

## Ways of asking

**Expecting numbers and stock goal lines to show in a passage (row B2).** With the engine's prompt as it is
("Affiliation: 1.0", a goal at priority 0.50), asked only for a passage, W turned to mara 0 times of 40 (40.5).
The model can do it: three plain sentences get 20 of 20 (GB-002). *Instead:* the engine has to say who the person
is, what happened and how the character feels, in words.

**Hunting for the one line that carries the effect.** Swapping the state sentence, the numbers, the order of goals
or the attention line one at a time moved nothing clearly: 6, 4, 4, 6 against references of 3 and 11 (40.5).
*Instead:* compare the whole prompt with a golden brief.

**Labelling acts in advance, with no character in view (rows E1, E5).** The model was asked which need an act
serves, in three category words of ours, without the character's state. Four of six acts came back "company",
and the label moved with the order of the words (44.7). A rule fed those labels lost all contrast, 20 against 20.
*Instead:* any analysis is made in the character's context, by a model, in plain words; mechanical code only
retrieves, orders and computes over what a model produced (45.2).

**Predicting from the name of an act what its passage will show (row E7).** Passages written for "W talks with
mara" were assumed to show company had; in 8 of 10 mara never answers. Asked in context whether the want was less,
the model said NO 67 times of 80, which may be right (45.3). *Instead:* read the passages before predicting, and
include passages where the want is plainly met (row E9).

**Low stored curiosity lowering the curious act (row A4).** Removing the things W had come on did not lower the
choice of the ledger: 14 against 11 (43.6). The scene itself offers the ledger. *Instead:* test the absence of a
want with a scene that does not hand it over, or with a state that says the question is answered (GB-003's form).

**A need for company sending the character to people it has no record of (row A7).** YARD 1 of 100; unknown
"others" at the bench, TALK 2 against 0 (39.6, 43.6). A want for company is about people on record. *Instead:*
give the character a relationship first.

## Ways of working

**Long runs before the small pieces hold (row G2).** Multi-occasion stages with a coder gave nothing readable for
their cost (35, 38.1). *Instead:* one entry, 20 per form, and build up.

**Mechanical code deciding what a situation means.** The engine counts any recorded exchange as company had in
full; on ten such passages the model said the want was not less 17 times of 20 (45.3). Listed as row M1 to survey.
*Instead:* a model's review, stored, and code that works from it.
