package rs.teslaris.sdg.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import rs.teslaris.core.model.commontypes.RecurrenceType;
import rs.teslaris.core.model.commontypes.ScheduledTaskMetadata;
import rs.teslaris.core.model.commontypes.ScheduledTaskType;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.sdg.SdgClassifiableSource;
import rs.teslaris.core.sdg.SdgSaveResult;
import rs.teslaris.core.service.interfaces.commontypes.TaskManagerService;
import rs.teslaris.sdg.client.SdgClassifierClient;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;
import rs.teslaris.sdg.exception.SdgClassificationNotConfiguredException;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.service.SdgBackfillServiceImpl;
import rs.teslaris.sdg.service.SdgBatchClassifier;
import rs.teslaris.sdg.source.SdgClassifiableSourceRegistry;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class SdgBackfillServiceTest {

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

    @Mock
    private TaskManagerService taskManagerService;

    @InjectMocks
    private SdgBackfillServiceImpl backfillService;

    private SdgClassifiableSource documents;

    private SdgClassifiableSource projects;


    @BeforeEach
    public void setUp() {
        when(settings.isConfigured()).thenReturn(true);
        when(settings.effectiveBatchSize()).thenReturn(2);
        when(classifierClient.isHealthy()).thenReturn(true);
        when(guard.startFullBackfill()).thenReturn(true);
        when(batchClassifier.classify(any(), any())).thenReturn(SdgSaveResult.empty());

        documents = mock(SdgClassifiableSource.class);
        when(documents.target()).thenReturn(SdgClassificationTarget.DOCUMENT);
        projects = mock(SdgClassifiableSource.class);
        when(projects.target()).thenReturn(SdgClassificationTarget.PROJECT);
    }

    @Test
    public void shouldRefuseSchedulingWhenNotConfigured() {
        when(settings.isConfigured()).thenReturn(false);

        assertThrows(SdgClassificationNotConfiguredException.class,
            () -> backfillService.scheduleBackfill(Instant.now(),
                List.of(SdgClassificationTarget.DOCUMENT), 1, RecurrenceType.ONCE));

        verify(taskManagerService, never()).scheduleTask(anyString(), any(), any(), any(),
            any());
    }

    @Test
    public void shouldScheduleTaskWithTargetsInRunOrder() {
        var timeToRun = Instant.now().plusSeconds(60);
        when(taskManagerService.scheduleTask(anyString(), eq(timeToRun), any(), eq(7),
            eq(RecurrenceType.ONCE))).thenReturn("task-id");

        backfillService.scheduleBackfill(timeToRun,
            List.of(SdgClassificationTarget.PERSON, SdgClassificationTarget.DOCUMENT,
                SdgClassificationTarget.PERSON), 7, RecurrenceType.ONCE);

        var captor = ArgumentCaptor.forClass(ScheduledTaskMetadata.class);
        verify(taskManagerService).saveTaskMetadata(captor.capture());
        assertEquals(ScheduledTaskType.SDG_CLASSIFICATION_BACKFILL, captor.getValue().getType());
        assertEquals(List.of("DOCUMENT", "PERSON"),
            captor.getValue().getMetadata().get("targets"));
        assertEquals(7, captor.getValue().getMetadata().get("userId"));
    }

    @Test
    public void shouldRefuseSecondBackfill() {
        when(guard.startFullBackfill()).thenReturn(false);

        backfillService.performBackfill(List.of(SdgClassificationTarget.DOCUMENT));

        verify(sourceRegistry, never()).inRunOrder(any());
        verify(guard, never()).finishFullBackfill();
    }

    @Test
    public void shouldReclassifyEverythingOfRequestedTargetsWithoutBudget() {
        var targets = List.of(SdgClassificationTarget.PROJECT, SdgClassificationTarget.DOCUMENT);
        when(sourceRegistry.inRunOrder(targets)).thenReturn(List.of(documents, projects));
        when(documents.findAllIds(0, 2)).thenReturn(List.of(1, 2));
        when(documents.findAllIds(2, 2)).thenReturn(List.of(3, 4));
        when(documents.findAllIds(4, 2)).thenReturn(List.of(5, 6));
        when(documents.findAllIds(6, 2)).thenReturn(List.of());
        when(projects.findAllIds(0, 2)).thenReturn(List.of(8));
        when(projects.findAllIds(8, 2)).thenReturn(List.of());

        backfillService.performBackfill(targets);

        var order = inOrder(batchClassifier, guard);
        order.verify(batchClassifier).classify(documents, List.of(1, 2));
        order.verify(batchClassifier).classify(documents, List.of(3, 4));
        order.verify(batchClassifier).classify(documents, List.of(5, 6));
        order.verify(batchClassifier).classify(projects, List.of(8));
        order.verify(guard).finishFullBackfill();
        verify(documents, never()).findIdsWithoutGoals(anyInt(), anyInt());
    }

    @Test
    public void shouldNotStartWhenServiceIsUnhealthy() {
        when(classifierClient.isHealthy()).thenReturn(false);

        backfillService.performBackfill(List.of(SdgClassificationTarget.DOCUMENT));

        verify(guard, never()).startFullBackfill();
    }
}
