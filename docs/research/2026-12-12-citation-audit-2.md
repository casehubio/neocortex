# Citation audit, second pass (2026-12-12)

Successor to [`2026-11-29-citation-audit.md`](2026-11-29-citation-audit.md). That audit stays the
record for what it covers. This pass adds the field survey
([`2026-12-10-cognitive-architecture-field-survey.md`](2026-12-10-cognitive-architecture-field-survey.md)),
the Davidson/Swampman note, the facet citations in `CognitiveDerivationEngine`, and the code citations
the first audit listed as UNVERIFIED or did not list. Java was read, not edited. The Java changes are
listed in [`citation-fixes-for-java.md`](citation-fixes-for-java.md).

## Method

- **Records read directly.** Unlike the earlier passes, this one could reach api.crossref.org,
  api.openalex.org, api.semanticscholar.org, export.arxiv.org and doi.org. Every entry below was
  looked up there (bibliographic search, or by DOI or arXiv id). Web search was used only for
  vendor pages and news.
- **What "confirmed" means.** A record matching authors, year, title and venue was retrieved in this
  session. The "Seen" column says how much of it: **abs** (abstract), **bib** (bibliographic record
  only), **review** (only a book review or reprint record, which confirms that the book exists).
  No full text was read, so no row is "confirmed full text".
- **What "claim" means.** "Claim: supported" means the abstract supports the claim made in the doc or
  code. "Not checked" means the source exists but the claim was not compared with its text.
- **Status codes.** CA = confirmed, abstract seen. CB = confirmed, bibliographic record only.
  COR = real source, wrongly cited; corrected (or correction listed for Java). ID = source
  identified by this audit, not by the original author. UNC = unconfirmed after a real attempt.
  NSF = no such source found. CNS = source exists but does not say what is claimed.
- **Privacy.** Only bibliographic terms were sent to the APIs.

## 1. Summary

| Status | First pass (§2–§4) | Continuation (§9–§12) | Total |
|---|---|---|---|
| CA (confirmed, abstract or full text) | 30 | 2 | 32 |
| CB (confirmed, bibliographic or review record only) | 99 | 47 | 146 |
| COR (corrected) | 17 | 11 | 28 |
| ID (identified by this audit) | 7 | 1 | 8 |
| UNC (unconfirmed) | 8 | 16 | 24 |
| NSF (no such source) | 0 | 0 | 0 |
| CNS (claim not supported by the cited source) | 10 | 1 | 11 |

Also counted separately: 40 further works cited only by author and year in cognitive-module Java were
found by title in OpenAlex (Java fixes list, section E; existence only). agency/docs and
wacky-manor/docs findings (§13) are not in these counts.

First-pass counts were revised in the continuation: Costa & McCrae 1992 and Frijda 1986 (two rows)
moved from UNC to CB; the Sophia CNS was withdrawn after the full text was read; Ozdemir 2025 gained a
CNS (population). The continuation column counts the works in §9, §11 and §12 that were resolved by hand, each once (a work that appears in two sections is counted where it first appears). The
automated passes in §14 (author–year check over 1,360 strings, title check over 528 reference
entries, arXiv check over 64 ids) are reported separately and not counted here.

First-pass counts are rows of §2–§4 (the appraisal-Javadoc row counts as 10; a few other rows group two or three sources and count once). A row can carry two codes (for example COR + CNS); it is counted under
each. **No cited source was found not to exist.** Every item the earlier web-search passes could not
find (GARP, REMT, MindForm, Persona-CAPS, the AGIMUD paper, the "J. Personality 2026" study, the 2024
*Memory* study, Ozdemir 2025's venue) has a record in Crossref, OpenAlex or arXiv.

**The serious finding is a mis-attribution that an earlier audit introduced.** The 2026-11-29 audit
(row "BMC Psychology 2026") recorded "Feng et al. (2026), *BMC Psychology* 14, 733 (344 adolescents).
Confirmed" and added the author "Feng" to the code and the PID-5 spec. The paper with that finding
and that sample is Fischer, Kalaivanan, Tong, Uchiyama, Fu, … Ellefson (2026), "Set-shifting and
task-switching make differential contributions to divergent thinking in adolescence", *BMC
Psychology* 14, doi:10.1186/s40359-026-04584-5 (abstract seen: N = 344; set-shifting predicted
fluency and originality). No author named Feng is on it, and the article number 733 was not
confirmed. The finding is right; the author was invented.

**Claims not supported by their cited source (CNS):** in the field survey, GARP "lacks drives /
personality / trust formation" (full text: six needs, four Big Five axes, trust in [0,1] per
relationship); Scherer 2009 "an ideal blueprint for agent models" (phrase not found; the model has no
OCC or PAD stage); AGIMUD "simple keyword mapping" (full text: appraisal-pattern triggers; the
fear→flee, anger→combat mapping itself is supported); MindForm "no implementation / no appraisal";
Revelle & Condon 2015 as "an R package"; Hume EVI 3 "emotion detection benchmarks"; Sentipolis "PAD
set directly from labels" (full text: LLM-appraised PAD deltas, labels read off PAD). The first
pass's Sophia CNS was wrong and is withdrawn (§2 row). New in the continuation: Ozdemir 2025 cited
for disorganised schizotypy (the k = 3 estimate is for symptoms in schizophrenia samples); ERL
(arXiv:2603.24639) "+14.3% over success-derived heuristics" (the paper's +14.3% is over baseline on
one split); the Bakker et al. 2014 "critical finding" (unchecked; tagged UNCONFIRMED). In the cognition docs and code: Kofler et al. 2024 for "impulsivity lowers working memory"
(the paper tests the opposite direction; the code already says so); Vois et al. 2026 for a
perfectionism → reappraisal term (the group-level effect is concerns ↔ suppression, and strivings →
reappraisal; nothing within person); Zuckerman 1994 for "sensation seeking habituates faster" (still
UNVERIFIED from the first audit; book now confirmed).

## 2. Field survey (2026-12-10)

