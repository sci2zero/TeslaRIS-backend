package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import rs.teslaris.core.model.skgif.researchproduct.ResearchProduct;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.model.common.ExportPersonName;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.service.impl.SKGIFExportServiceImpl;
import rs.teslaris.exporter.util.skgif.SKGIFFilterCriteria;
import rs.teslaris.exporter.util.skgif.SKGIFLocalIdentifier;

@SpringBootTest
public class SKGIFExportServiceTest {

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private SKGIFExportServiceImpl skgifExportService;

    private static ExportFunding funding(Integer id) {
        var funding = new ExportFunding();
        funding.setDatabaseId(id);
        return funding;
    }

    private static ExportDocument fundedDocument(Integer... fundingIds) {
        var document = new ExportDocument();
        document.setDatabaseId(1);
        document.setType(ExportPublicationType.JOURNAL_PUBLICATION);
        document.setFundingIds(List.of(fundingIds));
        return document;
    }

    @Test
    void shouldReturnSKGIFResponseWhenEntityExists() {
        // given
        var localIdentifier = 123;
        var exportPerson = new ExportPerson();
        exportPerson.setDatabaseId(localIdentifier);
        exportPerson.setName(new ExportPersonName("John", "", "Doe"));

        when(mongoTemplate.find(any(Query.class), eq(ExportPerson.class)))
            .thenReturn(List.of(exportPerson));

        // when
        var result =
            skgifExportService.getEntityById(ExportPerson.class, localIdentifier, false, null);

        // then
        assertNotNull(result);
        verify(mongoTemplate).find(any(Query.class), eq(ExportPerson.class));
    }

    @Test
    void shouldThrowNotFoundExceptionWhenEntityDoesNotExist() {
        // given
        var localIdentifier = 999;
        when(mongoTemplate.find(any(Query.class), eq(ExportPerson.class)))
            .thenReturn(Collections.emptyList());

        // when & then
        assertThrows(NotFoundException.class, () ->
            skgifExportService.getEntityById(ExportPerson.class, localIdentifier, false, null));
    }

    @Test
    void shouldThrowRuntimeExceptionWhenConversionFails() {
        // given
        var localIdentifier = 123;
        var exportPerson = new ExportPerson();
        exportPerson.setDatabaseId(localIdentifier);

        when(mongoTemplate.find(any(Query.class), eq(ExportPerson.class)))
            .thenReturn(List.of(exportPerson));

        // when & then
        assertThrows(RuntimeException.class, () ->
            skgifExportService.getEntityById(ExportPerson.class, localIdentifier, false, null));
    }

    @Test
    void shouldReturnSKGIFListResponseWithPagination() {
        // given
        var pageable = PageRequest.of(0, 10);
        var exportPersons = List.of(new ExportPerson(), new ExportPerson());
        var totalCount = 25L;

        when(mongoTemplate.count(any(Query.class), eq(ExportPerson.class)))
            .thenReturn(totalCount);
        when(mongoTemplate.find(any(Query.class), eq(ExportPerson.class)))
            .thenReturn(exportPersons);

        // when
        var result = skgifExportService.getEntitiesFiltered(
            ExportPerson.class, null, false, new SKGIFFilterCriteria(""),
            LocalDate.of(2020, 1, 1),
            LocalDate.of(2024, 1, 1),
            pageable, "http://example.com?page=0&page_size=50");

        // then
        assertNotNull(result);
        assertNotNull(result.getMeta());
        assertEquals(totalCount, result.getMeta().getPartOf().getTotalItems());
        assertNotNull(result.getGraph());

        verify(mongoTemplate).count(any(Query.class), eq(ExportPerson.class));
        verify(mongoTemplate).find(any(Query.class), eq(ExportPerson.class));
    }

    @Test
    void shouldFilterNullConversions() {
        // given
        var pageable = PageRequest.of(0, 10);
        var exportPersons = List.of(new ExportPerson(), new ExportPerson());
        var totalCount = 25L;

        when(mongoTemplate.count(any(Query.class), eq(ExportPerson.class)))
            .thenReturn(totalCount);
        when(mongoTemplate.find(any(Query.class), eq(ExportPerson.class)))
            .thenReturn(exportPersons);

        // when
        var result = skgifExportService.getEntitiesFiltered(
            ExportPerson.class, null, false, new SKGIFFilterCriteria(""),
            LocalDate.of(2020, 1, 1),
            LocalDate.of(2024, 1, 1),
            pageable, "http://example.com?page=0&page_size=50");

        // then
        assertNotNull(result);
        assertTrue(result.getGraph().stream().allMatch(Objects::nonNull));
    }

