package io.casehub.neocortex.cognition.flow;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Writer/reader census over the main sources of every cognitive module: what is written and never
 * read, read and never written, configured and never honoured. A finding fails the test unless it is
 * on the allow-list below with a reason; an allow-list entry that no longer matches anything fails
 * too, so the list cannot go stale.
 *
 * <p>This is a static census: it reads source text with patterns, not a compiler model. Where a
 * signal flows through a variable or a config record rather than a literal or a constant, the census
 * cannot follow it, and the entry is allow-listed with the reader named. Runs in well under a second.
 */
class SignalCensusTest {

    /** The cognitive modules (owner's scope): cognition, cognitive-*, mindmap-*, caps-*, social inference, memory feeding the pipeline. */
    static final List<String> MODULES = List.of(
            "cognition-api", "cognition", "cognitive-api", "cognitive-index", "cognitive-eidos", "cognitive-runtime",
            "mindmap-api", "mindmap", "mindmap-core", "mindmap-intelligence", "mindmap-inmem", "mindmap-sqlite",
            "caps-api", "caps-engine", "caps-llm-classifier", "caps-situation-cbr",
            "social-inference", "memory-api", "memory", "memory-core", "memory-seeding");

    /** kind:entry -> reason. Every entry was checked by hand against the source named in its reason. */
    static final Map<String, String> ALLOW = new LinkedHashMap<>();