| Reference (as written) | Status | Seen | Record | Notes and locations |
|---|---|---|---|---|
| Anderson 2007 | CB | bib | OUP book | survey §2.1 |
| Wu et al. 2024, LLM-ACTR | COR | abs | arXiv:2408.09176, "Cognitive LLMs: Towards Integrating Cognitive Architectures and LLMs for Manufacturing Decision-making" | Title in references corrected; first-author initial not confirmed |
| Honda et al. 2025, HAI | COR | bib | doi:10.1145/3765766.3765803, "Human-Like Remembering and Forgetting in LLM Agents: An ACT-R-Inspired Memory Architecture" | Title corrected |
| "Frontiers (2026)" ACT-R embeddings | ID | abs | Meghdadi, Duff & Demberg 2026, *Front. Lang. Sci.* 5, doi:10.3389/flang.2026.1721326 | No reference given; added |
| Laird 2012 | CB | bib | MIT Press, ISBN 978-0-262-12296-2 | |
| Marinier, Laird & Lewis 2009 | CA | abs | *Cogn. Syst. Res.* 10(1), 48–69, doi:10.1016/j.cogsys.2008.03.004 | |
| NL2GenSym 2025 | CA | abs | arXiv:2510.09355 (Yuan et al.) | |
| Wray, Kirk & Laird 2025 (AGI) | COR | abs | arXiv:2505.07087, "Applying Cognitive Design Patterns to General LLM Agents" | Title "Cognitive Design Patterns for LLM Agents" corrected |
| Wray, Kirk & Laird 2025 (CSR) | COR | bib | "Eliciting problem specifications for LLM-Modulo cognitive systems", *Cogn. Syst. Res.* | Title corrected |
| Ganeriwala et al. 2026 | COR | abs | arXiv:2611.40487, "Evaluating LLM Translation for Prompt-Enhanced ACT-R and Soar Models"; Parth Ganeriwala, Siyu Wu, Siddhartha Bhattacharyya, Frank E. Ritter | Title and initial ("A.") corrected |
| Rosenbloom et al. 2024 | CA | abs | ICCM 2024, arXiv:2412.16231 | "a proposal, not an implementation": supported |
| Franklin et al. 2016, *IEEE TAMD* 8(1), 19–30 | COR | bib | Franklin, Madl, D'Mello & Snaider 2014, *IEEE TAMD* 6(1), 19–41, doi:10.1109/TAMD.2013.2277589 | Year, volume, pages corrected |
| LIDA neuro-symbolic, "AGI 2025 / Springer 2026" | ID | bib | DiGilio & Agrawal 2025, LNCS, 147–158, doi:10.1007/978-3-032-00686-8_14 | MobileCLIP not checked |
| IntelMe "built on LIDA" | UNC | — | no source given | Tagged in place |
| Sun 2016 | CB | bib | OUP | |
| Sun 2025, "LLMs as CLARION's Bottom Level" | COR | abs | arXiv:2509.10972, "Enhancing Computational Cognitive Architectures with LLMs: A Case Study" | Title corrected; "LLMs as bottom level" from a secondary summary only |
| Mekik & Sun 2026, "pyClarion" | COR | abs | "Building Intelligent Agents Based on the Clarion Cognitive Architecture: Some Essential Principles", ICAART 2026, 660–667, doi:10.5220/0014496800004052 | Title corrected; abstract mentions pyClarion |
| BDI survey 2025 (98 papers) | CA (full text) | full | Agiollo & Omicini, arXiv:2510.20641 | 98 articles: seen. "Largely neglected" is not in the text (paper: desire generation "still lacking", intention filtering "underexplored"); replaced with a marked paraphrase. "Hesitant to delegate" not found; marked as the survey author's reading |
| AIWolf 2025 | CB | bib | Harada & Kano, AIWolfDial 2025, 22–36 | Authors added |
| P–R–B model 2026 | CB | bib | Martínez-Hernández et al., *MCA* 31(2), 37, doi:10.3390/mca31020037 | Authors added |
| Inworld docs | CB | page | 18 emotions, Emotional Fluidity 0–1 | |
| Convai State of Mind | CB | page | Plutchik's 8, turn by turn | |
| Convai 0–4 scale | UNC | — | not found on the cited page | Tagged in place |
| qu3ry.net 2026 | UNC | — | not found | Tagged in place |
| DataStudios 2025 (Replika) | CB | page | page exists | |
| Soul Machines receivership | CB | news | receivers appointed Feb 2026 (KPMG) | |
| Hume EVI 3 vs GPT-4o | CNS | vendor blog | blind user comparison, 8 of 9 emotions | Tagged in place |
| Sentipolis, "Fu, Y. et al." | COR + CNS | abs | Fu, C., Chen, Xiao, Xuan, Busso & Diab, Findings of ACL 2026, arXiv:2601.18027 | Author corrected. Full text read: "half-life of 120 minutes" seen. "PAD set directly from labels" contradicted: the LLM appraises events into per-dimension PAD deltas, and labels are read off PAD by nearest neighbour (tag strengthened; matrix cell annotated) |
| GARP, no authors | ID + CNS | abs | Molino, Chia, Bianchi, Chen & Szerlip 2026, arXiv:2611.11064 | Abstract: LLM appraisal, four Big Five axes, six needs, pairwise relationships. "Lacks drives", matrix "Personality —", "Drives —" contradicted (tagged). Full text read: OCC-tradition labels, PAD/circumplex mood, contagion and mood-congruent recall are described; pairwise relationships track trust in [0,1], so "lacks trust formation" is also contradicted (tag updated); OCC/PAD/contagion not checked |
| Chain-of-Emotion 2024 | CB | bib | Croissant, Frister, Schofield & McCall, *PLOS ONE*, doi:10.1371/journal.pone.0301033 | Authors added |
| Drift (Deeley 2026) | CB | bib | Authorea, doi:10.22541/au.177204201.13273275/v1 | |
| PersMem 2026 | CA | abs | Zhang, Xiang, Xie, Liu & Song, arXiv:2609.34372 | Authors added |
| REMT 2026 | ID | bib | Albanese 2026, *Front. AI* 9, 1749517 (Perspective) | Author added |
| Buscaroli & Tamburini 2026 | CA | abs | CAS @ LREC 2026, 74–92, doi:10.63317/3ksh2jy8fhaz | Planning overrides emotional authenticity: supported |
| Sophia, "Sun, Y. et al." | COR | abs | Sun, M., Hong & Zhang 2025, arXiv:2512.18202 | COR only. Author corrected. **Self-correction:** the first pass tagged Relatedness, Persistent-POMDP and the 36 h deployment as unsupported from the abstract alone; the full text has all three (Relatedness defined as a drive; Persistent-POMDP; a 36-hour horizon in the evaluation figure, and a 24-hour continuous deployment in the contributions). Tag removed |
| MindForm (Mavlonov 2026) | CA + CNS | abs | Zenodo series, e.g. doi:10.5281/zenodo.22078937 | "No implementation / no appraisal" contradicted by the Memory paper's abstract (tagged) |
| Desire-driven Autonomy 2024 | CA | abs | Wang et al., arXiv:2412.06435, ICLR 2025 | Authors added |
| ToM-agent 2025 | CA | abs | Yang, Guo, Iwasawa & Matsuo, arXiv:2501.15355 | |
| ToMA 2026 | CB | bib | Hwang, Yin, Carenini, West & Shwartz, Findings of ACL 2026, 11327–11360 | |
| Oguntola 2025, "Interpretable Theory of Mind" | COR | bib | "Theory of Mind in Multi-Agent Systems", PhD thesis, CMU-ML-25-118 | Title corrected |
| SELAgents 2026 | CA | abs | Torres 2026, *Sci. Rep.* 16, 18149, doi:10.1038/s41598-026-48309-5 | 49 % (0.73 vs 0.49), 10 agents, 200 steps: supported |
| Microsoft memory 2026 | CA | abs | arXiv:2605.08538 | Six mechanisms; "13,127 VSCode issues" seen in full text; authors Kerestecioglu, Robsky, Vasters, Sharma & Kesselman (Microsoft) |
| SCM 2026 | CA | abs | arXiv:2604.20943 | |
| ExpGraph 2026 | CA (full text v2) | full | Feng, T., Ye, … You, J., arXiv:2605.30712 (v2 retitled "ExpHarness") | "10 static benchmarks" and UIUC/UMD/Harvard/NTU/UIC/Meta affiliations seen; authors added; v2 title noted in survey |
| Emotional BDI 2026 | CB | bib | *Electronics* 15(8), 1691 | Authors not seen |
| AGIMUD (Berga 2026) | CA (full text) + CNS (narrowed) | full | arXiv:2609.26927 | **Self-correction:** the full text maps fear → flee and anger → combat and cites Frijda's action-tendency framework, so the survey's "fear→flight, anger→attack" is supported. Only "simple keyword mapping" is unsupported: emotions are "triggered by different appraisal patterns". Tag narrowed |
| "Do AI Personas Grow?" | CA | abs | Wang, M. et al., arXiv:2608.06485 | 11 life events not checked |
| Zeng, R. et al. 2025 | COR | bib | Zeng, W., Wang, B., … Hu, Q., Findings of ACL 2025, 23087–23100 | Initial corrected |
| Structured Personality Control | CA | abs | arXiv:2601.10025 | |
| State-machine personality | CA | abs | Pielage et al. 2026, arXiv:2602.22157 | |
| Algorithmic Habituation | CB | bib | *Brain Sciences* 16(5), 473 (28 Apr 2026) | "May 2026" → April |
| Qi et al. 2026 | CA | abs | ACL 2026, 28942–28956, doi:10.18653/v1/2026.acl-long.1336 (Yirui Qi) | L/M/S model, 16–84 %: supported |
| Mischel & Shoda 1995 | CB | bib | *Psych. Rev.* 102(2), 246–268 | |
| Shoda, LeeTiernan & Mischel 2002 | CA | abs | *PSPR* 6(4), 316–325 | 20 units not visible (abstract) |
| Read & Miller 2002 | CA | abs | *PSPR* 6(4), 357–369, doi:10.1207/S15327957PSPR0604_10 | 29 units not visible (abstract describes BAS/BIS/IS and agentic/communal goals) |
| Read et al. 2010, "Connectionist Models of Social Reasoning…" | COR | bib | Read, Monroe, Brownstein, Yang, Chopra & Miller 2010, "A neural network model of the structure and dynamics of human personality", *Psych. Rev.* 117(1), 61–92 | Title was that of a 1998 edited book |
| Read et al. 2018 | CB | bib | "Virtual personalities: a neural network model and its neurobiological underpinnings", *Personality Neuroscience*, PMID 30417168 | PMC id not re-checked |
| Revelle & Condon 2015 | CA + CNS | abs | *J. Res. Pers.* 56, 70–81 | Paper is the three-level model (with CTA); "an R package (psych)" not supported (tagged) |
| Deng et al. 2026 (SPIN) | CA | abs | Deng, Z., Li, Ge, Zhang, Zhang & Jiang, arXiv:2610.08328, NeurIPS 2026 | Initial "Y." corrected to "Z." |
| Persona-CAPS 2026 | CA | abs | Liu, An, Xu & Chen, EMNLP 2026, 34153–34184 | ESM if-then corpus: supported |
| Cognitive Core (ResearchGate 392774960) | UNC | — | not found | Tagged in references |
| Kotseruba & Tsotsos "2020, updated 2025", *IEEE* | COR | bib | "40 years of cognitive architectures…", *AI Review* 53(1), 17–94, doi:10.1007/s10462-018-9646-y | Venue, title corrected; "updated 2025" not found; 84 architectures confirmed |
| Zylos Research 2026 | UNC | — | not found | Tagged |
| Scherer 2001 | CB | bib | chapter in Scherer, Schorr & Johnstone (Eds.), OUP | Pages 92–120 not confirmed |
| Scherer 2009, "an ideal blueprint for agent models" | CA + CNS | abs | *Cogn. Emot.* 23(7), 1307–1351, doi:10.1080/02699930902928969 | Phrase not found; tagged |
| Ortony, Clore & Collins 1988 | CB | review | review records (1990, 1992) and CUP 2022 edition | |
| Mehrabian 1996 | CB | bib | *Curr. Psychol.* 14(4), 261–292, doi:10.1007/BF02686918 | |
| Frijda 1986 | CB (review) | review | Crossref: book review "The Emotions" (Frijda), *Contemporary Sociology*, 1988, doi:10.2307/2069691 | Confirms the book exists. No record of the book itself; queries in §9 |
| Loewenstein 1994 | CB | bib | *Psych. Bull.* 116(1), 75–98 | Upgraded from "partly" in the first audit |
| O'Reilly 1998 | CB | bib | *TiCS* 2(11), 455–462 | |

