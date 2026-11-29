package io.casehub.neocortex.memory.cbr;

import io.casehub.platform.api.path.Path;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * What a CBR record store holds for one tenant, as plain values: the save-point form of a store
 * (see {@code io.casehub.neocortex.cognitive.world.Snapshottable}). Cases are in storage order (the
 * order retrieval visits them, which breaks ties between equal scores); superseded cases are
 * included with their supersession state, and each case carries its current outcome and confidence
 * inside its record. Schemas are store-wide, ordered by case type.
 *
 * <p>{@link CbrRecord}, {@link FeatureValue} and {@link FeatureField} are open or sealed hierarchies;
 * written to JSON they need type information, which the world save point's JSON setup adds.
 *
 * @param idPosition how many ids the store's {@code SequenceIdSource} had handed out, or null when
 *                   the store mints random ids
 */
public record CbrStoreSnapshot(String tenantId, Long idPosition, List<CbrRecordSchema> schemas, List<Case> cases) {

    public CbrStoreSnapshot {
        Objects.requireNonNull(tenantId, "tenantId");
        schemas = List.copyOf(schemas);
        cases = List.copyOf(cases);
    }

    /**
     * One stored case. {@code id} is the store's internal id; {@code caseId} is the id callers use.
     */
    public record Case(String id, CbrRecord record, String caseType, String subjectId, String domain, String caseId,
                       Instant storedAt, Instant lastOutcomeAt, Instant supersededAt, String supersedingCaseId,
                       String supersessionReason, Path scope, Instant reinstatedAt) {}
}
