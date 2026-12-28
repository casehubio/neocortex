"""Cross-subject comparison: stage-by-stage metrics across familiarity tiers.

Usage:
    python3 cross_subject_comparison.py <biographies-dir> [-o output.json]
"""

import argparse
import json
import os
import sys

TIERS = {
    "high": ["darwin", "napoleon", "marie-curie", "margaret-thatcher", "frida-kahlo"],
    "medium": ["confucius", "frederick-douglass", "marcus-aurelius", "genghis-khan"],
    "low": ["ban-zhao", "wu-zetian"],
    "fictional": ["atticus-finch", "hermione-granger", "jean-luc-picard"],
}

TIER_ORDER = ["high", "medium", "low", "fictional"]


def _load_json(path: str) -> dict | None:
    try:
        with open(path) as f:
            return json.load(f)
    except (FileNotFoundError, json.JSONDecodeError):
        return None


def _word_count(path: str) -> int:
    try:
        with open(path) as f:
            return len(f.read().split())
    except FileNotFoundError:
        return 0


def _count_enrichment_features(memories: list[dict]) -> dict:
    experience = [m for m in memories if m.get("domain") == "experience"]
    total = len(experience)
    if total == 0:
        return {"total_experience": 0}

    with_pad = sum(1 for m in experience if m.get("cognitive", {}).get("pad"))
    occ_types = set()
    for m in experience:
        for e in m.get("cognitive", {}).get("occ_emotions", []) or []:
            occ_types.add(e.get("type", ""))
    with_caps = sum(1 for m in experience
                    if len(m.get("cognitive", {}).get("caps_inputs", {}) or {}) >= 3)
    with_drives = sum(1 for m in experience
                      if len(m.get("cognitive", {}).get("drive_impact", {}) or {}) >= 3)
    goal_count = sum(len(m.get("cognitive", {}).get("goal_impacts", []) or [])
                     for m in experience)
    sub_thought_types = set()
    for m in experience:
        for st in m.get("cognitive", {}).get("sub_thoughts", []) or []:
            sub_thought_types.add(st.get("type", ""))
    distortion_types = set()
    for m in experience:
        for cd in m.get("cognitive", {}).get("cognitive_distortions", []) or []:
            distortion_types.add(cd.get("type", ""))

    return {
        "total_experience": total,
        "with_pad": with_pad,
        "pad_pct": with_pad / total,
        "occ_type_count": len(occ_types - {""}),
        "with_caps": with_caps,
        "caps_pct": with_caps / total,
        "with_drives": with_drives,
        "drives_pct": with_drives / total,
        "goal_impact_count": goal_count,
        "sub_thought_types": len(sub_thought_types - {""}),
        "distortion_types": len(distortion_types - {""}),
    }


def extract_subject_metrics(biographies_dir: str) -> dict:
    result = {}

    for entry in sorted(os.listdir(biographies_dir)):
        subj_dir = os.path.join(biographies_dir, entry)
        if not os.path.isdir(subj_dir):
            continue
        engram_path = os.path.join(subj_dir, "engram.json")
        if not os.path.isfile(engram_path):
            continue
        corpus_dir = os.path.join(subj_dir, "corpus")
        if not os.path.isdir(corpus_dir):
            continue

        passages = _load_json(os.path.join(corpus_dir, "passages.json"))
        structure = _load_json(os.path.join(corpus_dir, "structure.json"))
        enriched = _load_json(os.path.join(corpus_dir, "enriched.json"))
        engram = _load_json(engram_path)

        if not all([passages, structure, enriched, engram]):
            print(f"WARNING: {entry} missing intermediates, skipping", file=sys.stderr)
            continue

        bio_words = _word_count(os.path.join(subj_dir, "biography.md"))
        passage_list = passages.get("passages", passages if isinstance(passages, list) else [])

        enrichment = _count_enrichment_features(enriched.get("memories", []))
        entity_enrichments = enriched.get("entity_enrichments", {})
        relationship_count = sum(
            1 for ee in entity_enrichments.values()
            if ee.get("relationship_bdi")
        )

        result[entry] = {
            "authoring": {
                "word_count": bio_words,
                "passage_count": len(passage_list),
            },
            "extraction": {
                "entity_count": len(structure.get("entities", [])),
                "edge_count": len(structure.get("edges", [])),
                "memory_count": len(structure.get("memories", [])),
            },
            "enrichment": enrichment | {"relationship_count": relationship_count},
            "assembly": {
                "node_count": len(engram.get("nodes", [])),
                "edge_count": len(engram.get("edges", [])),
                "memory_count": len(engram.get("memories", [])),
                "goal_count": sum(1 for n in engram.get("nodes", [])
                                  if n.get("subgraph_type") == "goal"),
            },
        }

    return result