## 3. Code citations (Java; read only)

Locations are in `cognitive-index/.../CognitiveDerivationEngine.java` (CDE) unless stated.

| Citation in code | Status | Seen | Record | Claim and notes |
|---|---|---|---|---|
| Feng et al. 2026, BMC Psychology (CDE:383) | COR | abs | Fischer et al. 2026, *BMC Psychol.* 14, doi:10.1186/s40359-026-04584-5 | Claim supported; author wrong (see §1). Spec corrected |
| Kofler et al. 2024 (CDE:333) | CB + CNS | bib | Kofler, Groves, Chan, … Singh 2024, *Front. Psychiatry* 15, 1277583 | Opposite causal direction; the code says so already |
| "2024 Memory study" (CDE:334) | ID | abs | Heydarloo, Issazadeghan & Soleymani 2024, *Memory* 33(2), 223–232, doi:10.1080/09658211.2024.2431249 | Lack of perseverance mediates WM → prospective memory: supported. era7 doc updated |
| Nikolin 2021 d = 0.34–0.65 (CDE:370) | CA | abs | Nikolin, Tan, Schwaab, Moffa, Loo & Martin 2021, *J. Affect. Disord.* 284, 1–8 | Deficit at 1-, 2-, 3-back: supported. d range not visible (S2 abstract, PubMed abstract PMID 33581489; no PMC copy; the open-access PDF is on a host this audit could not reach) |
| Martinussen 2005 | CB | bib | *JAACAP* 44(4), 377–384 | |
| Siddi 2017 | CB | bib | *Cogn. Neuropsychiatry* 22(3), 186–212 | |
| McCrae & Costa 1989 (r ~ .3, CDE:878) | CB | bib | *J. Pers.* 57(1), 17–40 | r ~ .3 not visible (abstract has no r values) |
| Gore & Widiger 2013 | CB | bib | *J. Abnorm. Psychol.* 122(3), 816–821 | |
| Meehl 1975 (CDE:469) | CB | bib | "Hedonic capacity: some conjectures", 1975 (PubMed record via OpenAlex) | |
| Germans & Kring 2000 | CB | bib | *PAID* 28(4), 659–672 | |
| Mehrabian 1996 (CDE:63, 475, 489; PromptRenderingConfig:28) | CB | bib | as §2 | |
| Seligman 1975 | CB | bib | *Helplessness*, Freeman (OpenAlex record; BJPsych review) | |
| Mikulincer & Shaver 2003 | CB | bib | *Adv. Exp. Soc. Psychol.* 35, 53–152 | |
| "HPD clinical literature" (CDE:485) | UNC | — | no source named | Attention Seeking +0.1 on arousal has no source |
| Silvia 2006 | CB | bib | *Exploring the Psychology of Interest*, OUP, doi:10.1093/acprof:oso/9780195158557.001.0001 | Year settled (first audit: "partly") |
| Pulcu et al. 2014 | CB | bib | *Psychol. Med.* 44(9), 1825–1834 (online 2013) | |
| Manning et al. 2014 | CB | bib | Manning, Hedden, Wickens, Whitfield-Gabrieli, Prelec…, *NeuroImage* 98, 42–49 | |
| Costa & McCrae 1992 | CB | bib | OpenAlex book record "Revised NEO Personality Inventory (NEO PI-R) and NEO Five-Factor Inventory (NEO-FFI)", 1992; APA PsycTESTS dataset doi:10.1037/t03907-000 (1992) | Confirmed by book-oriented queries (§9) |
| Blair 2005 | CB | bib | *Conscious. Cogn.* 14(4), 698–718 | |
| Trevisan et al. 2019 (CDE:852) | CA | abs | *J. Abnorm. Psychol.* 128(8), 765–776, doi:10.1037/abn0000454 | 66 samples, r = −.162: supported |
| Ozdemir et al. 2025 (CDE:858) | CA | abs | Ozdemir, Xiao, Griffiths & MacBeth 2025, *J. Clin. Psychol.* 81(6), 410–424, doi:10.1002/jclp.23788 | Bibliography now confirmed. Full text (PMC12050105) Table 5 read: "Disorganized symptoms … r = 0.32, k = 3, n = 2827", CI crossing 0, non-significant. It is disorganized **symptoms in schizophrenia samples**, not disorganised schizotypy as the code comment says: CNS for the population (Java fix in citation-fixes A3). (Earlier: not checked). Spec updated |
| Joormann & Gotlib 2010 | CB | bib | *Cogn. Emot.* 24(2), 281–298 | |
| "J. Personality 2026" three-wave (CDE:1147) | ID + CNS | abs | Vois, Damian & Negru-Subtirica 2026, *J. Pers.*, doi:10.1111/jopy.70077 | Group level: strivings → reappraisal (unidirectional), concerns ↔ suppression; within person: nothing. The code's comment matches this; the term it justifies acts on reappraisal, which the study links to strivings, not concerns |
| Read et al. 2018 PLOS ONE | CB | bib | Read, Clark, Rock & Coventry 2018, *PLOS ONE* 13(12), e0207514 | |
| Preece et al. 2023 | CB | bib | *J. Affect. Disord.* 324, 232–238 | |
| Gross & John 2003 | CB | bib | *JPSP* 85(2), 348–362 | |
| Rimé 2009 | CB | bib | *Emotion Review* 1(1), 60–85 | |
| Connor-Smith & Flachsbart 2007 | CB | bib | *JPSP* 93(6), 1080–1107 | |
| Eysenck 1967 | CB | bib | *The Biological Basis of Personality* (Routledge 2017 reissue record) | |
| Roberts et al. 2014 | CB | bib | *Dev. Psychol.* 50(5), 1315–1330 | |
| Nolen-Hoeksema 1991 | CB | bib | *J. Abnorm. Psychol.* 100(4), 569–582 | |
| Davis & Nolen-Hoeksema 2000 | CB | bib | *Cogn. Ther. Res.* 24(6), 699–711 | |
| Xie 2019 k = 12 (CDE:1299) | CA | abs | Xie, Kong, Yang & Chen 2019, *PAID* 139, 301–312 | Perfectionism–rumination: supported; k = 12 not visible in any accessible text |
| DeYoung 2015 | CB | bib | *J. Res. Pers.* 56, 33–58 | |
| McAdams 2001; Paulhus & Williams 2002; Patrick, Fowles & Krueger 2009 | CB | bib | *RGP* 5(2); *JRP* 36(6); *Dev. Psychopathol.* 21(3) | |
| Krueger et al. 2012 | CB | bib | *Psychol. Med.* 42(9), 1879–1890 (online 2011) | |
| Mischel & Shoda 1995 | CB | bib | as §2 | |
| Grajzel, Acar & Singer 2023 | CB | bib | *PAID* 214, 112338 | r = 0.20 not visible (no abstract in OpenAlex or S2) |
| Pillny et al. 2026 g = −0.28 | CA | abs | *Psych. Bull.* 152(1), 33–65, doi:10.1037/bul0000510 | g = −0.28 for MDD: supported |
| Chamberlain et al. 2006 | CB | bib | *Am. J. Psychiatry* 163(7), 1282–1284 | |
| Esterman et al. 2014 | CB | bib | *J. Neurosci.* 34(5), 1724–1730 | |
| Esterman & Rothlein 2019 | CB | bib | *Curr. Opin. Psychol.* 29, 174–180 | |
| Carson, Peterson & Higgins 2003 | CB | bib | *JPSP* 85(3), 499–506 | |
| Wang et al. 2018 (overinclusion) | CB | bib | Wang, Long, Plucker, Wang, Xu 2018, *Front. Psychol.* 9, 1766 | |
| Bereczkei 2014/2017 | CB (2017) / UNC (2014) | bib | 2017: *Machiavellianism*, Routledge, ch. "Flexibility". 2014: no single match; 2014 candidates listed in §9, none chosen | |
| Guralnik et al. 2000 | CB | bib | Guralnik, Schmeidler & Simeon 2000, *Am. J. Psychiatry* 157(1), 103–109 | |
| Wen et al. 2024 | CB | bib | *Cereb. Cortex* 34(5), doi:10.1093/cercor/bhae193 | |
| Philp et al. 2012 | CB | bib | Philp, Egan & Kane 2012, *Aust. J. Psychol.* 64(2), 68–74 | |
| Credé et al. 2017 | CB | bib | *JPSP* 113(3), 492–511 | N = 66,807 seen in the PubMed abstract (PMID 27845531): "88 independent samples representing 66,807 individuals" |
| Stahl et al. 2015 (CDE:1075) | CB | bib | *Int. J. Psychophysiol.* 97(2), 153–162 | Venue settled (first audit: "partly") |
| Avery & Blackford 2016 | CB | bib | "Slow to warm up: the role of habituation in social fear", *SCAN* 11(11), 1832–1840 | |
| Zuckerman 1994 (CDE:125) | CB + CNS | review | Corr 1995 review in *PAID* 18(6) | Book confirmed; "habituates faster" remains unsupported (first audit) |
| Appraisal Javadoc (CDE:916–947): Bar-Haim 2007; Cloninger 1987; Whiteside & Lynam 2001; Cyders & Smith 2008; Downey & Feldman 1996; Hewitt & Flett 1991; Kuppens et al. 2007; Crick & Dodge 1994; Larsen & Ketelaar 1991; Carver & White 1994 | CB (10) | bib | *Psych. Bull.* 133(1); *Arch. Gen. Psych.* 44(6); *PAID* 30(4); *Psych. Bull.* 134(6); *JPSP* 70(6); *JPSP* 60(3); *Cogn. Emot.* 21(4); *Psych. Bull.* 115(1); *JPSP* 61(1); *JPSP* 67(2) | Directions not checked against the text |
| Gray & McNaughton 2000; Gray 1982 | CB | bib | OUP 2nd ed. chapters; Gray 1982 *BBS* précis | |
| Ong, Zaki & Goodman 2019 (`OtherModelDerivationPhase`:28,44) | CB | bib | *Top. Cogn. Sci.* 11(2), 338–357 | |
| Ng & Diener 2009 (`EmotionRegulationTickParticipant`:127) | CB | bib | *J. Individ. Differ.* 30(2), 100–106 | |
| Rempel, Ross & Holmes 2001 (`RelationalTrust`:123) | CA | abs | *JPSP* 81(1), 57–64 | Confirmed earlier in the where-personality note |
| Higgins 1996 (`CognitionObservationBuilder`:33) | CB | bib | "Knowledge activation: accessibility, applicability, and salience" (OpenAlex) | |
| Higgins, King & Mavin 1982 (`CapsSettler`:42) | CB | bib | *JPSP* 43(1), 35–47 | |
| Nisbett et al. 2001 (`EdgeInferencePhase`:158) | CB | bib | *Psych. Rev.* 108(2), 291–310 | |
| Loewenstein 1987 (`Anticipation`:20) | CB | bib | *Econ. J.* 97(387), 666–684 | Wilson 2007 not searched |
| Carver & Scheier 1998 (`LlmCognitiveGoalDecomposer`:25) | CB | bib | CUP | Newell & Simon 1972 not searched |
| Lazarus & Folkman 1984 (`CognitionCore`:1598; `EmotionRegulationTickParticipant`:888) | CB | review | Springer; Kavanagh 1986 review | |
| Hopfield 1984 (`CapsSettler`:35) | CB | bib | *PNAS* 81(10), 3088–3092 | |
| Engle 2002 (`SearchBudget`:36) | CB | bib | *CDPS* 11(1), 19–23 | |
| "Bushman 2002" (`InteractionDynamics`:50) | CB | bib | Anderson & Bushman 2002, *Annu. Rev. Psychol.* 53, 27–51 | The code reads "Anderson & Bushman 2002" across a line break; no error |
| Berkowitz 1989; Groves & Thompson 1970; Eastwood et al. 2012 (`InteractionDynamics`) | CB | bib | *Psych. Bull.* 106(1); *Psych. Rev.* 77(5); *PPS* 7(5) | |
| Zaki & Williams 2013 | CB | bib | *Emotion* 13(5), 803–810 | Upgraded from UNVERIFIED |
| Easterbrook 1959; Gross 1998; Gross 2015 | CB | bib | *Psych. Rev.* 66(3); *RGP* 2(3); *Psych. Inq.* 26(1) | |
| Barrett 2017 (7 files) | CB | bib | "The theory of constructed emotion", *SCAN* 12, 1–23, doi:10.1093/scan/nsw154 | Which Barrett 2017 (paper or book) each file means was not resolved |
| Damasio 1994 | CB | review | *Descartes' Error* (BMJ 1995 review) | |
| Swap 1977 (`UserModelOrchestrator`:266) | CB | bib | *PSPB* 3(2), 248–251 | Pages now confirmed |
| Bjork & Bjork 1992 (`NodeActivity`, `UseDependentConfidenceDecay`) | CB | bib | "A new theory of disuse and an old theory of stimulus fluctuation" (OpenAlex) | Editors/pages not confirmed |
| Frijda 1986 (8 files) | CB (review) | review | see §3 row and §9 | |
| Ortony, Clore & Collins 1988 (3 files) | CB | review | as §2 | |
| Herrera 1983, Zamora 1990 (`PersonalityProfileHandlerTest`:294,307) | — | — | test fixture strings, not citations | No action |

