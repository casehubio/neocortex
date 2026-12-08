"""Defensive utilities for LLM pipeline scripts.

The root cause of pipeline crashes is explicit None in LLM-returned dicts.
dict.get(key, default) does NOT protect against explicit None — it only
provides a default when the key is ABSENT. These utilities also handle
type mismatches (dict where list expected, list where dict expected).
"""


def safe_list(data, key):
    val = data.get(key) if isinstance(data, dict) else None
    if isinstance(val, list):
        return val
    if isinstance(val, dict):
        return [val]
    return []


def safe_dict(data, key):
    val = data.get(key) if isinstance(data, dict) else None
    return val if isinstance(val, dict) else {}


def safe_str(data, key, default=''):
    val = data.get(key) if isinstance(data, dict) else None
    return val if isinstance(val, str) and val else default
