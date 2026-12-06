"""Shared LLM utilities for the extraction pipeline.

Provides retry logic, robust JSON parsing, and extraction reporting
across all LLM-calling scripts.
"""

import json
import sys
import time


def call_llm_with_retry(client, model, system, user_prompt,
                        max_tokens=2048, retries=3, delay=2.0):
    """Call the LLM with exponential backoff on transient failures.

    Retries on rate limits, timeouts, and connection errors.
    Raises on permanent failures (auth, invalid request).
    """
    import anthropic

    permanent_errors = (
        anthropic.AuthenticationError,
        anthropic.BadRequestError,
        anthropic.PermissionDeniedError,
    )

    last_error = None
    for attempt in range(retries + 1):
        try:
            response = client.messages.create(
                model=model,
                max_tokens=max_tokens,
                system=system,
                messages=[{'role': 'user', 'content': user_prompt}],
            )
            return response.content[0].text
        except permanent_errors:
            raise
        except Exception as e:
            last_error = e
            if attempt < retries:
                wait = delay * (2 ** attempt)
                print(f"    Retry {attempt + 1}/{retries} after {wait:.1f}s: {e}",
                      file=sys.stderr)
                time.sleep(wait)

    raise last_error


def parse_json_response(text):
    """Extract the first valid JSON object from an LLM response.

    Handles text before/after the JSON, multiple JSON objects,
    and malformed trailing content. Returns the first object
    containing 'merge_groups', 'verdicts', 'entities', 'edges',
    'memories', 'enrichments', 'new_entities', 'cultural_contexts',
    'drive_baselines', 'goal_coherence', 'reflections',
    or 'mood_snapshots'.
    """
    if not text:
        return None

    known_keys = {
        'merge_groups', 'verdicts', 'entities', 'edges', 'memories',
        'enrichments', 'new_entities', 'cultural_contexts',
        'drive_baselines', 'goal_coherence', 'reflections',
        'mood_snapshots', 'behavioural_attractors', 'cognitive_schemas',
        'disposition_profile', 'caps_patterns', 'relationship_stages',
        'relationship_bdi', 'theory_of_mind', 'relationship_cognitive_state',
        'motivation_taxonomy', 'pad', 'occ_emotions', 'sec',
        'action_tendencies', 'sub_thoughts', 'cognitive_distortions',
        'drive_impact', 'confidence', 'habituation', 'caps_inputs',
        'gaps',
        'resolutions', 'entries', 'frameworks', 'archetypes',
        'situational_profiles', 'standalone_entities', 'checks',
        'verified', 'closures',
    }

    start = text.find('{')
    if start < 0:
        return None

    depth = 0
    for i in range(start, len(text)):
        if text[i] == '{':
            depth += 1
        elif text[i] == '}':
            depth -= 1
            if depth == 0:
                try:
                    result = json.loads(text[start:i + 1])
                    if any(k in result for k in known_keys):
                        return result
                except json.JSONDecodeError:
                    pass
                start = text.find('{', i + 1)
                if start < 0:
                    return None
                depth = 0

    return None


class ExtractionReport:
    """Tracks per-passage success/failure across a pipeline run."""

    def __init__(self, stage_name):
        self.stage_name = stage_name
        self.succeeded = []
        self.failed = []
        self.warnings = []

    def record_success(self, passage_id):
        self.succeeded.append(passage_id)

    def record_failure(self, passage_id, error):
        self.failed.append((passage_id, str(error)))
        print(f"    FAILED {passage_id}: {error}", file=sys.stderr)

    def record_warning(self, passage_id, message):
        self.warnings.append((passage_id, message))

    def print_summary(self):
        total = len(self.succeeded) + len(self.failed)
        if total == 0:
            return
        print(f"\n--- {self.stage_name} Report ---")
        print(f"  Processed: {total}")
        print(f"  Succeeded: {len(self.succeeded)}")
        if self.failed:
            failed_ids = [pid for pid, _ in self.failed]
            print(f"  Failed: {len(self.failed)} ({', '.join(failed_ids)})")
        if self.warnings:
            print(f"  Warnings: {len(self.warnings)}")

    @property
    def has_failures(self):
        return len(self.failed) > 0
