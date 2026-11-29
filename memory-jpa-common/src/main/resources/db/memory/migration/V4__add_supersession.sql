-- Supersession (CaseMemoryStore.supersede / reinstate). A superseded row keeps every other column;
-- default query and scan exclude rows with superseded_at set. The stores write these times from the
-- JVM clock (Instant.now()), not the database clock.
ALTER TABLE memory_entry ADD COLUMN superseded_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE memory_entry ADD COLUMN superseding_memory_id VARCHAR(36);
ALTER TABLE memory_entry ADD COLUMN supersession_reason TEXT;
ALTER TABLE memory_entry ADD COLUMN reinstated_at TIMESTAMP WITH TIME ZONE;
CREATE INDEX memory_entry_superseded_idx ON memory_entry (tenant_id, domain, superseded_at);
