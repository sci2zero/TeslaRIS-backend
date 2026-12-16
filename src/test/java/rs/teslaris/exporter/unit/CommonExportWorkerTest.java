package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Collection;
import java.util.Date;
import java.util.List;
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
import rs.teslaris.exporter.model.common.CommonExportState;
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

        verify(mongoTemplate, never()).remove(any(Query.class), eq(ExportDocument.class));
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
        verify(mongoTemplate).remove(any(Query.class), eq(ExportDocument.class));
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
        verify(mongoTemplate).remove(any(Query.class), eq(ExportDocument.class));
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

    @Test
    public void shouldNotMoveTheStateWhenTheThresholdIsReached() {
        // When
        exportFiveWithFailures(Set.of(1, 2, 3));

        // Then
        verify(mongoTemplate, times(2)).save(any(ExportDocument.class));
        verify(mongoTemplate, never()).save(any(CommonExportState.class));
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
    }
}
