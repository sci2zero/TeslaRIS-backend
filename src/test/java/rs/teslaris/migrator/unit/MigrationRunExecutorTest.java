package rs.teslaris.migrator.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import rs.teslaris.core.applicationevent.MigrationRunFinishedEvent;
import rs.teslaris.core.util.migration.MigrationFollowUpGate;
import rs.teslaris.migrator.model.MigrationRun;
import rs.teslaris.migrator.model.MigrationRunStatus;
import rs.teslaris.migrator.pipeline.MigrationPipeline;
import rs.teslaris.migrator.pipeline.MigrationPipelineRunner;
import rs.teslaris.migrator.pipeline.ResolvedPipeline;
import rs.teslaris.migrator.pipeline.RunScopedCache;
import rs.teslaris.migrator.repository.MigrationRecordLogRepository;
import rs.teslaris.migrator.repository.MigrationRunRepository;
import rs.teslaris.migrator.service.impl.MigrationRunAnnouncer;
import rs.teslaris.migrator.service.impl.MigrationRunExecutor;
import rs.teslaris.migrator.util.MigrationEntityType;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class MigrationRunExecutorTest {

    @Mock
    private MigrationPipelineRunner pipelineRunner;

    @Mock
    private MigrationRunRepository runRepository;

    @Mock
    private MigrationRecordLogRepository recordLogRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private RunScopedCache firstCache;

    @Mock
    private RunScopedCache secondCache;

    @Mock
    private MigrationFollowUpGate followUpGate;

    private MigrationRunExecutor executor;


    @BeforeEach
    public void setUp() {
        executor = new MigrationRunExecutor(pipelineRunner, runRepository,
            List.of(firstCache, secondCache),
            new MigrationRunAnnouncer(recordLogRepository, eventPublisher, followUpGate),
            followUpGate);
        when(followUpGate.acquire(any(), any())).thenReturn(true);
    }

    @Test
    public void shouldFailTheRunWithoutRunningItWhenTheGateIsNotAcquired() {
        // given
        var run = MigrationRun.builder()
            .id("run-4")
            .source("test-source")
            .entityType(MigrationEntityType.PERSON)
            .status(MigrationRunStatus.RUNNING)
            .startedAt(Instant.now())
            .batchSize(2)
            .currentPage(0)
            .build();
        var resolved = new ResolvedPipeline<>(mock(MigrationPipeline.class),
            MigrationEntityType.PERSON);
        when(followUpGate.acquire("run-4", "test-source/PERSON")).thenReturn(false);

        // when
        executor.execute(resolved, run);

        // then
        assertEquals(MigrationRunStatus.FAILED, run.getStatus());
        verify(pipelineRunner, never()).run(any(), any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    public void shouldReleaseTheGateWhenAnnouncingFails() {
        // given
        var run = MigrationRun.builder()
            .id("run-5")
            .source("test-source")
            .entityType(MigrationEntityType.PERSON)
            .status(MigrationRunStatus.RUNNING)
            .startedAt(Instant.now())
            .batchSize(2)
            .currentPage(0)
            .build();
        var resolved = new ResolvedPipeline<>(mock(MigrationPipeline.class),
            MigrationEntityType.PERSON);
        when(recordLogRepository.findCreatedEntityTypes("run-5"))
            .thenThrow(new IllegalStateException("down"));

        // when
        executor.execute(resolved, run);

        // then
        verify(followUpGate).release("run-5", "announce failed");
    }

    @Test
    public void shouldClearEveryRunScopedCacheBeforeTheRun() {
        // given
        var run = MigrationRun.builder()
            .id("run-1")
            .source("test-source")
            .entityType(MigrationEntityType.PERSON)
            .status(MigrationRunStatus.RUNNING)
            .startedAt(Instant.now())
            .batchSize(2)
            .currentPage(0)
            .build();
        var resolved = new ResolvedPipeline<>(mock(MigrationPipeline.class),
            MigrationEntityType.PERSON);

        // when
        executor.execute(resolved, run);

        // then
        var order = inOrder(firstCache, secondCache, pipelineRunner);
        order.verify(firstCache).clearCache();
        order.verify(secondCache).clearCache();
        order.verify(pipelineRunner).run(any(), any());
    }

    @Test
    public void shouldAnnounceTheWindowOfTheRunEvenWhenItCreatedNothing() {
        // given
        var startedAt = Instant.parse("2026-12-01T10:00:00Z");
        var finishedAt = Instant.parse("2026-12-01T11:00:00Z");
        var run = MigrationRun.builder()
            .id("run-3")
            .source("test-source")
            .entityType(MigrationEntityType.PERSON)
            .status(MigrationRunStatus.RUNNING)
            .startedAt(startedAt)
            .finishedAt(finishedAt)
            .batchSize(2)
            .currentPage(0)
            .isUpdate(true)
            .build();
        var resolved = new ResolvedPipeline<>(mock(MigrationPipeline.class),
            MigrationEntityType.PERSON);

        when(recordLogRepository.findCreatedEntityTypes("run-3")).thenReturn(Set.of());

        // when
        executor.execute(resolved, run);

        // then
        var event = ArgumentCaptor.forClass(MigrationRunFinishedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());

        assertEquals(startedAt, event.getValue().updateWindowStart());
        assertEquals(finishedAt, event.getValue().updateWindowEnd());
        assertEquals(List.of("PERSON"), event.getValue().migratedEntityTypes());
        assertNull(event.getValue().createdEntityIdsByType());
        verify(recordLogRepository, never()).findTargetIdsByType(any(), any());
    }

    @Test
    public void shouldAnnounceTheMigratedSubtypeTogetherWithItsParent() {
        // given
        var run = MigrationRun.builder()
            .id("run-6")
            .source("test-source")
            .entityType(MigrationEntityType.THESIS)
            .status(MigrationRunStatus.RUNNING)
            .startedAt(Instant.parse("2026-12-01T10:00:00Z"))
            .finishedAt(Instant.parse("2026-12-01T11:00:00Z"))
            .batchSize(2)
            .currentPage(0)
            .isUpdate(true)
            .build();
        var resolved = new ResolvedPipeline<>(mock(MigrationPipeline.class),
            MigrationEntityType.THESIS);

        when(recordLogRepository.findCreatedEntityTypes("run-6")).thenReturn(Set.of());

        // when
        executor.execute(resolved, run);

        // then
        var event = ArgumentCaptor.forClass(MigrationRunFinishedEvent.class);
        verify(eventPublisher).publishEvent(event.capture());

        assertEquals(List.of("THESIS", "DOCUMENT"), event.getValue().migratedEntityTypes());
    }

    @Test
    public void shouldRunTheSamePipelineWhenCalledSynchronously() {
        // given
        var run = MigrationRun.builder()
            .id("run-2")
            .source("test-source")
            .entityType(MigrationEntityType.PERSON)
            .status(MigrationRunStatus.RUNNING)
            .startedAt(Instant.now())
            .batchSize(2)
            .currentPage(0)
            .build();
        var resolved = new ResolvedPipeline<>(mock(MigrationPipeline.class),
            MigrationEntityType.PERSON);

        // when
        executor.executeSynchronous(resolved, run);

        // then
        verify(pipelineRunner).run(any(), any());
    }
}
