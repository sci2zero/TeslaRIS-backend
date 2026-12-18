package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.util.ReflectionTestUtils;
import rs.teslaris.exporter.model.common.CommonExportFailure;
import rs.teslaris.exporter.model.common.CommonExportState;
import rs.teslaris.exporter.model.common.CommonExportStatus;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.service.impl.CommonExportWorkerImpl;
import rs.teslaris.exporter.util.ModifiedEntitySource;

@SpringBootTest
public class CommonExportWorkerTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private CommonExportWorkerImpl commonExportWorker;


    private void exportOneTombstone() {
        var tombstone = new ExportDocument();
        tombstone.setDatabaseId(5);
        tombstone.setType(ExportPublicationType.THESIS);
        tombstone.setDeleted(true);

        commonExportWorker.exportEntities(
            (pageable, allTime, since, failedIds) -> new PageImpl<>(List.of(5)),
            (Integer entity, Boolean computeRelations) -> tombstone,
            ExportDocument.class,
            entity -> entity,
            true,
            ExportPublicationType.THESIS,
            "THESIS");
    }

    @Test
    public void shouldKeepTheMetadataOfARecordThatBecameATombstone() {
        // Given
        var existingRecord = new ExportDocument();
        existingRecord.setDatabaseId(5);
        existingRecord.setOpenAccess(true);
        existingRecord.setDeleted(false);

        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(existingRecord);

        // When
        exportOneTombstone();

        // Then
        var captor = ArgumentCaptor.forClass(Update.class);
        verify(mongoTemplate).updateFirst(any(Query.class), captor.capture(),
            eq(ExportDocument.class));
        assertTrue(captor.getValue().getUpdateObject().toJson().contains("\"deleted\": true"));

        verify(mongoTemplate, never()).findAndRemove(any(Query.class), eq(ExportDocument.class));
        verify(mongoTemplate, never()).save(any(ExportDocument.class));
    }

    @Test
    public void shouldNotWriteARecordThatIsATombstoneAlready() {
        // Given
        var existingRecord = new ExportDocument();
        existingRecord.setDatabaseId(5);
        existingRecord.setDeleted(true);

        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(existingRecord);

        // When
        exportOneTombstone();

        // Then
        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(Update.class),
            eq(ExportDocument.class));
        verify(mongoTemplate, never()).save(any(ExportDocument.class));
    }

    @Test
    public void shouldWriteATombstoneOfARecordThatWasNeverExported() {
        // Given
        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class))).thenReturn(null);

        // When
        exportOneTombstone();

        // Then
        verify(mongoTemplate).findAndRemove(any(Query.class), eq(ExportDocument.class));
        verify(mongoTemplate).save(argThat((Object saved) ->
            saved instanceof ExportDocument document && document.getDeleted()));
    }

    @Test
    public void shouldReplaceTheRecordOfAnEntityThatIsNotATombstone() {
        // Given
        var exportDocument = new ExportDocument();
        exportDocument.setDatabaseId(5);
        exportDocument.setDeleted(false);

        // When
        commonExportWorker.exportEntities(
            (pageable, allTime, since, failedIds) -> new PageImpl<>(List.of(5)),
            (Integer entity, Boolean computeRelations) -> exportDocument,
            ExportDocument.class,
            entity -> entity,
            true,
            ExportPublicationType.THESIS,
            "THESIS");

        // Then
        verify(mongoTemplate).findAndRemove(any(Query.class), eq(ExportDocument.class));
        verify(mongoTemplate).save(exportDocument);
        verify(mongoTemplate, never()).findOne(any(Query.class), eq(ExportDocument.class));
    }

    private void exportWithFailures(ModifiedEntitySource<Integer> source,
                                    Set<Integer> failing) {
        ReflectionTestUtils.setField(commonExportWorker, "failedRunThreshold", 3);

        commonExportWorker.exportEntities(
            source,
            (Integer entity, Boolean computeRelations) -> {
                if (failing.contains(entity)) {
                    throw new IllegalStateException("Broken record");
                }

                var exportDocument = new ExportDocument();
                exportDocument.setDatabaseId(entity);
                exportDocument.setDeleted(false);
                return exportDocument;
            },
            ExportDocument.class,
            entity -> entity,
            false,
            ExportPublicationType.THESIS,
            "THESIS");
    }

    private void exportFiveWithFailures(Set<Integer> failing) {
        exportWithFailures((pageable, allTime, since, failedIds) ->
            new PageImpl<>(IntStream.rangeClosed(1, 5).boxed().toList()), failing);
    }

    @Test
    public void shouldExportEverythingWhenThereWasNoSuccessfulRun() {
        // Given
        var exportedAll = new AtomicReference<Boolean>();

        // When
        exportWithFailures((pageable, allTime, since, failedIds) -> {
            exportedAll.set(allTime);
            return new PageImpl<>(List.of());
        }, Set.of());

        // Then
        assertTrue(exportedAll.get());
    }

    @Test
    public void shouldContinueFromTheLastSuccessfulRunAndRetryItsFailures() {
        // Given
        var lastRun = new Date(1_700_000_000_000L);
        when(mongoTemplate.findById("THESIS", CommonExportState.class))
            .thenReturn(new CommonExportState("THESIS", lastRun, List.of(7, 9)));

        var exportedAll = new AtomicReference<Boolean>();
        var usedSince = new AtomicReference<Date>();
        var retriedIds = new AtomicReference<Collection<Integer>>();

        // When
        exportWithFailures((pageable, allTime, since, failedIds) -> {
            exportedAll.set(allTime);
            usedSince.set(since);
            retriedIds.set(failedIds);
            return new PageImpl<>(List.of());
        }, Set.of());

        // Then
        assertFalse(exportedAll.get());
        assertEquals(Date.from(lastRun.toInstant().minus(Duration.ofHours(1))), usedSince.get());
        assertEquals(List.of(7, 9), retriedIds.get());
        verify(mongoTemplate).save(argThat((Object saved) ->
            saved instanceof CommonExportState state && state.getFailedIds().isEmpty() &&
                state.getLastSuccessfulRun().after(lastRun)));
    }

    @Test
    public void shouldKeepTheFailedIdsOfARunBelowTheThreshold() {
        // When
        exportFiveWithFailures(Set.of(2, 4));

        // Then
        verify(mongoTemplate, times(3)).save(any(ExportDocument.class));
        verify(mongoTemplate).save(argThat((Object saved) ->
            saved instanceof CommonExportState state &&
                state.getFailedIds().equals(List.of(2, 4))));
    }

    private CommonExportState savedState() {
        var captor = ArgumentCaptor.forClass(Object.class);
        verify(mongoTemplate, atLeastOnce()).save(captor.capture());

        return captor.getAllValues().stream()
            .filter(CommonExportState.class::isInstance)
            .map(CommonExportState.class::cast)
            .reduce((first, second) -> second)
            .orElseThrow();
    }

    private CommonExportState existingState(List<Integer> failedIds) {
        var state = new CommonExportState("THESIS", new Date(1_700_000_000_000L), failedIds);
        when(mongoTemplate.findById("THESIS", CommonExportState.class)).thenReturn(state);
        return state;
    }

    private boolean exportsEverything() {
        var exportedAll = new AtomicReference<Boolean>();

        exportWithFailures((pageable, allTime, since, failedIds) -> {
            exportedAll.set(allTime);
            return new PageImpl<>(List.of());
        }, Set.of());

        return exportedAll.get();
    }

    private Date exportedDate(List<Integer> failedIds, Date previousDate, Date modifiedAt) {
        existingState(failedIds);

        if (Objects.nonNull(previousDate)) {
            var previousRecord = new ExportDocument();
            previousRecord.setLastUpdated(previousDate);
            when(mongoTemplate.findAndRemove(any(Query.class), eq(ExportDocument.class)))
                .thenReturn(previousRecord);
        }

        var exportDocument = new ExportDocument();
        exportDocument.setDatabaseId(5);
        exportDocument.setDeleted(false);
        exportDocument.setLastUpdated(modifiedAt);

        commonExportWorker.exportEntities(
            (pageable, allTime, since, ids) -> new PageImpl<>(List.of(5)),
            (Integer entity, Boolean computeRelations) -> exportDocument,
            ExportDocument.class,
            entity -> entity,
            false,
            ExportPublicationType.THESIS,
            "THESIS");

        return exportDocument.getLastUpdated();
    }

    @Test
    public void shouldKeepTheLastSuccessfulRunWhenTheThresholdIsReached() {
        // Given
        existingState(List.of());

        // When
        exportFiveWithFailures(Set.of(1, 2, 3));

        // Then
        var state = savedState();
        verify(mongoTemplate, times(2)).save(any(ExportDocument.class));
        assertEquals(new Date(1_700_000_000_000L), state.getLastSuccessfulRun());
        assertEquals(CommonExportStatus.FAILED, state.getStatus());
        assertEquals(List.of(1, 2, 3), state.getFailedIds());
        assertEquals(2, state.getExportedCount());
        assertEquals(3, state.getFailedCount());
    }

    @Test
    public void shouldSaveTheReasonsAndKeepTheFirstFailureDate() {
        // Given
        var failingSince = new Date(1_600_000_000_000L);
        var previousState = existingState(List.of(2));
        previousState.setFailures(
            List.of(new CommonExportFailure(2, "Old reason", failingSince)));

        // When
        exportFiveWithFailures(Set.of(2, 4));

        // Then
        var state = savedState();
        assertEquals(CommonExportStatus.SUCCESSFUL_WITH_FAILURES, state.getStatus());
        assertEquals(2, state.getFailures().size());
        assertEquals("Broken record", state.getFailures().getFirst().getReason());
        assertEquals(failingSince, state.getFailures().getFirst().getFailingSince());
        assertEquals(state.getStartedAt(), state.getFailures().getLast().getFailingSince());
    }

    @Test
    public void shouldLimitTheStoredFailuresButKeepAllIds() {
        // When
        var ids = IntStream.rangeClosed(1, 1200).boxed().toList();
        exportWithFailures((pageable, allTime, since, failedIds) -> {
            var start = (int) pageable.getOffset();
            return new PageImpl<>(
                ids.subList(start, Math.min(start + pageable.getPageSize(), ids.size())));
        }, Set.copyOf(ids.subList(0, 1150)));

        // Then
        var state = savedState();
        assertEquals(1000, state.getFailures().size());
        assertEquals(1150, state.getFailedIds().size());
        assertEquals(1150, state.getFailedCount());
    }

    @Test
    public void shouldExportEverythingAgainWhenTooManyRecordsFailed() {
        existingState(IntStream.rangeClosed(1, 1001).boxed().toList());

        assertTrue(exportsEverything());
    }

    @Test
    public void shouldExportEverythingAgainWhenAFullExportWasInterrupted() {
        var state = existingState(List.of());
        state.setFullExport(true);
        state.setStatus(CommonExportStatus.FAILED);
        state.setRunError("Interrupted");

        assertTrue(exportsEverything());
    }

    @Test
    public void shouldOnlyRetryTheFailuresOfAFullExportThatReachedTheThreshold() {
        var state = existingState(List.of(1, 2, 3));
        state.setFullExport(true);
        state.setStatus(CommonExportStatus.FAILED);

        assertFalse(exportsEverything());
    }

    @Test
    public void shouldSetANewDateWhenARetrySucceeds() {
        var testStart = new Date();

        assertFalse(exportedDate(List.of(5), null, new Date(1_000L)).before(testStart));
    }

    @Test
    public void shouldNotMoveTheExportDateBack() {
        assertEquals(new Date(9_000L),
            exportedDate(List.of(), new Date(9_000L), new Date(1_000L)));
    }

    @Test
    public void shouldUseTheModificationDateWhenItIsNewer() {
        assertEquals(new Date(9_000L),
            exportedDate(List.of(), new Date(1_000L), new Date(9_000L)));
    }

    @Test
    public void shouldStopTheRunWhenTheStorageIsUnreachable() {
        // Given
        when(mongoTemplate.save(any(ExportDocument.class)))
            .thenThrow(new DataAccessResourceFailureException("Mongo is down"));

        // When
        assertThrows(DataAccessResourceFailureException.class,
            () -> exportFiveWithFailures(Set.of()));

        // Then
        verify(mongoTemplate).save(any(ExportDocument.class));
        verify(mongoTemplate, never()).save(any(CommonExportState.class));

        var captor = ArgumentCaptor.forClass(Update.class);
        verify(mongoTemplate).updateFirst(any(Query.class), captor.capture(),
            eq(CommonExportState.class));
        assertTrue(captor.getValue().getUpdateObject().toJson().contains("Mongo is down"));
    }
}
