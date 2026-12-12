package io.casehub.neocortex.cognition.longitudinal;

import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Runs a scenario class a second time with every pipeline it builds assembled on the host path
 * ({@link LongRunPipeline} in host mode: what a host gets from {@code CognitionCoreFactory}'s defaults, see
 * {@link LongRunPipeline#LongRunPipeline(ScriptedModel, io.casehub.neocortex.cognition.core.CognitionConfig,
 * LongRunPipeline.Options, boolean)}). A sibling {@code SnnXxxHostPathTest extends SnnXxxTest} carries
 * {@code @ExtendWith(HostPath.class)}: the mode is on from before the scenario's {@code @BeforeAll} to after
 * its last test, so the scenario's own run and its assertions are reused unchanged. Reports and CSVs written
 * meanwhile get a {@code -host} suffix, and the journals of the host-path pipelines are summed into
 * {@code <scenario>-host-journal.txt} for {@link HostPathComparisonTest}.
 *
 * <p>Test classes run one after another in one JVM (the module runs no tests in parallel), which is what
 * a static mode needs.
 */
public final class HostPath implements BeforeAllCallback, AfterAllCallback {

    private static volatile String scenario;
    private static final List<HostJournal> journals = new ArrayList<>();
    private static final Set<String> recorded = new LinkedHashSet<>();

    /** Whether pipelines built now are assembled on the host path. */
    public static boolean active() {return scenario != null;}

    /** The suffix of report and CSV names written now. */
    static String suffix() {return active() ? "-host" : "";}

    static synchronized void register(HostJournal journal) {journals.add(journal);}

    static synchronized void recorded(String name) {
        if (active()) {recorded.add(name);}
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        synchronized (HostPath.class) {
            journals.clear();
            recorded.clear();
        }
        scenario = context.getRequiredTestClass().getSuperclass().getSimpleName();
    }

    @Override
    public void afterAll(ExtensionContext context) {
        String name = scenario;
        scenario = null;
        var total = new HostJournal();
        List<String> csvs;
        synchronized (HostPath.class) {
            journals.forEach(total::merge);
            csvs = List.copyOf(recorded);
            journals.clear();
            recorded.clear();
        }
        Report.writeRaw(name + "-host-journal",
                        "scenario " + name + "\ncsv " + String.join(" ", csvs) + "\n" + total.summary());
    }
}