## 4. Other docs

| Reference | Status | Seen | Record | Location and action |
|---|---|---|---|---|
| Davidson 1987 | CB | bib | *Proc. Addr. APA* 60(3), 441–, doi:10.2307/3131782 | Davidson/Swampman note |
| Clark & Chalmers 1998 | CB | bib | *Analysis* 58(1), 7–19 | same |
| Haraway 1985 | CB | review | reprint records only (1998, 2002) | same; *Socialist Review* 80 not seen |
| Parfit 1984; Clark 2003 | CB | bib / review | *Reasons and Persons* (OUP record dated 1986); Clark 2003: interview record only (2008) | Moore 1984 not searched |
| "Qi, W. et al. 2026" | COR | abs | Qi, Y. (Yirui) et al. 2026 | Corrected |
| "Ji, Y. et al. 2025, ACL 2025" | COR | bib | Ji, K. (Ke) et al., Findings of ACL 2025, doi:10.18653/v1/2025.findings-acl.1344 | Corrected |
| CharacterGPT, NAACL 2025 (no reference) | ID | bib | Park, Park & Lim 2025, NAACL Industry, doi:10.18653/v1/2025.naacl-industry.24 | Reference added; quote not checked |
| "Persona Drift (NeurIPS 2025)" | UNC | — | no paper named; none identified | Tagged in place |
| Social-inference evidence (16 references) | re-checked | bib / abs | see §12 | All found; Asch 1946 and Grether 1980 records added in place |

