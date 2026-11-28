package io.casehub.neocortex.memory.cbr.runtime;

import io.casehub.neocortex.memory.cbr.CbrMatch;
import io.casehub.neocortex.memory.cbr.CbrRecord;
import io.casehub.neocortex.memory.cbr.CbrQuery;
import io.casehub.neocortex.memory.cbr.CbrRecordStore;
import io.casehub.neocortex.memory.cbr.DelegatingCbrRecordStore;
import io.casehub.neocortex.memory.cbr.TemporalDecay;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TemporalDecayCbrRecordStore extends DelegatingCbrRecordStore {

    private volatile Clock clock;

    public TemporalDecayCbrRecordStore(CbrRecordStore delegate) {
        this(delegate, Clock.systemUTC());
    }

    /** Decays scores against {@code clock} instead of the system clock (deterministic replay). */
    public TemporalDecayCbrRecordStore(CbrRecordStore delegate, Clock clock) {
        super(delegate);
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Replaces the clock; for CDI subclasses that cannot take it through the constructor. */
    public void setClock(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public <C extends CbrRecord> List<CbrMatch<C>> retrieveSimilar(
            CbrQuery query, Class<C> caseType) {
        List<CbrMatch<C>> results = delegate.retrieveSimilar(query, caseType);
        if (query.temporalDecay() == null) {
            return results;
        }
        Instant           now     = clock.instant();
        TemporalDecay     decay   = query.temporalDecay();
        List<CbrMatch<C>> decayed = new ArrayList<>(results.size());
        for (var scored : results) {
            double factor = (scored.storedAt() != null)
                    ? decay.factor(scored.storedAt(), now) : 1.0;
            double adjustedScore = scored.score() * factor;
            if (adjustedScore >= query.minSimilarity()) {
                decayed.add(scored.withScore(adjustedScore));
            }
        }
        decayed.sort((a, b) -> Double.compare(b.score(), a.score()));
        return Collections.unmodifiableList(decayed);
    }
}
