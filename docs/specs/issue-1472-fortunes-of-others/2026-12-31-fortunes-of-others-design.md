# Feelings about what happens to somebody else (#1472, #1422)

Happy-for, pity, resentment and gloating could not arise: nothing appraised what an event means for anyone but the
character, and the one rule for pity never fired.

## The road

1. The appraisal reply may name whom the event befell and how good or bad it is for them, from -1 to 1
   (`other_fortune`, `OtherFortune`). Absent, 0, or about the character itself: nothing changes.
2. The name is matched, ignoring case, to the partner, then to the people the character has met. Nobody of that name: a
   stranger.
3. `FortunesOfOthers` combines the value with the trust the character holds for that person.
4. Each feeling has that person as its subject. It goes through habituation, personality gain, mood, regulation and
   coping like any other, and the prompt names it with the person, after the model's own narrative.

## The rule

F = the event's value for the other person, s = signed trust, d = max(0, -s), b = the stranger's share.

| | share | good event | bad event |
|---|---|---|---|
| fellow-feeling | b(1 - d) + (1 - b) max(0, s) | happy-for | pity |
| counter-feeling | d | resentment | gloating |

Counter-feeling leads once s is below -b / (1 + b) = -0.28. Pity is also scaled by the agent's `relationshipWeight`, as
it was before. b is held in `cognition/src/main/resources/cognitive-values.yaml` with its source, not in the code.

## Evidence (read 2026-12-31)

| Source | Seen | Used for |
|---|---|---|
| Yu, Li, Lu, Wang, Zhang & Ge 2023, doi:10.2147/prbm.s407271 | full text | b, and the pattern to reproduce. N = 42 students, imagined scenes |
| Cikara, Bruneau, Van Bavel & Saxe 2014, doi:10.1016/j.jesp.2014.06.007 | full text of Experiments 1 and 2 | both feelings at once; strangers do bring fellow-feeling |
| Schindler, Körner, Bauer, Hadji & Rudolph 2015, doi:10.1371/journal.pone.0137669 | full text of Study 2 | weaker, not absent, sympathy for a disliked person. N = 27 children |

Yu et al., good minus bad event, divided by the friend's value with no wrong done:

| | no wrong | slight wrong | serious wrong |
|---|---|---|---|
| friend | 1.00 | 0.34 | 0.10 |
| stranger | 0.39 | -0.33 | -0.52 |
| disliked | -0.18 | -0.64 | -0.72 |

## Experiment E1 (scripted, no model calls)

Four candidates over 1,728 histories each (144 at the neutral setting), predictions written first. Share passing, all / neutral:

| | trust | warmth less distrust | b with warmth | **b with trust** |
|---|---|---|---|---|
| a stranger is above 0 | 0 / 0 | 0 / 0 | 100 / 100 | **100 / 100** |
| a disliked person is below 0 | 100 / 100 | 100 / 100 | 91.7 / 91.7 | **91.7 / 91.7** |
| a stranger after a slight wrong is below 0 | 100 / 100 | 100 / 100 | 75.0 / 100 | **75.0 / 100** |
| a friend after a slight wrong falls, stays above 0 | 48.6 / 58.3 | 97.9 / 100 | 98.6 / 100 | **89.6 / 100** |
| after a serious one falls further, not below 0 | 40.3 / 41.7 | 56.9 / 58.3 | 56.3 / 58.3 | **79.2 / 91.7** |

Three of six predictions were wrong. No candidate reproduces the sizes: the smallest worst miss is 0.32.

## Limits

- No source was found for trust standing in for liking. Somebody warm to the character but distrusted counts as disliked.
- b comes from the same table as the pattern, so the stranger row is built in, not predicted.
- One person per event. Whether a real model fills in `other_fortune` well has not been measured.
- Left out: whether the person deserved it, malicious envy, and resentment being weaker than gloating.
