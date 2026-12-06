"""Cross-memory trajectory synthesis — connects per-memory point estimates
into longitudinal trajectories.

Runs between enrichment and assembly. Reads enriched.json (or engram.json),
produces trajectories.json alongside it.

Usage:
    python3 synthesize_trajectories.py <enriched.json> -o <trajectories.json>
"""

import argparse
import json
import os
import re
import sys
from collections import defaultdict
from dataclasses import dataclass, field, asdict


def _parse_year(period: str) -> int | None:
    """Extract the earliest year from a temporal period string."""
    if not period:
        return None
    match = re.search(r'\b(1[0-9]{3}|2[0-9]{3})\b', str(period))
    return int(match.group(1)) if match else None


def _experience_memories(data: dict) -> list[dict]:
    mems = data.get("memories", [])
    return [m for m in mems if m.get("domain") == "experience"]


def _sort_by_period(memories: list[dict]) -> list[dict]:
    """Sort memories by temporal period, putting unknowns last."""
    def sort_key(m):
        year = _parse_year(m.get("period") or m.get("temporal_period") or "")
        return (year if year else 9999, m.get("text", "")[:30])
    return sorted(memories, key=sort_key)


def synthesize_habituation(memories: list[dict]) -> list[dict]:
    """Group memories by stimulus type (via habituation.echoes + entity overlap)
    and derive response trajectories."""
    trajectories = []

    entity_groups = defaultdict(list)
    for i, m in enumerate(memories):
        h = m.get("habituation")
        if not h or not isinstance(h, dict):
            continue

        entities = set(m.get("related_entities", []) + m.get("mentioned_entities", []))
        subject = m.get("subject", "")

        for entity in entities:
            if entity and entity != subject:
                entity_groups[entity.lower()].append(i)

    for entity, indices in entity_groups.items():
        if len(indices) < 2:
            continue

        group_mems = [memories[i] for i in indices]
        group_mems = _sort_by_period(group_mems)

        points = []
        for m in group_mems:
            h = m.get("habituation", {})
            novelty = h.get("novelty", "unknown")
            score = h.get("habituation_score", 0.0)
            period = m.get("period") or m.get("temporal_period") or ""
            points.append({
                "period": period,
                "novelty": novelty,
                "score": score if isinstance(score, (int, float)) else 0.0,
                "text_preview": m.get("text", "")[:80],
            })

        novelty_values = [p["novelty"] for p in points]
        has_change = len(set(novelty_values)) > 1

        if has_change:
            trajectories.append({
                "stimulus": entity,
                "trajectory_type": "habituation",
                "points": points,
                "direction": _habituation_direction(novelty_values),
                "span": f"{points[0]['period']} → {points[-1]['period']}",
            })

    return trajectories


def _habituation_direction(novelty_values: list[str]) -> str:
    order = {"novel": 2, "familiar": 1, "habituated": 0}
    vals = [order.get(v, 1) for v in novelty_values]
    if len(vals) < 2:
        return "stable"
    if vals[-1] < vals[0]:
        return "habituating"
    if vals[-1] > vals[0]:
        return "sensitizing"
    return "fluctuating"


def synthesize_defense_patterns(memories: list[dict]) -> list[dict]:
    """Group defense mechanisms by type, identify recurring patterns."""
    type_instances = defaultdict(list)

    for m in memories:
        for dm in m.get("defense_mechanisms", []):
            dm_type = dm.get("type", "")
            if not dm_type:
                continue
            period = m.get("period") or m.get("temporal_period") or ""
            type_instances[dm_type].append({
                "period": period,
                "strength": dm.get("strength", 0.0),
                "trigger": dm.get("trigger", ""),
                "protected_from": dm.get("protected_from", ""),
                "text_preview": m.get("text", "")[:80],
            })

    patterns = []
    for dm_type, instances in type_instances.items():
        if len(instances) < 2:
            continue

        instances.sort(key=lambda x: _parse_year(x["period"]) or 9999)
        triggers = list(set(i["trigger"] for i in instances if i["trigger"]))
        strengths = [i["strength"] for i in instances if isinstance(i["strength"], (int, float))]

        patterns.append({
            "defense_type": dm_type,
            "trajectory_type": "defense_pattern",
            "occurrences": len(instances),
            "triggers": triggers,
            "strength_trend": _trend(strengths),
            "avg_strength": round(sum(strengths) / len(strengths), 2) if strengths else 0.0,
            "span": f"{instances[0]['period']} → {instances[-1]['period']}",
            "instances": instances,
        })

    return patterns


