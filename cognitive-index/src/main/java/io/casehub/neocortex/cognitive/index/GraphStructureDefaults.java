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


public record GraphStructureDefaults(
    double connectiveBias
) {
    // (A bucketed inferenceStyle was removed on 2026-12-12, B7: nothing read it; EdgeInferencePhase reads connectiveBias.)

    public GraphStructureDefaults {
        if (connectiveBias < 0.0 || connectiveBias > 1.0)
            throw new IllegalArgumentException("connectiveBias must be in [0,1], got " + connectiveBias);
    }

    public static GraphStructureDefaults defaults() {
        return new GraphStructureDefaults(0.5);
    }
}
