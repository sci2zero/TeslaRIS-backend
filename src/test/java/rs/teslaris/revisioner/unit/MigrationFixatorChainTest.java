package rs.teslaris.revisioner.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.function.IntConsumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import rs.teslaris.core.util.migration.MigrationFollowUpGate;
import rs.teslaris.revisioner.model.MigrationFixatorStepEvent;
import rs.teslaris.revisioner.model.fixator.DataQualityFixatorPipeline;
import rs.teslaris.revisioner.repository.DataQualityFixatorPipelineRepository;
import rs.teslaris.revisioner.service.interfaces.DataQualityFixatorRunService;
import rs.teslaris.revisioner.util.AssessmentChainTracker;
import rs.teslaris.revisioner.util.MigrationFixatorChain;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class MigrationFixatorChainTest {

    private static final Instant SINCE = Instant.parse("2026-12-01T11:00:00Z");

    @Mock
    private DataQualityFixatorPipelineRepository pipelineRepository;

    @Mock
    private DataQualityFixatorRunService fixatorRunService;

    @Mock
    private AssessmentChainTracker assessmentChainTracker;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private MigrationFollowUpGate followUpGate;

    @InjectMocks
    private MigrationFixatorChain chain;

    private static DataQualityFixatorPipeline pipeline(String name, int order) {
        var pipeline = new DataQualityFixatorPipeline();
        pipeline.setPipelineName(name);
        pipeline.setMigrationOrder(order);
        return pipeline;
    }

    private static DataQualityFixatorPipeline pipeline(String name, int order,
                                                       List<String> migratedTypeFilter) {
        var pipeline = pipeline(name, order);
        pipeline.setMigratedTypeFilter(migratedTypeFilter);
        return pipeline;
    }

    @Test
    public void shouldRunTheFirstPipelineInOrderAndHandTheRestToTheNextStep() {
        // given
        when(pipelineRepository
            .findAllByIsMandatoryAfterMigrationTrueAndMigrationOrderNotNullOrderByMigrationOrderAsc())
            .thenReturn(List.of(pipeline("first", 1), pipeline("second", 2)));
        var onComplete = ArgumentCaptor.forClass(IntConsumer.class);
        when(assessmentChainTracker.open(onComplete.capture())).thenReturn("chain-1");

        // when
        chain.handle(new MigrationFixatorStepEvent("run-1", SINCE, 9, List.of("PERSON"), null));

        // then
        var order = inOrder(fixatorRunService, assessmentChainTracker);
        order.verify(fixatorRunService).runPipelineForMigration("first", SINCE, 9, "chain-1");
        order.verify(assessmentChainTracker).complete("chain-1");
        verify(followUpGate, never()).release(any(), any());

        // when
        onComplete.getValue().accept(3);

        // then
        var next = ArgumentCaptor.forClass(MigrationFixatorStepEvent.class);
        verify(applicationEventPublisher).publishEvent(next.capture());
        assertEquals(List.of("second"), next.getValue().remainingPipelineNames());
        assertEquals(SINCE, next.getValue().assessedSince());
        assertEquals(List.of("PERSON"), next.getValue().migratedEntityTypes());
    }

    @Test
    public void shouldSelectOnlyPipelinesMatchingTheMigratedTypeOrItsParent() {
        // given
        when(pipelineRepository
            .findAllByIsMandatoryAfterMigrationTrueAndMigrationOrderNotNullOrderByMigrationOrderAsc())
            .thenReturn(List.of(
                pipeline("persons", 1, List.of("PERSON")),
                pipeline("documents", 2, List.of("DOCUMENT")),
                pipeline("theses", 3, List.of("THESIS")),
                pipeline("everything", 4, List.of())));
        var onComplete = ArgumentCaptor.forClass(IntConsumer.class);
        when(assessmentChainTracker.open(onComplete.capture())).thenReturn("chain-4");

        // when
        chain.handle(new MigrationFixatorStepEvent("run-1", SINCE, 9,
            List.of("THESIS", "DOCUMENT"), null));
        onComplete.getValue().accept(0);

        // then
        verify(fixatorRunService).runPipelineForMigration("documents", SINCE, 9, "chain-4");
        var next = ArgumentCaptor.forClass(MigrationFixatorStepEvent.class);
        verify(applicationEventPublisher).publishEvent(next.capture());
        assertEquals(List.of("theses", "everything"), next.getValue().remainingPipelineNames());
    }

    @Test
    public void shouldRunEveryPipelineWhenTheRunHasNoMigratedType() {
        // given
        when(pipelineRepository
            .findAllByIsMandatoryAfterMigrationTrueAndMigrationOrderNotNullOrderByMigrationOrderAsc())
            .thenReturn(List.of(pipeline("persons", 1, List.of("PERSON"))));
        when(assessmentChainTracker.open(any())).thenReturn("chain-5");

        // when
        chain.handle(new MigrationFixatorStepEvent("run-1", SINCE, 9, List.of(), null));

        // then
        verify(fixatorRunService).runPipelineForMigration("persons", SINCE, 9, "chain-5");
    }

    @Test
    public void shouldReleaseTheGateWhenNoPipelineMatchesTheMigratedType() {
        // given
        when(pipelineRepository
            .findAllByIsMandatoryAfterMigrationTrueAndMigrationOrderNotNullOrderByMigrationOrderAsc())
            .thenReturn(List.of(pipeline("documents", 1, List.of("DOCUMENT"))));

        // when
        chain.handle(new MigrationFixatorStepEvent("run-1", SINCE, 9, List.of("PERSON"), null));

        // then
        verify(fixatorRunService, never()).runPipelineForMigration(anyString(), any(), any(),
            any());
        verify(followUpGate).release("run-1", "fixators finished");
    }

    @Test
    public void shouldRunTheGivenRemainingPipelineWithoutReloadingThem() {
        // given
        when(assessmentChainTracker.open(any())).thenReturn("chain-2");

        // when
        chain.handle(new MigrationFixatorStepEvent("run-1", SINCE, 9, List.of("PERSON"),
            List.of("second")));

        // then
        verify(pipelineRepository, never())
            .findAllByIsMandatoryAfterMigrationTrueAndMigrationOrderNotNullOrderByMigrationOrderAsc();
        verify(fixatorRunService).runPipelineForMigration("second", SINCE, 9, "chain-2");
    }

    @Test
    public void shouldStopWhenNoPipelineRemains() {
        // when
        chain.handle(new MigrationFixatorStepEvent("run-1", SINCE, 9, List.of("PERSON"),
            List.of()));

        // then
        verify(assessmentChainTracker, never()).open(any());
        verify(fixatorRunService, never()).runPipelineForMigration(anyString(), any(), any(),
            any());
        verify(followUpGate).release("run-1", "fixators finished");
    }

    @Test
    public void shouldReleaseTheChainWhenThePipelineFails() {
        // given
        when(assessmentChainTracker.open(any())).thenReturn("chain-3");
        doThrow(new IllegalStateException("broken")).when(fixatorRunService)
            .runPipelineForMigration("first", SINCE, 9, "chain-3");

        // when
        chain.handle(new MigrationFixatorStepEvent("run-1", SINCE, 9, List.of("PERSON"),
            List.of("first")));

        // then
        verify(assessmentChainTracker).complete("chain-3");
    }
}
