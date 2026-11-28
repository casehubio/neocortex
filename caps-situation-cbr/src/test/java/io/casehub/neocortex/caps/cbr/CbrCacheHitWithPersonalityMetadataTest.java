package io.casehub.neocortex.caps.cbr;

import io.casehub.neocortex.caps.ClassificationContext;
import io.casehub.neocortex.caps.ClassificationResult;
import io.casehub.neocortex.caps.SituationActivation;
import io.casehub.neocortex.caps.SituationClassifier;
import io.casehub.neocortex.memory.cbr.inmem.InMemoryCbrRecordStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Production metadata carries PID-5 facets and appraisal weights besides the disposition axes
 * (PersonalityMetadataEnricher). The cache must hit for a second identical classification with
 * that metadata, and must still keep personalities apart.
 */
class CbrCacheHitWithPersonalityMetadataTest {

    private SituationClassifier delegate;
    private CbrCachingSituationDecorator decorator;
    private final ClassificationContext ctx = ClassificationContext.of("tenant-1");

    @BeforeEach
    void setUp() {
        delegate = mock(SituationClassifier.class);
        when(delegate.classify(anyString(), any(), any())).thenReturn(new ClassificationResult(
                List.of(new SituationActivation("social_threat", 0.8))));
        InMemoryCbrRecordStore store = new InMemoryCbrRecordStore();
        decorator = new CbrCachingSituationDecorator(delegate, store, 0.85, "haiku-pid5");
        decorator.registerSchema();
    }

    private static Map<String, String> personality(String anxiousness, String threatWeight) {
        var m = new HashMap<String, String>();
        m.put("event-type", "observation");
        m.put("disposition.socialOrient", "collaborative");
        m.put("disposition.ruleFollowing", "principled");
        m.put("disposition.riskAppetite", "conservative");
        m.put("disposition.autonomy", "semi-autonomous");
        m.put("disposition.conflictMode", "avoiding");
        m.put("pid5.anxiousness", anxiousness);
        m.put("pid5.withdrawal", "0.3");
        m.put("appraisal.threatWeight", threatWeight);
        return m;
    }

    @Test
    void aSecondIdenticalClassificationIsACacheHit() {
        var metadata = personality("0.8", "1.2");
        var first = decorator.classify("a stranger shouts at me", metadata, ctx);
        var second = decorator.classify("a stranger shouts at me", metadata, ctx);

        verify(delegate, times(1)).classify(anyString(), any(), any());
        assertThat(second.activations()).isEqualTo(first.activations());
        assertThat(second.caseId()).isEqualTo(first.caseId()).isNotNull();
    }

    @Test
    void differentFacetsOrAppraisalWeightsDoNotShareAnEntry() {
        decorator.classify("a stranger shouts at me", personality("0.8", "1.2"), ctx);
        decorator.classify("a stranger shouts at me", personality("0.2", "1.2"), ctx);
        decorator.classify("a stranger shouts at me", personality("0.8", "0.7"), ctx);

        verify(delegate, times(3)).classify(anyString(), any(), any());
    }
}