## 5. Labels that rest on weak sources (for the owner; not relabelled)

- `deriveCapacity` Perseveration term: "published finding (direction only)" is fine, but the author
  in the code is wrong (Feng → Fischer).
- `deriveRegulationDefaults` Rigid Perfectionism −0.1 on reappraisal: the cited study links
  *strivings* to reappraisal and *concerns* to suppression, at group level only. If Rigid
  Perfectionism is read as perfectionistic concerns, the cited source supports a suppression term,
  not a reappraisal term.
- `deriveMoodBaseline` Attention Seeking +0.1 on arousal: "HPD clinical literature", no source.
- `deriveHabituationConfig` and the habituation constant comment citing Zuckerman 1994: the book
  exists; the claim is unsupported.
- `deriveRewardProfile`, `deriveHabitDefaults`, `deriveBeliefResistanceFactor`,
  `deriveChannelModulationDefaults`: no citation at all. `deriveBeliefResistanceFactor` (base 0.3,
  clamp [0.1, 0.6]) and the additive reward and channel terms are not in the `1 + Σ`, [0.5, 1.5]
  form of the HANDOVER rule (the rule applies to new terms; these may predate it).

## 6. §9a coverage

The process × facet matrix in `2026-11-28-temporal-dynamics-rationale.md` §9a covered only the
provocation path. A supplementary table was added after it listing every other facet term in
`CognitiveDerivationEngine` with its coefficients, source and status.

## 7. Not done (updated after the continuation)

The first pass's list here (no full text, first-audit UNVERIFIED items, wacky-manor and agency, blogs
and specs) was worked through in §8–§14. What still remains is in §15.

## 8. Continuation: method (2026-12-12, second session)

- **Full texts read** (arXiv via export.arxiv.org; PubMed Central via NCBI eutils): Sentipolis
  (2601.18027), Sophia (2512.18202), GARP (2611.11064), AGIMUD (2609.26927), "Do AI Personas Grow?"
  (2608.06485), ExpGraph/ExpHarness (2605.30712 v2), Microsoft memory (2605.08538), BDI survey
  (2510.20641), Rosenbloom et al. (2412.16231), SCM (2604.20943), SPIN (2610.08328), ERL
  (2603.24639), Moskovitz et al. (2211.07036), Ozdemir et al. 2025 (PMC12050105), Tamada et al. 2025
  (PMC12486333). Rows that rest on these say "full".
- **Abstracts** came from Semantic Scholar, OpenAlex (inverted index) or PubMed eutils.
- **Queries** contained only author names, years, titles, DOIs or arXiv ids, and for books the
  publisher and series names.
- **Automated passes** (§14) check existence only. A hit there is a candidate record, not a
  confirmation. Rows in §9–§13 were resolved by hand.

## 9. Book-oriented queries (task 3)

| Work | Result | Queries sent |
|---|---|---|
| Costa & McCrae 1992, NEO PI-R / NEO-FFI professional manual (Psychological Assessment Resources) | **CB.** OpenAlex book record "Revised NEO Personality Inventory (NEO PI-R) and NEO Five-Factor Inventory (NEO-FFI)", 1992 (author string "R. B. McCrea" as typed in the record); APA PsycTESTS dataset doi:10.1037/t03907-000 (1992) | Crossref `query.bibliographic` "Costa McCrae 1992 Revised NEO Personality Inventory NEO PI-R and NEO Five-Factor Inventory NEO-FFI professional manual Psychological Assessment Resources"; OpenAlex `title.search` "NEO PI-R professional manual" and "revised NEO personality inventory", year 1992 |
| Frijda 1986, *The Emotions* (Cambridge University Press, Studies in Emotion and Social Interaction) | **CB (review).** No record of the book itself. Crossref returns a review of it: "The Emotions", *Contemporary Sociology*, 1988, doi:10.2307/2069691 (reviewer Gordon) | Crossref `query.bibliographic` "Frijda 1986 The Emotions Cambridge University Press Studies in Emotion and Social Interaction"; Crossref ISBN 9780521301558 (0 results); OpenAlex `title.search` "the emotions" 1986, `raw_author_name.search` frijda 1985–1988, `title.search.exact` "the emotions"; Semantic Scholar search (HTTP 429 twice). The citation as written is believed correct; not tagged |
| Bereczkei 2014 (`CDE:1571`, Deceitfulness) | **UNC.** No single match. Bereczkei's 2014 papers found: Szíjjártó & Bereczkei, *Curr. Psychol.* ("Cool syndrome"); Bereczkei & Birkás, "The insightful manipulator", *Int. J. Psychol. Stud.*; Bereczkei & Czibor, *PAID*, doi:10.1016/j.paid.2014.02.035; Paál & Bereczkei; Czibor, Vincze & Bereczkei, *Int. J. Psychol.* None chosen. Bereczkei 2017, *Machiavellianism* (Routledge, ch. "Flexibility") is confirmed | OpenAlex `raw_author_name.search` bereczkei, year 2014 |
| Gray & McNaughton 2000 | CB: OUP record (online edition dated 2003), doi:10.1093/acprof:oso/9780198522713.001.0001 | OpenAlex `title.search` "neuropsychology of anxiety" |
| Tangney & Dearing 2002, *Shame and Guilt* | CB: OpenAlex book record (dated 2004) | OpenAlex `title.search` "shame and guilt", 2002–2004 |
| Newell & Simon 1972; Mazur 1987 ("An adjusting procedure for studying delayed reinforcement") | CB: OpenAlex records | OpenAlex title or author + year |
| Schank & Abelson 1977; Bartlett 1932; Batson 1991; Riding & Rayner; Reis & Shaver; Howard & Matheson; Ford & Nichols; Edwards 1968 | CB from a reissue, reprint or later chapter record only (Bartlett 1995 reissue; Batson 2014 reissue; Riding & Rayner 2013 reissue; Reis & Shaver 2018 reprint; Howard & Matheson 2005 reprint; Ford & Nichols 2019 chapter; Edwards 1982 reprint in *Judgment under Uncertainty*, doi:10.1017/cbo9780511809477.026) | Crossref `query.bibliographic` author + year + title; OpenAlex title |
| Zuckerman 1994; Guilford 1967; Klinger 1971; Cattell 1971; Walker 2017; Miller 1944 (handbook chapter); Young, Klosko & Weishaar; Nathanson 1992 | CB from book reviews only | Crossref `query.bibliographic` author + year + title |
| Bowlby 1969; Janoff-Bulman 1992; Skinner 1953; Mark & Pearson 2001 | CB: book records | Crossref / OpenAlex author + title |
| Beck 1976 (*Cognitive Therapy and the Emotional Disorders*); De Bono 1970 | **UNC**: no record returned | Crossref `query.bibliographic` and OpenAlex title + author + year |

## 10. Numbers attributed to sources (task 4)

No number was changed. "Seen" means the number appeared in the text named.

