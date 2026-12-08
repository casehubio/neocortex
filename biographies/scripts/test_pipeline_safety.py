"""Tests for pipeline safety utilities — defensive None-handling."""

import pytest
from pipeline_safety import safe_list, safe_dict, safe_str


class TestSafeList:
    def test_key_present_with_list(self):
        assert safe_list({'a': [1, 2]}, 'a') == [1, 2]

    def test_key_absent(self):
        assert safe_list({}, 'a') == []

    def test_key_present_but_none(self):
        assert safe_list({'a': None}, 'a') == []

    def test_key_present_but_false(self):
        assert safe_list({'a': False}, 'a') == []

    def test_key_present_empty_list(self):
        assert safe_list({'a': []}, 'a') == []

    def test_dict_value_wrapped_in_list(self):
        assert safe_list({'a': {'x': 1}}, 'a') == [{'x': 1}]

    def test_data_not_a_dict(self):
        assert safe_list("not a dict", 'a') == []

    def test_data_is_none(self):
        assert safe_list(None, 'a') == []


class TestSafeDict:
    def test_key_present_with_dict(self):
        assert safe_dict({'a': {'x': 1}}, 'a') == {'x': 1}

    def test_key_absent(self):
        assert safe_dict({}, 'a') == {}

    def test_key_present_but_none(self):
        assert safe_dict({'a': None}, 'a') == {}

    def test_list_value_returns_empty_dict(self):
        assert safe_dict({'a': [1, 2]}, 'a') == {}

    def test_data_not_a_dict(self):
        assert safe_dict("not a dict", 'a') == {}

    def test_data_is_none(self):
        assert safe_dict(None, 'a') == {}


class TestSafeStr:
    def test_key_present(self):
        assert safe_str({'a': 'hello'}, 'a') == 'hello'

    def test_key_absent(self):
        assert safe_str({}, 'a') == ''

    def test_key_present_but_none(self):
        assert safe_str({'a': None}, 'a') == ''

    def test_custom_default(self):
        assert safe_str({'a': None}, 'a', 'fallback') == 'fallback'

    def test_data_not_a_dict(self):
        assert safe_str(None, 'a') == ''
