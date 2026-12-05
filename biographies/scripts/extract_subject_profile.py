#!/usr/bin/env python3
"""Phase 3: Subject-level profile extraction.

Assess dimensions that require the full corpus for a holistic view:
- Moral Foundations (Haidt 6 dimensions)
- Defense Mechanisms (Vaillant hierarchy)
- Decision-Making Profile (risk + temporal discounting)
- Affinity Profile (domain affinities + reward profile)

Usage: extract_subject_profile.py <enriched.json> -o subject_profile.json
"""

import argparse
import json
import sys
import time

from llm_client import create_client, model_id
from pipeline_state import atomic_write

MORAL_FOUNDATIONS_PROMPT = """You are a moral psychologist analysing a biographical subject through the lens of Haidt's Moral Foundations Theory (Haidt 2001; Graham et al. 2013).

Given the full biographical corpus, score the subject on each of 6 moral foundations. Base scores on biographical EVIDENCE, not assumptions. Scores represent the WEIGHT the subject places on each foundation, not whether they are "moral".

Foundations:
1. Care/Harm (moral_care): Value placed on preventing suffering and protecting the vulnerable [0.0-1.0]
2. Fairness/Cheating (moral_fairness): Value placed on justice, reciprocity, and proportionality [0.0-1.0]
3. Loyalty/Betrayal (moral_loyalty): Value placed on group allegiance, patriotism, self-sacrifice [0.0-1.0]
4. Authority/Subversion (moral_authority): Value placed on social hierarchy, deference, tradition [0.0-1.0]
5. Sanctity/Degradation (moral_sanctity): Value placed on purity, sacredness, bodily integrity [0.0-1.0]
6. Liberty/Oppression (moral_liberty): Value placed on individual freedom, resistance to domination [0.0-1.0]

Look for: Acts of compassion (care), reactions to injustice (fairness), group identification (loyalty), deference to hierarchy (authority), purity concerns (sanctity), resistance to domination (liberty).

Respond with JSON only:
{"moral_care": 0.0, "moral_fairness": 0.0, "moral_loyalty": 0.0, "moral_authority": 0.0, "moral_sanctity": 0.0, "moral_liberty": 0.0, "evidence": {"care": "...", "fairness": "...", "loyalty": "...", "authority": "...", "sanctity": "...", "liberty": "..."}}"""

DEFENSE_MECHANISMS_PROMPT = """You are a clinical psychologist analysing a biographical subject's defense mechanisms using Vaillant's hierarchy (Vaillant 1977).

Identify the subject's PRIMARY defense mechanism, any SECONDARY mechanisms, and the overall maturity level.

Vaillant hierarchy (from least to most adaptive):
- Pathological: denial, distortion, delusional projection
- Immature: acting out, passive aggression, projection, fantasy, somatization
- Neurotic: intellectualization, repression, displacement, reaction formation, dissociation
- Mature: sublimation, humour, altruism, suppression, anticipation

Respond with JSON only:
{"primary": "sublimation", "secondary": ["humour", "intellectualization"], "maturity": "mature", "evidence": {"primary": "evidence for primary mechanism...", "secondary": "evidence for secondary mechanisms..."}}"""

DECISION_MAKING_PROMPT = """You are a behavioural economist analysing a biographical subject's decision-making profile.

Assess from biographical evidence:
1. Risk attitude — how the subject responds to potential gains vs losses
2. Temporal discounting — how much the subject discounts future rewards

Risk dimensions [0.0-1.0]:
- risk_gains: willingness to take risks for potential gains (0=avoids all risk, 1=aggressive risk-seeking)
- risk_losses: sensitivity to potential losses (0=loss-insensitive, 1=extremely loss-averse)
- loss_aversion: ratio of loss sensitivity to gain sensitivity (0=symmetric, 1=strongly loss-averse)

Temporal discounting [0.0-1.0]:
- temporal_discount_rate: overall tendency to prefer immediate over future rewards (0=patient, 1=impulsive)
- domain_rates: per-domain rates where relevant (e.g., {"art": 0.1, "health": 0.6, "relationships": 0.3})

Respond with JSON only:
{"risk_gains": 0.0, "risk_losses": 0.0, "loss_aversion": 0.0, "temporal_discount_rate": 0.0, "domain_rates": {}, "evidence": {"risk": "...", "temporal": "..."}}"""

AFFINITY_PROFILE_PROMPT = """You are a motivational psychologist analysing a biographical subject's domain affinities and reward profile.

Assess from biographical evidence:
1. Domain affinities — how strongly the subject is drawn to each life domain [0.0-1.0]
2. Reward profile — personality-level reward processing dimensions [0.0-1.0]

For affinities, use the domains present in the subject's life. Common domains include:
art, music, literature, science, politics, religion, family, romance, medicine, nature, travel, education, social-activism, sport, craftsmanship, philosophy

Reward profile dimensions:
- reward_sensitivity: how strongly the subject responds to positive outcomes (0=muted, 1=intense)
- reward_dependence: how much behaviour is driven by reward-seeking (0=intrinsic, 1=reward-dependent)
- reward_persistence: how long the subject pursues a reward despite obstacles (0=gives up quickly, 1=relentless)

Respond with JSON only:
{"affinities": {"domain": 0.0, ...}, "reward_sensitivity": 0.0, "reward_dependence": 0.0, "reward_persistence": 0.0, "evidence": {"affinities": "...", "reward": "..."}}"""


def build_corpus_summary(enriched):
    """Build a text summary of the full corpus for subject-level assessment."""
    lines = []
    for mem in enriched.get('memories', []):
        text = mem.get('text', '')
        if text:
            lines.append(text)
    return '\n---\n'.join(lines[:100])


def extract_dimension(client, prompt, corpus_summary, dimension_name):
    """Extract a single subject-level dimension."""
    try:
        response = client.messages.create(
            model=model_id(),
            max_tokens=2048,
            system=prompt,
            messages=[{'role': 'user', 'content': corpus_summary}],
        )
        text = response.content[0].text
        start = text.find('{')
        end = text.rfind('}') + 1
        if start >= 0 and end > start:
            return json.loads(text[start:end])
    except Exception as e:
        print(f"  Warning: {dimension_name} extraction failed: {e}", file=sys.stderr)
    return None


def main():
    parser = argparse.ArgumentParser(description='Phase 3: subject-level profile extraction')
    parser.add_argument('enriched', help='Path to enriched corpus JSON')
    parser.add_argument('-o', '--output', required=True, help='Output path')
    args = parser.parse_args()

    client = create_client()

    with open(args.enriched, 'r') as f:
        enriched = json.load(f)

    corpus_summary = build_corpus_summary(enriched)
    result = {}

    dimensions = [
        ('moral_foundations', MORAL_FOUNDATIONS_PROMPT),
        ('defense_mechanisms', DEFENSE_MECHANISMS_PROMPT),
        ('decision_making', DECISION_MAKING_PROMPT),
        ('affinity_profile', AFFINITY_PROFILE_PROMPT),
    ]

    for name, prompt in dimensions:
        print(f"  Extracting {name}...")
        data = extract_dimension(client, prompt, corpus_summary, name)
        if data:
            result[name] = data
        time.sleep(0.3)

    enriched['subject_profile'] = result
    atomic_write(args.output, enriched)

    print(f"\nPhase 3 subject profile complete:")
    for name in [d[0] for d in dimensions]:
        status = 'extracted' if name in result else 'FAILED'
        print(f"  {name}: {status}")
    print(f"Output: {args.output}")


if __name__ == '__main__':
    main()