    static {
        // ── derived defaults (CognitiveDerivationEngine output) with no production reader ──
        // (B7, 2026-12-12, removed inferenceStyle, driveExpressions, rewardProfile and domainModulation because they had
        //  no reader and no confirmed source. They were restored on 2026-12-13 under the provenance rule in CLAUDE.md:
        //  a derived value that nothing reads yet is unfinished wiring to track, not dead code to delete.)
        String unread = "derived, no reader yet — unfinished wiring, tracked in the provenance register";
        ALLOW.put("derived:GraphStructureDefaults.inferenceStyle", unread);
        ALLOW.put("derived:ExpressionStyleDefaults.driveExpressions", unread);
        ALLOW.put("derived:AffinityProfile.rewardProfile", unread);
        ALLOW.put("derived:RewardProfile.feedbackSpeed", unread);
        ALLOW.put("derived:RewardProfile.noveltyDemand", unread);
        ALLOW.put("derived:RewardProfile.masterySatisfaction", unread);
        ALLOW.put("derived:HabituationConfig.domainModulation", unread);

        // ── memory domains ──
        ALLOW.put("domain-written-unread:disposition-transition",
                "seed: audit trail of disposition transitions (DispositionEvolutionPhase), kept for audit, pruned to 20");
        ALLOW.put("domain-written-unread:trajectory",
                "read by MemoryCoverageDimension through a String[] DOMAINS list the census cannot follow; written only by the engram import (memory-seeding)");
        ALLOW.put("domain-written-unread:solution",
                "CbrCaseEntry.DOMAIN (memory-api): generic CBR entry helper; nothing in the cognitive modules writes it either (CbrCaseEntry has no caller) — dead in scope, owner decision pending");
        ALLOW.put("domain-unused:concern",
                "AppraisalTickParticipant builds transient Memory objects in this domain for the appraisal's concern list; never stored or queried by design");
        ALLOW.put("domain-unused:strategy-learning",
                "flows through StrategyLearningConfig.memoryDomain() into StrategyMemory (cbrStore.store and CbrQuery.of on that field); the census cannot follow the field");

        // ── MindMap edge types written with no type-specific reader ──
        String generic = "no type-specific reader; read only generically (EntityKnowledgePromptSection renders any edge type of a known entity, MindMapExtractor context)";
        ALLOW.put("edge:about", "graduated node -> entity (ExperienceConsolidationPhase); " + generic);
        ALLOW.put("edge:aspires-to", "biography seeding (EntityEnrichmentHandler); declared in GoalVocabulary; " + generic);
        ALLOW.put("edge:associated-with", "engram seeding co-occurrence (CooccurrenceEdgePhase, ProjectHandler); " + generic);
        ALLOW.put("edge:causal-link", "sub-thought consolidation (SubThoughtConsolidationPhase); " + generic);
        ALLOW.put("edge:crystallised-from", "behavioural attractor -> source experience (BehavioralSynthesisPhase), provenance link; " + generic);
        ALLOW.put("edge:evidence-for", "biography seeding (BeliefHandler); " + generic);
        ALLOW.put("edge:pursues", "engram seeding (GoalLinkagePhase); declared in GoalVocabulary; " + generic);
        ALLOW.put("edge:summarizes", "community summary -> member (CommunitySummaryPhase, off by default); " + generic);

        // ── cognitiveKind node kinds ──
        ALLOW.put("kind-written-unread:cursor",
                "progress-cursor nodes (DriveAdaptationPhase, BeliefRevisionPhase) are found by node name; the kind only keeps them out of kind filters");
        ALLOW.put("kind-written-unread:synthetic-seed",
                "marks cold-start seeded goal nodes (SyntheticGraphWriter); provenance only");
        ALLOW.put("kind-read-unwritten:drive-intensity",
                "host-seeded character drives (consumer guide §What a host must call): read by MindMapDriveSource, AppraisalTickParticipant (concerns), CharacterDrivePromptSection, NeedsPyramidPromptSection, CognitionObservationBuilder, DriveAdaptationPhase (updates existing nodes only) and five mindmap-intelligence phases. Neocortex has no character-drive source; its four drive axes already reach appraisal through the drive profile and would count twice as nodes");
        ALLOW.put("kind-read-unwritten:relational-schema",
                "read by OtherModelDerivationPhase and DriveDescriptionGenerationPhase; no deterministic writer — present only if an LLM extraction (MindMapExtractor) or seeding data names this kind. The core writes its relational schema as person-subgraph overlay nodes (RelationalSchemaWriter), which these readers do not read; both readers run only with host drive-intensity nodes. Host-seeded (consumer guide §What a host must call)");
        ALLOW.put("kind-read-unwritten:personality-facet",
                "read by DriveDescriptionGenerationPhase; no deterministic writer (only LLM extraction or seeding data). Host-seeded (consumer guide §What a host must call); its only reader runs only with host drive-intensity nodes");
        ALLOW.put("kind-read-unwritten:attachment-style",
                "read by DriveDescriptionGenerationPhase; no deterministic writer (seeding writes the property personality-attachment-style, not this kind). Host-seeded (consumer guide §What a host must call); its only reader runs only with host drive-intensity nodes");

        // ── pipeline classes no main code constructs (B5, B6, B8); each is listed in the capability manifest ──
        ALLOW.put("unconstructed:MoodCongruentGoalAppraisal",
                "B5 not wired: weight mapping is a design choice with no confirmed source, mood already reaches appraisal through the prompt, agency passes current mood as baseline (inert); loop bounded, gain <= 0.11/cycle (MoodCongruentGoalAppraisalLoopTest). Manifest: mood-congruent-goal-appraisal");
        ALLOW.put("unconstructed:HeuristicActionAppraisal",
                "B6 not wired: strictness would act twice on one outcome experience (PersonalityMetadataEnricher already gives the classifier appraisal.self/otherStandardsStrictness). What it returned would reach mood (manifest: action-emotions). Manifest: heuristic-action-appraisal");
        ALLOW.put("unconstructed:MemoryHygieneScheduler",
                "B8 not wired: drives the CBR-record hygiene path, which is opt-in for a host's own record types (the reader"
                + " rule exists; over the pipeline's own records it would retire nothing). Manifest: cbr-record-hygiene");
        ALLOW.put("unconstructed:GroupNarrativeOrchestrator",
                "B8 host-constructed: the host names the group and members. Manifest: group-narrative");
        ALLOW.put("unconstructed:CorpusKnowledgePromptSection",
                "B8 host-constructed with its retriever and query text. Manifest: corpus-knowledge-section");
        ALLOW.put("unconstructed:RecurrenceGenerator",
                "B8 host-called utility (rrule expansion); no core caller. Manifest: recurrence-expansion");
        ALLOW.put("unconstructed:DriveAdaptationPhase",
                "B3 host bean: needs the host's reinforcement map (consumer guide, character dossier row); updates host-seeded drive-intensity nodes only. Manifest: character-nodes");
        ALLOW.put("unconstructed:GapReportGenerator",
                "engram-import tooling: renders an import quality report for a person running the import; not a pipeline participant");

        // ── config keys read by code but not in cognitive-pipeline-defaults.properties (prefix match) ──
        String storage = "storage/backend tuning owned by its module, not cognitive pipeline defaults";
        ALLOW.put("config-undocumented:casehub.cbr.", storage);
        ALLOW.put("config-undocumented:casehub.memory.", storage);
        ALLOW.put("config-undocumented:casehub.mindmap.sqlite.", storage);
        ALLOW.put("config-undocumented:casehub.cognitive.", "cognitive-index runtime housekeeping (profile/rules dirs, eviction scan), not model constants");

        // ── CognitionCore.configure* not called by builder or factory: host-called (asserted in the guide) ──
        ALLOW.put("host-configure:configureBehavioralSynthesis",
                "seed: host passes the BehavioralSynthesisPhase it runs, so the pipeline trace carries its last CAPS settlement");
        ALLOW.put("host-configure:configureTenantRegistrar",
                "seed: host hook called with the tenant id on every tick (e.g. to register tenants with its consolidation scheduler)");
        ALLOW.put("host-configure:configureTierFilter",
                "host override of personality dominance for the prompt tier filter; the core builds the filter itself from derived defaults when it has them");
    }

    static Path root;
    static final Map<Path, String> SRC = new TreeMap<>();

    @BeforeAll
    static void load() throws IOException {
        Path dir = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (dir != null && !Files.isDirectory(dir.resolve("cognition-api"))) dir = dir.getParent();
        assertThat(dir).as("repository root").isNotNull();
        root = dir;
        for (String m : MODULES) {
            Path main = root.resolve(m).resolve("src/main/java");
            if (!Files.isDirectory(main)) continue;
            try (Stream<Path> files = Files.walk(main)) {
                files.filter(p -> p.toString().endsWith(".java")).forEach(p -> {
                    try {SRC.put(p, Files.readString(p));} catch (IOException e) {throw new UncheckedIOException(e);}
                });
            }
        }
        assertThat(SRC).as("sources found").hasSizeGreaterThan(500);
    }

