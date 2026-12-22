# Citation audit, third pass (2026-12-22): published tests of emotion and persona in language models

Successor to [`2026-12-12-citation-audit-2.md`](2026-12-12-citation-audit-2.md), which stays the record for
what it covers. This pass records seven sources looked at for the cognitive TCK (#1418). None is cited in
code or in the provenance register. They bear on how the kit measures, not on any personality term.

## Method

- **Read through a browser** (Playwright) on arxiv.org on 2026-12-22: the abstract page of each source, and
  for source 1 the whole HTML version.
- **"full"** means the whole HTML version was read, appendices included; figures were seen as captions only
  and the reference list was not read. **"abs"** means the abstract only.
- **How they were found:** seven web searches. A search summary is not a source; nothing below rests on one.
- **Materials:** links were taken from each paper's own page. For five repositories the top level, the
  licence field and the start of the README were looked at (anonymous read). No data file or code was
  opened or run.
- **Privacy:** only bibliographic terms and paper ids were sent.

## 1. Sources

| # | Source | Version seen | Seen |
|---|---|---|---|
| 1 | Xiao, Zhang, Yang, Xuan, Huang. *The Chameleon's Limit: Investigating Persona Collapse and Homogenization in Large Language Models.* arXiv 2604.24698 | v2, 16 Oct 2026 | full |
| 2 | *Diagnosing and Repairing Persona Collapse in LLM Advice.* arXiv 2607.08326 (marked "Working draft"; authors not recorded in this pass) | v2, 14 Oct 2026 | abs |
| 3 | *Too Categorical to be Human: Emotion Concepts in LLMs and Humans.* arXiv 2508.05880 (authors not recorded in this pass) | v3, 6 Oct 2026 | abs |
| 4 | *Emotionally Numb or Empathetic? Evaluating How LLMs Feel Using EmotionBench.* arXiv 2308.03656; page comment: NeurIPS 2024 (authors not recorded in this pass) | v6, 4 Oct 2024 | abs |
| 5 | Serapio-García, Safdari, Crepy, Sun, Fitz, Romero, Abdulhai, Faust, Matarić. *Personality Traits in Large Language Models.* arXiv 2307.00184 (authors as given in the repository README) | v4, 11 Mar 2025 | abs |
| 6 | *Persistent Personas? Role-Playing, Instruction Following, and Safety in Extended Interactions.* arXiv 2512.12775; page comment: accepted to EACL 2026 (authors not recorded in this pass) | v2, 20 Jan 2026 | abs |
| 7 | *EQ-Bench: An Emotional Intelligence Benchmark for Large Language Models.* arXiv 2312.06281 (authors not recorded in this pass) | v2, 3 Jan 2024 | abs |

## 2. Source 1, as read in full

**Design.**

- Personas of 26 dimensions, sampled as combinations: 2,000 sampled, 856 removed by hand for
  contradiction, 1,144 kept. The persona is a prefix to every task prompt; the prompts are printed in
  full.
- Eight models: open-weight models of 4B to 32B parameters and role-play models. No general-purpose
  proprietary frontier model.
- Three tasks: a 44-item personality inventory (five-point answers), 131 moral scenarios (five-point
  answers), and three free self-introductions per persona.
- Human reference: 2,058 US participants, for the personality inventory only.
- The paper anchors to the human reference "rather than the theoretical combinatorial space", because
  human variation occupies a restricted part of it and mapping the whole space is intractable.

**Measures.**

- Over the population: Coverage (share of human neighbourhoods holding at least one generated persona),
  the Hopkins statistic (even spread against clustering), and local intrinsic dimensionality.
- By item: the inverse Simpson index (how many answer options are in use), the share of variance one
  assigned attribute explains, and the share of that taken by the strongest attribute.
- In free text: the rate at which an assigned attribute is stated, found by keyword match, with the
  limits of keyword matching stated; and the intra-class correlation over a persona's three samples
  (variance between personas against variance among one persona's samples).
- Fidelity: rank correlation between the assigned trait level and the trait score, with Cohen's d
  between High and Low personas as effect size.

**Findings, with the paper's numbers.**

- Coverage 0.06 to 0.80 against 1.00 for people. Hopkins 0.65 to 0.91 for seven of eight models against
  0.57. Intrinsic dimensionality 4.6 to 7.3 against 14.4, except one model at 22.3 whose Coverage is
  0.06.
- Subsampling from 50 to 1,100 personas (five draws each, 95% interval): more personas do not close the
  gap.
- Every model whose fidelity is above 0.9 has a mean d above 6 (the extreme: fidelity 0.94, d 13.7). The
  paper sets this against human group differences of about 0.1 to 0.5, with 2 called "huge".
- Persona fine-tuning narrows the population on two backbones. Turning the model's reasoning off changes
  little.
- In self-introductions the assigned attribute is stated at these rates, averaged over models: gender
  89%, country 86%, politics 57%, age 30%, social class 23%.
- Collapse depends on the task: the model most collapsed on personality is the most varied on moral
  reasoning.

**Limits the paper states.** The human reference is one country. No proprietary frontier model was run;
within one model family collapse persists from 4B to 32B and the larger models polarize more, and
"whether the largest proprietary systems behave the same way remains to be tested". No base models. It
states that its patterns "describe how models behave, not how people behave".

## 3. Sources 2 to 7, abstracts only

| # | What the abstract reports |
|---|---|
| 2 | Five advising styles over 1,280 situations in 14 contexts; human replies vary by situation, three frontier models default to one reassuring style; models encode when each style fits but replies do not reliably reflect it. |
| 3 | A benchmark of emotional scenarios over 15 emotion categories, built on appraisal dimensions, given to models and people; models represent emotion concepts "more categorically, homogeneously, and determinately than humans", across task framings and personas, from mid-training on and unchanged by post-training. |
| 4 | Over 400 situations for eight emotions in 36 factors; more than 1,200 human subjects as reference; seven models of varying size; models respond appropriately in general, fall short of alignment with people and "cannot establish connections between similar situations". |
| 5 | Personality tests given to 18 models; reliability and validity evidence is stronger for larger and instruction-tuned models; personality in output can be shaped along chosen dimensions. |
| 6 | Persona dialogues of over 100 rounds on seven models; persona fidelity degrades over the dialogue and replies move toward those of a model with no persona. |
| 7 | Models predict the intensity of characters' emotions in a dialogue, 60 questions; scores correlate 0.97 with a broad multi-domain benchmark. |

## 4. Materials the papers link to

| # | Link in the paper | Licence field | What the README says it holds |
|---|---|---|---|
| 1 | `github.com/Algoroxyolo/PersonaCollapse` | none set | Code and data for the three experiments: prompt construction, experiment runners, metrics, analysis. |
| 2 | none of its own found (it links two source datasets) | — | — |
| 3 | none found | — | — |
| 4 | `github.com/CUHK-ARISE/EmotionBench`; `huggingface.co/datasets/CUHK-ARISE/EmotionBench` | GPL-3.0; README: research use only, no commercial use | Scripts to run, evaluate and analyse; a `data/` folder. |
| 5 | `github.com/google-deepmind/personality_in_llms` | Apache-2.0 | Notebooks for the paper's analyses, inference scripts, the test-administration sessions. |
| 6 | `github.com/peluz/persistent-personas` | MIT | Source code; generations for all personas, models and conditions in `results/`. |
| 7 | `github.com/EQ-bench/EQ-Bench`; `eqbench.com` | MIT | The benchmark pipeline and prompts; later versions add benchmarks scored by a model as judge. |

## 5. What these do and do not support here

- Every source tests a model that is given a persona or a situation in its prompt. None tests an
  architecture that holds state between moments. So none counts for or against an engine term.
- They bear on method: what to measure, what to hold fixed, and what a result may claim.
- Nothing here is a finding about people that the engine's terms may cite. Sources 1, 3 and 4 compare
  models with people; only source 1 was read beyond its abstract.
