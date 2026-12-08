"""Structured JSON-line event emitter for pipeline observability.

Every pipeline operation emits events to progress.jsonl (append-only).
Events are the pipeline's audit trail and a UI's data source. Each line
is a self-contained JSON object — no parsing state required.
"""

import json
import os
from datetime import datetime, timezone


class PipelineEventEmitter:
    def __init__(self, output_dir):
        self._path = os.path.join(output_dir, 'progress.jsonl')
        os.makedirs(output_dir, exist_ok=True)
        self._file = open(self._path, 'a')

    def emit(self, event, **kwargs):
        record = {
            'ts': datetime.now(timezone.utc).isoformat(),
            'event': event,
            **kwargs,
        }
        self._file.write(json.dumps(record) + '\n')
        self._file.flush()

    def pipeline_start(self, source, output_dir, mode, max_passes):
        self.emit('pipeline_start', source=source, output_dir=output_dir, mode=mode, max_passes=max_passes)

    def pass_start(self, pass_n):
        self.emit('pass_start', **{'pass': pass_n})

    def step_start(self, step, items_total=None):
        self.emit('step_start', step=step, items_total=items_total)

    def item_start(self, index, total, item_id, label):
        self.emit('item_start', item={'index': index, 'total': total, 'id': item_id, 'label': label[:80]})

    def item_complete(self, index, total, item_id, duration_ms, metrics=None):
        self.emit('item_complete', item={'index': index, 'total': total, 'id': item_id},
                  duration_ms=duration_ms, metrics=metrics or {})

    def item_skip(self, index, total, item_id, reason):
        self.emit('item_skip', item={'index': index, 'total': total, 'id': item_id}, reason=reason)

    def item_error(self, index, total, item_id, error_class, message, retryable):
        self.emit('item_error', item={'index': index, 'total': total, 'id': item_id},
                  error={'error_class': error_class, 'message': message, 'retryable': retryable})

    def item_retry(self, index, total, item_id, attempt, max_attempts):
        self.emit('item_retry', item={'index': index, 'total': total, 'id': item_id},
                  retry={'attempt': attempt, 'max_attempts': max_attempts})

    def step_complete(self, step, total, successes, skips, errors, duration_ms):
        self.emit('step_complete', step=step,
                  stats={'total': total, 'successes': successes, 'skips': skips, 'errors': errors},
                  duration_ms=duration_ms)

    def pass_complete(self, pass_n, new_memories, new_entities, new_edges):
        self.emit('pass_complete', **{'pass': pass_n},
                  new_memories=new_memories, new_entities=new_entities, new_edges=new_edges)

    def converged(self, total_passes):
        self.emit('converged', total_passes=total_passes)

    def pipeline_complete(self, total_duration_ms, summary):
        self.emit('pipeline_complete', total_duration_ms=total_duration_ms, summary=summary)

    def pipeline_error(self, error_class, message, last_step=None):
        self.emit('pipeline_error', error_class=error_class, message=message, last_step=last_step)

    def __enter__(self):
        return self

    def __exit__(self, *args):
        self.close()

    def close(self):
        if self._file and not self._file.closed:
            self._file.close()