    // ───────────────────────── 1. derived defaults ─────────────────────────

    static final Pattern EXCLUDED_READER = Pattern.compile("CognitiveDerivationEngine|Snapshot|Deserializer|Json|Codec");

    @Test
    void everyDerivedDefaultHasAProductionReader() {
        Map<String, String> found = new TreeMap<>();
        Set<String> seen = new TreeSet<>();
        walkRecord("CognitiveDefaults", "CognitiveDefaults", 0, seen, found);
        assertThat(seen).as("records walked").hasSizeGreaterThan(20);
        check("derived", found);
    }

    private void walkRecord(String type, String path, int depth, Set<String> seen, Map<String, String> found) {
        var def = recordFile(type);
        if (def == null || !seen.add(type)) return;
        for (String[] comp : components(def.getValue(), type)) {
            String ftype = comp[0], fname = comp[1];
            String cpath = path + "." + fname;
            if (cpath.startsWith("CognitiveDefaults.descriptor")) continue;  // an input view the engine reads, not an output
            if (!hasReader(def.getKey(), def.getValue(), type, fname)) found.put(type + "." + fname, cpath);
            if (depth < 3) walkRecord(ftype, cpath, depth + 1, seen, found);
        }
    }

    private Map.Entry<Path, String> recordFile(String type) {
        for (var e : SRC.entrySet()) {
            if (e.getKey().getFileName().toString().equals(type + ".java")
                && Pattern.compile("record\\s+" + type + "\\s*\\(").matcher(e.getValue()).find()) return e;
        }
        return null;
    }

