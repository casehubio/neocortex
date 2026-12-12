package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * {@link S10bRelationshipHistoryOnceTest} with every pipeline assembled on the host path; reports go to {@code S10bRelationshipHistoryOnceTest-host.txt}.
 * Assertions that fail on the host path are kept unchanged and disabled here as FINDINGs, with the numbers.
 */
@ExtendWith(HostPath.class)
class S10bRelationshipHistoryOnceHostPathTest extends S10bRelationshipHistoryOnceTest {

    /** Attributed by ablation: the test passes on the host path with -Dlongitudinal.host.without=interaction-dynamics (interaction dynamics left out, everything else kept). The assertion is kept in {@link S10bRelationshipHistoryOnceTest#notDeclaredDiscountsTheRepairByWarinessAsBefore} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): first repair, not declared: trust 0.13204, formula on the scripted repair size gives 0.13363 (diff 0.00159). The formula assumes the appraised size is the scripted one; interaction dynamics changes the appraised size.")
    void notDeclaredDiscountsTheRepairByWarinessAsBefore() {super.notDeclaredDiscountsTheRepairByWarinessAsBefore();}

    /** Attributed by ablation: the test passes on the host path with -Dlongitudinal.host.without=interaction-dynamics (interaction dynamics left out, everything else kept). The assertion is kept in {@link S10bRelationshipHistoryOnceTest#declaredGivesTheRepairItsUndiscountedGainOnTheAppraisedSize} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): first repair, declared: trust 0.20328, undiscounted formula on the scripted size gives 0.20719 (diff 0.00391), for the same reason.")
    void declaredGivesTheRepairItsUndiscountedGainOnTheAppraisedSize() {super.declaredGivesTheRepairItsUndiscountedGainOnTheAppraisedSize();}

    /** Attributed by ablation: the test passes on the host path with -Dlongitudinal.host.without=interaction-dynamics (interaction dynamics left out, everything else kept). The assertion is kept in {@link S10bRelationshipHistoryOnceTest#theBuildAndTheBetrayalAreTheSameEitherWay} and still runs on the hand-built path. */
    @Override
    @Test
    @Disabled("FINDING (host path): wariness after the first repair is 0.50903, the healing formula on the scripted size gives 0.50149 (diff 0.00754), for the same reason.")
    void theBuildAndTheBetrayalAreTheSameEitherWay() {super.theBuildAndTheBetrayalAreTheSameEitherWay();}
}
