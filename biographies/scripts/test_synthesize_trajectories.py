"""Tests for synthesize_trajectories.py."""

import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from synthesize_trajectories import (
    synthesize_habituation,
    synthesize_defense_patterns,
    synthesize_belief_evolution,
    synthesize_relationship_trajectories,
    synthesize_tom_development,
    synthesize_all,
    _parse_year,
    _trend,
)


def _exp_memory(**kwargs):
    m = {"domain": "experience", "text": kwargs.pop("text", "A test memory.")}
    m.update(kwargs)
    return m


class TestParseYear(unittest.TestCase):
    def test_simple_year(self):
        self.assertEqual(_parse_year("1929"), 1929)

    def test_year_range(self):
        self.assertEqual(_parse_year("1925-1926"), 1925)

    def test_month_year(self):
        self.assertEqual(_parse_year("March 1939"), 1939)

    def test_no_year(self):
        self.assertIsNone(_parse_year("unknown"))

    def test_empty(self):
        self.assertIsNone(_parse_year(""))


class TestTrend(unittest.TestCase):
    def test_increasing(self):
        self.assertEqual(_trend([0.1, 0.2, 0.5, 0.8]), "increasing")

    def test_decreasing(self):
        self.assertEqual(_trend([0.8, 0.7, 0.3, 0.1]), "decreasing")

    def test_stable(self):
        self.assertEqual(_trend([0.5, 0.5, 0.5, 0.5]), "stable")

    def test_insufficient(self):
        self.assertEqual(_trend([0.5]), "insufficient_data")


class TestHabituation(unittest.TestCase):
    def test_detects_trajectory_across_entity(self):
        mems = [
            _exp_memory(period="1920", related_entities=["Paris"],
                        habituation={"novelty": "novel", "habituation_score": 1.0}),
            _exp_memory(period="1925", related_entities=["Paris"],
                        habituation={"novelty": "familiar", "habituation_score": 0.5}),
            _exp_memory(period="1930", related_entities=["Paris"],
                        habituation={"novelty": "habituated", "habituation_score": 0.1}),
        ]
        result = synthesize_habituation(mems)
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0]["stimulus"], "paris")
        self.assertEqual(result[0]["direction"], "habituating")
        self.assertEqual(len(result[0]["points"]), 3)

    def test_no_trajectory_when_all_same(self):
        mems = [
            _exp_memory(period="1920", related_entities=["Paris"],
                        habituation={"novelty": "novel", "habituation_score": 1.0}),
            _exp_memory(period="1925", related_entities=["Paris"],
                        habituation={"novelty": "novel", "habituation_score": 0.9}),
        ]
        result = synthesize_habituation(mems)
        self.assertEqual(len(result), 0)

    def test_ignores_subject_entity(self):
        mems = [
            _exp_memory(period="1920", subject="Frida", related_entities=["Frida"],
                        habituation={"novelty": "novel", "habituation_score": 1.0}),
            _exp_memory(period="1925", subject="Frida", related_entities=["Frida"],
                        habituation={"novelty": "familiar", "habituation_score": 0.5}),
        ]
        result = synthesize_habituation(mems)
        self.assertEqual(len(result), 0)


class TestDefensePatterns(unittest.TestCase):
    def test_detects_recurring_defense(self):
        mems = [
            _exp_memory(period="1925", defense_mechanisms=[
                {"type": "sublimation", "strength": 0.8, "trigger": "pain",
                 "protected_from": "despair"}]),
            _exp_memory(period="1930", defense_mechanisms=[
                {"type": "sublimation", "strength": 0.9, "trigger": "loss",
                 "protected_from": "grief"}]),
            _exp_memory(period="1935", defense_mechanisms=[
                {"type": "sublimation", "strength": 0.7, "trigger": "betrayal",
                 "protected_from": "rage"}]),
        ]
        result = synthesize_defense_patterns(mems)
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0]["defense_type"], "sublimation")
        self.assertEqual(result[0]["occurrences"], 3)
        self.assertIn("pain", result[0]["triggers"])

    def test_no_pattern_for_single_occurrence(self):
        mems = [
            _exp_memory(defense_mechanisms=[
                {"type": "denial", "strength": 0.5, "trigger": "shock",
                 "protected_from": "reality"}]),
        ]
        result = synthesize_defense_patterns(mems)
        self.assertEqual(len(result), 0)


class TestBeliefEvolution(unittest.TestCase):
    def test_tracks_belief_across_extraction_and_entrenchment(self):
        mems = [
            _exp_memory(period="1920", belief_extraction={
                "beliefs": [{"text": "Art requires suffering",
                             "cognitive_kind": "core-belief", "confidence": 0.6}]}),
            _exp_memory(period="1930", belief_entrenchment={
                "belief": "Art requires suffering",
                "direction": "reinforced", "resistance": 0.8}),
        ]
        result = synthesize_belief_evolution(mems)
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0]["evolution"], "reinforced")

    def test_no_evolution_for_single_mention(self):
        mems = [
            _exp_memory(belief_extraction={
                "beliefs": [{"text": "Life is suffering",
                             "cognitive_kind": "core-belief", "confidence": 0.5}]}),
        ]
        result = synthesize_belief_evolution(mems)
        self.assertEqual(len(result), 0)


class TestRelationshipTrajectories(unittest.TestCase):
    def test_builds_trajectory_from_memories(self):
        data = {"memories": [
            {"domain": "relationship", "text": "...", "period": "1929",
             "other_agent": "Diego", "quality_signal": "POSITIVE",
             "trust_trajectory": "increasing"},
            {"domain": "relationship", "text": "...", "period": "1935",
             "other_agent": "Diego", "quality_signal": "NEGATIVE",
             "trust_trajectory": "decreasing"},
        ]}
        result = synthesize_relationship_trajectories(data)
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0]["other_agent"], "Diego")
        self.assertEqual(result[0]["interactions"], 2)

    def test_no_trajectory_for_single_interaction(self):
        data = {"memories": [
            {"domain": "relationship", "text": "...", "period": "1929",
             "other_agent": "Diego", "quality_signal": "POSITIVE"},
        ]}
        result = synthesize_relationship_trajectories(data)
        self.assertEqual(len(result), 0)


class TestTomDevelopment(unittest.TestCase):
    def test_tracks_attribution_accuracy(self):
        mems = [
            _exp_memory(period="1920", theory_of_mind=[
                {"target": "Diego", "attribution": "He's loyal",
                 "accuracy": "inaccurate", "confidence": 0.8}]),
            _exp_memory(period="1935", theory_of_mind=[
                {"target": "Diego", "attribution": "He'll betray again",
                 "accuracy": "accurate", "confidence": 0.9}]),
        ]
        result = synthesize_tom_development(mems)
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0]["target"], "Diego")
        self.assertEqual(result[0]["attributions"], 2)

    def test_no_development_for_single_attribution(self):
        mems = [
            _exp_memory(theory_of_mind=[
                {"target": "Diego", "attribution": "He cares",
                 "accuracy": "accurate", "confidence": 0.7}]),
        ]
        result = synthesize_tom_development(mems)
        self.assertEqual(len(result), 0)


class TestSynthesizeAll(unittest.TestCase):
    def test_summary_counts(self):
        data = {"memories": [_exp_memory() for _ in range(5)]}
        result = synthesize_all(data)
        self.assertIn("summary", result)
        self.assertEqual(result["summary"]["total"], 0)
        for key in ("habituation", "defense_patterns", "belief_evolution",
                     "relationship_trajectories", "theory_of_mind"):
            self.assertIn(key, result)


if __name__ == "__main__":
    unittest.main()