    static List<String[]> components(String text, String type) {
        Matcher m = Pattern.compile("record\\s+" + type + "\\s*\\((.*?)\\)\\s*(implements[^{]*)?\\{", Pattern.DOTALL).matcher(text);
        if (!m.find()) return List.of();
        String body = m.group(1).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "")
                               .replaceAll("@[\\w.]+(\\([^)]*\\))?", "");
        String prev;
        do {prev = body; body = body.replaceAll("<[^<>]*>", "");} while (!body.equals(prev));
        List<String[]> out = new ArrayList<>();
        for (String part : body.split(",")) {
            String[] toks = part.trim().split("\\s+");
            if (toks.length >= 2 && toks[toks.length - 1].matches("[A-Za-z_]\\w*")) {
                String t = toks[toks.length - 2];
                out.add(new String[]{t.substring(t.lastIndexOf('.') + 1).replace("[]", ""), toks[toks.length - 1]});
            }
        }
        return out;
    }

    /** Read directly ({@code .name()} elsewhere) or through a method of its own record that uses it and is called elsewhere. */
    private boolean hasReader(Path defining, String text, String type, String field) {
        if (calledElsewhere(defining, field)) return true;
        Matcher md = Pattern.compile("(?m)^\\s+(?:public\\s+|static\\s+|default\\s+)*[\\w<>\\[\\],.? ]+\\s+(\\w+)\\s*\\([^)]*\\)\\s*\\{").matcher(text);
        while (md.find()) {
            String method = md.group(1);
            if (method.equals(type) || method.startsWith("with") || method.equals(field)) continue;
            String body = braceBody(text, md.end() - 1);
            if (Pattern.compile("\\b" + field + "\\b").matcher(body).find() && calledElsewhere(defining, method)) return true;
        }
        return false;
    }

    private boolean calledElsewhere(Path defining, String method) {
        Pattern call = Pattern.compile("\\." + method + "\\(");
        for (var e : SRC.entrySet()) {
            if (e.getKey().equals(defining) || EXCLUDED_READER.matcher(e.getKey().getFileName().toString()).find()) continue;
            if (call.matcher(e.getValue()).find()) return true;
        }
        return false;
    }

    static String braceBody(String text, int open) {
        int depth = 0;
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '{') depth++;
            else if (c == '}' && --depth == 0) return text.substring(open, i + 1);
        }
        return text.substring(open);
    }

    // ───────────────────────── 2. memory domains ─────────────────────────

    static final Pattern DOMAIN_DECL = Pattern.compile(
            "(?:static\\s+final\\s+[\\w.]*MemoryDomain\\s+(\\w+)\\s*=\\s*)?new\\s+(?:[\\w.]*\\.)?MemoryDomain\\(\\s*\"([^\"]+)\"\\s*\\)");
    static final Pattern DOMAIN_READ = Pattern.compile(
            "MemoryQuery|forSubjects?\\(|forEntit(?:y|ies)\\(|MemoryScanRequest|CbrQuery\\.of\\(|\\.query\\(|\\.scan\\(|\\.equals\\(|findSuperseded");
    static final Pattern DOMAIN_WRITE = Pattern.compile("MemoryInput|\\.store\\(|storeAll|supersede\\(");

    @Test
    void memoryDomainsWrittenAreReadAndReadAreWritten() {
        Map<String, Set<String>> writes = new TreeMap<>(), reads = new TreeMap<>();
        for (var e : SRC.entrySet()) {
            String[] lines = e.getValue().split("\n", -1);
            String cls = stem(e.getKey());
            for (int i = 0; i < lines.length; i++) {
                String two = lines[i] + (i + 1 < lines.length ? " " + lines[i + 1] : "");
                Matcher m = DOMAIN_DECL.matcher(two);
                while (m.find()) {
                    if (m.start() > lines[i].length()) continue;
                    String dom = m.group(2), constant = m.group(1);
                    writes.computeIfAbsent(dom, k -> new TreeSet<>());
                    reads.computeIfAbsent(dom, k -> new TreeSet<>());
                    if (constant == null) {
                        classify(lines, i, cls, writes.get(dom), reads.get(dom));
                    } else {
                        constantUses(e.getKey(), cls, constant, i, writes.get(dom), reads.get(dom));
                    }
                }
            }
        }
        Map<String, String> found = new TreeMap<>();
        for (String dom : writes.keySet()) {
            boolean w = !writes.get(dom).isEmpty(), r = !reads.get(dom).isEmpty();
            if (w && !r) found.put("domain-written-unread:" + dom, "writers " + writes.get(dom));
            if (!w && r) found.put("domain-read-unwritten:" + dom, "readers " + reads.get(dom));
            if (!w && !r) found.put("domain-unused:" + dom, "declared, never stored or queried");
        }
        check(found, "domain-written-unread", "domain-read-unwritten", "domain-unused");
    }

    private void constantUses(Path defining, String cls, String constant, int declLine, Set<String> w, Set<String> r) {
        Pattern own = Pattern.compile("(?<![\\w.])" + constant + "\\b");
        Pattern qualified = Pattern.compile("\\b" + cls + "\\." + constant + "\\b");
        Pattern staticImport = Pattern.compile("import static [\\w.]*\\b" + cls + "\\.(" + constant + "|\\*);");
        for (var e : SRC.entrySet()) {
            boolean same = e.getKey().equals(defining);
            boolean imported = staticImport.matcher(e.getValue()).find();
            String[] lines = e.getValue().split("\n", -1);
            for (int k = 0; k < lines.length; k++) {
                if (same && k == declLine) continue;
                if (lines[k].stripLeading().startsWith("import")) continue;
                if (qualified.matcher(lines[k]).find() || ((same || imported) && own.matcher(lines[k]).find())) {
                    classify(lines, k, stem(e.getKey()), w, r);
                }
            }
        }
    }

    private static void classify(String[] lines, int k, String file, Set<String> w, Set<String> r) {
        StringBuilder window = new StringBuilder();
        for (int j = Math.max(0, k - 3); j < Math.min(lines.length, k + 2); j++) window.append(lines[j]).append(' ');
        StringBuilder wide = new StringBuilder();
        for (int j = Math.max(0, k - 8); j <= k; j++) wide.append(lines[j]).append(' ');
        boolean maintenance = MAINTENANCE.matcher(enclosingMethod(lines, k)).find();
        if (!maintenance && (DOMAIN_READ.matcher(window).find() || wide.toString().contains("Set<MemoryDomain>")
                             || wide.toString().contains("List<MemoryDomain>"))) r.add(file + ":" + (k + 1));
        if (DOMAIN_WRITE.matcher(window).find()) w.add(file + ":" + (k + 1));
    }

    /** A query made only to prune old records is housekeeping, not a reader of what is stored. */
    static final Pattern MAINTENANCE = Pattern.compile("(?i)retire|purge|prune|evict|erase");
    static final Pattern METHOD_DECL = Pattern.compile("^\\s+(?:public\\s+|private\\s+|protected\\s+|static\\s+|final\\s+|synchronized\\s+)*[\\w<>\\[\\],.? ]+\\s+(\\w+)\\s*\\(");

    static String enclosingMethod(String[] lines, int k) {
        for (int j = k; j >= 0; j--) {
            Matcher m = METHOD_DECL.matcher(lines[j]);
            if (m.find() && !lines[j].contains(" new ") && !lines[j].contains("=") && !lines[j].contains("return ")) return m.group(1);
        }
        return "";
    }

    // ───────────────────────── 3. MindMap vocabulary ─────────────────────────

    @Test
    void edgeTypesWrittenHaveATypeSpecificReader() {
        Map<String, String> written = new TreeMap<>();
        Pattern call = Pattern.compile("(?:EdgeInput\\.of|new\\s+EdgeInput)\\(");
        for (var e : SRC.entrySet()) {
            String text = e.getValue();
            Matcher m = call.matcher(text);
            while (m.find()) {
                List<String> args = topLevelArgs(text, m.end() - 1);
                if (args.size() >= 3) {
                    Matcher lit = Pattern.compile("^\\s*\"([^\"]+)\"\\s*$").matcher(args.get(2));
                    if (lit.find()) written.merge(lit.group(1), stem(e.getKey()), (a, b) -> a.contains(b) ? a : a + "," + b);
                }
            }
        }
        assertThat(written).as("edge literals found").hasSizeGreaterThan(5);
        Map<String, String> found = new TreeMap<>();
        for (var t : written.entrySet()) {
            String q = Pattern.quote("\"" + t.getKey() + "\"");
            Pattern reader = Pattern.compile(q + "\\.equals\\(|equals\\(" + q + "|neighbors\\([^;]*" + q + "|withEdgeType\\(" + q
                                             + "|HasEdgeType\\(" + q + "|case\\s+" + q + "|EDGE[A-Z_]*\\s*=\\s*Set\\.of\\([^;]*" + q);
            boolean read = SRC.values().stream().anyMatch(s -> reader.matcher(s).find());
            if (!read) found.put("edge:" + t.getKey(), "written by " + t.getValue());
        }
        check("edge", found);
    }

    @Test
    void cognitiveKindsWrittenAreReadAndReadAreWritten() {
        Map<String, Set<String>> writes = new TreeMap<>(), reads = new TreeMap<>();
        Pattern write = Pattern.compile("\"cognitiveKind\"\\s*,\\s*(\"[^\"]+\"|[A-Z_]+)\\s*[,)]|GraduationResult\\(\\s*\"([^\"]+)\"");
        Pattern readEq = Pattern.compile("(\"[^\"]+\"|[A-Z_]+)\\.equals\\([^;]*(?:\"cognitiveKind\"|\\bkind\\b)");
        Pattern readFilter = Pattern.compile("withProperty(?:Filter|In)\\(\\s*\"cognitiveKind\"\\s*,\\s*(\"[^\"]+\"|[A-Z_]+)");
        Pattern caseKind = Pattern.compile("case\\s+(\"[^\"]+\")\\s*->");
        for (var e : SRC.entrySet()) {
            String text = e.getValue(), file = stem(e.getKey());
            Map<String, String> constants = stringConstants(text);
            Matcher m = write.matcher(text);
            while (m.find()) {
                if (text.substring(Math.max(0, m.start() - 40), m.start()).contains("withPropertyFilter")) continue;
                String v = m.group(2) != null ? m.group(2) : resolve(m.group(1), constants);
                if (v != null && !v.isEmpty()) writes.computeIfAbsent(v, k -> new TreeSet<>()).add(file);
            }
            for (Pattern p : List.of(readEq, readFilter)) {
                Matcher r = p.matcher(text);
                while (r.find()) {
                    String v = resolve(r.group(1), constants);
                    if (v != null) reads.computeIfAbsent(v, k -> new TreeSet<>()).add(file);
                }
            }
            if (text.contains("\"cognitiveKind\"")) {
                Matcher c = caseKind.matcher(text);
                while (c.find()) reads.computeIfAbsent(resolve(c.group(1), constants), k -> new TreeSet<>()).add(file);
            }
        }
        assertThat(reads).as("kind readers found").containsKey("drive-intensity");
        Map<String, String> found = new TreeMap<>();
        for (var w : writes.entrySet()) {
            if (Set.of("none", "unknown", "other").contains(w.getKey())) continue; // getOrDefault fallbacks, not kinds
            if (!reads.containsKey(w.getKey())) found.put("kind-written-unread:" + w.getKey(), "writers " + w.getValue());
        }
        for (var r : reads.entrySet()) {
            if (!writes.containsKey(r.getKey()) && !r.getKey().isEmpty() && !Character.isUpperCase(r.getKey().charAt(0))) {
                // only kinds that can be told apart from switch labels over other properties
                if (r.getValue().stream().anyMatch(f -> SRC.entrySet().stream().anyMatch(s -> stem(s.getKey()).equals(f)
                        && s.getValue().contains("\"" + r.getKey() + "\".equals(n.properties().get(\"cognitiveKind\")")))) {
                    found.put("kind-read-unwritten:" + r.getKey(), "readers " + r.getValue());
                }
            }
        }
        check(found, "kind-written-unread", "kind-read-unwritten");
    }

    static Map<String, String> stringConstants(String text) {
        Map<String, String> out = new LinkedHashMap<>();
        Matcher m = Pattern.compile("static\\s+final\\s+String\\s+([A-Z_]+)\\s*=\\s*\"([^\"]*)\"").matcher(text);
        while (m.find()) out.put(m.group(1), m.group(2));
        return out;
    }

    static String resolve(String token, Map<String, String> constants) {
        if (token.startsWith("\"")) return token.substring(1, token.length() - 1);
        if (constants.containsKey(token)) return constants.get(token);
        for (String text : SRC.values()) {  // a public constant of another class
            Map<String, String> c = stringConstants(text);
            if (c.containsKey(token) && text.contains("String " + token)) return c.get(token);
        }
        return null;
    }

    static List<String> topLevelArgs(String text, int open) {
        List<String> args = new ArrayList<>();
        int depth = 0;
        boolean inString = false;
        StringBuilder cur = new StringBuilder();
        for (int i = open; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inString) {
                cur.append(c);
                if (c == '\\' && i + 1 < text.length()) cur.append(text.charAt(++i));
                else if (c == '"') inString = false;
                continue;
            }
            if (c == '"') {inString = true; cur.append(c); continue;}
            if (c == '(') {if (depth++ > 0) cur.append(c); continue;}
            if (c == ')') {
                if (--depth == 0) {args.add(cur.toString()); return args;}
                cur.append(c);
                continue;
            }
            if (c == ',' && depth == 1) {args.add(cur.toString()); cur.setLength(0); continue;}
            cur.append(c);
        }
        return args;
    }

    // ───────────────────────── 4. configuration keys ─────────────────────────

    record Key(String key, boolean commented, int line) {}

    static List<Key> defaultsKeys() throws IOException {
        List<String> lines = Files.readAllLines(root.resolve("cognition/src/main/resources/cognitive-pipeline-defaults.properties"));
        List<Key> keys = new ArrayList<>();
        Pattern p = Pattern.compile("^(#)?\\s*(casehub\\.[\\w.<>-]+)\\s*=");
        for (int i = 0; i < lines.size(); i++) {
            Matcher m = p.matcher(lines.get(i));
            if (m.find() && !m.group(2).contains("<")) keys.add(new Key(m.group(2), m.group(1) != null, i));
        }
        return keys;
    }

    /** The note under the section header a line belongs to. */
    static String sectionNote(int line) throws IOException {
        List<String> lines = Files.readAllLines(root.resolve("cognition/src/main/resources/cognitive-pipeline-defaults.properties"));
        int start = line;
        while (start > 0 && !lines.get(start).startsWith("# ───")) start--;
        StringBuilder note = new StringBuilder();
        // the section's lead-in: from the header to its first key, commented or not
        for (int i = start; i < lines.size(); i++) {
            if (i > start && lines.get(i).matches("^#?\\s*casehub\\..*=.*")) break;
            note.append(lines.get(i)).append('\n');
        }
        return note.toString();
    }

    /** Every key code reads: @ConfigProperty, @IfBuildProperty, getValue literals, and @ConfigMapping prefix + kebab(method). */
    static Map<String, String> codeKeys() {
        Map<String, String> keys = new TreeMap<>();
        Pattern prop = Pattern.compile("@(?:ConfigProperty|IfBuildProperty)\\(\\s*name\\s*=\\s*\"([^\"]+)\"");
        Pattern get = Pattern.compile("get(?:Optional)?Value\\(\\s*\"([^\"]+)\"");
        Pattern mapping = Pattern.compile("@ConfigMapping\\(\\s*prefix\\s*=\\s*\"([^\"]+)\"");
        Pattern method = Pattern.compile("(?:@WithName\\(\"([^\"]+)\"\\)\\s*)?(?:@WithDefault\\(\"[^\"]*\"\\)\\s*)?(?:@WithName\\(\"([^\"]+)\"\\)\\s*)?[\\w<>.,? ]+\\s+(\\w+)\\(\\)\\s*;");
        for (var e : SRC.entrySet()) {
            String text = e.getValue(), file = stem(e.getKey());
            for (Pattern p : List.of(prop, get)) {
                Matcher m = p.matcher(text);
                while (m.find()) keys.put(m.group(1), file);
            }
            Matcher mm = mapping.matcher(text);
            if (mm.find()) {
                // nested group interfaces: a method returning one contributes its keys under the method's name
                Map<String, String> groups = new HashMap<>();
                String top = text.substring(text.indexOf('{', mm.end()) + 1);
                Matcher gi = Pattern.compile("\\binterface\\s+(\\w+)\\s*\\{").matcher(top);
                StringBuilder outer = new StringBuilder();
                int from = 0;
                while (gi.find(from)) {
                    int open = gi.end() - 1, depth = 0, close = open;
                    for (int i = open; i < top.length(); i++) {
                        if (top.charAt(i) == '{') depth++;
                        else if (top.charAt(i) == '}' && --depth == 0) {close = i; break;}
                    }
                    groups.put(gi.group(1), top.substring(open + 1, close));
                    outer.append(top, from, gi.start());
                    from = close + 1;
                }
                outer.append(top.substring(from));
                Pattern returning = Pattern.compile("(?:@WithName\\(\"([^\"]+)\"\\)\\s*)?(\\w+)\\s+(\\w+)\\(\\)\\s*;");
                Matcher me = method.matcher(outer);
                while (me.find()) {
                    String name = me.group(1) != null ? me.group(1) : me.group(2) != null ? me.group(2) : kebab(me.group(3));
                    Matcher rt = returning.matcher(me.group());
                    String group = rt.find() ? groups.get(rt.group(2)) : null;
                    if (group == null) {keys.put(mm.group(1) + "." + name, file); continue;}
                    Matcher ge = method.matcher(group);
                    while (ge.find()) {
                        String inner = ge.group(1) != null ? ge.group(1) : ge.group(2) != null ? ge.group(2) : kebab(ge.group(3));
                        keys.put(mm.group(1) + "." + name + "." + inner, file);
                    }
                }
            }
        }
        return keys;
    }

    /** A group method returning a nested interface contributes that interface's keys under its own name. */
    @Test
    void aNestedConfigGroupNamesItsKeysUnderTheGroup() {
        Map<String, String> keys = codeKeys();
        assertThat(keys).containsKeys("casehub.needs-pyramid.decay.safety", "casehub.needs-pyramid.resting.understanding",
                "casehub.mindmap.consolidation.graduation.text-similarity.embedding-threshold");
        assertThat(keys).doesNotContainKeys("casehub.needs-pyramid.safety", "casehub.needs-pyramid.decay",
                "casehub.mindmap.consolidation.graduation.enabled");
    }

    @Test
    void everyPipelineDefaultsKeyIsReadByCode() throws IOException {
        Map<String, String> code = codeKeys();
        String all = String.join("\n", SRC.values());
        Map<String, String> found = new TreeMap<>();
        for (Key k : defaultsKeys()) {
            if (code.containsKey(k.key()) || all.contains("\"" + k.key() + "\"")) continue;
            if (k.commented()) {
                String note = sectionNote(k.line());
                // a commented key documenting a plain record default, as the section says
                if (note.contains("record")) continue;
                found.put("defaults-documented-unread:" + k.key(), "commented, line " + (k.line() + 1) + ", section names no record");
            } else {
                found.put("defaults-active-unread:" + k.key(), "active key, line " + (k.line() + 1) + ", read by no code");
            }
        }
        check(found, "defaults-active-unread", "defaults-documented-unread");
    }

    @Test
    void everyConfigKeyCodeReadsIsInPipelineDefaults() throws IOException {
        Set<String> defaults = new TreeSet<>();
        for (Key k : defaultsKeys()) defaults.add(k.key());
        Map<String, String> found = new TreeMap<>();
        for (var e : codeKeys().entrySet()) {
            if (!defaults.contains(e.getKey())) found.put("config-undocumented:" + e.getKey(), "read by " + e.getValue());
        }
        checkPrefixes("config-undocumented", found);
    }

    // ───────────────────────── 5. CognitionConfig flags ─────────────────────────

    @Test
    void everyCognitionConfigFlagIsCheckedAtRuntime() {
        String config = source("cognition-api", "CognitionConfig.java");
        Matcher acc = Pattern.compile("public boolean (\\w+)\\(\\)\\s*\\{\\s*return isEnabled\\(Subsystem\\.(\\w+)\\);").matcher(config);
        Map<String, String> accessor = new TreeMap<>();
        while (acc.find()) accessor.put(acc.group(2), acc.group(1));
        Matcher en = Pattern.compile("enum Subsystem \\{([^}]*)}").matcher(config);
        assertThat(en.find()).isTrue();
        String enumBody = en.group(1).replaceAll("(?s)/\\*.*?\\*/", "");
        Map<String, String> found = new TreeMap<>();
        for (String s : enumBody.split(",")) {
            String sub = s.trim();
            if (sub.isEmpty()) continue;
            String acc2 = accessor.get(sub);
            Pattern check = Pattern.compile((acc2 != null ? "\\." + acc2 + "\\(\\)|" : "")
                                            + "isEnabled\\(([\\w.]*Subsystem\\.)?" + sub + "\\)");
            boolean honoured = SRC.entrySet().stream()
                    .filter(e -> !e.getKey().getFileName().toString().equals("CognitionConfig.java"))
                    .anyMatch(e -> Stream.of(e.getValue().split("\n"))
                            .filter(l -> !l.contains("CapabilityStatus"))      // the manifest reports, it does not act
                            .anyMatch(l -> check.matcher(l).find()));
            if (!honoured) found.put("flag:" + sub, "no runtime check outside the capability manifest");
        }
        assertThat(accessor).hasSizeGreaterThan(25);
        check("flag", found);
    }

    // ───────────────────────── 6. configure* methods ─────────────────────────

    @Test
    void everyConfigureMethodIsWiredOrHostCalledAndDocumented() throws IOException {
        String core = source("cognition", "CognitionCore.java");
        String wiring = source("cognition", "CognitivePipelineBuilder.java") + source("cognition", "CognitionCoreFactory.java");
        Matcher m = Pattern.compile("public\\s+[\\w<>?, ]+\\s+(configure\\w*)\\(").matcher(core);
        Set<String> methods = new TreeSet<>();
        while (m.find()) methods.add(m.group(1));
        assertThat(methods).hasSizeGreaterThan(20);
        Map<String, String> found = new TreeMap<>();
        for (String method : methods) {
            if (!wiring.contains("." + method + "(")) found.put("host-configure:" + method, "called by neither builder nor factory");
        }
        check("host-configure", found);

        String guide = Files.readString(root.resolve("docs/guides/consumer-guide.md"));
        int at = guide.indexOf("### What a host must call (cognition)");
        assertThat(at).as("consumer guide section").isGreaterThanOrEqualTo(0);
        int end = guide.indexOf("\n### ", at + 5);
        String section = guide.substring(at, end < 0 ? guide.length() : end);
        List<String> undocumented = found.keySet().stream().map(k -> k.substring(k.indexOf(':') + 1))
                                         .filter(name -> !section.contains(name)).toList();
        assertThat(undocumented).as("host-called configure methods named in consumer-guide §What a host must call").isEmpty();
    }

    /**
     * A node kind that main code reads but no neocortex code writes has to come from the host; each one is
     * then a host obligation, named in consumer-guide §What a host must call (A3, A8).
     */
    @Test
    void everyKindReadButNotWrittenIsADocumentedHostObligation() throws IOException {
        String guide = Files.readString(root.resolve("docs/guides/consumer-guide.md"));
        int at = guide.indexOf("### What a host must call (cognition)");
        int end = guide.indexOf("\n### ", at + 5);
        String section = guide.substring(at, end < 0 ? guide.length() : end);
        List<String> undocumented = ALLOW.keySet().stream().filter(k -> k.startsWith("kind-read-unwritten:"))
                                         .map(k -> k.substring(k.indexOf(':') + 1))
                                         .filter(kind -> !section.contains("`" + kind + "`")).toList();
        assertThat(undocumented).as("host-seeded node kinds named in consumer-guide §What a host must call").isEmpty();
    }

    // ───────────────────────── 7. pipeline classes never constructed ─────────────────────────

    static final Pattern PUBLIC_CLASS = Pattern.compile("^public\\s+(?:final\\s+)?class\\s+(\\w+)([^{]*)\\{", Pattern.MULTILINE);
    static final Pattern PIPELINE_SPI = Pattern.compile("\\b(GoalAppraisal|ActionAppraisal|CognitionPromptRenderer|CognitionTickParticipant|ConsolidationPhase)\\b");
    static final Pattern CDI_SCOPE = Pattern.compile("@(ApplicationScoped|Singleton|Dependent|RequestScoped)\\b");

    /**
     * B5, B6, B8: a pipeline implementation (appraisal, prompt section, tick participant, consolidation phase) or an
     * orchestrator, scheduler or generator that no main code constructs and that is not a CDI bean does nothing
     * unless a host builds it. Each one is listed with the reason it is not wired. A utility class (private
     * constructor) counts as used when main code calls it.
     */
    @Test
    void everyPipelineClassIsConstructedOrItsAbsenceIsDocumented() {
        String all = String.join("\n", SRC.values());
        Map<String, String> found = new TreeMap<>();
        SRC.forEach((path, text) -> {
            Matcher m = PUBLIC_CLASS.matcher(text);
            while (m.find()) {
                String name = m.group(1), header = m.group(2);
                if (!PIPELINE_SPI.matcher(header).find() && !name.matches(".*(Orchestrator|Scheduler|Generator)")) continue;
                if (CDI_SCOPE.matcher(text.substring(Math.max(0, m.start() - 400), m.start())).find()) continue;
                boolean utility = text.contains("private " + name + "()");
                String others = all.replace(text, "");
                boolean used = utility
                        ? others.contains(name + ".")
                        : Pattern.compile("new\\s+(?:[\\w.]+\\.)?" + name + "\\s*[(<]|\\b" + name + "::new").matcher(all).find()
                          || Pattern.compile("@Produces[^;{]*?\\b" + name + "\\b\\s+\\w+\\s*\\(", Pattern.DOTALL).matcher(all).find();
                if (!used) found.put("unconstructed:" + name, root.relativize(path).toString());
            }
        });
        check("unconstructed", found);
    }

    // ───────────────────────── helpers ─────────────────────────

    static String source(String module, String fileName) {
        return SRC.entrySet().stream()
                  .filter(e -> e.getKey().startsWith(root.resolve(module)) && e.getKey().getFileName().toString().equals(fileName))
                  .map(Map.Entry::getValue).findFirst().orElseThrow(() -> new AssertionError(fileName + " not found in " + module));
    }

    static String stem(Path p) {
        String n = p.getFileName().toString();
        return n.substring(0, n.length() - ".java".length());
    }

    static String kebab(String s) {
        return s.replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase();
    }

    private static void check(String kind, Map<String, String> found) {
        Map<String, String> prefixed = new TreeMap<>();
        found.forEach((k, v) -> prefixed.put(k.startsWith(kind + ":") ? k : kind + ":" + k, v));
        check(prefixed, kind);
    }

    /** {@code found} keys are already "kind:entry"; fails on unallowed findings and on stale allow entries of these kinds. */
    private static void check(Map<String, String> found, String... kinds) {
        List<String> problems = new ArrayList<>();
        found.forEach((k, v) -> {if (!ALLOW.containsKey(k)) problems.add("NOT ALLOWED  " + k + "  (" + v + ")");});
        for (String a : ALLOW.keySet()) {
            for (String kind : kinds) {
                if (a.startsWith(kind + ":") && !found.containsKey(a)) problems.add("STALE ALLOW  " + a + "  — no longer found; remove it");
            }
        }
        assertThat(problems).as("census findings").isEmpty();
    }

    private static void checkPrefixes(String kind, Map<String, String> found) {
        List<String> problems = new ArrayList<>();
        List<String> allow = ALLOW.keySet().stream().filter(a -> a.startsWith(kind + ":")).toList();
        found.forEach((k, v) -> {
            if (allow.stream().noneMatch(k::startsWith)) problems.add("NOT ALLOWED  " + k + "  (" + v + ")");
        });
        for (String a : allow) {
            if (found.keySet().stream().noneMatch(k -> k.startsWith(a))) problems.add("STALE ALLOW  " + a);
        }
        assertThat(problems).as("census findings").isEmpty();
    }
}
