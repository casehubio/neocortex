/*
 * Copyright 2026-Present The Case Hub Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.casehub.neocortex.cognition.core;

import io.casehub.neocortex.cognition.core.CognitionConfig.Subsystem;
import io.casehub.neocortex.cognition.drive.DriveAxis;
import io.casehub.neocortex.cognition.drive.DriveComposer;
import io.casehub.neocortex.cognition.drive.DriveConfig;
import io.casehub.neocortex.cognition.drive.DriveIntensity;
import io.casehub.neocortex.cognition.drive.DriveOrchestrator;
import io.casehub.neocortex.cognition.drive.DriveSource;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelConfig;
import io.casehub.neocortex.cognition.mentalmodel.MentalModelOrchestrator;
import io.casehub.neocortex.cognition.mood.MoodConfig;
import io.casehub.neocortex.cognition.mood.MoodOrchestrator;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The manifest must tell a host which capabilities will actually do something, so that a
 * capability whose flag is on but which has nothing wired behind it is visible at start-up.
 */
class CapabilityManifestTest {

    private static final DriveSource NOOP_DRIVE = (a, t) -> new DriveIntensity(DriveAxis.CURIOSITY, 0.0, "none");

    private final MoodOrchestrator mood = new MoodOrchestrator(MoodConfig.defaults());
    private final DriveOrchestrator drives = new DriveOrchestrator(
            NOOP_DRIVE, NOOP_DRIVE, NOOP_DRIVE, NOOP_DRIVE,
            mood, new DriveComposer(), DriveConfig.defaults());

    private static Map<String, CapabilityStatus> byName(List<CapabilityStatus> manifest) {
        return manifest.stream().collect(Collectors.toMap(CapabilityStatus::name, Function.identity()));
    }

    @Test
    void manifestCoversEverySubsystemFlag() {
        var core = CognitivePipelineBuilder.create(mood, drives).build();
        var names = byName(core.capabilityManifest()).keySet();
        for (Subsystem subsystem : Subsystem.values()) {
            assertThat(names).contains(CapabilityStatus.nameOf(subsystem));
        }
    }

    /**
     * A5: behavioural attractors come from behavioural synthesis, which classifies each experience with a
     * {@code SituationClassifier}; without one nothing reaches the behavioural section, so the manifest
     * must not report it as wired.
     */
    @Test
    void withoutASituationClassifierBehaviouralSynthesisIsReportedAsNotWired() {
        var store = new io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore();
        var without = byName(CognitivePipelineBuilder.create(mood, drives).mindMapStore(store).build().capabilityManifest());
        assertThat(without.get("behavioral").wired()).isFalse();
        assertThat(without.get("behavioral").note()).contains("SituationClassifier");
        assertThat(without.get("caps-situations").wired()).isFalse();

        var topology = new io.casehub.neocortex.caps.engine.VolatileCapsEngine().topology();
        var with = byName(CognitivePipelineBuilder.create(mood, drives).mindMapStore(store)
                .situationClassifier(new io.casehub.neocortex.caps.engine.RuleBasedSituationClassifier(topology))
                .build().capabilityManifest());
        assertThat(with.get("behavioral").wired()).isTrue();
        assertThat(with.get("caps-situations").wired()).isTrue();
    }

    /**
     * B3: the character-drive nodes ({@code cognitiveKind=drive-intensity}) and the relational-schema,
     * personality-facet and attachment-style nodes are read by the core and by consolidation phases but written
     * by no neocortex code; a host seeds them. The manifest must say so instead of reporting the sections that
     * read them as plainly live.
     */
    @Test
    void characterNodesAreReportedAsHostSupplied() {
        var store = new io.casehub.neocortex.mindmap.inmem.InMemoryMindMapStore();
        var manifest = byName(CognitivePipelineBuilder.create(mood, drives).mindMapStore(store).build().capabilityManifest());

        var nodes = manifest.get("character-nodes");
        assertThat(nodes).isNotNull();
        assertThat(nodes.hostSupplied()).isTrue();
        assertThat(nodes.note()).contains("drive-intensity", "relational-schema", "personality-facet", "attachment-style");
        assertThat(nodes.toString()).contains("host-supplied");
        assertThat(manifest.get("character-drives").hostSupplied()).isTrue();
        assertThat(manifest.get("needs-pyramid").hostSupplied()).isTrue();
        assertThat(manifest.get("mood").hostSupplied()).isFalse();
    }

