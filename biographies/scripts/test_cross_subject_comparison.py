"""Tests for cross-subject comparison script."""

import json
import pytest
from pathlib import Path

from cross_subject_comparison import extract_subject_metrics, build_comparison_matrix


def _make_biography(tmpdir: Path, subject: str, word_count: int) -> None:
    subj_dir = tmpdir / subject
    subj_dir.mkdir(parents=True, exist_ok=True)
    (subj_dir / "biography.md").write_text(" ".join(["word"] * word_count))


def _make_passages(tmpdir: Path, subject: str, count: int) -> None:
    corpus = tmpdir / subject / "corpus"
    corpus.mkdir(parents=True, exist_ok=True)
    passages = {"stats": {}, "passages": [{"id": i} for i in range(count)]}
    (corpus / "passages.json").write_text(json.dumps(passages))


def _make_structure(tmpdir: Path, subject: str, entities: int, edges: int, memories: int) -> None:
    corpus = tmpdir / subject / "corpus"
    corpus.mkdir(parents=True, exist_ok=True)
    data = {
        "entities": [{"id": i} for i in range(entities)],
        "edges": [{"id": i} for i in range(edges)],
        "memories": [{"id": i} for i in range(memories)],
        "stats": {},
    }
    (corpus / "structure.json").write_text(json.dumps(data))


def _make_enriched(tmpdir: Path, subject: str, memories: list[dict]) -> None:
    corpus = tmpdir / subject / "corpus"
    corpus.mkdir(parents=True, exist_ok=True)
    data = {"stats": {}, "entities": [], "edges": [], "memories": memories,
            "entity_enrichments": {}, "phase2b_reflections": [],
            "phase2b_mood_snapshots": [], "personality_profile": {},
            "subject_profile": {}}
    (corpus / "enriched.json").write_text(json.dumps(data))


def _make_engram(tmpdir: Path, subject: str, nodes: int, edges: int, memories: int) -> None:
    subj_dir = tmpdir / subject
    subj_dir.mkdir(parents=True, exist_ok=True)
    data = {
        "nodes": [{"id": i, "subgraph_type": "goal" if i < 5 else "person"} for i in range(nodes)],
        "edges": [{"id": i} for i in range(edges)],
        "memories": [{"text": f"memory {i}", "domain": "experience"} for i in range(memories)],
    }
    (subj_dir / "engram.json").write_text(json.dumps(data))


def _make_full_subject(tmpdir: Path, subject: str) -> None:
    _make_biography(tmpdir, subject, 10000)
    _make_passages(tmpdir, subject, 20)
    _make_structure(tmpdir, subject, 300, 600, 200)
    enriched_mems = [
        {
            "text": f"Memory about {subject}",
            "domain": "experience",
            "cognitive": {
                "pad": {"pleasure": 0.5, "arousal": 0.3, "dominance": 0.4},
                "occ_emotions": [{"type": "joy"}],
                "sec": {"novelty": 0.5},
                "action_tendencies": [{"type": "approach"}],
                "drive_impact": {"curiosity": 0.5, "affiliation": 0.3, "competence": 0.2},
                "caps_inputs": {"field1": 1, "field2": 1, "field3": 1},
                "goal_impacts": [{"goal": "g1", "status": "active"}],
                "sub_thoughts": [{"type": "reflection", "text": "r1"},
                                 {"type": "doubt", "text": "d1"},
                                 {"type": "resolve", "text": "r2"}],
                "cognitive_distortions": [{"type": "overgeneralisation"}],
                "habituation": {"novelty": "novel"},
            },
        }
        for _ in range(50)
    ]
    _make_enriched(tmpdir, subject, enriched_mems)
    _make_engram(tmpdir, subject, 100, 300, 50)


class TestExtractSubjectMetrics:
    def test_single_subject_correct_counts(self, tmp_path):
        _make_full_subject(tmp_path, "test-subject")
        metrics = extract_subject_metrics(str(tmp_path))
        assert "test-subject" in metrics
        m = metrics["test-subject"]
        assert m["authoring"]["word_count"] == 10000
        assert m["authoring"]["passage_count"] == 20
        assert m["extraction"]["entity_count"] == 300
        assert m["extraction"]["edge_count"] == 600
        assert m["extraction"]["memory_count"] == 200
        assert m["assembly"]["node_count"] == 100
        assert m["assembly"]["edge_count"] == 300
        assert m["assembly"]["memory_count"] == 50

    def test_missing_intermediate_skips_gracefully(self, tmp_path):
        subj = tmp_path / "incomplete-subject"
        subj.mkdir()
        (subj / "biography.md").write_text("short bio")
        metrics = extract_subject_metrics(str(tmp_path))
        assert "incomplete-subject" not in metrics

    def test_multiple_subjects(self, tmp_path):
        _make_full_subject(tmp_path, "subject-a")
        _make_full_subject(tmp_path, "subject-b")
        metrics = extract_subject_metrics(str(tmp_path))
        assert len(metrics) == 2
        assert "subject-a" in metrics
        assert "subject-b" in metrics

    def test_enrichment_metrics_extracted(self, tmp_path):
        _make_full_subject(tmp_path, "test-subject")
        metrics = extract_subject_metrics(str(tmp_path))
        e = metrics["test-subject"]["enrichment"]
        assert e["total_experience"] == 50
        assert e["with_pad"] == 50
        assert e["pad_pct"] == 1.0
        assert e["occ_type_count"] == 1
        assert e["with_caps"] == 50
        assert e["with_drives"] == 50
        assert e["sub_thought_types"] == 3
        assert e["distortion_types"] == 1


class TestBuildComparisonMatrix:
    def test_tier_aggregation(self, tmp_path):
        _make_full_subject(tmp_path, "subject-a")
        _make_full_subject(tmp_path, "subject-b")
        metrics = extract_subject_metrics(str(tmp_path))
        tiers = {"high": ["subject-a"], "low": ["subject-b"]}
        matrix = build_comparison_matrix(metrics, tiers)
        assert "high" in matrix["tier_aggregates"]
        assert "low" in matrix["tier_aggregates"]
        assert matrix["tier_aggregates"]["high"]["mean"]["authoring"]["word_count"] == 10000

    def test_missing_subject_in_tier_skipped(self, tmp_path):
        _make_full_subject(tmp_path, "subject-a")
        metrics = extract_subject_metrics(str(tmp_path))
        tiers = {"high": ["subject-a", "nonexistent"]}
        matrix = build_comparison_matrix(metrics, tiers)
        assert matrix["tier_aggregates"]["high"]["count"] == 1


class TestOutputSchema:
    def test_matrix_has_required_keys(self, tmp_path):
        _make_full_subject(tmp_path, "subject-a")
        metrics = extract_subject_metrics(str(tmp_path))
        tiers = {"high": ["subject-a"]}
        matrix = build_comparison_matrix(metrics, tiers)
        assert "tiers" in matrix
        assert "per_subject" in matrix
        assert "tier_aggregates" in matrix
        agg = matrix["tier_aggregates"]["high"]
        assert "count" in agg
        assert "mean" in agg
        for stage in ["authoring", "extraction", "enrichment", "assembly"]:
            assert stage in agg["mean"]
