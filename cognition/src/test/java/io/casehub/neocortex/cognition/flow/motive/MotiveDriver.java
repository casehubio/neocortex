package io.casehub.neocortex.cognition.flow.motive;

import io.casehub.neocortex.cognition.flow.FlowHost;
import io.casehub.neocortex.cognition.flow.motive.MotiveCandidate.Marks;
import io.casehub.neocortex.mindmap.MindMapNode;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import io.casehub.platform.api.identity.PrincipalId;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

import static io.casehub.neocortex.cognition.flow.FlowHost.TENANT;

/**
 * The host side of a candidate: after each {@link FlowHost#step} it lets the candidate update the agent's state
 * and writes the levels as {@code drive-intensity} nodes the agent owns ({@code drive-type}, {@code intensity},
 * {@code agent-id} and the agent principal; no {@code description}, no prose). The pipeline's readers are used
 * unchanged. An agent with no seat is never written for.
 */
public final class MotiveDriver {

    private static final Pattern DRIVE_LINE = Pattern.compile("(?m)^- ([^:\\n]+): (-?[0-9.]+)$");

    public final FlowHost host;
    public final MotiveCandidate candidate;
    /** Motive name to the {@code drive-type} written (identity for placeholders; axis names under axis wiring). */
    private final UnaryOperator<String> typeOf;
    private final Map<String, MotiveState> states = new TreeMap<>();
    /** The appraisal prompt each agent's last step sent, or null when that step sent none. */
    private final Map<String, String> lastAppraisalPrompt = new LinkedHashMap<>();

    public MotiveDriver(FlowHost host, MotiveCandidate candidate, UnaryOperator<String> typeOf) {
        this.host = host;
        this.candidate = candidate;
        this.typeOf = typeOf;
    }

    public MotiveDriver seat(String agent, MotiveState initial) {
        states.put(agent, initial.copy());
        return this;
    }

    public MotiveState state(String agent) {return states.get(agent);}

    /** One host step with the event's marks, then the candidate's update and the node write. */
    public void step(String agent, Duration advance, String key, String text, String partner, Marks marks) {
        int before = host.model.prompts("appraisal").size();
        host.step(agent, advance, key, text, partner);
        var sent = host.model.prompts("appraisal");
        lastAppraisalPrompt.put(agent, sent.size() > before ? sent.get(sent.size() - 1) : null);
        var s = states.get(agent);
        if (s == null) {return;}
        candidate.afterStep(s, marks);
        write(agent, candidate.levels(s));
    }

    /** A consolidation boundary for every seated agent: strength may move; no node is written. */
    public void boundary() {
        states.values().forEach(candidate::atBoundary);
    }

    /** The candidate state's save point, to keep beside the core's. */
    public Map<String, MotiveState> snapshot() {
        var out = new TreeMap<String, MotiveState>();
        states.forEach((a, s) -> out.put(a, s.copy()));
        return out;
    }

    public void restore(Map<String, MotiveState> saved) {
        states.clear();
        saved.forEach((a, s) -> states.put(a, s.copy()));
    }

    // ------------------------------------------------------------------ the writer

    private void write(String agent, Map<String, Double> levels) {
        var existing = new TreeMap<String, MindMapNode>();
        for (var n : nodes(agent)) {existing.put(n.properties().get("drive-type"), n);}
        var wanted = new TreeMap<String, Double>();
        levels.forEach((m, v) -> wanted.put(typeOf.apply(m), v));
        for (var e : wanted.entrySet()) {
            String value = Double.toString(e.getValue());
            var node = existing.remove(e.getKey());
            if (node == null) {
                host.mindMap.addNode(NodeInput.of(e.getKey(), mind(agent)).withProperties(Map.of(
                        "cognitiveKind", "drive-intensity", "agent-id", agent, "drive-type", e.getKey(), "intensity", value))
                                              .withPrincipalId(PrincipalId.agent(agent)), TENANT);
            } else if (!value.equals(node.properties().get("intensity"))) {
                host.mindMap.updateNode(node.id(), NodeUpdate.empty().withPropertiesToSet(Map.of("intensity", value)), TENANT);
            }
        }
        // A motive the candidate no longer gives a level (C4: a closed concern) loses its node. Only nodes this
        // driver's candidate could have written are removed: the candidate's own motives.
        for (var gone : existing.values()) {
            if (gone.properties().get("description") == null) {host.mindMap.eraseNode(gone.id(), TENANT);}
        }
    }

    private String mind(String agent) {
        String name = "cognitive-" + agent;
        return host.mindMap.listSubgraphs(TENANT).stream().filter(sg -> name.equals(sg.name())).findFirst()
                           .map(sg -> sg.id())
                           .orElseGet(() -> host.mindMap.createSubgraph(new SubgraphInput(name, SubgraphTypes.COGNITIVE, null), TENANT));
    }

    // ------------------------------------------------------------------ what a test reads

    /** Level (ii): the agent's {@code drive-intensity} nodes, by the query the readers use. */
    public List<MindMapNode> nodes(String agent) {
        return host.mindMap.search(MindMapQuery.of(TENANT, 2000).withType(SubgraphTypes.COGNITIVE)
                                               .withPropertyFilter("cognitiveKind", "drive-intensity")
                                               .withPropertyFilter("agent-id", agent));
    }

    /** Level (ii): {@code drive-type} to the node's {@code intensity}. */
    public Map<String, Double> nodeLevels(String agent) {
        var out = new TreeMap<String, Double>();
        for (var n : nodes(agent)) {out.put(n.properties().get("drive-type"), Double.parseDouble(n.properties().get("intensity")));}
        return out;
    }

    /**
     * Level (iii): the {@code Drives:} block of the appraisal prompt the agent's last step sent (drive name to the
     * printed number), or null when that step sent no appraisal prompt.
     */
    public Map<String, Double> appraisalDrives(String agent) {
        String prompt = lastAppraisalPrompt.get(agent);
        if (prompt == null) {return null;}
        int from = prompt.indexOf("Drives:\n"), to = prompt.indexOf("\nSituation:");
        var out = new TreeMap<String, Double>();
        if (from < 0 || to < from) {return out;}
        var m = DRIVE_LINE.matcher(prompt.substring(from, to));
        while (m.find()) {out.put(m.group(1), Double.parseDouble(m.group(2)));}
        return out;
    }

    public String lastAppraisalPrompt(String agent) {return lastAppraisalPrompt.get(agent);}
}