| Number (location) | Result |
|---|---|
| Nikolin 2021, d = 0.34–0.65 (`CDE:370`) | **Not visible.** S2 abstract and tldr, PubMed abstract (PMID 33581489); no PMC copy. The open-access PDF is on a host this audit could not reach |
| Xie 2019, k = 12 (`CDE:1299`) | **Not visible** (abstract only) |
| Ozdemir 2025, k = 3 (`CDE:858`, PID-5 spec) | **Seen** in PMC12050105, Table 5: "Disorganized symptoms 0.19 0.32 0.23 … k = 3, n = 2827", CI −0.22 to 0.72. The population is schizophrenia samples, not schizotypy (CNS; Java fix A3) |
| Grajzel, Acar & Singer 2023, r = 0.20, "63 studies" | **Not visible** (no abstract in OpenAlex or S2) |
| Credé et al. 2017, N = 66,807 (`CDE:1674`) | **Seen** in PubMed abstract (PMID 27845531): "584 effect sizes from 88 independent samples representing 66,807 individuals" |
| McCrae & Costa 1989, r ~ .3 (`CDE:878`) | **Not visible** (abstract has no r values) |
| Shoda, LeeTiernan & Mischel 2002, 20 units | **Not visible** (abstract) |
| Read & Miller 2002, 29 units | **Not visible** (abstract) |
| Sentipolis, 120-min half-life | **Seen** in full text: "Emotion decays with a half-life of 120 minutes" |
| Gross & John 2003, r = .36 | **Not visible** |
| Multon et al. 1991, 14% | **Not visible** (no abstract) |
| Felitti et al. 1998, OR 12.2; `caps-topology.yaml` OR 4.6 | **Not visible.** PubMed abstract gives "4- to 12-fold increased health risks for alcoholism, drug abuse, depression, and suicide attempt" |
| Tamada et al. 2025, ρ = 0.24 (neglect–BIS) | **Seen** in PMC12486333, Table 3 (Spearman ρ, CATS neglect × BIS = 0.24*). Record: *Psychiatry Clin. Neurosci. Rep.* 4(4), doi:10.1002/pcn5.70210 |
| Barańczuk 2019, correlations | **Not visible.** Record *PAID* 139, 217–227, doi:10.1016/j.paid.2018.11.025; abstract gives directions only |
| Connor-Smith & Flachsbart 2007, correlations | **Not visible** |
| Bosse, Pontier & Treur 2010, 0.3 level | **Not visible.** Record *CSR* 11(3), 211–230, doi:10.1016/j.cogsys.2009.10.001 |
| Marsella & Gratch 2009, "16 strategies" | **Not visible.** Record *CSR* 10(1), 70–90, doi:10.1016/j.cogsys.2008.03.005 |
| Pillny et al. 2026, g = −0.28 | Seen in abstract (first pass) |
| Trevisan et al. 2019, 66 samples, r = −.162 | Seen in abstract (first pass) |
| Microsoft memory paper, 13,127 VSCode issues | **Seen** in full text |
| ExpGraph, 10 benchmarks | **Seen** in v2 full text ("10 static benchmarks") |
| "Do AI Personas Grow?", 11 life events | **Seen** in full text ("11 major life events") |
| BDI survey, 98 papers | **Seen** in full text ("98 articles"; 81 of 98 on belief representation or planning) |
| GARP, 25 of 27 runs | Seen in abstract |
| Sophia, 36-hour horizon | **Seen** in full text (evaluation figure, T = 36 h); a 24-hour continuous deployment is also mentioned |
| ERL, +14.3% (issue-338 spec and decisions) | **Seen** in full text, but as failure heuristics over the no-heuristic baseline on the Search split, not over success-derived heuristics (CNS, tagged) |
| Bond & DePaulo 2006, 54% / 47% / 61%; Levine et al. 1999 percentages; Kramer 2025, 95% of 76 votes | Not re-checked in this pass (first-audit statuses stand) |

## 11. New corrections and tags in neocortex docs (tasks 1–2)

| Citation as it was | Status | Seen | Record | Location and action |
|---|---|---|---|---|
| Riddell, Wolf & Lappe (2026), "Motivation biases behavioral responses without altering perception" | COR | abs | Wolf, C., Lappe, M. & Riddell, H. (2026), "Motivation biases behavior but not perception", *Commun. Psychol.* 4, 72, doi:10.1038/s44271-026-00461-4. Abstract supports the claim | `research/drive-expression-evaluation-research.md:36, 502`, corrected |
| Frischen, Fenske & Smilek 2012 (in-text) | COR | bib | Eastwood, Frischen, Fenske & Smilek 2012 (the reference list was already right) | `research/2026-11-28-temporal-dynamics-rationale.md:258`, corrected |
| Inga, J., et al. (2025), Bayesian Inverse Games | COR | bib | Jain, Liu, Peters, Fridovich-Keil & Topcu (2026), arXiv:2601.00696. No author named Inga | `specs/issue-692-hypothesis-tracking/2026-10-25-prior-art-research.md:82`, corrected |
| Dias, J. et al. (2022), FAtiMA Toolkit, *ACM TIIS* 12(2) | COR | bib | Mascarenhas, Guimarães, Prada, Santos, Dias … (2022), *ACM TiiS* 12(1), 1–30, doi:10.1145/3510822. The 2014 heading is Dias, Mascarenhas & Paiva, "FAtiMA Modular", LNCS 44–56 | `research/2026-09-23-computational-emotion-research.md:297, 719`, corrected |
| Limbrecht-Ecklundt, K. et al. (2013), "Pleasure, Arousal, Dominance: Mehrabian and Russell revisited" | COR (+ claim UNC) | bib | Bakker, van der Voordt, Vink & de Boon (2014), *Curr. Psychol.* 33(3), 405–421, doi:10.1007/s12144-014-9219-4. No Limbrecht paper on PAD was found. The "critical finding" attributed to it was not checked (no abstract) | same file, lines 161, 168, 730; corrected and the finding tagged UNCONFIRMED |
| Bosse, T. et al. (2010), "A BDI-based model of emotion regulation using exhaustion", *CSR* 11(3), 289–302 | COR | bib | Bosse, Pontier & Treur (2010), "A computational model based on Gross' emotion regulation theory", *CSR* 11(3), 211–230. No paper with the cited title found | `specs/issue-839-search-budget-situational-strength/…-design.md:512`, corrected |
| Shoda & LeeTiernan (2002), "What remains invariant?", *PSPR* 6(4), 316–325 | COR | bib | *PSPR* 6(4), 316–325 is Shoda, LeeTiernan & Mischel, "Personality as a dynamical system". No record titled "What remains invariant?" | `specs/issue-765-cognitive-richness/…-design.md:232`, corrected |
| Davis & Nolen-Hoeksema (1998), *CTR* 22(4), 419–432 | COR | bib | (2000), *CTR* 24(6), 699–711, doi:10.1023/A:1005591412406 | same spec, line 239, corrected |
| Moskovitz, T. et al. (2024), "The minimum description length principle for online continual learning (MDL-C)", arXiv:2211.07036 | COR | full | Moskovitz, Miller, Sahani & Botvinick (2022), "A unified theory of dual-process control"; the model is called MDL-C in the text | `specs/issue-597-…/…-design.md:328` and `blog/2026-11-30-the-query-knows-what-it-wants.md:51` (year), corrected |
| Bijttebier et al. (2009), *J. Psychopathol. Behav. Assess.* | COR | bib | Bijttebier, Beck, Claes & Vandereycken (2009), *Clin. Psychol. Rev.* 29, 421–430 | `specs/issue-406-…/…-schema-design.md:2272`, corrected |
| Milicka, J. et al. (2024), "Can LLMs simulate child cognition?" | COR | bib | Milička, Marklová, VanSlambrouck, Pospíšilová … (2024), "Large language models are able to downplay their cognitive abilities to fit the persona they simulate", *PLOS ONE* 19, e0298522 | `research/2026-11-11-process-constraint-regulation-findings.md:51`, corrected |
| ExpGraph, no authors | ID | full | Feng, T., Ye, C., … You, J. (2026); v2 retitled "ExpHarness" | field survey, reference added |
| ERL (arXiv:2603.24639), "+14.3% improvement over success-derived ones" | CA + CNS | full | Allard, Teinturier … 2026, "Experiential Reflective Learning for Self-Improving LLM Agents" | `specs/issue-338-…/…-design.md:9` and `decisions.md:41`, tagged |
| Asch 1946 | CB | bib | *J. Abnorm. Soc. Psychol.* 41(3), 258–290, doi:10.1037/h0055756 | social-inference evidence, record added |
| Grether 1980 | CB | bib | *QJE* 95(3), 537ff., doi:10.2307/1885092 | social-inference evidence, record added; claim not checked |
| Zaki & Williams 2013; Gross 1998; Gross 2015; Nathanson 1992 (first-audit UNVERIFIED, `EmotionRegulationGenerationPhase`) | CB (Nathanson: review) | bib | *Emotion* 13(5), 803–810; *RGP* 2(3), 271–299; *Psychol. Inq.* 26(1), 1–26; *Shame and Pride* (reviews 1992–94) | none needed |
| Petter et al. 2025 (REVIEW.md: "could not be verified") | CB | bib | Petter, Mehta, Petrova, Kindt & Sheppes (2025), "Emotion regulation, fast or slow: A computational model of strategy choice", *Emotion* 25(5), 1273–1292, doi:10.1037/emo0001471 | none needed |
| Golman & Loewenstein 2016 (`InformationGapDetector:36`, `InformationGapScore:4`, plans) | UNC | bib | No 2016 record. Golman & Loewenstein (2018), "Information gaps", *Decision*, doi:10.1037/dec0000068, and a 2012 SSRN version exist | listed in Java fixes B8 |
| Steunebrink, Dastani & Meyer (2009), "The OCC model revisited", KI 2009 | UNC | — | Not found | not tagged (workshop paper; may simply be unindexed) |
| Sleep, C. E. et al. (2019), "Mapping the nomological network of the FFM", *Personality Disorders* | UNC | — | Not found. Sleep, Weiss, Lynam & Miller (2019), *Clin. Psychol. Rev.* 71, 1–26, is on the triarchic model's nomological network | `blog/2026-10-07-mdp02-…` and synthesis doc; not tagged (candidate only) |
| Baskin-Sommers, A. R. et al. (2011), "Psychopathy and the attention bottleneck", *CABN* | UNC | — | Not found. Candidates: Tillem, Weinstein & Baskin-Sommers (2021), *CABN* 21, 881–893; Baskin-Sommers & Brazil (2022), "The importance of an exaggerated attention bottleneck …" (volume not recorded) | not tagged (candidates only) |
| Yang, J. et al. (2025), ERP study of avoidant attachment | UNC | — | Candidate: Yang, Sun, Liu & Wu (2025), *Int. J. Psychol.* 60, doi:10.1002/ijop.70119 (title differs) | not tagged |
| Bergmann & Müller (2017), "Process-Oriented CBR", ICCBR 2017 | UNC | — | Candidate: Zeyen, Müller & Bergmann (2017), "Conversational process-oriented CBR", LNCS 403–419 | not tagged |
| Rao & Georgeff 1995 (ICMAS); Bartneck 2002; Mowrer 1947; Miu et al. 2022; Hersey & Blanchard 1969; Marsella, Gratch & Petta 2010; Wiggins & Trapnell 1996; Becker-Asano 2008 (thesis); Beck 1976 | UNC (9) | — | No record returned (conference papers, theses and old journals are often unindexed). Becker-Asano & Wachsmuth 2009 (*AAMAS journal*) and Hersey & Blanchard 1969 (*Research Management*) exist | not tagged |
| Ibrahim & Chen 2000 | CB (author order) | bib | Chen & Ibrahim (2000), "Power prior distributions for regression models", *Stat. Sci.* 15, 46–60, doi:10.1214/ss/1009212673 — Crossref and OpenAlex list Chen first | not changed; the owner may want "Chen & Ibrahim 2000" |

