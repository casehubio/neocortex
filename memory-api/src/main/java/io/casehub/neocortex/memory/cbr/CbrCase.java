package io.casehub.neocortex.memory.cbr;

public interface CbrCase {
    String problem();
    String solution();
    String outcome();
    Double confidence();
}