def _mean(values: list[float | int]) -> float:
    return sum(values) / len(values) if values else 0


def _aggregate_stage(subjects_data: list[dict], stage: str) -> dict:
    if not subjects_data:
        return {}
    keys = subjects_data[0].get(stage, {}).keys()
    agg = {}
    for k in keys:
        vals = [s[stage][k] for s in subjects_data if k in s.get(stage, {})]
        if not vals:
            continue
        agg[k] = _mean(vals)
    return agg


def build_comparison_matrix(metrics: dict, tiers: dict) -> dict:
    tier_data = {}
    tier_aggregates = {}

    for tier_name, slugs in tiers.items():
        subjects_in_tier = {s: metrics[s] for s in slugs if s in metrics}
        tier_data[tier_name] = subjects_in_tier

        if subjects_in_tier:
            data_list = list(subjects_in_tier.values())
            tier_aggregates[tier_name] = {
                "count": len(subjects_in_tier),
                "mean": {
                    "authoring": _aggregate_stage(data_list, "authoring"),
                    "extraction": _aggregate_stage(data_list, "extraction"),
                    "enrichment": _aggregate_stage(data_list, "enrichment"),
                    "assembly": _aggregate_stage(data_list, "assembly"),
                },
            }

    return {
        "tiers": tiers,
        "per_subject": metrics,
        "tier_aggregates": tier_aggregates,
    }


def print_comparison(matrix: dict) -> None:
    stages = ["authoring", "extraction", "enrichment", "assembly"]
    for tier_name in TIER_ORDER:
        agg = matrix["tier_aggregates"].get(tier_name, {})
        if not agg:
            continue
        print(f"\n=== {tier_name.upper()} (n={agg['count']}) ===")
        for stage in stages:
            stage_means = agg["mean"].get(stage, {})
            if stage_means:
                parts = [f"{k}={v:.0f}" if isinstance(v, float) and v > 100
                         else f"{k}={v:.2f}" if isinstance(v, float)
                         else f"{k}={v}"
                         for k, v in stage_means.items()]
                print(f"  {stage}: {', '.join(parts)}")

        subjects = matrix["per_subject"]
        for slug in matrix["tiers"].get(tier_name, []):
            if slug in subjects:
                s = subjects[slug]
                print(f"    {slug}: bio={s['authoring']['word_count']}w "
                      f"passages={s['authoring']['passage_count']} "
                      f"struct_ent={s['extraction']['entity_count']} "
                      f"engram_mem={s['assembly']['memory_count']}")


def main():
    parser = argparse.ArgumentParser(description="Cross-subject comparison")
    parser.add_argument("biographies_dir", help="Path to biographies/ directory")
    parser.add_argument("-o", "--output", help="Output JSON path")
    args = parser.parse_args()

    metrics = extract_subject_metrics(args.biographies_dir)
    matrix = build_comparison_matrix(metrics, TIERS)
    print_comparison(matrix)

    if args.output:
        with open(args.output, "w") as f:
            json.dump(matrix, f, indent=2)
        print(f"\nWritten to {args.output}")


if __name__ == "__main__":
    main()
