"""Tests for shared LLM utilities."""

from llm_utils import parse_json_response, ExtractionReport


class TestParseJsonResponse:
    def test_entities_key(self):
        result = parse_json_response('{"entities": [{"name": "X"}]}')
        assert result is not None
        assert 'entities' in result

    def test_enrichment_key(self):
        result = parse_json_response('{"pad": {"pleasure": 0.5}, "occ_emotions": []}')
        assert result is not None
        assert 'pad' in result

    def test_drive_baselines(self):
        result = parse_json_response('{"drive_baselines": {"curiosity": 0.8}}')
        assert result is not None

    def test_gaps_key(self):
        result = parse_json_response('{"gaps": []}')
        assert result is not None

    def test_unknown_key_returns_none(self):
        result = parse_json_response('{"random_key": "value"}')
        assert result is None


class TestExtractionReport:
    def test_success_tracking(self):
        report = ExtractionReport('Test')
        report.record_success('p-001')
        report.record_success('p-002')
        assert len(report.succeeded) == 2
        assert not report.has_failures

    def test_failure_tracking(self, capsys):
        report = ExtractionReport('Test')
        report.record_success('p-001')
        report.record_failure('p-002', 'timeout')
        assert len(report.succeeded) == 1
        assert len(report.failed) == 1
        assert report.has_failures

    def test_print_summary(self, capsys):
        report = ExtractionReport('Gap Sweep')
        report.record_success('p-001')
        report.record_failure('p-002', 'timeout')
        report.print_summary()
        captured = capsys.readouterr()
        assert 'Gap Sweep' in captured.out
        assert 'Succeeded: 1' in captured.out
        assert 'Failed: 1' in captured.out
        assert 'p-002' in captured.out
