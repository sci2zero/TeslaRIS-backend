package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.service.impl.CommonExportWorkerImpl;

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
            (Pageable pageable, Boolean allTime) -> new PageImpl<>(List.of(5)),
            (Integer entity, Boolean computeRelations) -> tombstone,
            ExportDocument.class,
            entity -> entity,
            true,
            ExportPublicationType.THESIS);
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
        verify(mongoTemplate, never()).save(any());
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
        verify(mongoTemplate, never()).save(any());
    }

    @Test
    public void shouldWriteATombstoneOfARecordThatWasNeverExported() {
        // Given
        when(mongoTemplate.findOne(any(Query.class), eq(ExportDocument.class))).thenReturn(null);

        // When
        exportOneTombstone();

        // Then
        var captor = ArgumentCaptor.forClass(ExportDocument.class);
        verify(mongoTemplate).remove(any(Query.class), eq(ExportDocument.class));
        verify(mongoTemplate).save(captor.capture());
        assertEquals(true, captor.getValue().getDeleted());
    }

    @Test
    public void shouldReplaceTheRecordOfAnEntityThatIsNotATombstone() {
        // Given
        var exportDocument = new ExportDocument();
        exportDocument.setDatabaseId(5);
        exportDocument.setDeleted(false);

        // When
        commonExportWorker.exportEntities(
            (Pageable pageable, Boolean allTime) -> new PageImpl<>(List.of(5)),
            (Integer entity, Boolean computeRelations) -> exportDocument,
            ExportDocument.class,
            entity -> entity,
            true,
            ExportPublicationType.THESIS);

        // Then
        verify(mongoTemplate).remove(any(Query.class), eq(ExportDocument.class));
        verify(mongoTemplate).save(exportDocument);
        verify(mongoTemplate, never()).findOne(any(Query.class), eq(ExportDocument.class));
    }
}
