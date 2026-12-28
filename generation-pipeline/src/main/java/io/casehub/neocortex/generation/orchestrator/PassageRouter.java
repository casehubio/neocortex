package io.casehub.neocortex.generation.orchestrator;

import io.casehub.neocortex.generation.Passage;
import io.casehub.neocortex.generation.PeriodSpec;

import java.time.ZoneOffset;
import java.util.List;

public class PassageRouter {

    public static List<Passage> forPeriod(List<Passage> all, PeriodSpec period) {
        return all.stream().filter(p -> {
            if (p.dateHint() == null) return true;
            var date = p.dateHint().atZone(ZoneOffset.UTC).toLocalDate();
            return !date.isBefore(period.start()) && !date.isAfter(period.end());
        }).toList();
    }

    public static List<Passage> forItem(List<Passage> all,
                                        List<String> entityNames,
                                        List<String> aliases) {
        if (entityNames.isEmpty() && aliases.isEmpty()) return List.of();
        return all.stream().filter(p ->
                entityNames.stream().anyMatch(n -> p.text().contains(n)) ||
                        aliases.stream().anyMatch(a -> p.text().contains(a))
        ).toList();
    }
}
