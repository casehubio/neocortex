-- Supersession (CaseMemoryStore.supersede / reinstate). A superseded row keeps every other column;
-- default query and scan exclude rows with superseded_at set. Times are ISO-8601 truncated to millis,
-- like created_at, from the JVM clock (Instant.now()), not the database clock.
ALTER TABLE memory_entry ADD COLUMN superseded_at TEXT;
ALTER TABLE memory_entry ADD COLUMN superseding_memory_id TEXT;
ALTER TABLE memory_entry ADD COLUMN supersession_reason TEXT;
ALTER TABLE memory_entry ADD COLUMN reinstated_at TEXT;

CREATE INDEX IF NOT EXISTS memory_entry_superseded_idx
    ON memory_entry (tenant_id, domain, superseded_at);