def synthesize_belief_evolution(memories: list[dict]) -> list[dict]:
    """Connect belief_extraction and belief_entrenchment instances."""
    belief_map = defaultdict(list)

    for m in memories:
        be = m.get("belief_extraction")
        if be and isinstance(be, dict):
            for belief in be.get("beliefs", []):
                text = belief.get("text", "")
                if text:
                    belief_map[text.lower()].append({
                        "event": "extraction",
                        "period": m.get("period") or m.get("temporal_period") or "",
                        "confidence": belief.get("confidence", 0.0),
                        "cognitive_kind": belief.get("cognitive_kind", ""),
                        "text_preview": m.get("text", "")[:80],
                    })

        ent = m.get("belief_entrenchment")
        if ent and isinstance(ent, dict):
            belief_text = ent.get("belief", "")
            if belief_text:
                belief_map[belief_text.lower()].append({
                    "event": ent.get("direction", "unknown"),
                    "period": m.get("period") or m.get("temporal_period") or "",
                    "resistance": ent.get("resistance", 0.0),
                    "text_preview": m.get("text", "")[:80],
                })

    trajectories = []
    for belief_text, events in belief_map.items():
        if len(events) < 2:
            continue

        events.sort(key=lambda x: _parse_year(x["period"]) or 9999)

        directions = [e["event"] for e in events if e["event"] not in ("extraction", "unknown")]
        trajectory_type = "stable"
        if "revised" in directions:
            trajectory_type = "revised"
        elif "challenged" in directions:
            trajectory_type = "challenged"
        elif "reinforced" in directions:
            trajectory_type = "reinforced"

        trajectories.append({
            "belief": belief_text[:120],
            "trajectory_type": "belief_evolution",
            "evolution": trajectory_type,
            "events": events,
            "span": f"{events[0]['period']} → {events[-1]['period']}",
        })

    return trajectories


def synthesize_relationship_trajectories(data: dict) -> list[dict]:
    """Group relationship memories by other_agent, derive trust/quality trajectory."""
    all_mems = data.get("memories", [])
    agent_groups = defaultdict(list)

    for m in all_mems:
        rel = m.get("relationship")
        other = None
        quality = None
        trust = None

        if isinstance(rel, dict):
            other = rel.get("other_agent", "")
            quality = rel.get("quality_signal", "")
            trust = rel.get("trust_trajectory", "")

        if not other:
            other = m.get("other_agent", "")
        if not quality:
            quality = m.get("quality_signal", "")
        if not trust:
            trust = m.get("trust_trajectory", "")

        if other:
            period = m.get("period") or m.get("temporal_period") or ""
            agent_groups[other].append({
                "period": period,
                "quality": quality,
                "trust_trajectory": trust,
                "domain": m.get("domain", ""),
                "text_preview": m.get("text", "")[:80],
            })

    trajectories = []
    for agent, points in agent_groups.items():
        if len(points) < 2:
            continue

        points.sort(key=lambda x: _parse_year(x["period"]) or 9999)
        qualities = [p["quality"] for p in points if p["quality"]]
        trust_values = [p["trust_trajectory"] for p in points if p["trust_trajectory"]]

        overall_quality = "MIXED"
        if qualities:
            pos = qualities.count("POSITIVE")
            neg = qualities.count("NEGATIVE")
            if pos > neg * 2:
                overall_quality = "POSITIVE"
            elif neg > pos * 2:
                overall_quality = "NEGATIVE"

        overall_trust = "stable"
        if trust_values:
            if trust_values[-1] == "decreasing":
                overall_trust = "declining"
            elif trust_values[-1] == "increasing":
                overall_trust = "growing"

        trajectories.append({
            "other_agent": agent,
            "trajectory_type": "relationship",
            "interactions": len(points),
            "overall_quality": overall_quality,
            "trust_direction": overall_trust,
            "span": f"{points[0]['period']} → {points[-1]['period']}",
            "points": points,
        })

    return trajectories


