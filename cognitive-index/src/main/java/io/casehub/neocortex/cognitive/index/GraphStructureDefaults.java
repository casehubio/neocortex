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
package io.casehub.neocortex.cognitive.index;

import java.util.Objects;

/**
 * Derived graph-structure settings of an agent.
 *
 * <p><b>Provenance:</b> unsourced — {@code inferenceStyle}: {@code CognitiveDerivationEngine.deriveGraphStructure}
 * labels an agent CONNECTIVE when its connective bias is above 0.6, CATEGORICAL when it is below 0.4 and BALANCED
 * between. The label is named as a derived output in the design
 * (docs/specs/issue-758-pipeline-wiring-and-corpus/2026-11-02-cognitive-eidos-bridge-design.md, derivation pathway 7);
 * no source is recorded for the three-way split or for the cut points 0.6 and 0.4 in the citation audits
 * (docs/research/2026-11-29-citation-audit.md, docs/research/2026-12-12-citation-audit-2.md) or in
 * docs/research/2026-12-13-decision-literature.md; not yet searched with a browser (2026-12-13).
 *
 * <p>Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance). The edge
 * inference phase reads the numeric connective bias, not this label. The component and its derivation were removed on
 * 2026-12-12 (B7) for having no reader, and restored on 2026-12-13: that is not a reason to delete under the
 * provenance rule.
 *
 * @param inferenceStyle three-way label of {@code connectiveBias}; required (a profile that sets
 *                       {@code graphStructure} must give it).
 * @param connectiveBias the derived connective bias, in [0, 1]; the edge inference phase reads it.
 */
public record GraphStructureDefaults(
    InferenceStyle inferenceStyle,
    double connectiveBias
) {
    /**
     * The three inference-style labels.
     *
     * <p><b>Provenance:</b> unsourced — see the record's {@code inferenceStyle} component: no source is recorded for
     * the three-way split or its cut points; not yet searched with a browser (2026-12-13).
     *
     * <p>Derived, no reader yet — unfinished wiring to track, not dead code (see CLAUDE.md, Provenance).
     */
    public enum InferenceStyle { CONNECTIVE, CATEGORICAL, BALANCED }

    public GraphStructureDefaults {
        Objects.requireNonNull(inferenceStyle, "inferenceStyle required");
        if (connectiveBias < 0.0 || connectiveBias > 1.0)
            throw new IllegalArgumentException("connectiveBias must be in [0,1], got " + connectiveBias);
    }

    public static GraphStructureDefaults defaults() {
        return new GraphStructureDefaults(InferenceStyle.BALANCED, 0.5);
    }
}
