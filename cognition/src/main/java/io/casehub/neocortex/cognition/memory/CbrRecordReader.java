package io.casehub.neocortex.cognition.memory;

import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.cbr.CbrMatch;
import io.casehub.neocortex.memory.cbr.CbrRecord;

import java.time.Instant;
import java.util.function.Predicate;

/**
 * Something that reads CBR records, described by which records it can still retrieve. CBR-record hygiene
 * ({@link MemoryHygieneOrchestratorImpl} over a {@code CbrRecordStore}) neither evicts nor merges away a
 * record that a reader registered with it can still retrieve: the rule experience hygiene applies to
 * experience memories ({@link ExperienceReader}).
 *
 * <p>Unlike an experience reader, a CBR reader that retrieves by similarity cannot be left out: experiences
 * are read through windows and cursors and a similarity search over them is a search of whatever is kept, but
 * most CBR readers are nothing but a similarity or feature query with no bound on age, so any record of their
 * case type is one they can still retrieve. Such a reader holds every record of what it reads
 * ({@link CbrRecordReaders#everyRecord}).
 */
public interface CbrRecordReader {

    /** For the record: which component this is. */
    String name();

    /** Whether this reader reads records of this domain and case type at all. */
    boolean reads(MemoryDomain domain, String caseType);

    /**
     * For one hygiene pass over {@code tenantId} at {@code now}: whether this reader can still retrieve a
     * record of a domain and case type it {@link #reads}.
     */
    Predicate<CbrMatch<CbrRecord>> canStillRetrieve(String tenantId, Instant now);
}