    @Test
    void shouldHandleEmptyResults() {
        // given
        var pageable = PageRequest.of(0, 10);
        var totalCount = 0L;

        when(mongoTemplate.count(any(Query.class), eq(ExportPerson.class)))
            .thenReturn(totalCount);
        when(mongoTemplate.find(any(Query.class), eq(ExportPerson.class)))
            .thenReturn(Collections.emptyList());

        // when
        var result = skgifExportService.getEntitiesFiltered(
            ExportPerson.class, null, false, new SKGIFFilterCriteria(""),
            LocalDate.of(2020, 1, 1),
            LocalDate.of(2024, 1, 1),
            pageable, "http://example.com?page=0&page_size=50");

        // then
        assertNotNull(result);
        assertEquals(0, result.getMeta().getPartOf().getTotalItems());
        assertTrue(result.getGraph().isEmpty());
    }

    @Test
    void shouldApplyDocumentTypeConstraintsForVenue() {
        // given
        var pageable = PageRequest.of(0, 10);
        var exportDocuments = List.of(new ExportDocument());
        var totalCount = 5L;

        when(mongoTemplate.count(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(totalCount);
        when(mongoTemplate.find(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(exportDocuments);

        // when
        var result = skgifExportService.getEntitiesFiltered(
            ExportDocument.class, null, true, new SKGIFFilterCriteria(""),
            LocalDate.of(2020, 1, 1),
            LocalDate.of(2024, 1, 1),
            pageable, "http://example.com?page=0&page_size=50");

        // then
        assertNotNull(result);
        verify(mongoTemplate).count(any(Query.class), eq(ExportDocument.class));
        verify(mongoTemplate).find(any(Query.class), eq(ExportDocument.class));
    }

    @Test
    void shouldApplyDocumentTypeConstraintsForNonVenue() {
        // given
        var pageable = PageRequest.of(0, 10);
        var exportDocuments = List.of(new ExportDocument());
        var totalCount = 5L;

        when(mongoTemplate.count(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(totalCount);
        when(mongoTemplate.find(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(exportDocuments);

        // when
        var result = skgifExportService.getEntitiesFiltered(
            ExportDocument.class, null, false, new SKGIFFilterCriteria(""),
            LocalDate.of(2020, 1, 1),
            LocalDate.of(2024, 1, 1),
            pageable, "http://example.com?page=0&page_size=50");

        // then
        assertNotNull(result);
        verify(mongoTemplate).count(any(Query.class), eq(ExportDocument.class));
        verify(mongoTemplate).find(any(Query.class), eq(ExportDocument.class));
    }

    @Test
    void shouldLinkProductOnlyToVisibleFundings() {
        // given
        when(mongoTemplate.find(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(List.of(fundedDocument(3, 4)));
        when(mongoTemplate.find(any(Query.class), eq(ExportFunding.class)))
            .thenReturn(List.of(funding(3)));

        // when
        var result = skgifExportService.getEntityById(ExportDocument.class, 1, false, null);

        // then
        var product = (ResearchProduct) result.getGraph().getFirst();
        assertEquals(List.of(SKGIFLocalIdentifier.of(SKGIFLocalIdentifier.GRANT, 3)),
            product.getFunding());

        var fundingQuery = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(fundingQuery.capture(), eq(ExportFunding.class));
        assertEquals(false, fundingQuery.getValue().getQueryObject().get("deleted"));
    }

    @Test
    void shouldLinkListedProductsOnlyToVisibleFundings() {
        // given
        when(mongoTemplate.find(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(List.of(fundedDocument(3, 4), fundedDocument(4)));
        when(mongoTemplate.find(any(Query.class), eq(ExportFunding.class)))
            .thenReturn(List.of(funding(3)));

        // when
        var result = skgifExportService.getEntitiesFiltered(ExportDocument.class, null, false,
            new SKGIFFilterCriteria(""), null, null, PageRequest.of(0, 10),
            "http://example.com?page=0&page_size=10");

        // then
        var first = (ResearchProduct) result.getGraph().get(0);
        var second = (ResearchProduct) result.getGraph().get(1);
        assertEquals(List.of(SKGIFLocalIdentifier.of(SKGIFLocalIdentifier.GRANT, 3)),
            first.getFunding());
        assertNull(second.getFunding());
        verify(mongoTemplate).find(any(Query.class), eq(ExportFunding.class));
    }

    @Test
    void shouldNotFindProductsByHiddenFunding() {
        // given
        when(mongoTemplate.find(any(Query.class), eq(ExportFunding.class)))
            .thenReturn(List.of());
        when(mongoTemplate.find(any(Query.class), eq(ExportDocument.class)))
            .thenReturn(List.of());

        // when
        skgifExportService.getEntitiesFiltered(ExportDocument.class, null, false,
            new SKGIFFilterCriteria("funding.local_identifier:grant-4"), null, null,
            PageRequest.of(0, 10), "http://example.com?page=0&page_size=10");

        // then
        var fundingQuery = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(fundingQuery.capture(), eq(ExportFunding.class));
        assertEquals(4, fundingQuery.getValue().getQueryObject().get("database_id"));
        assertEquals(false, fundingQuery.getValue().getQueryObject().get("deleted"));

        var productQuery = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(productQuery.capture(), eq(ExportDocument.class));
        assertEquals(new Document("$in", List.of()),
            productQuery.getValue().getQueryObject().get("funding_ids"));
    }
}