## 12. Social-inference evidence: re-check against the databases (task 2)

All entries in `2026-12-01-social-inference-evidence.md` §references were looked up again.

| Reference | Status | Record |
|---|---|---|
| Bond & DePaulo 2006 | CB | *PSPR* 10(3), 214–234, doi:10.1207/s15327957pspr1003_2 |
| Levine, Park & McCornack 1999 | CB | *Commun. Monogr.* 66(2), 125–144, doi:10.1080/03637759909376468 |
| Levine 2014 | CB | "Truth-Default Theory (TDT)", *JLSP* 33(4), 378–392, doi:10.1177/0261927x14535916 |
| Edwards 1968 | CB (reprint) | 1982 reprint in *Judgment under Uncertainty*, doi:10.1017/cbo9780511809477.026 |
| Phillips & Edwards 1966 | CB | *J. Exp. Psychol.* 72(3), 346–354, doi:10.1037/h0023653 |
| Nickerson 1998 | CB | *RGP* 2(2), 175–220, doi:10.1037/1089-2680.2.2.175 |
| Rabin & Schrag 1999 | CB | *QJE* 114(1), 37–82, doi:10.1162/003355399555945 |
| Asch 1946 | CB | see §11 (the doc said "secondary only"; the record is now given) |
| Combs, Penn, Wicher & Waldheter 2007 | CB | *Cogn. Neuropsychiatry* 12(2), 128–143, doi:10.1080/13546800600787854 |
| Slovic 1993 | CB | *Risk Anal.* 13(6), 675–682 |
| Kramer 2025 | not in bibliographic databases | Commentary in *The Conversation*; the doc already says "not peer reviewed" |
| Knight 2026 | CB | arXiv:2605.10233; v1 title as cited; current version retitled "Vote-Left: A Deterministic Coordination Strategy for the Faithful in The Traitors" |
| Ibraheem, Gates, DeNero & Griffiths 2020 | CB | OpenAlex record, *Proc. CogSci* 2020 |
| Ibraheem, Zhou & DeNero 2022 | CB | arXiv:2207.02253 (NAACL 2022 per the doc; pages not checked) |
| de Ruiter & Kachergis 2018 | CB | arXiv:1811.07851 |
| Lai et al. 2023 | CB | Findings of ACL 2023, 6570–6588, doi:10.18653/v1/2023.findings-acl.411 |
| Serrino, Kleiman-Weiner, Parkes & Tenenbaum 2019 | CB | NeurIPS 2019 (OpenAlex; arXiv:1906.02330) |
| Braverman, Etesami & Mossel 2008 | CB | *Ann. Appl. Probab.* 18(3), 825–846, doi:10.1214/07-aap456 |
| Yao 2008 (arXiv:0804.0071) | CA | Abstract says the main theorem of Braverman et al. needs correction: the doc's summary is supported |
| O'Gara 2023 | CB | arXiv:2308.01404 |
| Light, Cai, Shen & Hu 2023 | CB | arXiv:2310.05036 |
| Grether 1980 | CB | see §11 |

## 13. `examples/wacky-manor/docs` and `agency/docs` (task 5; read only, not edited)

Method: the author–year pass (§14) over both trees, the title pass over
their reference entries, an arXiv-id check of their 28 ids, and manual review of the flagged items.

**agency/docs (findings for the agency owner; nothing edited there):**
- `specs/issue-296-goal-aware-cognitive-loop/2026-09-23-computational-emotion-research.md` is a copy
  of the neocortex research note and has the same faults, uncorrected: line 168 and 720
  "Limbrecht-Ecklundt, K. et al. (2013)" should be Bakker, van der Voordt, Vink & de Boon (2014),
  *Curr. Psychol.* 33(3), 405–421; line 161 "Critical finding (Limbrecht et al.)" is unchecked; lines
  297 and 709 "Dias, J. et al. (2022) … *ACM TIIS* 12(2)" should be Mascarenhas et al. (2022), 12(1),
  1–30; "Steunebrink et al. (2009), The OCC Model Revisited" and Becker-Asano 2008 thesis and
  Bartneck 2002 are unconfirmed (§11). `decisions.md:66` cites the same
  "Pleasure, Arousal, Dominance: Mehrabian and Russell revisited" item as "Limbrecht et al.", and
  `decisions.md:78` uses the unchecked "Limbrecht et al. finding" as part of the reason for a decision.
- All 28 arXiv ids resolve to the paper named next to them. Titles differ only where the paper was
  renamed after v1 (LUFY 2409.12524, MIRROR 2506.00430, both match their v1 titles).
- Author–year citations checked by hand and found: Takata, Masumori & Ikegami 2024 (*Entropy* 26(12),
  1092); Ma et al. 2023 (arXiv:2312.11865, Chain of Summarization); Smith, Bradbury & Karney 2025
  (*Perspect. Psychol. Sci.*); Dias, Mascarenhas & Paiva 2014 (FAtiMA Modular, LNCS 44–56);
  Petter et al. 2025 and arXiv:2607.20803 and 2601.10025 (all three listed in an agency REVIEW.md as
  "could not be verified"; all exist). Other author–year strings in agency/docs had only the
  automated existence check of §14. System-name citations ("DPT-Agent 2025" and similar) were checked
  only where an arXiv id is given.
- No other wrong strings from the neocortex corrections (Feng 2026, Inga, Riddell order, Shoda
  "What remains invariant?", Moskovitz title, Bosse title) occur in agency/docs.

