package io.casehub.neocortex.cognition.flow;

/** Opens the harness's package-private prompt rendering to the motive stage's package. Test scope. */
public final class MotiveAccess {

    private MotiveAccess() {}

    /** The character prompt as {@link PipelineFlowTest} assembles it: every prompt section's text. */
    public static String render(FlowHost h, String agent, String partner) {
        return PipelineFlowTest.render(h, agent, partner);
    }
}
