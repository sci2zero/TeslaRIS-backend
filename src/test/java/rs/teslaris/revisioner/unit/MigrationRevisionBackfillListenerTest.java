package rs.teslaris.revisioner.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
import rs.teslaris.core.applicationevent.MigrationRunFinishedEvent;
import rs.teslaris.core.util.migration.MigrationFollowUpGate;
import rs.teslaris.revisioner.model.MigrationFixatorStepEvent;
import rs.teslaris.revisioner.service.interfaces.RevisionService;
import rs.teslaris.revisioner.util.AssessmentChainTracker;
import rs.teslaris.revisioner.util.MigrationRevisionBackfillListener;
import rs.teslaris.revisioner.util.ModifiedEntityFinder;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class MigrationRevisionBackfillListenerTest {

    private static final Instant START = Instant.parse("2026-12-01T10:00:00Z");

    private static final Instant END = Instant.parse("2026-12-01T11:00:00Z");

    @Mock
    private RevisionService revisionService;

    @Mock
    private ModifiedEntityFinder modifiedEntityFinder;

    @Mock
    private AssessmentChainTracker assessmentChainTracker;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private MigrationFollowUpGate followUpGate;

    @InjectMocks
    private MigrationRevisionBackfillListener listener;

    @Test
    public void shouldRecordANewMajorLineForEveryEntityUpdatedInTheRunWindow() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-1", "hydrator", List.of("PERSON"), Set.of("PERSON"),
                null,
                START, END, false, null);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(7, 8), "THESIS", List.of(3)));

        // when
        listener.handle(event);

        // then
        verify(revisionService).recordRevisionFromCurrentState("PERSON", 7, null, null);
        verify(revisionService).recordRevisionFromCurrentState("PERSON", 8, null, null);
        verify(revisionService).recordRevisionFromCurrentState("THESIS", 3, null, null);
        verify(revisionService, never()).createRevisionFromCurrentState(any(), any(), any());
    }

    @Test
    public void shouldLeaveTheCreatedEntitiesOfTheRun() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-2", "hydrator", List.of("PERSON"), Set.of("PERSON"),
                Map.of("PERSON", List.of(1)), START, END, false, null);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(2)));

        // when
        listener.handle(event);

        // then
        verify(revisionService).recordRevisionFromCurrentState("PERSON", 2, null, null);
        verify(revisionService, never()).recordRevisionFromCurrentState("PERSON", 1, null, null);
        verify(revisionService, never()).createRevisionFromCurrentState(any(), any(), any());
    }

    @Test
    public void shouldDoNothingWhenNothingWasUpdatedInTheRunWindow() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-3", "hydrator", List.of("PERSON"), Set.of("PERSON"),
                null,
                START, END, false, null);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(Map.of());

        // when
        listener.handle(event);

        // then
        verifyNoInteractions(revisionService);
    }

    @Test
    public void shouldNotLookWhenTheRunHasNoWindow() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-4", "hydrator", List.of("PERSON"), Set.of("PERSON"),
                null,
                null, END, false, null);

        // when
        listener.handle(event);

        // then
        verifyNoInteractions(modifiedEntityFinder, revisionService);
    }

    @Test
    public void shouldOpenNoChainWhenFixatorsWereNotAskedFor() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-5", "hydrator", List.of("PERSON"), Set.of(), null,
                START, END, false, 9);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(4)));

        // when
        listener.handle(event);

        // then
        verify(assessmentChainTracker, never()).open(any());
        verify(revisionService).recordRevisionFromCurrentState("PERSON", 4, null, null);
    }

    @Test
    public void shouldBackfillWithinAChainAndReleaseItWhenFixatorsWereAskedFor() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-6", "hydrator", List.of("PERSON"), Set.of(), null,
                START, END, true, 9);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(4)));
        when(assessmentChainTracker.open(any())).thenReturn("chain-1");

        // when
        listener.handle(event);

        // then
        verify(revisionService).recordRevisionFromCurrentState("PERSON", 4, null, "chain-1");
        verify(assessmentChainTracker).complete("chain-1");
    }

    @Test
    public void shouldStartTheFixatorsOnceTheChainCompletesWithAssessments() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-7", "hydrator", List.of("PERSON"), Set.of(), null,
                START, END, true, 9);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(4)));
        var onComplete = ArgumentCaptor.forClass(IntConsumer.class);
        when(assessmentChainTracker.open(onComplete.capture())).thenReturn("chain-2");

        // when
        listener.handle(event);
        onComplete.getValue().accept(1);

        // then
        var step = ArgumentCaptor.forClass(MigrationFixatorStepEvent.class);
        verify(applicationEventPublisher).publishEvent(step.capture());
        assertEquals("run-7", step.getValue().runId());
        assertEquals(9, step.getValue().userId());
        assertEquals(List.of("PERSON"), step.getValue().migratedEntityTypes());
        assertNull(step.getValue().remainingPipelineNames());
    }

    @Test
    public void shouldNotStartTheFixatorsWhenNothingWasReassessed() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-8", "hydrator", List.of("PERSON"), Set.of(), null,
                START, END, true, 9);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(4)));
        var onComplete = ArgumentCaptor.forClass(IntConsumer.class);
        when(assessmentChainTracker.open(onComplete.capture())).thenReturn("chain-3");

        // when
        listener.handle(event);
        onComplete.getValue().accept(0);

        // then
        verify(applicationEventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    public void shouldOpenNoChainWithoutAUserToRunTheFixatorsAs() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-9", "hydrator", List.of("PERSON"), Set.of(), null,
                START, END, true, null);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(4)));

        // when
        listener.handle(event);

        // then
        verify(assessmentChainTracker, never()).open(any());
        verify(revisionService).recordRevisionFromCurrentState("PERSON", 4, null, null);
    }

    @Test
    public void shouldReleaseTheGateOnceTheBackfillFinishesWithoutFixators() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-10", "hydrator", List.of("PERSON"), Set.of(), null,
                START, END, false, 9);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(4)));

        // when
        listener.handle(event);

        // then
        verify(followUpGate).release("run-10", "backfill finished");
    }

    @Test
    public void shouldReleaseTheGateWhenNothingWasUpdated() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-11", "hydrator", List.of("PERSON"), Set.of(), null,
                START, END, true, 9);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(Map.of());

        // when
        listener.handle(event);

        // then
        verify(followUpGate).release("run-11", "backfill finished");
    }

    @Test
    public void shouldLeaveTheGateToTheFixatorChain() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-12", "hydrator", List.of("PERSON"), Set.of(), null,
                START, END, true, 9);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(4)));
        when(assessmentChainTracker.open(any())).thenReturn("chain-4");

        // when
        listener.handle(event);

        // then
        verify(followUpGate, never()).release(any(), any());
    }

    @Test
    public void shouldReleaseTheGateWhenTheChainReassessedNothing() {
        // given
        var event =
            new MigrationRunFinishedEvent("run-13", "hydrator", List.of("PERSON"), Set.of(), null,
                START, END, true, 9);
        when(modifiedEntityFinder.findUpdatedBetween(START, END)).thenReturn(
            Map.of("PERSON", List.of(4)));
        var onComplete = ArgumentCaptor.forClass(IntConsumer.class);
        when(assessmentChainTracker.open(onComplete.capture())).thenReturn("chain-5");

        // when
        listener.handle(event);
        onComplete.getValue().accept(0);

        // then
        verify(followUpGate).release("run-13", "fixators skipped, nothing reassessed");
    }
}