**examples/wacky-manor/docs:** the citations found all resolve to real works: Frijda 1986 (review
record), Easterbrook 1959, Damasio 1994, Kashdan et al. 2015, Barrett 2017 (reviews), Mischel & Shoda
1995, Tracy & Robins 2004. "Hanna-Barbera 1968" and "Pitstop 1969" are not citations. No reference
lists in the eval docs. Numbers in the eval reports are the project's own measurements, not
attributed to sources, and were not audited.

## 14. Automated inventory over all docs and code (tasks 1, 2, 5, 6)

These passes find candidate records; they do not confirm title, venue or claim.

- **Author–year pass.** 1,360 distinct author–year strings were extracted from every `*.md`,
  `*.java` and `*.yaml` in neocortex (438 locations in cognitive-module Java) and from
  agency/docs and wacky-manor/docs. Each was searched in Crossref (author query, year
  ±1, first author and co-authors must match) with OpenAlex as fallback. 942 returned at least one
  record by the same first author in that window; 418 returned none. Of the 418, almost all are not
  citations (biography timelines such as "Coronation and Austerlitz 1804", venue strings such as
  "NeurIPS 2023", system names). The real citations among them were checked by hand and are in §9,
  §11 and the Java list.
- **Reference-entry title pass.** 528 distinct reference-list entries ("Surname, X. (Year). Title …")
  were searched in Crossref by the whole entry. 338 matched on title, first author and year; 46 matched
  on title with a minor difference (book reissue year, author order, chapter versus book); 144 did not
  match. The 144 were reviewed: most are books, chapters, theses, arXiv papers (checked separately)
  or entries whose "title" is a description ("Seligman (1975). Helplessness — learned helplessness and
  autonomy loss"). The real faults found are the corrections in §11.
- **arXiv pass.** 64 distinct arXiv ids (133 locations) in the three trees were fetched. Every id
  resolves to the paper the text names, apart from the titles corrected in §11 (Moskovitz) and
  version renames (ExpGraph → ExpHarness, LUFY, MIRROR, Knight).

## 15. Where this audit stopped

- The 942 author–year hits were not each compared by title with the work the doc means. For common
  surnames ("Barrett 2017", "Gross 1998", "Scherer 2001") the first hit is often an unrelated paper;
  those strings were checked by hand only where they occur in the cognitive-module Java (all of
  them; see the Java fixes list, section E) or in a reference list (title pass).
- Claims were compared with text only where §2, §10, §11 say so. Most CB rows are "source exists;
  claim not checked against text".
- The 144 unmatched reference entries were reviewed for faults, not each resolved to a record.
- Semantic Scholar rate-limited every request in the last hour, so no Frijda 1986 or Bereczkei
  2014 search there.
- No `.java` or `.properties` file was edited.

## 16. Sources confirmed during the second fix batch (2026-12-12)

Confirmed against bibliographic records (OpenAlex, Semantic Scholar, Crossref). "Abstract seen" means the claim noted
was read in the abstract; no full text was read for any entry.

| Source | Record | What was seen | Used for |
|---|---|---|---|
| Gross, J. J. (1998). The emerging field of emotion regulation: an integrative review. *Review of General Psychology* 2(3), 271–299. doi:10.1037/1089-2680.2.3.271 | OpenAlex | abstract: regulation can act at five points in the emotion-generative process | B2 (order of regulation and mood) |
| Gross, J. J. (1998). Antecedent- and response-focused emotion regulation. *JPSP* 74(1), 224–237. doi:10.1037/0022-3514.74.1.224 | OpenAlex | abstract: reappraisal decreased disgust experience; suppression did not, and increased sympathetic activation | B2; owner question on suppression's mood shift |
| Gross, J. J., & John, O. P. (2003). *JPSP* 85(2), 348–362 | OpenAlex | record | B2 |
| Folkman, S., & Lazarus, R. S. (1985). If it changes it must be a process. *JPSP* 48(1), 150–170. doi:10.1037/0022-3514.48.1.150 | OpenAlex | abstract: an encounter unfolds; emotion and coping assessed at three stages | B2 (coping changes what follows) |
| Folkman, S., & Lazarus, R. S. (1988). Coping as a mediator of emotion. *JPSP* 54(3), 466–475. doi:10.1037/0022-3514.54.3.466 | OpenAlex | abstract: coping mediated emotion change between two stages of an encounter | B2 |
| Neary, R. S., & Zuckerman, M. (1976). Sensation seeking, trait and state anxiety, and the electrodermal orienting response. *Psychophysiology* 13(3), 205–211. doi:10.1111/j.1469-8986.1976.tb00098.x | OpenAlex | abstract: high sensation seekers gave a greater initial orienting response to novel stimuli; no difference in habituation rate in two experiments | B9: risk-axis habituation term removed |
| Ridgeway, D., & Hare, R. D. (1981). Sensation seeking and psychophysiological responses to auditory stimulation. *Psychophysiology* 18(6), 613–618. doi:10.1111/j.1469-8986.1981.tb01833.x | OpenAlex | abstract: no difference in skin-conductance or vasomotor habituation between high and low sensation seekers (n = 16, 15) | B9 |
| King, R. J., Bayon, E. P., Clark, D. B., & Taylor, C. B. (1988). *Psychiatry Research* 25(1), 65–72. doi:10.1016/0165-1781(88)90159-x | OpenAlex | abstract: in 35 panic patients, histrionic traits correlated with activity level, not heart rate | B9: Attention Seeking → arousal relabelled design choice |
| Bronstein, M. V., Everaert, J., Castro, A., Joormann, J., & Cannon, T. D. (2019). *Behaviour Research and Therapy* 113, 18–24. doi:10.1016/j.brat.2018.12.006 | Semantic Scholar | abstract: n = 231; impaired belief revision partially mediated the link between analytic reasoning and persecutory ideation | B9: Suspiciousness → belief resistance, direction only |
| Akkuş Çutuk, Z. (2020). *Journal of Human Sciences* 17(4). doi:10.14687/jhs.v17i4.6090 | Crossref | abstract: n = 375; perfectionism related to lower cognitive flexibility | B9: Rigid Perfectionism → belief resistance, direction only for flexibility |
| Forgas, J. P. (1995). Mood and judgment: the affect infusion model (AIM). *Psychological Bulletin* 117(1), 39–66. doi:10.1037/0033-2909.117.1.39 | OpenAlex | abstract: affect infusion into judgments depends on processing strategy (multiprocess model) | B5: MoodCongruentGoalAppraisal left unwired; javadoc |

**Note added 2026-12-13: restored under the provenance rule.** The table above records the risk-axis habituation term
as removed (B9). It was restored on 2026-12-13. `CLAUDE.md` ("Provenance of Cognitive Rules and Constants") says a term
is removed only when it is shown wrong, and that when published findings point both ways the term is `contested` and
stays. `RISK_HABITUATION_RATE` in `CognitiveDerivationEngine` is again conservative 0.1, measured 0.2, bold 0.3, with
the label `contested`:

- For: LaRowe, Patrick, Curtin & Kline (2006), startle habituation (abstract seen).
- Against: Neary & Zuckerman (1976), Ridgeway & Hare (1981) and Blanch, Balada & Aluja (2014), no difference
  (abstracts seen); Jiang, Mei, Yi & Zheng (2019), reversed on the novelty P3 (abstract seen).
- The records for LaRowe 2006, Blanch 2014 and Jiang 2019 are in `2026-12-13-decision-literature.md` (Q1, Q2e); the
  other two are in the table above. No full text was read for any of the five.
- Magnitudes (0.1 / 0.2 / 0.3): `unsourced`.
- Open question: these sources measure physiological habituation; whether that is the right human measure for this
  model variable is not yet settled. Resolution: habituation experiment (provenance process step 1–4).

The rows above are left as written. Four derived values that B7 had removed, because nothing read them and no source
was confirmed for them, were restored in the same change, each labelled `unsourced` (not yet searched with a browser,
2026-12-13) and each marked "derived, no reader yet": `HabituationConfig.domainModulation`;
`GraphStructureDefaults.inferenceStyle`; the reward profile (`deriveRewardProfile`, `RewardProfile`,
`AffinityProfile.rewardProfile`; §5 above lists the derivation as having no citation at all); and the per-drive
expression styles (`deriveExpressionStyles`, `ExpressionStyleDefaults`; the sources its comments name are bibliographic
records only, §3 and §9 above, and none of the claims was compared with a text).
