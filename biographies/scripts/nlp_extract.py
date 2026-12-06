#!/usr/bin/env python3
"""Step 2: Mechanical NLP extraction — entity concordance + temporal expressions.

Input:  passages.json (from chunk.py)
Output: nlp-baseline.json — entity concordance index, temporal expressions, noun chunks

Uses spaCy for NER, noun chunks, and temporal extraction.
Produces the exhaustive candidate pool that LLM passes are audited against.

Usage:
    python3 nlp_extract.py <passages.json> [--output nlp-baseline.json]
"""

import argparse
import json
import sys
from collections import defaultdict

import spacy


ENTITY_TYPE_MAP = {
    'PERSON': 'person',
    'GPE': 'place',
    'LOC': 'place',
    'FAC': 'place',
    'ORG': 'organisation',
    'DATE': 'date',
    'TIME': 'date',
    'WORK_OF_ART': 'work-of-art',
    'EVENT': 'activity',
    'NORP': 'group',
    'PRODUCT': 'project',
}


POSITIVE_WORDS = {
    'love', 'joy', 'happy', 'proud', 'grateful', 'admire', 'hope', 'triumph',
    'beautiful', 'wonderful', 'delight', 'comfort', 'tender', 'warm', 'gentle',
    'passionate', 'bold', 'brave', 'strong', 'creative', 'free', 'alive',
    'satisfied', 'peaceful', 'secure', 'confident', 'respected', 'honoured',
}
NEGATIVE_WORDS = {
    'pain', 'suffer', 'grief', 'shame', 'fear', 'anger', 'hate', 'despair',
    'bitter', 'cruel', 'violent', 'betray', 'abandon', 'reject', 'humiliate',
    'anguish', 'agony', 'torment', 'jealous', 'resentment', 'disgust',
    'lonely', 'helpless', 'hopeless', 'devastated', 'broken', 'wounded',
}

MALE_PRONOUNS = {'he', 'him', 'his', 'himself'}
FEMALE_PRONOUNS = {'she', 'her', 'hers', 'herself'}


def heuristic_coreference(doc, entities: dict) -> list[dict]:
    """Resolve pronouns to the most recently mentioned person entity.

    Simple heuristic: for each pronoun, find the nearest preceding PERSON
    entity in the same or previous sentence. ~60% accurate but better than
    no coreference at all.
    """
    persons = []
    for ent in doc.ents:
        if ent.label_ == 'PERSON':
            persons.append({
                'name': ent.text.strip(),
                'start': ent.start,
                'end': ent.end,
            })

    resolutions = []
    for token in doc:
        lower = token.text.lower()
        if lower not in MALE_PRONOUNS and lower not in FEMALE_PRONOUNS:
            continue

        best = None
        best_dist = float('inf')
        for p in persons:
            if p['end'] <= token.i:
                dist = token.i - p['end']
                if dist < best_dist:
                    best_dist = dist
                    best = p

        if best and best_dist < 50:
            resolutions.append({
                'pronoun': token.text,
                'resolved_to': best['name'],
                'token_index': token.i,
                'distance': best_dist,
                'confidence': max(0.3, 1.0 - best_dist / 50),
            })

    return resolutions


def compute_passage_sentiment(doc) -> dict:
    """Keyword-based coarse sentiment for a passage."""
    words = {token.text.lower() for token in doc if token.is_alpha}
    pos = len(words & POSITIVE_WORDS)
    neg = len(words & NEGATIVE_WORDS)
    total = pos + neg
    if total == 0:
        return {'polarity': 'neutral', 'positive_count': 0, 'negative_count': 0}
    if pos > neg * 1.5:
        polarity = 'positive'
    elif neg > pos * 1.5:
        polarity = 'negative'
    else:
        polarity = 'mixed'
    return {'polarity': polarity, 'positive_count': pos, 'negative_count': neg}


def build_concordance(passages: list[dict], nlp) -> dict:
    """Build entity concordance index from NLP analysis of all passages."""
    entities: dict[str, dict] = {}
    temporal_expressions: list[dict] = []
    all_noun_chunks: dict[str, dict] = {}
    coreference_resolutions: list[dict] = []
    passage_sentiments: dict[str, dict] = {}

    for passage in passages:
        doc = nlp(passage['text'])
        pid = passage['id']

        corefs = heuristic_coreference(doc, entities)
        for coref in corefs:
            coref['passage_id'] = pid
            key = coref['resolved_to'].lower()
            if key in entities:
                entities[key]['mentions'] += 1
                if pid not in entities[key]['passages']:
                    entities[key]['passages'].append(pid)
        coreference_resolutions.extend(corefs)

        passage_sentiments[pid] = compute_passage_sentiment(doc)

        for ent in doc.ents:
            canonical = ent.text.strip()
            if not canonical or len(canonical) < 2:
                continue

            nlp_type = ENTITY_TYPE_MAP.get(ent.label_, 'unknown')

            if ent.label_ in ('DATE', 'TIME'):
                temporal_expressions.append({
                    'text': canonical,
                    'passage_id': pid,
                    'start_char': ent.start_char + passage['start'],
                    'end_char': ent.end_char + passage['start'],
                    'label': ent.label_,
                })
                continue

            key = canonical.lower()
            if key not in entities:
                entities[key] = {
                    'canonical': canonical,
                    'type': nlp_type,
                    'spacy_label': ent.label_,
                    'mentions': 0,
                    'passages': [],
                    'aliases': set(),
                    'confidence': round(1.0 if ent.label_ in ('PERSON', 'GPE', 'DATE') else 0.8, 2),
                    'positions': [],
                }

            entry = entities[key]
            entry['mentions'] += 1
            if pid not in entry['passages']:
                entry['passages'].append(pid)
            entry['aliases'].add(canonical)
            entry['positions'].append({
                'passage_id': pid,
                'start_char': ent.start_char + passage['start'],
                'end_char': ent.end_char + passage['start'],
            })

        for chunk in doc.noun_chunks:
            chunk_text = chunk.text.strip()
            if len(chunk_text) < 3:
                continue
            chunk_key = chunk_text.lower()
            if chunk_key not in all_noun_chunks:
                all_noun_chunks[chunk_key] = {
                    'text': chunk_text,
                    'mentions': 0,
                    'passages': [],
                }
            nc = all_noun_chunks[chunk_key]
            nc['mentions'] += 1
            if pid not in nc['passages']:
                nc['passages'].append(pid)

    for e in entities.values():
        e['aliases'] = sorted(e['aliases'])

    return {
        'entities': entities,
        'temporal_expressions': temporal_expressions,
        'noun_chunks': all_noun_chunks,
        'coreference_resolutions': coreference_resolutions,
        'passage_sentiments': passage_sentiments,
    }


