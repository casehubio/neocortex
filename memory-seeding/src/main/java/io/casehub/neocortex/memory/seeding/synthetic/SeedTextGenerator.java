package io.casehub.neocortex.memory.seeding.synthetic;

import java.util.List;

public interface SeedTextGenerator {

    List<SeedContentUnit> generate(List<SeedContentUnit> units);
}