def synthesize_tom_development(memories: list[dict]) -> list[dict]:
    """Track theory of mind attribution accuracy about specific people over time."""
    target_groups = defaultdict(list)

    for m in memories:
        for tom in m.get("theory_of_mind", []):
            target = tom.get("target", "")
            if not target:
                continue
            period = m.get("period") or m.get("temporal_period") or ""
            target_groups[target].append({
                "period": period,
                "attribution": tom.get("attribution", ""),
                "accuracy": tom.get("accuracy", "unknown"),
                "confidence": tom.get("confidence", 0.0),
                "text_preview": m.get("text", "")[:80],
            })

    trajectories = []
    for target, points in target_groups.items():
        if len(points) < 2:
            continue

        points.sort(key=lambda x: _parse_year(x["period"]) or 9999)
        accuracies = [p["accuracy"] for p in points if p["accuracy"] != "unknown"]
        confidences = [p["confidence"] for p in points
                       if isinstance(p["confidence"], (int, float))]

        accuracy_trend = "unknown"
        if accuracies:
            accurate_count = accuracies.count("accurate")
            inaccurate_count = accuracies.count("inaccurate")
            if accurate_count > inaccurate_count:
                accuracy_trend = "improving"
            elif inaccurate_count > accurate_count:
                accuracy_trend = "declining"
            else:
                accuracy_trend = "mixed"

        trajectories.append({
            "target": target,
            "trajectory_type": "theory_of_mind",
            "attributions": len(points),
            "accuracy_trend": accuracy_trend,
            "confidence_trend": _trend(confidences),
            "span": f"{points[0]['period']} → {points[-1]['period']}",
            "points": points,
        })

    return trajectories


def _trend(values: list[float]) -> str:
    if len(values) < 2:
        return "insufficient_data"
    first_half = values[:len(values) // 2]
    second_half = values[len(values) // 2:]
    avg_first = sum(first_half) / len(first_half) if first_half else 0
    avg_second = sum(second_half) / len(second_half) if second_half else 0
    diff = avg_second - avg_first
    if diff > 0.1:
        return "increasing"
    if diff < -0.1:
        return "decreasing"
    return "stable"


def synthesize_all(data: dict) -> dict:
    """Run all trajectory synthesis operations."""
    mems = _experience_memories(data)
    all_mems_sorted = _sort_by_period(mems)

    result = {
        "habituation": synthesize_habituation(all_mems_sorted),
        "defense_patterns": synthesize_defense_patterns(all_mems_sorted),
        "belief_evolution": synthesize_belief_evolution(all_mems_sorted),
        "relationship_trajectories": synthesize_relationship_trajectories(data),
        "theory_of_mind": synthesize_tom_development(all_mems_sorted),
    }

    result["summary"] = {
        "habituation_trajectories": len(result["habituation"]),
        "defense_patterns": len(result["defense_patterns"]),
        "belief_evolutions": len(result["belief_evolution"]),
        "relationship_trajectories": len(result["relationship_trajectories"]),
        "tom_developments": len(result["theory_of_mind"]),
        "total": sum(len(v) for v in result.values() if isinstance(v, list)),
    }

    return result


def main():
    parser = argparse.ArgumentParser(
        description="Cross-memory trajectory synthesis")
    parser.add_argument("input", help="Path to enriched.json or engram.json")
    parser.add_argument("-o", "--output", help="Output trajectories.json path")
    args = parser.parse_args()

    with open(args.input) as f:
        data = json.load(f)

    result = synthesize_all(data)

    output_path = args.output
    if not output_path:
        output_path = os.path.join(os.path.dirname(args.input), "trajectories.json")

    with open(output_path, "w") as f:
        json.dump(result, f, indent=2)

    print(f"=== Trajectory Synthesis ===")
    s = result["summary"]
    print(f"  Habituation trajectories: {s['habituation_trajectories']}")
    print(f"  Defense patterns:         {s['defense_patterns']}")
    print(f"  Belief evolutions:        {s['belief_evolutions']}")
    print(f"  Relationship trajectories: {s['relationship_trajectories']}")
    print(f"  Theory of mind:           {s['tom_developments']}")
    print(f"  Total trajectories:       {s['total']}")
    print(f"\nOutput: {output_path}")


if __name__ == "__main__":
    main()