def compute_depth_tiers(entities: dict) -> dict:
    """Assign depth tiers based on percentile ranking of prominence score."""
    if not entities:
        return {}

    scored = []
    for key, e in entities.items():
        prominence = e['mentions'] + len(e['passages']) * 2
        scored.append((key, prominence))

    scored.sort(key=lambda x: x[1], reverse=True)
    total = len(scored)

    tiers = {}
    for i, (key, score) in enumerate(scored):
        percentile = i / total
        if percentile < 0.15:
            tier = 'central'
        elif percentile < 0.50:
            tier = 'supporting'
        else:
            tier = 'peripheral'
        tiers[key] = tier
        entities[key]['depth_tier'] = tier
        entities[key]['prominence_score'] = score

    return tiers


def build_gap_template(entities: dict) -> list[dict]:
    """Create a gap report template — to be filled after LLM passes."""
    return [
        {
            'entity': e['canonical'],
            'nlp_type': e['type'],
            'mentions': e['mentions'],
            'depth_tier': e.get('depth_tier', 'unknown'),
            'llm_status': 'pending',
            'mindmap_node_id': None,
            'notes': '',
        }
        for e in sorted(entities.values(), key=lambda x: x['mentions'], reverse=True)
    ]


def main():
    parser = argparse.ArgumentParser(description='NLP entity extraction and concordance')
    parser.add_argument('passages', help='Path to passages.json from chunk.py')
    parser.add_argument('--output', '-o', default='nlp-baseline.json', help='Output JSON file')
    parser.add_argument('--model', '-m', default='en_core_web_lg', help='spaCy model name (lg preferred for accuracy)')
    args = parser.parse_args()

    model_name = args.model
    try:
        nlp = spacy.load(model_name)
    except OSError:
        if model_name == 'en_core_web_lg':
            print(f"  en_core_web_lg not installed, falling back to en_core_web_sm", file=sys.stderr)
            model_name = 'en_core_web_sm'
            nlp = spacy.load(model_name)
        else:
            raise
    print(f"Loading spaCy model: {model_name}")

    with open(args.passages, 'r') as f:
        data = json.load(f)

    passages = data['passages']
    print(f"Processing {len(passages)} passages...")

    result = build_concordance(passages, nlp)
    compute_depth_tiers(result['entities'])
    gap_template = build_gap_template(result['entities'])

    entity_list = sorted(result['entities'].values(), key=lambda x: x['mentions'], reverse=True)
    type_counts = defaultdict(int)
    tier_counts = defaultdict(int)
    for e in entity_list:
        type_counts[e['type']] += 1
        tier_counts[e.get('depth_tier', 'unknown')] += 1

    stats = {
        'total_entities': len(entity_list),
        'total_temporal': len(result['temporal_expressions']),
        'total_noun_chunks': len(result['noun_chunks']),
        'by_type': dict(type_counts),
        'by_tier': dict(tier_counts),
    }

    coref_count = len(result.get('coreference_resolutions', []))
    sentiments = result.get('passage_sentiments', {})
    sentiment_dist = defaultdict(int)
    for s in sentiments.values():
        sentiment_dist[s['polarity']] += 1
    stats['coreference_resolutions'] = coref_count
    stats['passage_sentiments'] = dict(sentiment_dist)

    output = {
        'stats': stats,
        'entities': {k: v for k, v in sorted(result['entities'].items(), key=lambda x: x[1]['mentions'], reverse=True)},
        'temporal_expressions': result['temporal_expressions'],
        'noun_chunks_top50': dict(sorted(result['noun_chunks'].items(), key=lambda x: x[1]['mentions'], reverse=True)[:50]),
        'coreference_resolutions': result.get('coreference_resolutions', []),
        'passage_sentiments': sentiments,
        'gap_template': gap_template,
    }

    with open(args.output, 'w') as f:
        json.dump(output, f, indent=2, default=str)

    print(f"\nResults:")
    print(f"  Entities: {stats['total_entities']}")
    for t, c in sorted(type_counts.items()):
        print(f"    {t}: {c}")
    print(f"  Temporal expressions: {stats['total_temporal']}")
    print(f"  Noun chunks: {stats['total_noun_chunks']}")
    print(f"  Depth tiers: {dict(tier_counts)}")
    print(f"  Coreference resolutions: {coref_count}")
    print(f"  Passage sentiments: {dict(sentiment_dist)}")
    print(f"\nOutput: {args.output}")


if __name__ == '__main__':
    main()