    /**
     * B5, B6, B8: classes the core never constructs are listed in the manifest with why, as "off" (nothing a host
     * gets by default) or host-supplied, so a host reading the manifest is not left to find them in the sources.
     */
    @Test
    void classesTheCoreNeverBuildsAreReportedWithTheirReason() {
        var manifest = byName(CognitivePipelineBuilder.create(mood, drives).build().capabilityManifest());
        for (String off : List.of("mood-congruent-goal-appraisal", "heuristic-action-appraisal", "cbr-record-hygiene")) {
            assertThat(manifest.get(off)).as(off).isNotNull();
            assertThat(manifest.get(off).enabled()).as(off).isFalse();
            assertThat(manifest.get(off).note()).as(off).contains("not wired");
        }
        for (String host : List.of("group-narrative", "corpus-knowledge-section", "recurrence-expansion", "snapshot-store",
                                   "drive-goal-bridge", "action-emotions")) {
            assertThat(manifest.get(host)).as(host).isNotNull();
            assertThat(manifest.get(host).hostSupplied()).as(host).isTrue();
        }
        // The action-emotion path says what it does not do yet, so the gap is tracked where a host reads it.
        assertThat(manifest.get("action-emotions").note()).contains("Not done yet", "not regulated");
        assertThat(manifest.get("heuristic-action-appraisal").note()).doesNotContain("discards the emotions");
        var core = CognitivePipelineBuilder.create(mood, drives).build();
        assertThat(core.enabledButUnwired()).doesNotContain("mood-congruent-goal-appraisal", "heuristic-action-appraisal",
                                                           "cbr-record-hygiene");
    }

    @Test
    void minimalCoreReportsMoodAndDrivesLive() {
        var manifest = byName(CognitivePipelineBuilder.create(mood, drives).build().capabilityManifest());
        assertThat(manifest.get("mood").live()).isTrue();
        assertThat(manifest.get("drives").live()).isTrue();
    }

    @Test
    void enabledFlagWithNothingWiredIsReportedAsNotLive() {
        var core = CognitivePipelineBuilder.create(mood, drives).build();
        var manifest = byName(core.capabilityManifest());

        for (String name : List.of("mental-model", "regulation", "appraisal", "coping")) {
            assertThat(manifest.get(name).enabled()).as("%s flag", name).isTrue();
            assertThat(manifest.get(name).wired()).as("%s wired", name).isFalse();
            assertThat(manifest.get(name).live()).as("%s live", name).isFalse();
        }
        assertThat(core.enabledButUnwired()).contains("mental-model", "regulation", "appraisal", "coping");
    }

    @Test
    void wiringAnOrchestratorMakesItsCapabilityLive() {
        var mentalModel = new MentalModelOrchestrator(null, MentalModelConfig.defaults(), Clock.systemUTC(), null);
        var core = CognitivePipelineBuilder.create(mood, drives).mentalModel(mentalModel).build();

        assertThat(byName(core.capabilityManifest()).get("mental-model").live()).isTrue();
        assertThat(core.enabledButUnwired()).doesNotContain("mental-model");
    }

    @Test
    void disabledFlagIsNeverReportedAsUnwired() {
        var core = CognitivePipelineBuilder.create(mood, drives).config(CognitionConfig.none()).build();

        assertThat(core.enabledButUnwired()).isEmpty();
        assertThat(byName(core.capabilityManifest()).get("mood").live()).isFalse();
    }

    @Test
    void unflaggedComponentsAreListed() {
        var manifest = byName(CognitivePipelineBuilder.create(mood, drives).build().capabilityManifest());
        assertThat(manifest).containsKeys("search-budget", "curiosity-section", "theory-of-mind", "gut-feeling",
                "proactive-regulation", "resource-pool", "journal", "snapshot-store", "cache-eviction");
        assertThat(manifest.get("journal").wired()).as("the default journal is a no-op").isFalse();
    }
}
