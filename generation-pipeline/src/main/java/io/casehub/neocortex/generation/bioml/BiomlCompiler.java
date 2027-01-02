package io.casehub.neocortex.generation.bioml;

import io.casehub.neocortex.cognitive.Confidence;
import io.casehub.neocortex.cognitive.index.CognitiveDefaultsRegistry;
import io.casehub.neocortex.cognitive.index.CognitiveDerivationEngine;
import io.casehub.neocortex.cognitive.index.DescriptorView;
import io.casehub.neocortex.cognitive.index.DispositionAxes;
import io.casehub.neocortex.cognitive.index.PersonalityFacet;
import io.casehub.neocortex.generation.bioml.provenance.AtomAddress;
import io.casehub.neocortex.generation.bioml.provenance.ProvenanceIndex;
import io.casehub.neocortex.generation.bioml.provenance.SourceLocation;
import io.casehub.neocortex.memory.CaseMemoryStore;
import io.casehub.neocortex.memory.MemoryDomain;
import io.casehub.neocortex.memory.MemoryInput;
import io.casehub.neocortex.memory.Subject;
import io.casehub.neocortex.memory.experience.ExperienceAttributeKeys;
import io.casehub.neocortex.mindmap.EdgeInput;
import io.casehub.neocortex.mindmap.MindMapQuery;
import io.casehub.neocortex.mindmap.MindMapStore;
import io.casehub.neocortex.mindmap.NodeInput;
import io.casehub.neocortex.mindmap.NodeUpdate;
import io.casehub.neocortex.mindmap.SubgraphInput;
import io.casehub.neocortex.mindmap.SubgraphTypes;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class BiomlCompiler {

    private static final MemoryDomain EXPERIENCE = new MemoryDomain("experience");
    private static final MemoryDomain REFLECTION = new MemoryDomain("reflection");
    private static final MemoryDomain RELATIONSHIP = new MemoryDomain("relationship");
    private static final MemoryDomain MOOD = new MemoryDomain("mood");

    /**
     * @param personalityDerived whether cognitive defaults were derived and registered, which needs a registry
     * @param personality        the document's own personality block, null when it has none
     */
    public record CompileResult(
        int nodes, int edges, int memories,
        Map<String, String> entityNodeIds,
        boolean personalityDerived,
        BiomlBlock.@Nullable Personality personality,
        ProvenanceIndex provenanceIndex
    ) {}

    public static CompileResult compile(
            BiomlDocument doc,
            MindMapStore mindMap,
            CaseMemoryStore memory,
            String tenantId) {return compile(doc, mindMap, memory, tenantId, null, null);}

    public static CompileResult compile(
            BiomlDocument doc,
            MindMapStore mindMap,
            CaseMemoryStore memory,
            String tenantId,
            CognitiveDefaultsRegistry registry,
            String agentId) {
        var ctx = new CompileContext(doc, mindMap, memory, tenantId, registry, agentId);

        for (var entity : doc.entities()) {
            if (entity.meta().supersededBy() != null) {continue;}
            compileEntity(entity, ctx);
        }
        for (var period : doc.periods()) {
            if (period.meta().supersededBy() != null) {continue;}
            compilePeriod(period, ctx);
        }
        for (var cognitive : doc.cognitiveEntries()) {
            if (cognitive.meta().supersededBy() != null) {continue;}
            compileCognitive(cognitive, ctx);
        }

        for (var theme : doc.themes()) {
            if (theme.meta().supersededBy() != null) {continue;}
            compileTheme(theme, ctx);
        }

        for (var at : doc.ambivalentTensions()) {
            if (at.meta().supersededBy() != null) {continue;}
            compileAmbivalentTension(at, ctx);
        }

        boolean personalityDerived = compilePersonality(doc.personality(), ctx);

        return new CompileResult(ctx.nodeCount, ctx.edgeCount, ctx.memoryCount,
                                 Map.copyOf(ctx.entityNodeIds), personalityDerived, doc.personality(), ctx.provenance);
    }


    private static void compileEntity(BiomlBlock.Entity entity, CompileContext ctx) {
        String nodeId;
        var    existing = ctx.mindMap.resolveNode(entity.canonical(), null, ctx.tenantId);
        if (existing != null) {
            nodeId = existing.id();
        } else {
            String subgraphType = mapEntityTypeToSubgraph(entity.type());
            String subgraphId   = ctx.getOrCreateSubgraph(subgraphType, entity.type());

            var nodeInput = NodeInput.of(entity.canonical(), subgraphId)
                                     .withConfidence(mapConfidence(entity.confidence()));

            if (!entity.aliases().isEmpty()) {
                nodeInput = nodeInput.withProperty("aliases", String.join(", ", entity.aliases()));
            }
            if (entity.born() != null) {
                nodeInput = nodeInput.withProperty("born", String.valueOf(entity.born()));
            }
            if (!entity.sources().isEmpty()) {
                nodeInput = nodeInput.withProperty("source-passages", String.join(",", entity.sources()));
            }

            nodeId = ctx.mindMap.addNode(nodeInput, ctx.tenantId);
            ctx.nodeCount++;
            ctx.provenance.record(new AtomAddress(AtomAddress.Kind.NODE_LABEL, nodeId, null),
                    new SourceLocation("entity", entity.id(), "canonical"), "compileEntity.node");
            if (!entity.aliases().isEmpty()) {
                ctx.provenance.record(new AtomAddress(AtomAddress.Kind.NODE_PROP, nodeId, "aliases"),
                        new SourceLocation("entity", entity.id(), "aliases"), "compileEntity.node");
            }
            if (entity.born() != null) {
                ctx.provenance.record(new AtomAddress(AtomAddress.Kind.NODE_PROP, nodeId, "born"),
                        new SourceLocation("entity", entity.id(), "born"), "compileEntity.node");
            }
        }

        ctx.entityNodeIds.put(entity.id(), nodeId);
        ctx.canonicalNames.put(entity.id(), entity.canonical());
        if (entity.type() != null && !entity.type().isEmpty()) {
            ctx.entityTypes.put(entity.id(), entity.type());
        }
        if (entity.born() != null && entity.id().equals(ctx.doc.header().subject())) {
            ctx.subjectBornYear = entity.born();
        }

        for (String alias : entity.aliases()) {
            ctx.mindMap.addAlias(nodeId, alias, ctx.tenantId);
        }

        for (var psych : entity.psychBlocks()) {
            storePsychMemories(psych, entity.id(), entity.id(), MemoryScope.empty(), ctx);
        }

        for (var period : entity.periods()) {
            if (period.meta().supersededBy() != null) {continue;}
            compilePeriodRelationships(period, nodeId, entity.id(), ctx);
            compilePeriodPsych(period, nodeId, ctx);
            compilePeriodMemories(period, entity.id(), ctx);
            compileEntityPeriodEvents(period, ctx);
        }

        for (var rel : entity.relationships()) {
            compileRelationship(rel, nodeId, entity.id(), ctx);
        }
    }

    private static void compilePeriod(BiomlBlock.Period period, CompileContext ctx) {
        String subjectId = ctx.doc.header().subject();
        if (period.description() != null && !period.description().isBlank()) {
            var subject = Subject.of("entity", subjectId);
            var input = MemoryInput.of(subject, EXPERIENCE, ctx.tenantId, period.description())
                    .withAttribute("period-id", period.id())
                    .withAttribute("date-range", period.dateRange() != null ? period.dateRange() : "");
            var periodScope = ctx.buildPeriodScope(period);
            input = applyScope(input, "observation", periodScope);
            ctx.storeAndRecord(input, "period", period.id(), "compilePeriod.observation");
            ctx.memoryCount++;
        }
        for (var psych : period.psychBlocks()) {
            var periodPsychScope = ctx.buildPeriodScope(period);
            storePsychMemories(psych, subjectId, period.id(), periodPsychScope, ctx);
        }
        for (var event : period.events()) {
            if (event.meta().supersededBy() != null) {continue;}
            compileEvent(event, ctx);
        }
        for (var subPeriod : period.subPeriods()) {
            if (subPeriod.meta().supersededBy() != null) {continue;}
            compilePeriod(subPeriod, ctx);
        }
    }

    private static void compileEntityPeriodEvents(BiomlBlock.Period period, CompileContext ctx) {
        for (var event : period.events()) {
            if (event.meta().supersededBy() != null) {continue;}
            compileEvent(event, ctx);
        }
        for (var subPeriod : period.subPeriods()) {
            if (subPeriod.meta().supersededBy() != null) {continue;}
            compileEntityPeriodEvents(subPeriod, ctx);
        }
    }

    private static void compilePeriodRelationships(BiomlBlock.Period period,
            String sourceNodeId, String sourceEntityRef, CompileContext ctx) {
        for (var rel : period.relationships()) {
            compileRelationship(rel, sourceNodeId, sourceEntityRef, ctx);
        }
        for (var subPeriod : period.subPeriods()) {
            compilePeriodRelationships(subPeriod, sourceNodeId, sourceEntityRef, ctx);
        }
    }

    private static void compilePeriodMemories(BiomlBlock.Period period,
            String entityRef, CompileContext ctx) {
        if (period.description() != null && !period.description().isBlank()) {
            String text = period.description();
            String entityName = ctx.resolveCanonicalName(entityRef);
            if (entityName != null) {
                text = entityName + ": " + text;
            }
            var subject = Subject.of("entity", entityRef);
            var input = MemoryInput.of(subject, EXPERIENCE, ctx.tenantId, text)
                    .withAttribute(ExperienceAttributeKeys.SUBJECT, entityName != null ? entityName : entityRef)
                    .withAttribute("period-id", period.id())
                    .withAttribute("date-range", period.dateRange() != null ? period.dateRange() : "");
            var periodScope = ctx.buildPeriodScope(period);
            input = applyScope(input, "observation", periodScope);
            ctx.storeAndRecord(input, "period", period.id(), "compilePeriodMemories.observation");
            ctx.memoryCount++;
        }
        boolean relational = !period.relationships().isEmpty();
        for (var psych : period.psychBlocks()) {
            var entityPeriodPsychScope = ctx.buildPeriodScope(period);
            storePsychMemories(psych, entityRef, period.id(), entityPeriodPsychScope, relational, ctx);
        }
        for (var subPeriod : period.subPeriods()) {
            if (subPeriod.meta().supersededBy() != null) {continue;}
            compilePeriodMemories(subPeriod, entityRef, ctx);
        }
    }

    private static void compilePeriodPsych(BiomlBlock.Period period,
            String nodeId, CompileContext ctx) {
        for (var psych : period.psychBlocks()) {
            if (psych.computed() != null) {
                applyComputedToNode(psych.computed(), nodeId, ctx);
            }
        }
    }

    private static void compileEvent(BiomlBlock.Event event, CompileContext ctx) {
        String subjectId = ctx.doc.header().subject();
        var scope = ctx.buildEventScope(event);
        boolean multiParticipant = event.participants().size() >= 2;

        if (multiParticipant && event.description() != null && !event.description().isBlank()) {
            var relSb = new StringBuilder(event.description());
            var participantNames = new ArrayList<String>();
            for (var p : event.participants()) {
                String name = ctx.resolveCanonicalName(p.entityRef());
                if (name != null) {participantNames.add(name);}
            }
            if (!participantNames.isEmpty()) {
                relSb.append(" Between: ").append(String.join(", ", participantNames)).append(".");
            }
            var relSubject = Subject.of("entity", subjectId);
            var relInput = MemoryInput.of(relSubject, RELATIONSHIP, ctx.tenantId, relSb.toString())
                    .withConfidence(mapConfidence(event.confidence()))
                    .withAttribute("kind", "interaction")
                    .withAttribute("event-id", event.id())
                    .withAttribute("when", event.when());
            relInput = applyScope(relInput, "relationship", scope);
            ctx.storeAndRecord(relInput, "event", event.id(), "compileEvent.relationship");
            ctx.memoryCount++;
        }

        for (var participant : event.participants()) {
            var sb = new StringBuilder();

            String participantName = ctx.resolveCanonicalName(participant.entityRef());
            if (participantName != null) {
                sb.append(participantName).append(": ");
            }

            sb.append(event.description());

            for (var psych : participant.psychBlocks()) {
                if (!psych.felt().isEmpty()) {
                    sb.append(" Felt: ").append(String.join(", ", psych.felt())).append(".");
                }
                if (!psych.mechanisms().isEmpty()) {
                    sb.append(" Mechanism: ").append(String.join(", ", psych.mechanisms())).append(".");
                }
            }

            appendRelates(event.relates(), sb, ctx);

            var subject = Subject.of("entity", participant.entityRef());
            String subjectName = participantName != null ? participantName : participant.entityRef();
            var input = MemoryInput.of(subject, EXPERIENCE, ctx.tenantId, sb.toString())
                                   .withConfidence(mapConfidence(event.confidence()))
                                   .withAttribute(ExperienceAttributeKeys.SUBJECT, subjectName)
                                   .withAttribute("event-id", event.id())
                                   .withAttribute("when", event.when())
                                   .withAttribute("role", participant.role());

            if (event.where() != null && !event.where().isEmpty()) {
                input = input.withAttribute("where", event.where());
            }
            if (event.source() != null && !event.source().isEmpty()) {
                input = input.withAttribute("source", event.source());
            }

            var computed = participant.psychBlocks().stream()
                                      .map(BiomlBlock.Psych::computed)
                                      .filter(c -> c != null)
                                      .findFirst()
                                      .orElse(null);

            if (computed != null && !computed.appraisal().isEmpty()) {
                Double p = computed.appraisal().get("conduciveness");
                Double a = computed.appraisal().get("control");
                Double d = computed.appraisal().get("norm-compat");
                input = input.withPad(p, a, d);
            }

            input = applyScope(input, "observation", scope);
            ctx.storeAndRecord(input, "event", event.id(), "compileEvent.observation");
            ctx.memoryCount++;

            for (var psych : participant.psychBlocks()) {
                storePsychMemories(psych, participant.entityRef(), event.id(), scope, multiParticipant, ctx);
            }
        }

        if (event.participants().isEmpty()) {
            var sb = new StringBuilder(event.description());
            appendRelates(event.relates(), sb, ctx);

            var subject = Subject.of("entity", subjectId);
            String subjectName = ctx.resolveCanonicalName(subjectId);
            var input = MemoryInput.of(subject, EXPERIENCE, ctx.tenantId, sb.toString())
                                   .withConfidence(mapConfidence(event.confidence()))
                                   .withAttribute(ExperienceAttributeKeys.SUBJECT, subjectName != null ? subjectName : subjectId)
                                   .withAttribute("event-id", event.id())
                                   .withAttribute("when", event.when());
            input = applyScope(input, "observation", scope);
            ctx.storeAndRecord(input, "event", event.id(), "compileEvent.observation");
            ctx.memoryCount++;
        }
    }

    private static void appendRelates(java.util.List<String> relates, StringBuilder sb, CompileContext ctx) {
        if (relates == null || relates.isEmpty()) {return;}
        var names = new java.util.ArrayList<String>();
        for (String ref : relates) {
            String name = ctx.resolveCanonicalName(ref);
            if (name != null) {
                names.add(name);
            }
        }
        if (!names.isEmpty()) {
            sb.append(" Related to: ").append(String.join(", ", names)).append(".");
        }
    }


    private static void compileRelationship(BiomlBlock.Relationship rel,
                                            String sourceNodeId, String sourceEntityRef,
                                            CompileContext ctx) {
        String targetNodeId = resolveEntityNode(rel.target(), ctx);
        if (targetNodeId == null) {return;}
        var edgeInput = EdgeInput.of(sourceNodeId, targetNodeId, rel.type())
                .withConfidence(Confidence.stated(1.0, Instant.now()));
        String edgeId = ctx.mindMap.addEdge(edgeInput, ctx.tenantId);
        ctx.edgeCount++;
        ctx.provenance.record(new AtomAddress(AtomAddress.Kind.EDGE, edgeId, null),
                new SourceLocation("relationship", rel.type(), rel.target()), "compileRelationship.edge");

        String sourceName = ctx.resolveCanonicalName(sourceEntityRef);
        String targetName = ctx.resolveCanonicalName(rel.target());
        if (sourceName == null) {sourceName = sourceEntityRef;}
        if (targetName == null) {targetName = rel.target();}
        String text = sourceName + ": " + rel.type() + " relationship with " + targetName;
        var subject = Subject.of("entity", sourceEntityRef);
        var scope = MemoryScope.empty();
        String sourceTyped = ctx.resolveInlineTyped(sourceEntityRef);
        String targetTyped = ctx.resolveInlineTyped(rel.target());
        var related = new ArrayList<String>();
        var mentioned = new ArrayList<String>();
        if (targetTyped != null) {
            related.add(targetTyped);
            mentioned.add(targetTyped);
        }
        if (sourceTyped != null && !mentioned.contains(sourceTyped)) {
            mentioned.add(sourceTyped);
        }
        scope = scope.withEntities(List.copyOf(related), List.copyOf(mentioned));
        var input = MemoryInput.of(subject, RELATIONSHIP, ctx.tenantId, text)
                .withAttribute("kind", "relationship-edge")
                .withAttribute("relationship-type", rel.type())
                .withAttribute("target-entity", rel.target());
        input = applyScope(input, "relationship", scope);
        ctx.storeAndRecord(input, "relationship", rel.type() + ":" + rel.target(), "compileRelationship.memory");
        ctx.memoryCount++;
    }

    private static void compileCognitive(BiomlBlock.Cognitive cognitive, CompileContext ctx) {
        boolean isGoal = "goal".equals(cognitive.kind());
        String subgraphType = isGoal ? SubgraphTypes.GOAL : SubgraphTypes.COGNITIVE;
        String subgraphName = isGoal ? "goal" : "cognitive";
        String subgraphId = ctx.getOrCreateSubgraph(subgraphType, subgraphName);
        var nodeInput = NodeInput.of(cognitive.id(), subgraphId)
                                 .withConfidence(mapConfidence(cognitive.confidence()))
                                 .withProperty("kind", cognitive.kind())
                                 .withProperty("content", cognitive.content());
        if (isGoal) {
            nodeInput = nodeInput.withProperty("description", cognitive.content())
                                 .withProperty("status", "active")
                                 .withProperty("recognitionSource", "authored");
        }

        if (cognitive.sources() != null && !cognitive.sources().isEmpty()) {
            nodeInput = nodeInput.withProperty("source-passages", String.join(",", cognitive.sources()));
        }

        String nodeId = ctx.mindMap.addNode(nodeInput, ctx.tenantId);
        ctx.nodeCount++;
        ctx.provenance.record(new AtomAddress(AtomAddress.Kind.NODE_PROP, nodeId, "kind"),
                new SourceLocation("cognitive", cognitive.id(), "kind"), "compileCognitive.node");
        ctx.provenance.record(new AtomAddress(AtomAddress.Kind.NODE_PROP, nodeId, "content"),
                new SourceLocation("cognitive", cognitive.id(), "content"), "compileCognitive.node");

        if (cognitive.holder() != null && !cognitive.holder().isEmpty()) {
            String holderNodeId = resolveEntityNode(cognitive.holder(), ctx);
            if (holderNodeId != null) {
                var edge = EdgeInput.of(holderNodeId, nodeId, "holds-" + cognitive.kind())
                        .withConfidence(mapConfidence(cognitive.confidence()));
                String edgeId = ctx.mindMap.addEdge(edge, ctx.tenantId);
                ctx.edgeCount++;
                ctx.provenance.record(new AtomAddress(AtomAddress.Kind.EDGE, edgeId, null),
                        new SourceLocation("cognitive", cognitive.id(), "holder"), "compileCognitive.edge");
            }
        }

        if (cognitive.content() != null && !cognitive.content().isBlank()) {
            String holderId = cognitive.holder() != null ? cognitive.holder() : ctx.doc.header().subject();
            var subject = Subject.of("entity", holderId);
            var domain = "relationship".equals(cognitive.kind()) ? RELATIONSHIP : REFLECTION;
            var input = MemoryInput.of(subject, domain, ctx.tenantId, cognitive.content())
                    .withConfidence(mapConfidence(cognitive.confidence()))
                    .withAttribute("kind", cognitive.kind())
                    .withAttribute("cognitive-id", cognitive.id());

            var cogScope = MemoryScope.empty();
            if (cognitive.holder() != null) {
                String holderTyped = ctx.resolveInlineTyped(cognitive.holder());
                if (holderTyped != null) {
                    cogScope = cogScope.withEntities(List.of(holderTyped), List.of(holderTyped));
                }
            }
            input = applyScope(input, "reflection", cogScope);

            ctx.storeAndRecord(input, "cognitive", cognitive.id(), "compileCognitive");
            ctx.memoryCount++;
        }

        for (var period : cognitive.periods()) {
            if (period.meta().supersededBy() != null) {continue;}
            compilePeriod(period, ctx);
        }
    }

    private static void compileTheme(BiomlBlock.Theme theme, CompileContext ctx) {
        if (theme.description() != null && !theme.description().isBlank()) {
            String holderId = ctx.doc.header().subject();
            var subject = Subject.of("entity", holderId);

            var relatedTyped = new ArrayList<String>();
            var mentionedTyped = new ArrayList<String>();
            if (theme.relates() != null) {
                for (String ref : theme.relates()) {
                    String typed = ctx.resolveInlineTyped(ref);
                    if (typed != null) {
                        relatedTyped.add(typed);
                        mentionedTyped.add(typed);
                    }
                }
            }
            if (theme.manifestsIn() != null) {
                for (String ref : theme.manifestsIn()) {
                    String typed = ctx.resolveInlineTyped(ref);
                    if (typed != null && !mentionedTyped.contains(typed)) {
                        mentionedTyped.add(typed);
                    }
                }
            }
            var themeScope = MemoryScope.empty()
                    .withEntities(List.copyOf(relatedTyped), List.copyOf(mentionedTyped));

            var input = MemoryInput.of(subject, REFLECTION, ctx.tenantId, theme.description())
                    .withAttribute("kind", theme.kind())
                    .withAttribute("theme-id", theme.id());
            input = applyScope(input, "reflection", themeScope);
            ctx.storeAndRecord(input, "theme", theme.id(), "compileTheme");
            ctx.memoryCount++;
        }
        for (var psych : theme.psychBlocks()) {
            storePsychMemories(psych, ctx.doc.header().subject(), theme.id(), MemoryScope.empty(), ctx);
        }
    }

    private static void compileAmbivalentTension(BiomlBlock.AmbivalentTension tension, CompileContext ctx) {
        String subjectNodeId = resolveEntityNode(tension.subject(), ctx);
        if (subjectNodeId == null) {return;}

        String cogSubgraphId = ctx.getOrCreateSubgraph(SubgraphTypes.COGNITIVE, "cognitive");

        if (tension.approach() != null) {
            compileStancePole(tension, tension.approach(), "approach", subjectNodeId, cogSubgraphId, ctx);
        }
        if (tension.avoidance() != null) {
            compileStancePole(tension, tension.avoidance(), "avoidance", subjectNodeId, cogSubgraphId, ctx);
        }
    }

    private static void compileStancePole(BiomlBlock.AmbivalentTension tension,
                                          BiomlBlock.AmbivalentTension.Pole pole,
                                          String directionTrait,
                                          String subjectNodeId,
                                          String cogSubgraphId,
                                          CompileContext ctx) {
        var props = new LinkedHashMap<String, String>();
        props.put("subject-id", subjectNodeId);
        props.put("subject-name", tension.subject());
        props.put("description", pole.description());
        props.put("ambivalence-source", "authored");
        if (ctx.agentId != null) {props.put("agent-id", ctx.agentId);}

        var existingQuery = MindMapQuery.of(ctx.tenantId, 1)
                                        .withTraits(java.util.Set.of("evaluative-stance", directionTrait))
                                        .withPropertyFilter("subject-id", subjectNodeId);
        var existing = ctx.mindMap.search(existingQuery);

        if (!existing.isEmpty()) {
            String existingId = existing.getFirst().id();
            ctx.mindMap.updateNode(existingId,
                                   NodeUpdate.empty()
                                             .withName(pole.description())
                                             .withPad(pole.pleasure(), pole.arousal(), pole.dominance())
                                             .withPropertiesToSet(props),
                                   ctx.tenantId);
            return;
        }

        var nodeInput = NodeInput.of(pole.description(), cogSubgraphId)
                                 .withTraits(java.util.Set.of("evaluative-stance", directionTrait))
                                 .withPad(pole.pleasure(), pole.arousal(), pole.dominance())
                                 .withProvenance("biographical-import")
                                 .withProperties(props);

        String stanceId = ctx.mindMap.addNode(nodeInput, ctx.tenantId);
        ctx.nodeCount++;
        ctx.provenance.record(new AtomAddress(AtomAddress.Kind.NODE_PROP, stanceId, "description"),
                new SourceLocation("tension", tension.id(), directionTrait), "compileStancePole.node");

        String edgeId = ctx.mindMap.addEdge(EdgeInput.of(stanceId, subjectNodeId, "evaluates")
                                     .withConfidence(Confidence.stated(1.0, Instant.now()))
                                     .withProvenance("biographical-import"), ctx.tenantId);
        ctx.edgeCount++;
        ctx.provenance.record(new AtomAddress(AtomAddress.Kind.EDGE, edgeId, null),
                new SourceLocation("tension", tension.id(), "evaluates"), "compileStancePole.edge");
    }


    private static String resolveEntityNode(String entityRef, CompileContext ctx) {
        String existing = ctx.entityNodeIds.get(entityRef);
        if (existing != null) {return existing;}

        var resolved = ctx.mindMap.resolveNode(entityRef, null, ctx.tenantId);
        if (resolved != null) {
            ctx.entityNodeIds.put(entityRef, resolved.id());
            return resolved.id();
        }

        java.util.logging.Logger.getLogger("BiomlCompiler").warning(
                "Unresolved entity reference '" + entityRef + "' — skipping");
        return null;
    }

    private static void storePsychMemories(BiomlBlock.Psych psych,
                                           String entityRef, String contextId,
                                           MemoryScope scope, CompileContext ctx) {
        storePsychMemories(psych, entityRef, contextId, scope, false, ctx);
    }

    private static void storePsychMemories(BiomlBlock.Psych psych,
                                           String entityRef, String contextId,
                                           MemoryScope scope, boolean relational,
                                           CompileContext ctx) {
        var    subject     = Subject.of("entity", entityRef);
        String subjectName = ctx.resolveCanonicalName(entityRef);
        String subjectAttr = subjectName != null ? subjectName : entityRef;
        var relationalDomain = relational ? RELATIONSHIP : REFLECTION;
        var relationalEventType = relational ? "relationship" : "reflection";
        if (!psych.felt().isEmpty()) {
            var input = MemoryInput.of(subject, MOOD, ctx.tenantId,
                                       String.join("; ", psych.felt()))
                                   .withAttribute(ExperienceAttributeKeys.SUBJECT, subjectAttr)
                                   .withAttribute("context-id", contextId);
            input = applyScope(input, "mood-snapshot", scope);
            ctx.storeAndRecord(input, "psych", contextId, "storePsych.felt");
            ctx.memoryCount++;
        }
        if (!psych.patterns().isEmpty()) {
            var input = MemoryInput.of(subject, relationalDomain, ctx.tenantId,
                                       String.join("; ", psych.patterns()))
                                   .withAttribute(ExperienceAttributeKeys.SUBJECT, subjectAttr)
                                   .withAttribute("context-id", contextId)
                                   .withAttribute("kind", "pattern");
            input = applyScope(input, relationalEventType, scope);
            ctx.storeAndRecord(input, "psych", contextId, "storePsych.patterns");
            ctx.memoryCount++;
        }
        if (!psych.mechanisms().isEmpty()) {
            var input = MemoryInput.of(subject, relationalDomain, ctx.tenantId,
                                       String.join("; ", psych.mechanisms()))
                                   .withAttribute(ExperienceAttributeKeys.SUBJECT, subjectAttr)
                                   .withAttribute("context-id", contextId)
                                   .withAttribute("kind", "mechanism");
            input = applyScope(input, relationalEventType, scope);
            ctx.storeAndRecord(input, "psych", contextId, "storePsych.mechanisms");
            ctx.memoryCount++;
        }
        if (!psych.behavioral().isEmpty()) {
            var input = MemoryInput.of(subject, EXPERIENCE, ctx.tenantId,
                                       String.join("; ", psych.behavioral()))
                                   .withAttribute(ExperienceAttributeKeys.SUBJECT, subjectAttr)
                                   .withAttribute("context-id", contextId)
                                   .withAttribute("kind", "behavioral");
            input = applyScope(input, "observation", scope);
            ctx.storeAndRecord(input, "psych", contextId, "storePsych.behavioral");
            ctx.memoryCount++;
        }
        if (!psych.triggers().isEmpty()) {
            var input = MemoryInput.of(subject, relationalDomain, ctx.tenantId,
                                       String.join("; ", psych.triggers()))
                                   .withAttribute(ExperienceAttributeKeys.SUBJECT, subjectAttr)
                                   .withAttribute("context-id", contextId)
                                   .withAttribute("kind", "trigger");
            input = applyScope(input, relationalEventType, scope);
            ctx.storeAndRecord(input, "psych", contextId, "storePsych.triggers");
            ctx.memoryCount++;
        }
    }

    private static void applyComputedToNode(BiomlBlock.Computed computed,
            String nodeId, CompileContext ctx) {
        Double p = computed.appraisal().get("conduciveness");
        Double a = computed.appraisal().get("control");
        Double d = computed.appraisal().get("norm-compat");
        if (p != null || a != null || d != null) {
            ctx.mindMap.updateNode(nodeId,
                    NodeUpdate.empty().withPad(p, a, d), ctx.tenantId);
        }
    }


    private static boolean compilePersonality(BiomlBlock.Personality personality,
                                              CompileContext ctx) {
        if (personality == null || ctx.registry == null || ctx.agentId == null) {
            return false;
        }
        if (personality.disposition().isEmpty()) {return false;}

        var axes = new DispositionAxes(
                personality.disposition().getOrDefault("socialOrient", "moderate"),
                personality.disposition().getOrDefault("ruleFollowing", "moderate"),
                personality.disposition().getOrDefault("riskAppetite", "moderate"),
                personality.disposition().getOrDefault("autonomy", "moderate"),
                personality.disposition().getOrDefault("conflictMode", "moderate"));

        var facets = new ArrayList<PersonalityFacet>();
        for (var entry : personality.facets().entrySet()) {
            String normalized = normalizeFacetName(entry.getKey());
            double score      = Math.max(0.0, Math.min(1.0, entry.getValue() / 100.0));
            facets.add(new PersonalityFacet(normalized, score, "bioml"));
        }

        var descriptor = new DescriptorView(ctx.agentId, axes,
                                            List.of(), List.of(), null, facets);
        var defaults = CognitiveDerivationEngine.derive(descriptor);
        ctx.registry.register(defaults);
        return true;
    }

    private static String normalizeFacetName(String name) {
        var     sb        = new StringBuilder();
        boolean nextUpper = true;
        for (char c : name.replace('_', ' ').toCharArray()) {
            if (Character.isWhitespace(c)) {
                nextUpper = true;
                sb.append(c);
            } else if (nextUpper) {
                sb.append(Character.toUpperCase(c));
                nextUpper = false;
            } else {
                sb.append(Character.toLowerCase(c));
                nextUpper = false;
            }
        }
        return sb.toString();
    }

    private static Confidence mapConfidence(String confidenceStr) {
        if (confidenceStr == null || confidenceStr.isEmpty()) {
            return Confidence.unknown(0.5);
        }
        var now = Instant.now();
        return switch (confidenceStr) {
            case "stated" -> Confidence.stated(1.0, now);
            case "inferred" -> Confidence.inferred(0.7, now);
            case "speculated" -> Confidence.speculated(0.4, now);
            default -> Confidence.unknown(0.5);
        };
    }

    private static String mapEntityTypeToSubgraph(String entityType) {
        if (entityType == null || entityType.isEmpty()) return SubgraphTypes.GENERAL;
        return switch (entityType) {
            case "person" -> SubgraphTypes.PERSON;
            case "place" -> SubgraphTypes.PLACE;
            case "organisation" -> SubgraphTypes.ORGANISATION;
            case "concept" -> SubgraphTypes.CONCEPT;
            case "activity" -> SubgraphTypes.ACTIVITY;
            default -> SubgraphTypes.GENERAL;
        };
    }


    private static MemoryInput applyScope(MemoryInput input, String eventType, MemoryScope scope) {
        input = input.withAttribute(ExperienceAttributeKeys.EVENT_TYPE, eventType);
        if (scope.period() != null && !scope.period().isBlank()) {
            input = input.withAttribute(ExperienceAttributeKeys.PERIOD, scope.period());
        }
        if (!scope.relatedEntities().isEmpty()) {
            input = input.withAttribute(ExperienceAttributeKeys.RELATED_ENTITIES,
                                        String.join(", ", scope.relatedEntities()));
        }
        if (!scope.mentionedEntities().isEmpty()) {
            input = input.withAttribute(ExperienceAttributeKeys.MENTIONED_ENTITIES,
                                        String.join(", ", scope.mentionedEntities()));
        }
        if (scope.developmentalPeriod() != null) {
            input = input.withAttribute(ExperienceAttributeKeys.DEVELOPMENTAL_PERIOD,
                                        scope.developmentalPeriod());
        }
        return input;
    }

    private static class CompileContext {
        final BiomlDocument             doc;
        final MindMapStore              mindMap;
        final CaseMemoryStore           memory;
        final String                    tenantId;
        final CognitiveDefaultsRegistry registry;
        final String                    agentId;
        final Map<String, String>       entityNodeIds = new LinkedHashMap<>();
        final Map<String, String>       subgraphIds   = new LinkedHashMap<>();
        int nodeCount;
        int edgeCount;
        int memoryCount;
        final Map<String, String> canonicalNames = new LinkedHashMap<>();
        final Map<String, String> entityTypes    = new LinkedHashMap<>();
        Integer subjectBornYear;
        final ProvenanceIndex provenance = new ProvenanceIndex();

        CompileContext(BiomlDocument doc, MindMapStore mindMap,
                       CaseMemoryStore memory, String tenantId,
                       CognitiveDefaultsRegistry registry, String agentId) {
            this.doc      = doc;
            this.mindMap  = mindMap;
            this.memory   = memory;
            this.tenantId = tenantId;
            this.registry = registry;
            this.agentId  = agentId;
        }

        private static final Map<String, String> SCOPE_ATTR_RULES = Map.of(
                ExperienceAttributeKeys.EVENT_TYPE, "applyScope.eventType",
                ExperienceAttributeKeys.PERIOD, "applyScope.period",
                ExperienceAttributeKeys.RELATED_ENTITIES, "applyScope.relatedEntities",
                ExperienceAttributeKeys.MENTIONED_ENTITIES, "applyScope.mentionedEntities",
                ExperienceAttributeKeys.DEVELOPMENTAL_PERIOD, "applyScope.developmentalPeriod"
        );

        String storeAndRecord(MemoryInput input, String blockType, String blockId, String rule) {
            String memoryId = memory.store(input);
            provenance.record(new AtomAddress(AtomAddress.Kind.MEMORY_TEXT, memoryId, null),
                    new SourceLocation(blockType, blockId, "text"), rule);
            for (var attr : input.attributes().entrySet()) {
                String attrRule = SCOPE_ATTR_RULES.getOrDefault(attr.getKey(), rule);
                provenance.record(new AtomAddress(AtomAddress.Kind.MEMORY_ATTR, memoryId, attr.getKey()),
                        new SourceLocation(blockType, blockId, attr.getKey()), attrRule);
            }
            if (input.pleasure() != null || input.arousal() != null || input.dominance() != null) {
                provenance.record(new AtomAddress(AtomAddress.Kind.MEMORY_PAD, memoryId, null),
                        new SourceLocation(blockType, blockId, "pad"), rule + ".pad");
            }
            return memoryId;
        }

        String getOrCreateSubgraph(String type, String name) {
            return subgraphIds.computeIfAbsent(type, t -> {
                var input = new SubgraphInput(name, t, null);
                return mindMap.createSubgraph(input, tenantId);
            });
        }

        String resolveCanonicalName(String entityRef) {
            String cached = canonicalNames.get(entityRef);
            if (cached != null) {return cached;}
            String nodeId = entityNodeIds.get(entityRef);
            if (nodeId == null) {return null;}
            var node = mindMap.getNode(nodeId, tenantId);
            if (node == null) {return null;}
            canonicalNames.put(entityRef, node.name());
            return node.name();
        }

        String resolveEntityType(String entityRef) {
            return entityTypes.get(entityRef);
        }

        String resolveInlineTyped(String entityRef) {
            String name = resolveCanonicalName(entityRef);
            if (name == null) {return null;}
            String type = resolveEntityType(entityRef);
            if (type == null) {return name;}
            return name + "[" + type + "]";
        }

        List<String> resolveInlineTypedList(List<String> refs) {
            if (refs == null || refs.isEmpty()) {return List.of();}
            var names = new ArrayList<String>();
            for (String ref : refs) {
                String typed = resolveInlineTyped(ref);
                if (typed != null) {names.add(typed);}
            }
            return List.copyOf(names);
        }

        MemoryScope buildEventScope(BiomlBlock.Event event) {
            var relatedTyped   = resolveInlineTypedList(event.relates());
            var mentionedTyped = new ArrayList<>(relatedTyped);
            for (var p : event.participants()) {
                String typed = resolveInlineTyped(p.entityRef());
                if (typed != null && !mentionedTyped.contains(typed)) {
                    mentionedTyped.add(typed);
                }
            }
            String dp = deriveDevelopmentalPeriod(event.when());
            return new MemoryScope(event.when(), relatedTyped, List.copyOf(mentionedTyped), dp);
        }

        MemoryScope buildPeriodScope(BiomlBlock.Period period) {
            String dp = deriveDevelopmentalPeriod(period.dateRange());
            return new MemoryScope(period.dateRange(), List.of(), List.of(), dp);
        }

        String deriveDevelopmentalPeriod(String dateStr) {
            if (dateStr == null || dateStr.isBlank()) {return null;}
            if (subjectBornYear == null) {return null;}
            try {
                String yearPart = dateStr.replaceAll("[^0-9].*", "");
                if (yearPart.length() < 4) {return null;}
                int year = Integer.parseInt(yearPart.substring(0, 4));
                int age  = year - subjectBornYear;
                if (age < 0) {return null;}
                if (age <= 12) {return "childhood (0-12)";}
                if (age <= 17) {return "adolescence (13-17)";}
                if (age <= 30) {return "early_adulthood (18-30)";}
                return "adulthood (30+)";
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }
}
