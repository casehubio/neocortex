package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.bioml.BiomlBlock;
import io.casehub.neocortex.generation.bioml.BiomlDocument;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ReferenceValidator {

    public static List<UnresolvedRef> validate(BiomlDocument doc,
                                               Set<String> inventoryEntityIds,
                                               Set<String> eventIds,
                                               Set<String> periodIds) {
        var unresolved = new ArrayList<UnresolvedRef>();

        for (BiomlBlock.Period period : doc.periods()) {
            for (BiomlBlock.Event event : period.events()) {
                for (BiomlBlock.Participant participant : event.participants()) {
                    if (!inventoryEntityIds.contains(participant.entityRef())) {
                        unresolved.add(new UnresolvedRef("entity",
                                participant.entityRef(),
                                "event " + event.id() + " participant"));
                    }
                }
            }
        }

        for (BiomlBlock.Cognitive entry : doc.cognitiveEntries()) {
            if (!entry.holder().isBlank() && !inventoryEntityIds.contains(entry.holder())) {
                unresolved.add(new UnresolvedRef("entity",
                        entry.holder(),
                        entry.kind() + " " + entry.id() + " holder"));
            }

            for (BiomlBlock.Period period : entry.periods()) {
                if (!periodIds.contains(period.id())) {
                    unresolved.add(new UnresolvedRef("period",
                            period.id(),
                            entry.kind() + " " + entry.id() + " period ref"));
                }
            }
        }

        return unresolved;
    }
}
