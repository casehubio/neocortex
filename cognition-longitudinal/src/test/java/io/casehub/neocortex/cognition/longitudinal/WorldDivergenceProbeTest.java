package io.casehub.neocortex.cognition.longitudinal;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.casehub.neocortex.memory.MemoryScanRequest;
import io.casehub.neocortex.mindmap.MindMapQuery;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Diagnostic: runs {@link WorldScenario} twice and prints which parts of the world differ between
 * the two runs, through the public read APIs only (no world snapshot). Kept as the record of what
 * diverged before exact replay; run with {@code -Dworld.probe=true}.
 */
@org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "world.probe", matches = "true")
class WorldDivergenceProbeTest {

    @Test
    void printWhatDiffersBetweenTwoRuns() throws Exception {
        var a = dump(run());
        var b = dump(run());
        var diverged = new TreeSet<String>();
        var keys = new TreeSet<>(a.keySet());
        keys.addAll(b.keySet());
        for (var k : keys) {
            if (!java.util.Objects.equals(a.get(k), b.get(k))) {diverged.add(k.replaceAll("\\[\\d+\\]", "[]"));}
        }
        Report.println("World divergence probe: " + diverged.size() + " differing field kinds\n  "
                       + String.join("\n  ", diverged));
    }

    static WorldScenario run() {
        var w = WorldScenario.fresh(Boolean.getBoolean("world.probe.deterministic"));
        w.run(0, 90);
        return w;
    }

    static TreeMap<String, String> dump(WorldScenario w) throws Exception {
        var out = new TreeMap<String, String>();
        var mapper = new ObjectMapper().registerModule(new JavaTimeModule())
                                       .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
        var p = w.p;
        for (var agent : WorldScenario.AGENTS) {
            flatten("agent." + agent, mapper.valueToTree(p.core.snapshot(agent, LongRunPipeline.TENANT)), out);
        }
        var nodes = new ArrayList<>(p.mindMap.search(MindMapQuery.of(LongRunPipeline.TENANT, 1_000_000).withIncludeSuperseded(true)));
        nodes.sort(java.util.Comparator.comparing(n -> n.name() + "|" + n.subgraphType()));
        for (int i = 0; i < nodes.size(); i++) {
            var n = nodes.get(i);
            out.put("mindmap.node[" + i + "].id", n.id());
            out.put("mindmap.node[" + i + "].name", n.name());
            out.put("mindmap.node[" + i + "].createdAt", String.valueOf(n.createdAt()));
            out.put("mindmap.node[" + i + "].updatedAt", String.valueOf(n.updatedAt()));
            out.put("mindmap.node[" + i + "].subgraphId", n.subgraphId());
            out.put("mindmap.node[" + i + "].confidence", String.valueOf(n.confidence()));
            out.put("mindmap.node[" + i + "].traits(order)", String.valueOf(new ArrayList<>(n.traits())));
            int ni = i; new TreeMap<>(n.properties()).forEach((k, v) -> out.put("mindmap.node[" + ni + "].property." + k, v));
        }
        out.put("mindmap.search order", nodes.stream().map(n -> n.name()).toList().toString());
        var memories = p.memory.scan(new MemoryScanRequest(LongRunPipeline.TENANT, null, null, null, 1_000_000, null,
                                                           null, MemoryScanRequest.Order.OLDEST_FIRST, true));
        for (int i = 0; i < memories.size(); i++) {
            var m = memories.get(i);
            out.put("memory[" + i + "].memoryId", m.memoryId());
            out.put("memory[" + i + "].text", m.text());
            out.put("memory[" + i + "].createdAt", String.valueOf(m.createdAt()));
            out.put("memory[" + i + "].attributes(order)", String.valueOf(new ArrayList<>(m.attributes().keySet())));
            int mi = i; new TreeMap<>(m.attributes()).forEach((k, v) -> out.put("memory[" + mi + "].attribute." + k, v));
        }
        @SuppressWarnings("unchecked")
        List<Object> cases = (List<Object>) LongRunPipeline.getField(p.cbr, "cases");
        for (int i = 0; i < cases.size(); i++) {
            var c = cases.get(i);
            for (var comp : c.getClass().getRecordComponents()) {
                var acc = comp.getAccessor(); acc.setAccessible(true);
                out.put("cbr[" + i + "]." + comp.getName(), String.valueOf(acc.invoke(c)));
            }
        }
        for (var agent : WorldScenario.AGENTS) {
            var s = p.caps.loadState(LongRunPipeline.TENANT, agent);
            out.put("caps." + agent + ".generation", String.valueOf(s.generation()));
            new TreeMap<>(s.weights()).forEach((k, v) -> out.put("caps." + agent + ".weight." + k, v.toString()));
            double sum = 0;
            for (var v : s.weights().values()) {sum += Math.abs(v.effectiveWeight());}
            out.put("caps." + agent + ".weightSum(iteration order)", Double.toString(sum));
        }
        return out;
    }

    static void flatten(String prefix, com.fasterxml.jackson.databind.JsonNode n, TreeMap<String, String> out) {
        if (n.isObject()) {
            var it = n.fields();
            while (it.hasNext()) {
                var e = it.next();
                flatten(prefix + "." + e.getKey(), e.getValue(), out);
            }
        } else if (n.isArray()) {
            for (int i = 0; i < n.size(); i++) {flatten(prefix + "[" + i + "]", n.get(i), out);}
        } else {
            out.put(prefix, n.asText());
        }
    }
}
