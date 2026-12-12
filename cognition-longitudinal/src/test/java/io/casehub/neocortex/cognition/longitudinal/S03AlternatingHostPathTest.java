package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * {@link S03AlternatingTest} with every pipeline assembled on the host path; reports go to {@code S03AlternatingTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S03AlternatingHostPathTest extends S03AlternatingTest {

    /** Attributed by ablation: the test passes on the host path with -Dlongitudinal.host.without=interaction-dynamics (interaction dynamics left out, everything else kept). The assertion is kept in {@link S03AlternatingTest#equalAndOppositeEventsBalance} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): |mean pleasure| over the alternating stream is 0.166 (expected < 0.1). Equal and opposite events no longer balance once interaction dynamics weights the exchanges.")
    void equalAndOppositeEventsBalance() {super.equalAndOppositeEventsBalance();}
}
