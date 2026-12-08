"""Tests for structured JSON-line event emitter."""

import json
import os
import pytest

from pipeline_events import PipelineEventEmitter


class TestPipelineEventEmitter:
    def test_creates_progress_file(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.pipeline_start('source.md', str(tmp_path), 'fixed-point', 5)
        emitter.close()
        assert os.path.exists(tmp_path / 'progress.jsonl')

    def test_pipeline_start_event(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.pipeline_start('source.md', str(tmp_path), 'fixed-point', 5)
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            event = json.loads(f.readline())
        assert event['event'] == 'pipeline_start'
        assert event['source'] == 'source.md'
        assert event['mode'] == 'fixed-point'
        assert 'ts' in event

    def test_item_lifecycle(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.item_start(1, 10, 'p-001', 'Test passage...')
        emitter.item_complete(1, 10, 'p-001', duration_ms=1234, metrics={'pad_present': True})
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            lines = f.readlines()
        start = json.loads(lines[0])
        complete = json.loads(lines[1])
        assert start['event'] == 'item_start'
        assert start['item']['index'] == 1
        assert start['item']['total'] == 10
        assert start['item']['id'] == 'p-001'
        assert complete['event'] == 'item_complete'
        assert complete['duration_ms'] == 1234
        assert complete['metrics']['pad_present'] is True

    def test_item_error_event(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.item_error(5, 10, 'p-005', 'NoneResponseError', 'LLM returned None', retryable=True)
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            event = json.loads(f.readline())
        assert event['event'] == 'item_error'
        assert event['error']['error_class'] == 'NoneResponseError'
        assert event['error']['retryable'] is True

    def test_item_retry_event(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.item_retry(5, 10, 'p-005', attempt=2, max_attempts=3)
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            event = json.loads(f.readline())
        assert event['event'] == 'item_retry'
        assert event['retry']['attempt'] == 2
        assert event['retry']['max_attempts'] == 3

    def test_step_complete_event(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.step_complete('enrich_cognitive', total=100, successes=95, skips=3, errors=2, duration_ms=120000)
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            event = json.loads(f.readline())
        assert event['event'] == 'step_complete'
        assert event['step'] == 'enrich_cognitive'
        assert event['stats']['total'] == 100
        assert event['stats']['errors'] == 2

    def test_item_skip_event(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.item_skip(3, 10, 'p-003', reason='already processed')
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            event = json.loads(f.readline())
        assert event['event'] == 'item_skip'
        assert event['reason'] == 'already processed'

    def test_multiple_events_append(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.pass_start(1)
        emitter.step_start('chunk', items_total=50)
        emitter.step_start('enrich', items_total=None)
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            lines = f.readlines()
        assert len(lines) == 3

    def test_converged_event(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.converged(total_passes=3)
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            event = json.loads(f.readline())
        assert event['event'] == 'converged'
        assert event['total_passes'] == 3

    def test_pipeline_complete_event(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.pipeline_complete(total_duration_ms=300000, summary={'passes': 3})
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            event = json.loads(f.readline())
        assert event['event'] == 'pipeline_complete'
        assert event['total_duration_ms'] == 300000
        assert event['summary']['passes'] == 3

    def test_pipeline_error_event(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        emitter.pipeline_error('RuntimeError', 'something broke', last_step='enrich')
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            event = json.loads(f.readline())
        assert event['event'] == 'pipeline_error'
        assert event['error_class'] == 'RuntimeError'
        assert event['last_step'] == 'enrich'

    def test_label_truncated_to_80_chars(self, tmp_path):
        emitter = PipelineEventEmitter(str(tmp_path))
        long_label = 'x' * 200
        emitter.item_start(1, 1, 'p-001', long_label)
        emitter.close()
        with open(tmp_path / 'progress.jsonl') as f:
            event = json.loads(f.readline())
        assert len(event['item']['label']) == 80
