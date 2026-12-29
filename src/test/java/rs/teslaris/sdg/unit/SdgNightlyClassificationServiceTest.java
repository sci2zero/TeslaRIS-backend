package rs.teslaris.sdg.unit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.sdg.SdgClassifiableSource;
import rs.teslaris.core.sdg.SdgSaveResult;
import rs.teslaris.sdg.client.SdgClassifierAuthenticationException;
import rs.teslaris.sdg.client.SdgClassifierClient;
import rs.teslaris.sdg.client.SdgClassifierRequestException;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.service.SdgBatchClassifier;
import rs.teslaris.sdg.service.SdgNightlyClassificationService;
import rs.teslaris.sdg.source.SdgClassifiableSourceRegistry;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class SdgNightlyClassificationServiceTest {

    @Mock
    private SdgClassifierSettings settings;

    @Mock
    private SdgClassifierClient classifierClient;

    @Mock
    private SdgClassificationGuard guard;

    @Mock
    private SdgClassifiableSourceRegistry sourceRegistry;

    @Mock
    private SdgBatchClassifier batchClassifier;

    @InjectMocks
    private SdgNightlyClassificationService nightlyService;

    private SdgClassifiableSource documents;

    private SdgClassifiableSource persons;


    @BeforeEach
    public void setUp() {
        when(settings.isNightlyEnabled()).thenReturn(true);
        when(settings.isConfigured()).thenReturn(true);
        when(settings.getNightlyBudget()).thenReturn(5);
        when(settings.effectiveBatchSize()).thenReturn(2);
        when(classifierClient.isHealthy()).thenReturn(true);
        when(guard.tryStartNightly()).thenReturn(true);
        when(batchClassifier.classify(any(), any())).thenReturn(SdgSaveResult.empty());

        documents = mock(SdgClassifiableSource.class);
        when(documents.target()).thenReturn(SdgClassificationTarget.DOCUMENT);
        persons = mock(SdgClassifiableSource.class);
        when(persons.target()).thenReturn(SdgClassificationTarget.PERSON);
        when(sourceRegistry.inRunOrder()).thenReturn(List.of(documents, persons));
    }

    @Test
    public void shouldDoNothingWhenNightlyIsDisabled() {
        when(settings.isNightlyEnabled()).thenReturn(false);

        nightlyService.runNightly();

        verify(guard, never()).tryStartNightly();
        verify(batchClassifier, never()).classify(any(), any());
    }

    @Test
    public void shouldDoNothingWhenNotConfigured() {
        when(settings.isConfigured()).thenReturn(false);

        nightlyService.runNightly();

        verify(classifierClient, never()).isHealthy();
        verify(guard, never()).tryStartNightly();
    }

    @Test
    public void shouldSkipWhenServiceIsUnhealthy() {
        when(classifierClient.isHealthy()).thenReturn(false);

        nightlyService.runNightly();

        verify(guard, never()).tryStartNightly();
    }

    @Test
    public void shouldSkipWhenGuardIsBusy() {
        when(guard.tryStartNightly()).thenReturn(false);

        nightlyService.runNightly();

        verify(batchClassifier, never()).classify(any(), any());
        verify(guard, never()).finishNightly();
    }

    @Test
    public void shouldClassifyDocumentsFirstWithinBudgetUsingKeysetPaging() {
        when(documents.findIdsWithoutGoals(0, 2)).thenReturn(List.of(1, 2));
        when(documents.findIdsWithoutGoals(2, 2)).thenReturn(List.of(5, 9));
        when(documents.findIdsWithoutGoals(9, 1)).thenReturn(List.of());
        when(persons.findIdsWithoutGoals(0, 1)).thenReturn(List.of(4));

        nightlyService.runNightly();

        var order = inOrder(batchClassifier, guard);
        order.verify(batchClassifier).classify(documents, List.of(1, 2));
        order.verify(batchClassifier).classify(documents, List.of(5, 9));
        order.verify(batchClassifier).classify(persons, List.of(4));
        order.verify(guard).finishNightly();
    }

    @Test
    public void shouldNotTouchNextSourceWhenBudgetIsUsed() {
        when(documents.findIdsWithoutGoals(0, 2)).thenReturn(List.of(1, 2));
        when(documents.findIdsWithoutGoals(2, 2)).thenReturn(List.of(3, 4));
        when(documents.findIdsWithoutGoals(4, 1)).thenReturn(List.of(5));

        nightlyService.runNightly();

        verify(persons, never()).findIdsWithoutGoals(anyInt(), anyInt());
    }

    @Test
    public void shouldContinueAfterFailedBatch() {
        when(documents.findIdsWithoutGoals(0, 2)).thenReturn(List.of(1, 2));
        when(documents.findIdsWithoutGoals(2, 2)).thenReturn(List.of(3));
        when(documents.findIdsWithoutGoals(3, 2)).thenReturn(List.of());
        when(batchClassifier.classify(documents, List.of(1, 2)))
            .thenThrow(new SdgClassifierRequestException("failed"));

        nightlyService.runNightly();

        verify(batchClassifier).classify(documents, List.of(3));
    }

    @Test
    public void shouldEndRunOnAuthenticationFailure() {
        when(documents.findIdsWithoutGoals(0, 2)).thenReturn(List.of(1, 2));
        when(batchClassifier.classify(documents, List.of(1, 2)))
            .thenThrow(new SdgClassifierAuthenticationException("rejected"));

        nightlyService.runNightly();

        verify(persons, never()).findIdsWithoutGoals(anyInt(), anyInt());
        verify(guard).finishNightly();
    }

    @Test
    public void shouldStopWhenFullBackfillAsks() {
        when(guard.shouldNightlyStop()).thenReturn(true);

        nightlyService.runNightly();

        verify(documents, never()).findIdsWithoutGoals(anyInt(), anyInt());
        verify(persons, never()).findIdsWithoutGoals(eq(0), anyInt());
        verify(guard).finishNightly();
    }
}
