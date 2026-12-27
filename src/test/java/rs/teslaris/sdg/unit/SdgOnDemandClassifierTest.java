package rs.teslaris.sdg.unit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.sdg.SdgClassifiableSource;
import rs.teslaris.core.sdg.SdgSaveResult;
import rs.teslaris.sdg.client.SdgClassifierUnavailableException;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.service.SdgBatchClassifier;
import rs.teslaris.sdg.service.SdgOnDemandClassifier;
import rs.teslaris.sdg.source.PersonContributionSdgSource;
import rs.teslaris.sdg.source.SdgClassifiableSourceRegistry;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class SdgOnDemandClassifierTest {

    @Mock
    private SdgClassifierSettings settings;

    @Mock
    private SdgClassificationGuard guard;

    @Mock
    private SdgClassifiableSourceRegistry sourceRegistry;

    @Mock
    private PersonContributionSdgSource personContributionSource;

    @Mock
    private SdgBatchClassifier batchClassifier;

    private SdgClassifiableSource documents;

    private SdgClassifiableSource persons;

    private SdgOnDemandClassifier classifier;


    @BeforeEach
    public void setUp() {
        when(settings.isConfigured()).thenReturn(true);
        when(settings.effectiveBatchSize()).thenReturn(16);
        when(settings.getOnDemandMaxInFlight()).thenReturn(1);
        when(settings.getOnDemandRetryAfterMinutes()).thenReturn(30);
        when(guard.isBackfillActive()).thenReturn(false);
        when(batchClassifier.classify(any(), any())).thenReturn(SdgSaveResult.empty());
        when(personContributionSource.target())
            .thenReturn(SdgClassificationTarget.PERSON_CONTRIBUTION);
        when(personContributionSource.findDocumentContributionIdsWithoutGoals(any()))
            .thenReturn(List.of());

        documents = mock(SdgClassifiableSource.class);
        when(documents.target()).thenReturn(SdgClassificationTarget.DOCUMENT);
        when(sourceRegistry.find(SdgClassificationTarget.DOCUMENT))
            .thenReturn(Optional.of(documents));
        persons = mock(SdgClassifiableSource.class);
        when(persons.target()).thenReturn(SdgClassificationTarget.PERSON);
        when(sourceRegistry.find(SdgClassificationTarget.PERSON)).thenReturn(Optional.of(persons));

        classifier = new SdgOnDemandClassifier(settings, guard, sourceRegistry,
            personContributionSource, batchClassifier, Runnable::run);
    }

    @Test
    public void shouldClassifyMissingEntity() {
        when(persons.findIdsWithoutGoalsAmong(List.of(5))).thenReturn(List.of(5));

        assertTrue(classifier.requestClassification(SdgClassificationTarget.PERSON, 5));

        verify(batchClassifier).classify(persons, List.of(5));
    }

    @Test
    public void shouldNotClassifyEntityThatAlreadyHasGoalsOrNoText() {
        when(persons.findIdsWithoutGoalsAmong(List.of(5))).thenReturn(List.of());

        assertFalse(classifier.requestClassification(SdgClassificationTarget.PERSON, 5));

        verify(batchClassifier, never()).classify(any(), any());
    }

    @Test
    public void shouldAlsoClassifyMissingContributionsOfDocument() {
        when(documents.findIdsWithoutGoalsAmong(List.of(14))).thenReturn(List.of());
        when(personContributionSource.findDocumentContributionIdsWithoutGoals(14))
            .thenReturn(List.of(28, 29));
        when(personContributionSource.findIdsWithoutGoalsAmong(List.of(28, 29)))
            .thenReturn(List.of(28, 29));

        assertTrue(classifier.requestClassification(SdgClassificationTarget.DOCUMENT, 14));

        verify(batchClassifier).classify(personContributionSource, List.of(28, 29));
        verify(batchClassifier, never()).classify(documents, List.of(14));
    }

    @Test
    public void shouldDoNothingWhileBackfillIsActive() {
        when(guard.isBackfillActive()).thenReturn(true);

        assertFalse(classifier.requestClassification(SdgClassificationTarget.PERSON, 5));

        verify(persons, never()).findIdsWithoutGoalsAmong(any());
    }

    @Test
    public void shouldDoNothingWhenNotConfigured() {
        when(settings.isConfigured()).thenReturn(false);

        assertFalse(classifier.requestClassification(SdgClassificationTarget.PERSON, 5));

        verify(batchClassifier, never()).classify(any(), any());
    }

    @Test
    public void shouldNotRetryRecentlyTriedEntity() {
        when(persons.findIdsWithoutGoalsAmong(List.of(5))).thenReturn(List.of(5));
        when(batchClassifier.classify(any(), any()))
            .thenThrow(new SdgClassifierUnavailableException("down"));

        classifier.requestClassification(SdgClassificationTarget.PERSON, 5);
        classifier.requestClassification(SdgClassificationTarget.PERSON, 5);

        verify(batchClassifier, times(1)).classify(persons, List.of(5));
    }

    @Test
    public void shouldDropRequestWhileAnotherIsInFlight() throws Exception {
        when(persons.findIdsWithoutGoalsAmong(List.of(1))).thenReturn(List.of(1));
        when(persons.findIdsWithoutGoalsAmong(List.of(2))).thenReturn(List.of(2));
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        when(batchClassifier.classify(persons, List.of(1))).thenAnswer(invocation -> {
            started.countDown();
            release.await(5, TimeUnit.SECONDS);
            return SdgSaveResult.empty();
        });

        var first = new Thread(
            () -> classifier.requestClassification(SdgClassificationTarget.PERSON, 1));
        first.start();
        started.await(5, TimeUnit.SECONDS);

        assertFalse(classifier.requestClassification(SdgClassificationTarget.PERSON, 2));

        release.countDown();
        first.join(5000);

        verify(batchClassifier, never()).classify(persons, List.of(2));
    }
}
